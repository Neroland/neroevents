package za.co.neroland.neroevents.scavenger;

import java.util.EnumSet;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.payload.registry.CorePayloadEntities;

/**
 * A scavenger: wreck pickers in patched suits, bolted together from the same plating they come for. One type with
 * three {@link ScavengerRole roles}. It never spawns by itself; events bring them and take them away again, and a
 * spawn egg makes one that belongs to nobody.
 *
 * <p>An event's scavenger knows its event and, sometimes, a block to work on. Its blows at that block are only
 * reported to {@link ScavengerSquad}; the event decides what they do, so the mob itself never changes a block. No
 * player is ever stored on it.
 */
public class ScavengerEntity extends PathfinderMob implements Enemy {

    private static final EntityDataAccessor<Integer> DATA_ROLE =
            SynchedEntityData.defineId(ScavengerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WORKING =
            SynchedEntityData.defineId(ScavengerEntity.class, EntityDataSerializers.BOOLEAN);

    /** How long a scavenger outlives an event that is gone (its event may still be resuming after a restart). */
    private static final int ORPHAN_GRACE_TICKS = 200;
    /** A wreck piece not reached in this time is given up. */
    private static final int WRECK_PATIENCE_TICKS = 200;
    /** A worker turns on a player who comes this close. */
    private static final double INTERRUPT_RANGE = 5.0D;

    private @Nullable UUID instanceId;
    private @Nullable ScavengerObjective objective;
    private int objectiveAge;

    @SuppressWarnings("this-escape")
    public ScavengerEntity(EntityType<? extends ScavengerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, ScavengerRole.SCOUT.health())
                .add(Attributes.MOVEMENT_SPEED, ScavengerRole.SCOUT.speed())
                .add(Attributes.ATTACK_DAMAGE, ScavengerRole.SCOUT.damage())
                .add(Attributes.ARMOR, ScavengerRole.SCOUT.armour())
                .add(Attributes.KNOCKBACK_RESISTANCE, ScavengerRole.SCOUT.knockbackResistance())
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    /** A scavenger for an event; the caller adds it to the level. */
    static ScavengerEntity forEvent(ServerLevel level, UUID instance, ScavengerRole role, BlockPos pos,
            @Nullable ScavengerObjective objective) {
        ScavengerEntity mob = new ScavengerEntity(CorePayloadEntities.SCAVENGER.get(), level);
        mob.snapTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.getRandom().nextFloat() * 360.0F, 0.0F);
        mob.setRole(role);
        mob.instanceId = instance;
        mob.objective = objective;
        mob.setPersistenceRequired();
        return mob;
    }

    /** A scavenger that stands still and belongs to no event (gallery and demo world). */
    public static ScavengerEntity display(ServerLevel level, ScavengerRole role, double x, double y, double z,
            float yaw) {
        ScavengerEntity mob = new ScavengerEntity(CorePayloadEntities.SCAVENGER.get(), level);
        mob.snapTo(x, y, z, yaw, 0.0F);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setRole(role);
        mob.setNoAi(true);
        mob.setSilent(true);
        //? if >=26.3 {
        mob.setPermanentlyInvulnerable(true);
        //?} else {
        /*mob.setInvulnerable(true);
        *///?}
        mob.setPersistenceRequired();
        return mob;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new WorkGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROLE, 0);
        builder.define(DATA_WORKING, false);
    }

    // --- role ----------------------------------------------------------------------------------------

    public ScavengerRole role() {
        return ScavengerRole.byOrdinal(this.entityData.get(DATA_ROLE));
    }

    /** Whether it is at work on its objective right now (the client plays the tool for it). */
    public boolean working() {
        return this.entityData.get(DATA_WORKING);
    }

    /** Changes the role with its numbers and heals to full. */
    public final void setRole(ScavengerRole role) {
        this.entityData.set(DATA_ROLE, role.ordinal());
        applyNumbers(role);
        setHealth(getMaxHealth());
    }

    private void applyNumbers(ScavengerRole role) {
        base(getAttribute(Attributes.MAX_HEALTH), role.health());
        base(getAttribute(Attributes.MOVEMENT_SPEED), role.speed());
        base(getAttribute(Attributes.ATTACK_DAMAGE), role.damage());
        base(getAttribute(Attributes.ARMOR), role.armour());
        base(getAttribute(Attributes.KNOCKBACK_RESISTANCE), role.knockbackResistance());
    }

    private static void base(@Nullable AttributeInstance attribute, double value) {
        if (attribute != null) {
            attribute.setBaseValue(value);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason spawnReason, SpawnGroupData groupData) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnReason, groupData);
        setRole(ScavengerRole.byOrdinal(this.random.nextInt(ScavengerRole.values().length)));
        return result;
    }

    // --- event ---------------------------------------------------------------------------------------

    @Nullable UUID instanceId() {
        return this.instanceId;
    }

    @Nullable ScavengerObjective objective() {
        return this.objective;
    }

    void assign(@Nullable ScavengerObjective next) {
        this.objective = next;
        this.objectiveAge = 0;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL && !isNoAi()) {
            discard();
            return;
        }
        ScavengerObjective work = this.objective;
        if (work != null && work.kind() == ScavengerObjective.Kind.WRECK
                && ++this.objectiveAge > WRECK_PATIENCE_TICKS) {
            assign(null);
        }
        if (this.instanceId != null && this.tickCount > ORPHAN_GRACE_TICKS && this.tickCount % 20 == 0
                && ScavengerSquad.live(this.instanceId).isEmpty()) {
            discard(); // its event ended while it was unloaded
        }
    }

    /** One blow at the objective: seen, heard, and reported to the event. */
    private void strike(ScavengerObjective work) {
        //? if >=26.3 {
        swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
        //?} else {
        /*swing(InteractionHand.MAIN_HAND);
        *///?}
        playSound(role() == ScavengerRole.CUTTER ? ScavengerSounds.TORCH : ScavengerSounds.WORK, 1.0F,
                0.9F + this.random.nextFloat() * 0.2F);
        ScavengerSquad.onWork(this.instanceId, work.pos());
        if (work.kind() == ScavengerObjective.Kind.WRECK) {
            assign(null);
        }
    }

    /** Whether a player is close enough to matter more than the work. A Scout always goes for the player. */
    private boolean distracted() {
        LivingEntity target = getTarget();
        return target != null && target.isAlive()
                && (role() == ScavengerRole.SCOUT || distanceToSqr(target) <= INTERRUPT_RANGE * INTERRUPT_RANGE);
    }

    //? if >=1.21.2 {
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
    //?} else {
    /*@Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
    *///?}
        if (hurt && role() == ScavengerRole.CUTTER) {
            target.igniteForSeconds(2);
            playSound(ScavengerSounds.TORCH, 0.8F, 1.1F);
        }
        return hurt;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return this.instanceId == null;
    }

    // --- saving --------------------------------------------------------------------------------------

    //? if >=1.21.6 {
    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
    //?} else {
    /*@Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ValueOutput output = ValueOutput.of(tag, this.registryAccess());
    *///?}
        output.putInt("ScavengerRole", role().ordinal());
        if (this.instanceId != null) {
            output.putString("NeroEventsInstance", this.instanceId.toString());
        }
        if (this.objective != null) {
            output.putInt("ObjectiveKind", this.objective.kind().ordinal());
            output.putLong("ObjectivePos", this.objective.pos().asLong());
        }
    }

    //? if >=1.21.6 {
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
    //?} else {
    /*@Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ValueInput input = ValueInput.of(tag, this.registryAccess());
    *///?}
        // The numbers are saved by vanilla with the attributes; only the look needs restoring.
        this.entityData.set(DATA_ROLE, ScavengerRole.byOrdinal(input.getIntOr("ScavengerRole", 0)).ordinal());
        String instance = input.getStringOr("NeroEventsInstance", "");
        try {
            this.instanceId = instance.isEmpty() ? null : UUID.fromString(instance);
        } catch (IllegalArgumentException malformed) {
            this.instanceId = null;
        }
        int kind = input.getIntOr("ObjectiveKind", -1);
        this.objective = kind < 0 ? null : new ScavengerObjective(ScavengerObjective.Kind.byOrdinal(kind),
                BlockPos.of(input.getLongOr("ObjectivePos", 0L)));
    }

    // --- voice ---------------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return ScavengerSounds.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ScavengerSounds.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ScavengerSounds.DEATH;
    }

    /** Walk to the objective and work on it, a blow every few ticks. Paths again at most once a second. */
    private static final class WorkGoal extends Goal {

        private static final int REPATH_TICKS = 20;

        private final ScavengerEntity mob;
        private int repath;
        private int untilBlow;

        WorkGoal(ScavengerEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.objective != null && !mob.distracted();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            repath = 0;
            untilBlow = mob.role().workTicks();
        }

        @Override
        public void stop() {
            mob.entityData.set(DATA_WORKING, false);
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            ScavengerObjective work = mob.objective;
            if (work == null) {
                return;
            }
            double x = work.pos().getX() + 0.5D;
            double y = work.pos().getY() + 0.5D;
            double z = work.pos().getZ() + 0.5D;
            mob.getLookControl().setLookAt(x, y, z);
            double reach = work.kind().reach();
            boolean there = mob.distanceToSqr(x, y, z) <= reach * reach;
            mob.entityData.set(DATA_WORKING, there);
            if (!there) {
                if (--repath <= 0) {
                    repath = REPATH_TICKS;
                    mob.getNavigation().moveTo(x, work.pos().getY(), z, 1.0D);
                }
                return;
            }
            mob.getNavigation().stop();
            if (--untilBlow <= 0) {
                untilBlow = mob.role().workTicks();
                mob.strike(work);
            }
        }
    }
}

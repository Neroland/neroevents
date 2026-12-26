package za.co.neroland.neroevents.scavenger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.event.PayloadContext;
import za.co.neroland.neroevents.event.ServerPayloadContext;
import za.co.neroland.neroevents.participation.Contributions;
import za.co.neroland.neroevents.payload.EventEntityIndex;
import za.co.neroland.neroevents.payload.PendingCredits;
import za.co.neroland.neroevents.payload.debris.WreckDecay;
import za.co.neroland.neroevents.payload.debris.WreckDecay.WreckRecord;
import za.co.neroland.neroevents.payload.debris.WreckState;
import za.co.neroland.neroevents.payload.registry.CorePayloadEntities;
import za.co.neroland.neroevents.protect.Footprint;

/** The running-server {@link ScavengerWorld}. */
public final class ServerScavengerWorld implements ScavengerWorld {

    /** How far around the anchor an event's scavengers are looked for after a restart. */
    private static final int FIND_RADIUS = 128;

    private final ServerPayloadContext ctx;
    private final ServerLevel level;

    private ServerScavengerWorld(ServerPayloadContext ctx, ServerLevel level) {
        this.ctx = ctx;
        this.level = level;
    }

    /** The context's world, or null when it is not a running server's or its dimension is not loaded. */
    public static @Nullable ScavengerWorld of(PayloadContext context) {
        if (!(context instanceof ServerPayloadContext s)) {
            return null;
        }
        ServerLevel level = s.level();
        return level == null ? null : new ServerScavengerWorld(s, level);
    }

    @Override
    public void resetIndex() {
        EventEntityIndex.resetForServer(ctx.server());
    }

    @Override
    public boolean peaceful() {
        return level.getDifficulty() == Difficulty.PEACEFUL;
    }

    @Override
    public int drain(PendingCredits pending) {
        return pending.drainInto(ctx);
    }

    @Override
    public List<UUID> playersInBounds(Footprint bounds) {
        List<UUID> out = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (bounds.contains(player.getBlockX(), player.getBlockZ())
                    && Contributions.attributable(ctx.server(), player)) {
                out.add(player.getUUID());
            }
        }
        return out;
    }

    private @Nullable ScavengerEntity scavenger(UUID entity) {
        return level.getEntity(entity) instanceof ScavengerEntity mob && !mob.isRemoved() ? mob : null;
    }

    @Override
    public boolean isGone(UUID entity) {
        Entity e = level.getEntity(entity);
        return e == null || e.isRemoved() || !e.isAlive();
    }

    @Override
    public @Nullable UUID spawn(UUID instance, ScavengerRole role, BlockPos pos,
            @Nullable ScavengerObjective objective) {
        ScavengerEntity mob = ScavengerEntity.forEvent(level, instance, role, pos, objective);
        if (!level.noCollision(mob) || !level.addFreshEntity(mob)) {
            return null;
        }
        puff(mob);
        return mob.getUUID();
    }

    @Override
    public boolean busy(UUID entity) {
        ScavengerEntity mob = scavenger(entity);
        return mob == null || mob.objective() != null;
    }

    @Override
    public void assign(UUID entity, @Nullable ScavengerObjective objective) {
        ScavengerEntity mob = scavenger(entity);
        if (mob != null) {
            mob.assign(objective);
        }
    }

    @Override
    public void dismiss(UUID entity) {
        ScavengerEntity mob = scavenger(entity);
        if (mob != null) {
            puff(mob);
            mob.discard();
        }
    }

    private void puff(ScavengerEntity mob) {
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mob.getX(), mob.getY() + 0.8D, mob.getZ(), 6, 0.3D, 0.5D,
                0.3D, 0.01D);
    }

    @Override
    public List<UUID> find(UUID instance, BlockPos centre) {
        List<UUID> out = new ArrayList<>();
        double reach = (double) FIND_RADIUS * FIND_RADIUS;
        for (ScavengerEntity mob : level.getEntities(CorePayloadEntities.SCAVENGER.get(),
                e -> e.isAlive() && instance.equals(e.instanceId()) && e.blockPosition().distSqr(centre) <= reach)) {
            out.add(mob.getUUID());
        }
        return out;
    }

    @Override
    public List<BlockPos> wreckPieces(BlockPos centre, int radius) {
        WreckDecay.DecayWorld wrecks = WreckDecay.worldOf(ctx.server());
        List<BlockPos> out = new ArrayList<>();
        for (WreckRecord record : WreckState.get(ctx.server()).records()) {
            if (!record.dimension().equals(ctx.dimension())
                    || record.origin().distSqr(centre) > (double) radius * radius) {
                continue;
            }
            for (BlockPos cell : record.cells()) {
                if (takeable(wrecks.kind(ctx.dimension(), cell))) {
                    out.add(cell);
                }
            }
        }
        // From the top down, so nothing is left hanging.
        out.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        return out;
    }

    private static boolean takeable(WreckDecay.@Nullable CellKind kind) {
        return kind != null && kind != WreckDecay.CellKind.NOT_OURS && kind != WreckDecay.CellKind.CRATE_WITH_LOOT;
    }

    @Override
    public boolean strip(BlockPos pos) {
        WreckDecay.DecayWorld wrecks = WreckDecay.worldOf(ctx.server());
        if (!takeable(wrecks.kind(ctx.dimension(), pos))) {
            return false;
        }
        level.levelEvent(2001, pos, Block.getId(level.getBlockState(pos))); // the block's own break effect
        wrecks.replace(ctx.dimension(), pos, WreckDecay.Replacement.AIR);
        return true;
    }
}

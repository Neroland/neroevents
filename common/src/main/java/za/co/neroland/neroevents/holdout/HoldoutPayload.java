package za.co.neroland.neroevents.holdout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.event.DefinitionFields;
import za.co.neroland.neroevents.event.EventDefinition;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.event.EventOutcome;
import za.co.neroland.neroevents.event.PayloadConfig;
import za.co.neroland.neroevents.event.PayloadContext;
import za.co.neroland.neroevents.event.PayloadState;
import za.co.neroland.neroevents.event.PayloadType;
import za.co.neroland.neroevents.event.ResumeResult;
import za.co.neroland.neroevents.event.StartResult;
import za.co.neroland.neroevents.event.TickResult;
import za.co.neroland.neroevents.protect.Footprint;
import za.co.neroland.neroevents.scavenger.ScavengerObjective;
import za.co.neroland.neroevents.scavenger.ScavengerRole;
import za.co.neroland.neroevents.scavenger.ScavengerSquad;
import za.co.neroland.neroevents.scavenger.ScavengerWorld;
import za.co.neroland.neroevents.scavenger.ServerScavengerWorld;

/**
 * {@code neroevents:holdout}: a Distress Beacon wakes near the anchor and scavengers keep coming to break it.
 *
 * <p>Every blow costs the beacon one health; a Field Repair Kit gives some back. The beacon has to be held for
 * {@code hold_ticks}, and the clock only runs while somebody is there. It is won when the time is up and lost when
 * the beacon falls or everyone leaves for good. What a story scores is the health that was left.
 *
 * <p>Needs Neroland Core only. The one block it sets is the beacon, in a free, protection-checked cell of a loaded
 * chunk, and it takes it away again when the event ends.
 */
public final class HoldoutPayload implements PayloadType<HoldoutPayload.Config, HoldoutPayload.State> {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "holdout");

    static final int SWEEP_TICKS = 20;
    /** How far from the anchor the beacon may stand. */
    static final int SITE_RADIUS = 10;
    /** No new crew this close to the end. */
    static final int LAST_CREW_TICKS = 400;
    /** Credit for one repair, as a fraction of the objective. */
    static final double REPAIR_CREDIT = 0.25D;

    /** The {@code payload} object (snake_case; every key optional). */
    public record Config(int beaconHealth, int repairHealth, int holdTicks, int waveIntervalTicks, int baseCount,
            int perPlayer, int maxAlive, int spawnPerTick, int spawnRadiusMin, int spawnRadiusMax)
            implements PayloadConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                DefinitionFields.optional(Codec.intRange(20, 2000), "beacon_health", 200)
                        .forGetter(Config::beaconHealth),
                DefinitionFields.optional(Codec.intRange(1, 2000), "repair_health", 40)
                        .forGetter(Config::repairHealth),
                DefinitionFields.optional(Codec.intRange(600, 24000), "hold_ticks", 6000).forGetter(Config::holdTicks),
                DefinitionFields.optional(Codec.intRange(200, 6000), "wave_interval_ticks", 900)
                        .forGetter(Config::waveIntervalTicks),
                DefinitionFields.optional(Codec.intRange(1, 24), "base_count", 3).forGetter(Config::baseCount),
                DefinitionFields.optional(Codec.intRange(0, 8), "per_player", 1).forGetter(Config::perPlayer),
                DefinitionFields.optional(Codec.intRange(1, 48), "max_alive", 16).forGetter(Config::maxAlive),
                DefinitionFields.optional(Codec.intRange(1, 8), "spawn_per_tick", 2).forGetter(Config::spawnPerTick),
                DefinitionFields.optional(Codec.intRange(8, 64), "spawn_radius_min", 16)
                        .forGetter(Config::spawnRadiusMin),
                DefinitionFields.optional(Codec.intRange(8, 64), "spawn_radius_max", 28)
                        .forGetter(Config::spawnRadiusMax)
        ).apply(inst, Config::new));

        public static final Config DEFAULT = new Config(200, 40, 6000, 900, 3, 1, 16, 2, 16, 28);

        int ringMin() {
            return Math.min(spawnRadiusMin, spawnRadiusMax);
        }

        int ringMax() {
            return Math.max(spawnRadiusMin, spawnRadiusMax);
        }

        /** How many come at once with this many players around. */
        int crewSize(int players) {
            return Math.min(maxAlive, baseCount + perPlayer * Math.max(0, players));
        }
    }

    /** Per-instance state. Saved: the beacon, its health, the clock and the squad's counts; never a player. */
    public static final class State implements PayloadState {
        final ScavengerSquad squad;
        final int maxHealth;
        final int repairHealth;
        @Nullable BlockPos beacon;
        int health;
        int heldTicks;
        int wave;
        long nextWaveAt;
        long lastSweepAt;

        State(UUID instance, Config config) {
            this.squad = new ScavengerSquad(instance);
            this.maxHealth = config.beaconHealth();
            this.repairHealth = config.repairHealth();
            this.health = maxHealth;
        }

        /** Where the beacon stands; null before the start. */
        public @Nullable BlockPos beacon() {
            return beacon;
        }

        public int health() {
            return health;
        }

        public int maxHealth() {
            return maxHealth;
        }

        /** The scavengers this holdout sent. */
        public ScavengerSquad squad() {
            return squad;
        }

        /** One kit's worth of health; false when there is nothing to mend. */
        synchronized boolean mend(UUID player) {
            if (health <= 0 || health >= maxHealth) {
                return false;
            }
            health = Math.min(maxHealth, health + repairHealth);
            squad.pending().objective(player, REPAIR_CREDIT);
            return true;
        }

        synchronized void hurt(int blows) {
            health = Math.max(0, health - blows);
        }
    }

    /** Running holdouts by event, for the repair kit and for a beacon that wants to know if it is still needed. */
    private static final Map<UUID, State> LIVE = new ConcurrentHashMap<>();

    private final Function<PayloadContext, ? extends ScavengerWorld> worlds;
    private final Function<PayloadContext, ? extends BeaconSite> sites;

    public HoldoutPayload() {
        this(ServerScavengerWorld::of, ServerBeaconSite::of);
    }

    /** Tests: a fake world. */
    public HoldoutPayload(Function<PayloadContext, ? extends ScavengerWorld> worlds,
            Function<PayloadContext, ? extends BeaconSite> sites) {
        this.worlds = worlds;
        this.sites = sites;
    }

    /** Whether the event's holdout is running. */
    public static boolean running(@Nullable UUID instance) {
        return instance != null && LIVE.containsKey(instance);
    }

    /** A player used one repair kit on the event's beacon; true when it mended something. */
    public static boolean repair(@Nullable UUID instance, UUID player) {
        State state = instance == null ? null : LIVE.get(instance);
        return state != null && state.mend(player);
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public MapCodec<Config> configCodec() {
        return Config.CODEC;
    }

    @Override
    public List<String> validate(Config config) {
        List<String> warnings = new ArrayList<>();
        if (config.spawnRadiusMin() > config.spawnRadiusMax()) {
            warnings.add("spawn_radius_min is above spawn_radius_max; the two are swapped");
        }
        if (config.baseCount() > config.maxAlive()) {
            warnings.add("base_count is above max_alive; every crew is cut to " + config.maxAlive());
        }
        return warnings;
    }

    @Override
    public Footprint footprint(EventDefinition definition, Config config, Identifier dimension, BlockPos anchor) {
        return Footprint.cylinder(dimension, anchor, config.ringMax(), anchor.getY() - 8, anchor.getY() + 16);
    }

    @Override
    public State createState(EventInstance instance, Config config) {
        return new State(instance.id(), config);
    }

    @Override
    public StartResult onStart(PayloadContext ctx, Config config, State state) {
        ScavengerWorld world = worlds.apply(ctx);
        BeaconSite site = sites.apply(ctx);
        if (world == null || site == null || ctx.anchor() == null) {
            return StartResult.skip("no_room");
        }
        if (world.peaceful()) {
            return StartResult.skip("peaceful");
        }
        BlockPos pos = findSite(ctx, site);
        if (pos == null || !site.place(pos, ctx.instance().id())) {
            return StartResult.skip("no_room");
        }
        world.resetIndex();
        state.beacon = pos;
        state.squad.enlist();
        LIVE.put(ctx.instance().id(), state);
        state.nextWaveAt = ctx.now() + SWEEP_TICKS;
        state.lastSweepAt = ctx.now();
        return StartResult.ok();
    }

    /**
     * The free cell nearest the anchor that a crew can walk up to: the ground around it is level within one block.
     * Without such a cell, the nearest free one.
     */
    private static @Nullable BlockPos findSite(PayloadContext ctx, BeaconSite site) {
        BlockPos anchor = ctx.anchor();
        if (anchor == null) {
            return null;
        }
        BlockPos fallback = null;
        for (int radius = 0; radius <= SITE_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos pos = surface(ctx, anchor.getX() + dx, anchor.getZ() + dz);
                    if (pos == null || !site.fits(pos)
                            || !ctx.protection().mayAffect(ctx.dimension(), pos).allowed()) {
                        continue;
                    }
                    if (level(ctx, pos)) {
                        return pos;
                    }
                    if (fallback == null) {
                        fallback = pos;
                    }
                }
            }
        }
        return fallback;
    }

    private static @Nullable BlockPos surface(PayloadContext ctx, int x, int z) {
        OptionalInt y = ctx.world().surfaceY(ctx.dimension(), x, z);
        if (y.isEmpty() || y.getAsInt() <= ctx.world().minBuildHeight(ctx.dimension())
                || y.getAsInt() + 2 >= ctx.world().maxBuildHeight(ctx.dimension())) {
            return null;
        }
        return new BlockPos(x, y.getAsInt() + 1, z);
    }

    private static boolean level(PayloadContext ctx, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos beside = surface(ctx, pos.getX() + dx, pos.getZ() + dz);
                if (beside == null || Math.abs(beside.getY() - pos.getY()) > 1) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public TickResult tick(PayloadContext ctx, Config config, State state) {
        ScavengerWorld world = worlds.apply(ctx);
        BeaconSite site = sites.apply(ctx);
        BlockPos beacon = state.beacon;
        if (world == null || site == null || beacon == null) {
            return TickResult.proceed(); // the dimension is not loaded: nothing can move
        }
        world.drain(state.squad.pending());
        int blows = state.squad.takeHits().size();
        if (blows > 0) {
            state.hurt(blows);
            site.struck(beacon);
        }
        long now = ctx.now();
        boolean sweep = now - state.lastSweepAt >= SWEEP_TICKS;
        if (state.health <= 0 || sweep && !site.stands(beacon, ctx.instance().id())) {
            site.remove(beacon, ctx.instance().id(), true);
            return finish(ctx, world, state, 0, EventOutcome.FAILURE);
        }
        site.show(beacon, state.health, state.maxHealth);
        if (sweep) {
            int elapsed = (int) Math.min(SWEEP_TICKS * 2L, now - state.lastSweepAt);
            state.lastSweepAt = now;
            state.squad.sweep(world);
            int players = world.playersInBounds(ctx.bounds()).size();
            if (players > 0) {
                state.heldTicks += elapsed;
                if (state.heldTicks >= config.holdTicks()) {
                    return finish(ctx, world, state, state.health, EventOutcome.SUCCESS);
                }
                if (now >= state.nextWaveAt && config.holdTicks() - state.heldTicks > LAST_CREW_TICKS) {
                    state.squad.muster(ScavengerRole.crew(state.wave, config.crewSize(players), ctx.random()));
                    state.wave++;
                    state.nextWaveAt = now + config.waveIntervalTicks();
                }
            }
        }
        if (state.squad.arriving()) {
            state.squad.place(ctx, world, config.ringMin(), config.ringMax(), config.spawnPerTick(), config.maxAlive(),
                    new ScavengerObjective(ScavengerObjective.Kind.BEACON, beacon));
        }
        return TickResult.progress(state.health, state.maxHealth);
    }

    private static TickResult finish(PayloadContext ctx, ScavengerWorld world, State state, int health,
            EventOutcome outcome) {
        state.squad.withdraw(world);
        if (outcome == EventOutcome.SUCCESS) {
            for (UUID player : world.playersInBounds(ctx.bounds())) {
                state.squad.pending().survival(player, 0);
            }
        }
        world.drain(state.squad.pending()); // in the tick: the credit must land before the resolve
        ctx.progress(health, state.maxHealth); // what a story scores
        return TickResult.resolved(outcome);
    }

    /** The event ran out before the beacon was held long enough: everyone left it. */
    @Override
    public EventOutcome onTimeout(PayloadContext ctx, Config config, State state) {
        ctx.progress(0, state.maxHealth);
        return EventOutcome.FAILURE;
    }

    @Override
    public void onCleanup(PayloadContext ctx, Config config, State state) {
        LIVE.remove(ctx.instance().id());
        state.squad.disband(worlds.apply(ctx));
        BeaconSite site = sites.apply(ctx);
        if (site != null && state.beacon != null) {
            site.remove(state.beacon, ctx.instance().id(), false);
        }
    }

    @Override
    public CompoundTag saveState(State state) {
        CompoundTag tag = new CompoundTag();
        if (state.beacon != null) {
            tag.putLong("beacon", state.beacon.asLong());
        }
        tag.putInt("health", state.health);
        tag.putInt("heldTicks", state.heldTicks);
        tag.putInt("wave", state.wave);
        tag.putLong("nextWaveAt", state.nextWaveAt);
        state.squad.save(tag);
        return tag;
    }

    @Override
    public State loadState(EventInstance instance, Config config, CompoundTag tag) {
        State state = new State(instance.id(), config);
        state.beacon = tag.contains("beacon") ? BlockPos.of(tag.getLongOr("beacon", 0L)) : null;
        state.health = Math.max(0, Math.min(state.maxHealth, tag.getIntOr("health", state.maxHealth)));
        state.heldTicks = Math.max(0, tag.getIntOr("heldTicks", 0));
        state.wave = Math.max(0, tag.getIntOr("wave", 0));
        state.nextWaveAt = tag.getLongOr("nextWaveAt", 0L);
        state.squad.load(tag);
        return state;
    }

    @Override
    public ResumeResult onResume(PayloadContext ctx, Config config, State state) {
        if (state.beacon == null) {
            return ResumeResult.refuse("resume_failed");
        }
        LIVE.put(ctx.instance().id(), state);
        state.lastSweepAt = ctx.now();
        ScavengerWorld world = worlds.apply(ctx);
        if (world == null) {
            state.squad.enlist();
        } else {
            world.resetIndex();
            state.squad.recall(world, ctx.anchor());
        }
        return ResumeResult.ok();
    }

    /** Test isolation. */
    static void resetForTests() {
        LIVE.clear();
    }
}

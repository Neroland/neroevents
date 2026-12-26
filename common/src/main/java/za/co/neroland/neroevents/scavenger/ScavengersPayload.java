package za.co.neroland.neroevents.scavenger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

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

/**
 * {@code neroevents:scavengers}: a crew of NeroEvents' own scavengers comes to the anchor, in one of two moods.
 *
 * <p>In a <b>raid</b> they come in waves and go for the players; it is won when players beat at least
 * {@code success_kill_fraction} of everyone who came. In a <b>strip</b> one crew comes for the wreck: it cuts
 * NeroEvents' own wreck blocks out, piece by piece, and leaves when there is nothing left to take or at the wave
 * timeout. A crate that still holds loot is never touched, and no scavenger ever breaks any other block.
 *
 * <p>Needs Neroland Core only. The crew appears in loaded chunks, a few per tick, never inside a protected area,
 * drops nothing, and is gone when the event ends.
 */
public final class ScavengersPayload implements PayloadType<ScavengersPayload.Config, ScavengersPayload.State> {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "scavengers");

    static final int SWEEP_TICKS = 20;
    /** Placement attempts at the start are bounded by the spawn rate times this. */
    static final int START_ATTEMPT_FACTOR = 10;
    /** How far from the anchor a crew looks for wreck pieces. */
    static final int STRIP_RADIUS = 40;
    /** The shortest visit of a stripping crew, so an already empty wreck still gets one. */
    static final int STRIP_MIN_TICKS = 600;

    /** What the crew is here for. */
    public enum Mode {
        RAID, STRIP;

        static final Codec<Mode> CODEC = Codec.STRING.comapFlatMap(Mode::parse, Mode::key);

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        private static DataResult<Mode> parse(String name) {
            for (Mode mode : values()) {
                if (mode.key().equals(name)) {
                    return DataResult.success(mode);
                }
            }
            return DataResult.error(() -> "unknown mode " + name + " (raid or strip)");
        }
    }

    /** The {@code payload} object (snake_case; every key optional). */
    public record Config(Mode mode, int waves, int baseCount, int perPlayer, int maxAlive, int spawnPerTick,
            int waveTimeoutTicks, int waveDelayTicks, int spawnRadiusMin, int spawnRadiusMax,
            double successKillFraction) implements PayloadConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                DefinitionFields.optional(Mode.CODEC, "mode", Mode.RAID).forGetter(Config::mode),
                DefinitionFields.optional(Codec.intRange(1, 8), "waves", 3).forGetter(Config::waves),
                DefinitionFields.optional(Codec.intRange(1, 24), "base_count", 4).forGetter(Config::baseCount),
                DefinitionFields.optional(Codec.intRange(0, 8), "per_player", 2).forGetter(Config::perPlayer),
                DefinitionFields.optional(Codec.intRange(1, 48), "max_alive", 24).forGetter(Config::maxAlive),
                DefinitionFields.optional(Codec.intRange(1, 8), "spawn_per_tick", 2).forGetter(Config::spawnPerTick),
                DefinitionFields.optional(Codec.intRange(200, 12000), "wave_timeout_ticks", 1800)
                        .forGetter(Config::waveTimeoutTicks),
                DefinitionFields.optional(Codec.intRange(0, 2400), "wave_delay_ticks", 200)
                        .forGetter(Config::waveDelayTicks),
                DefinitionFields.optional(Codec.intRange(8, 64), "spawn_radius_min", 16)
                        .forGetter(Config::spawnRadiusMin),
                DefinitionFields.optional(Codec.intRange(8, 64), "spawn_radius_max", 28)
                        .forGetter(Config::spawnRadiusMax),
                DefinitionFields.optional(Codec.doubleRange(0.0D, 1.0D), "success_kill_fraction", 0.5D)
                        .forGetter(Config::successKillFraction)
        ).apply(inst, Config::new));

        public static final Config DEFAULT = new Config(Mode.RAID, 3, 4, 2, 24, 2, 1800, 200, 16, 28, 0.5D);

        int ringMin() {
            return Math.min(spawnRadiusMin, spawnRadiusMax);
        }

        int ringMax() {
            return Math.max(spawnRadiusMin, spawnRadiusMax);
        }

        /** A stripping crew is always one wave. */
        int waveCount() {
            return mode == Mode.STRIP ? 1 : waves;
        }

        /** How many come in a wave with this many players around. */
        int crewSize(int players) {
            return Math.min(maxAlive, baseCount + perPlayer * Math.max(0, players));
        }
    }

    enum Phase { ARRIVING, HERE, WAITING }

    /** Per-instance state. Saved: the wave, its timers and the squad's counts. */
    public static final class State implements PayloadState {
        final ScavengerSquad squad;
        int wave;
        Phase phase = Phase.ARRIVING;
        long waveStartedAt;
        long waveEndedAt;
        long lastSweepAt;
        final Deque<BlockPos> pieces = new ArrayDeque<>();

        State(UUID instance) {
            this.squad = new ScavengerSquad(instance);
        }

        /** The current wave, from 0. */
        public int wave() {
            return wave;
        }

        public ScavengerSquad squad() {
            return squad;
        }
    }

    private final Function<PayloadContext, ? extends ScavengerWorld> worlds;

    public ScavengersPayload() {
        this(ServerScavengerWorld::of);
    }

    /** Tests: a fake world. */
    public ScavengersPayload(Function<PayloadContext, ? extends ScavengerWorld> worlds) {
        this.worlds = worlds;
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
            warnings.add("base_count is above max_alive; every wave is cut to " + config.maxAlive());
        }
        return warnings;
    }

    @Override
    public Footprint footprint(EventDefinition definition, Config config, Identifier dimension, BlockPos anchor) {
        return Footprint.cylinder(dimension, anchor, config.ringMax(), anchor.getY() - 8, anchor.getY() + 16);
    }

    @Override
    public State createState(EventInstance instance, Config config) {
        return new State(instance.id());
    }

    @Override
    public StartResult onStart(PayloadContext ctx, Config config, State state) {
        ScavengerWorld world = worlds.apply(ctx);
        if (world == null || ctx.anchor() == null) {
            return StartResult.skip("no_room");
        }
        if (world.peaceful()) {
            return StartResult.skip("peaceful");
        }
        world.resetIndex();
        state.squad.enlist();
        beginWave(ctx, world, config, state);
        // The first crew is placed here, so an event with nowhere to stand is an honest skip.
        if (place(ctx, world, config, state, config.spawnPerTick() * START_ATTEMPT_FACTOR) == 0) {
            state.squad.disband(world);
            return StartResult.skip("no_room");
        }
        return StartResult.ok();
    }

    @Override
    public TickResult tick(PayloadContext ctx, Config config, State state) {
        ScavengerWorld world = worlds.apply(ctx);
        if (world == null) {
            return TickResult.proceed(); // the dimension is not loaded: nothing can move
        }
        world.drain(state.squad.pending());
        for (BlockPos pos : state.squad.takeHits()) {
            if (config.mode() == Mode.STRIP && ctx.protection().mayAffect(ctx.dimension(), pos).allowed()) {
                world.strip(pos);
            }
        }
        int waves = config.waveCount();
        long now = ctx.now();
        switch (state.phase) {
            case ARRIVING -> {
                place(ctx, world, config, state, config.spawnPerTick());
                if (!state.squad.arriving()) {
                    state.phase = Phase.HERE;
                    state.lastSweepAt = now;
                    if (state.squad.alive().isEmpty()) {
                        return endWave(ctx, world, config, state); // a later wave with no room ends at once
                    }
                    if (config.mode() == Mode.RAID) {
                        ctx.note("event.neroevents.wave.started", state.wave + 1, waves);
                    }
                }
            }
            case HERE -> {
                boolean sweep = now - state.lastSweepAt >= SWEEP_TICKS;
                if (sweep) {
                    state.lastSweepAt = now;
                    if (state.squad.sweep(world)
                            || config.mode() == Mode.STRIP && nothingLeft(ctx, world, state, now)) {
                        return endWave(ctx, world, config, state);
                    }
                }
                if (now >= state.waveStartedAt + config.waveTimeoutTicks()) {
                    state.squad.sweep(world);
                    return endWave(ctx, world, config, state);
                }
            }
            case WAITING -> {
                if (now >= state.waveEndedAt + config.waveDelayTicks()) {
                    beginWave(ctx, world, config, state);
                }
            }
            default -> {
            }
        }
        return TickResult.progress(state.wave, waves);
    }

    /** Gives every idle scavenger its next piece of the wreck; true once it is all gone. */
    private static boolean nothingLeft(PayloadContext ctx, ScavengerWorld world, State state, long now) {
        BlockPos anchor = ctx.anchor();
        if (anchor == null) {
            return true;
        }
        if (state.pieces.isEmpty()) {
            // Also the second look, for pieces nobody got to the first time round.
            state.pieces.addAll(world.wreckPieces(anchor, STRIP_RADIUS));
            if (state.pieces.isEmpty()) {
                return now >= state.waveStartedAt + STRIP_MIN_TICKS;
            }
        }
        for (UUID mob : state.squad.alive()) {
            if (world.busy(mob)) {
                continue;
            }
            BlockPos piece = state.pieces.pollFirst();
            if (piece == null) {
                break;
            }
            world.assign(mob, new ScavengerObjective(ScavengerObjective.Kind.WRECK, piece));
        }
        return false;
    }

    @Override
    public EventOutcome onTimeout(PayloadContext ctx, Config config, State state) {
        return EventOutcome.FAILURE;
    }

    @Override
    public void onCleanup(PayloadContext ctx, Config config, State state) {
        state.squad.disband(worlds.apply(ctx));
    }

    @Override
    public CompoundTag saveState(State state) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("wave", state.wave);
        tag.putString("phase", state.phase.name());
        tag.putLong("waveStartedAt", state.waveStartedAt);
        tag.putLong("waveEndedAt", state.waveEndedAt);
        state.squad.save(tag);
        return tag;
    }

    @Override
    public State loadState(EventInstance instance, Config config, CompoundTag tag) {
        State state = new State(instance.id());
        state.wave = Math.max(0, tag.getIntOr("wave", 0));
        state.phase = Phase.valueOf(tag.getStringOr("phase", Phase.ARRIVING.name())); // malformed: resume_failed
        state.waveStartedAt = tag.getLongOr("waveStartedAt", 0L);
        state.waveEndedAt = tag.getLongOr("waveEndedAt", 0L);
        state.squad.load(tag);
        return state;
    }

    @Override
    public ResumeResult onResume(PayloadContext ctx, Config config, State state) {
        ScavengerWorld world = worlds.apply(ctx);
        if (world == null) {
            state.squad.enlist();
            return ResumeResult.ok();
        }
        world.resetIndex();
        state.squad.recall(world, ctx.anchor());
        if (state.phase == Phase.ARRIVING) {
            state.phase = Phase.HERE; // the rest of the queue did not survive the restart
        }
        state.lastSweepAt = ctx.now();
        return ResumeResult.ok();
    }

    private static void beginWave(PayloadContext ctx, ScavengerWorld world, Config config, State state) {
        int players = world.playersInBounds(ctx.bounds()).size();
        state.squad.muster(ScavengerRole.crew(config.mode() == Mode.STRIP ? 1 : state.wave, config.crewSize(players),
                ctx.random()));
        state.waveStartedAt = ctx.now();
        state.phase = Phase.ARRIVING;
    }

    private static int place(PayloadContext ctx, ScavengerWorld world, Config config, State state, int attempts) {
        return state.squad.place(ctx, world, config.ringMin(), config.ringMax(), attempts, config.maxAlive(), null);
    }

    private static TickResult endWave(PayloadContext ctx, ScavengerWorld world, Config config, State state) {
        state.squad.withdraw(world);
        for (UUID player : world.playersInBounds(ctx.bounds())) {
            state.squad.pending().survival(player, state.wave);
        }
        world.drain(state.squad.pending()); // in the tick: the last wave's credit must land before the resolve
        state.wave++;
        int waves = config.waveCount();
        if (state.wave >= waves) {
            // The last progress is what a story scores: how much of the crew was beaten, not how many waves came.
            ctx.progress(Math.min(state.squad.killed(), state.squad.placed()), Math.max(1, state.squad.placed()));
            return TickResult.resolved(state.squad.beaten(config.successKillFraction()) ? EventOutcome.SUCCESS
                    : EventOutcome.FAILURE);
        }
        state.phase = Phase.WAITING;
        state.waveEndedAt = ctx.now();
        return TickResult.progress(state.wave, waves);
    }
}

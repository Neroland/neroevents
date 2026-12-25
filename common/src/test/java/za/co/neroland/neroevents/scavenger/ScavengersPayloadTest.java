package za.co.neroland.neroevents.scavenger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.EnginePayloadContext;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.event.EventOrigin;
import za.co.neroland.neroevents.event.EventOutcome;
import za.co.neroland.neroevents.event.EventPhase;
import za.co.neroland.neroevents.event.PayloadContext;
import za.co.neroland.neroevents.event.StartResult;
import za.co.neroland.neroevents.event.TestInstances;
import za.co.neroland.neroevents.event.TickResult;
import za.co.neroland.neroevents.payload.EventEntityIndex;
import za.co.neroland.neroevents.protect.Footprint;
import za.co.neroland.neroevents.protect.ProtectionQuery;
import za.co.neroland.neroevents.protect.ProtectionSource;
import za.co.neroland.neroevents.testing.FakeClock;
import za.co.neroland.neroevents.testing.FakeWorldView;
import za.co.neroland.neroevents.testing.TestSources.DenyAllSource;
import za.co.neroland.neroevents.testing.TestSources.DenyInBoxSource;
import za.co.neroland.neroevents.testing.scavenger.FakeScavengerWorld;

/** The scavengers against a fake level: starting, waves, the living cap, kills, stripping a wreck, resuming. */
class ScavengersPayloadTest {

    private static final Identifier DIM = FakeWorldView.OVERWORLD;
    private static final BlockPos ANCHOR = new BlockPos(0, 64, 0);

    private FakeWorldView view;
    private FakeClock clock;
    private FakeScavengerWorld fake;
    private List<ProtectionSource> sources;
    private EventInstance instance;
    private ScavengersPayload payload;

    @BeforeEach
    void setUp() {
        ScavengerSquad.resetForTests();
        view = new FakeWorldView().allChunksLoaded(DIM).online(DIM, 1);
        clock = new FakeClock(1000L);
        fake = new FakeScavengerWorld();
        sources = new ArrayList<>();
        instance = new EventInstance(UUID.randomUUID(), TestInstances.definition("scavenger_test", "raid", null), DIM,
                ANCHOR, Footprint.cylinder(DIM, ANCHOR, 64, -64, 319), EventOrigin.ADMIN, 42L, 0L,
                EventPhase.SCHEDULED);
        TestInstances.phase(instance, EventPhase.ACTIVE);
        payload = new ScavengersPayload(ctx -> fake);
    }

    @AfterEach
    void tearDown() {
        ScavengerSquad.resetForTests();
        EventEntityIndex.clearInstance(instance.id());
    }

    private PayloadContext ctx() {
        return new EnginePayloadContext(instance, view, new ProtectionQuery(sources), clock);
    }

    private static ScavengersPayload.Config config(String json) {
        return ScavengersPayload.Config.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result()
                .orElseThrow();
    }

    private ScavengersPayload.State started(ScavengersPayload.Config config) {
        ScavengersPayload.State state = payload.createState(instance, config);
        assertTrue(payload.onStart(ctx(), config, state).started());
        return state;
    }

    private TickResult run(ScavengersPayload.Config config, ScavengersPayload.State state, int max) {
        TickResult result = TickResult.proceed();
        for (int i = 0; i < max && !(result instanceof TickResult.Resolved); i++) {
            result = payload.tick(ctx(), config, state);
            clock.advance(1);
        }
        return result;
    }

    private void killEveryone(ScavengersPayload.State state) {
        for (UUID mob : fake.living()) {
            state.squad().recordKill(mob, true);
            fake.gone.add(mob);
        }
    }

    private static EventOutcome outcome(TickResult result) {
        return assertInstanceOf(TickResult.Resolved.class, result).outcome();
    }

    @Test
    void everyKeyIsOptional() {
        assertEquals(ScavengersPayload.Config.DEFAULT, config("{}"));
        assertTrue(ScavengersPayload.Config.CODEC.codec()
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"mode\":\"picnic\"}")).result().isEmpty());
        assertEquals(2, payload.validate(config(
                "{\"base_count\":20,\"max_alive\":5,\"spawn_radius_min\":40,\"spawn_radius_max\":20}")).size());
    }

    @Test
    void nowhereToStandIsASkip() {
        sources.add(new DenyAllSource("deny"));
        ScavengersPayload.Config config = config("{}");
        StartResult result = payload.onStart(ctx(), config, payload.createState(instance, config));
        assertFalse(result.started());
        assertEquals("no_room", result.skipReason());
        assertTrue(fake.spawned.isEmpty());
        assertTrue(ScavengerSquad.live(instance.id()).isEmpty());
    }

    @Test
    void peacefulIsASkip() {
        fake.peaceful = true;
        ScavengersPayload.Config config = config("{}");
        assertEquals("peaceful", payload.onStart(ctx(), config, payload.createState(instance, config)).skipReason());
    }

    @Test
    void neverMoreThanTheCapAliveAndNeverOnProtectedGround() {
        sources.add(new DenyInBoxSource("box", 0, -1000, 1000, 1000));
        for (int i = 0; i < 10; i++) {
            fake.players.put(UUID.randomUUID(), ANCHOR);
        }
        ScavengersPayload.Config config = config("{\"base_count\":10,\"per_player\":4,\"max_alive\":6}");
        ScavengersPayload.State state = started(config);
        run(config, state, 60);
        assertFalse(fake.spawned.isEmpty());
        assertTrue(fake.living().size() <= 6);
        assertTrue(fake.spawned.values().stream().allMatch(pos -> pos.getX() < 0));
    }

    @Test
    void beatingEveryWaveWins() {
        UUID player = UUID.randomUUID();
        fake.players.put(player, ANCHOR);
        ScavengersPayload.Config config = config("{\"waves\":2,\"wave_delay_ticks\":40}");
        ScavengersPayload.State state = started(config);
        run(config, state, 30);
        assertEquals(6, fake.spawned.size(), "four and two for the one player");
        killEveryone(state);
        run(config, state, 70);
        assertEquals(1, state.wave());
        assertEquals(12, fake.spawned.size());
        assertTrue(fake.roles.containsValue(ScavengerRole.HAULER), "haulers come from the second wave on");
        killEveryone(state);
        assertEquals(EventOutcome.SUCCESS, outcome(run(config, state, 60)));
        assertEquals(2, fake.credits.stream().filter(c -> c.equals("survival " + player)).count());
        assertEquals(1.0D, TestInstances.progress(instance), 1.0E-6D);
    }

    @Test
    void aCrewNobodyStopsLeavesAndTheEventIsLost() {
        ScavengersPayload.Config config = config("{\"waves\":1,\"wave_timeout_ticks\":200}");
        ScavengersPayload.State state = started(config);
        TickResult result = run(config, state, 400);
        assertFalse(outcome(result) == EventOutcome.SUCCESS);
        assertEquals(fake.spawned.size(), fake.dismissed.size(), "they leave without loot");
        assertEquals(fake.spawned.size(), state.squad().escaped());
    }

    @Test
    void aKillCountsOnceAndOnlyForAPlayer() {
        ScavengerSquad squad = new ScavengerSquad(instance.id());
        UUID mob = UUID.randomUUID();
        assertFalse(squad.recordKill(mob, false));
        assertTrue(squad.recordKill(mob, true));
        assertFalse(squad.recordKill(mob, true));
        assertEquals(1, squad.killed());
    }

    @Test
    void aStrippingCrewTakesTheWreckButNothingProtected() {
        BlockPos open = new BlockPos(-3, 65, 0);
        BlockPos second = new BlockPos(-4, 65, 0);
        BlockPos guarded = new BlockPos(5, 65, 0);
        fake.wreck.addAll(List.of(open, second, guarded));
        ScavengersPayload.Config config = config("{\"mode\":\"strip\",\"base_count\":3}");
        ScavengersPayload.State state = started(config);
        sources.add(new DenyInBoxSource("box", 0, -1000, 1000, 1000));
        TickResult result = TickResult.proceed();
        for (int i = 0; i < 2000 && !(result instanceof TickResult.Resolved); i++) {
            for (UUID mob : fake.living()) {
                ScavengerObjective work = fake.work.remove(mob);
                if (work != null) {
                    ScavengerSquad.onWork(instance.id(), work.pos());
                }
            }
            result = payload.tick(ctx(), config, state);
            clock.advance(1);
        }
        assertInstanceOf(TickResult.Resolved.class, result);
        assertTrue(fake.stripped.containsAll(List.of(open, second)));
        assertFalse(fake.stripped.contains(guarded));
    }

    @Test
    void aRestartKeepsTheCountAndFindsTheCrewAgain() {
        ScavengersPayload.Config config = config("{\"waves\":2}");
        ScavengersPayload.State state = started(config);
        run(config, state, 30);
        UUID first = fake.living().get(0);
        state.squad().recordKill(first, true);
        fake.gone.add(first);
        CompoundTag saved = payload.saveState(state);
        assertFalse(saved.toString().contains(first.toString()), "no entity or player id is saved");
        ScavengerSquad.resetForTests();
        ScavengersPayload.State loaded = payload.loadState(instance, config, saved);
        assertTrue(payload.onResume(ctx(), config, loaded).resumed());
        assertEquals(1, loaded.squad().killed());
        assertEquals(state.squad().placed(), loaded.squad().placed());
        assertEquals(fake.living().size(), loaded.squad().alive().size());
        payload.onCleanup(ctx(), config, loaded);
        assertTrue(fake.living().isEmpty());
        assertTrue(ScavengerSquad.live(instance.id()).isEmpty());
    }
}

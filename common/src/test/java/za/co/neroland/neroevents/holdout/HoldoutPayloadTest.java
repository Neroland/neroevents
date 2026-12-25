package za.co.neroland.neroevents.holdout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import org.jetbrains.annotations.Nullable;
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
import za.co.neroland.neroevents.event.TestInstances;
import za.co.neroland.neroevents.event.TickResult;
import za.co.neroland.neroevents.payload.EventEntityIndex;
import za.co.neroland.neroevents.protect.Footprint;
import za.co.neroland.neroevents.protect.ProtectionQuery;
import za.co.neroland.neroevents.protect.ProtectionSource;
import za.co.neroland.neroevents.scavenger.ScavengerObjective;
import za.co.neroland.neroevents.scavenger.ScavengerSquad;
import za.co.neroland.neroevents.testing.FakeClock;
import za.co.neroland.neroevents.testing.FakeWorldView;
import za.co.neroland.neroevents.testing.TestSources.DenyAllSource;
import za.co.neroland.neroevents.testing.TestSources.DenyInBoxSource;
import za.co.neroland.neroevents.testing.scavenger.FakeScavengerWorld;

/** The holdout against a fake level: placing the beacon, its health, repairs, winning, losing, resuming. */
class HoldoutPayloadTest {

    private static final Identifier DIM = FakeWorldView.OVERWORLD;
    private static final BlockPos ANCHOR = new BlockPos(0, 64, 0);

    /** One cell that may hold the beacon. */
    private static final class FakeSite implements BeaconSite {
        boolean fits = true;
        @Nullable BlockPos placed;
        int shown = -1;
        boolean broken;

        @Override
        public boolean fits(BlockPos pos) {
            return fits;
        }

        @Override
        public boolean place(BlockPos pos, UUID instance) {
            placed = pos;
            return true;
        }

        @Override
        public boolean stands(BlockPos pos, UUID instance) {
            return pos.equals(placed);
        }

        @Override
        public void show(BlockPos pos, int health, int maxHealth) {
            shown = health;
        }

        @Override
        public void struck(BlockPos pos) {
        }

        @Override
        public void remove(BlockPos pos, UUID instance, boolean fell) {
            if (placed != null) {
                placed = null;
                broken = fell;
            }
        }
    }

    private final UUID player = UUID.randomUUID();
    private FakeWorldView view;
    private FakeClock clock;
    private FakeScavengerWorld fake;
    private FakeSite site;
    private List<ProtectionSource> sources;
    private EventInstance instance;
    private HoldoutPayload payload;
    private final HoldoutPayload.Config config = config("{\"hold_ticks\":2000,\"beacon_health\":100}");

    @BeforeEach
    void setUp() {
        HoldoutPayload.resetForTests();
        view = new FakeWorldView().allChunksLoaded(DIM).online(DIM, 1);
        clock = new FakeClock(1000L);
        fake = new FakeScavengerWorld();
        fake.players.put(player, ANCHOR);
        site = new FakeSite();
        sources = new ArrayList<>();
        instance = new EventInstance(UUID.randomUUID(), TestInstances.definition("holdout_test", "raid", null), DIM,
                ANCHOR, Footprint.cylinder(DIM, ANCHOR, 64, -64, 319), EventOrigin.ADMIN, 42L, 0L,
                EventPhase.SCHEDULED);
        TestInstances.phase(instance, EventPhase.ACTIVE);
        payload = new HoldoutPayload(ctx -> fake, ctx -> site);
    }

    @AfterEach
    void tearDown() {
        HoldoutPayload.resetForTests();
        ScavengerSquad.live(instance.id()).ifPresent(squad -> squad.disband(null));
        EventEntityIndex.clearInstance(instance.id());
    }

    private PayloadContext ctx() {
        return new EnginePayloadContext(instance, view, new ProtectionQuery(sources), clock);
    }

    private static HoldoutPayload.Config config(String json) {
        return HoldoutPayload.Config.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result()
                .orElseThrow();
    }

    private HoldoutPayload.State started() {
        HoldoutPayload.State state = payload.createState(instance, config);
        assertTrue(payload.onStart(ctx(), config, state).started());
        return state;
    }

    private TickResult run(HoldoutPayload.State state, int max) {
        TickResult result = TickResult.proceed();
        for (int i = 0; i < max && !(result instanceof TickResult.Resolved); i++) {
            result = payload.tick(ctx(), config, state);
            clock.advance(1);
        }
        return result;
    }

    private void strike(HoldoutPayload.State state, int blows) {
        for (int i = 0; i < blows; i++) {
            ScavengerSquad.onWork(instance.id(), state.beacon());
        }
        run(state, 1);
    }

    private static EventOutcome outcome(TickResult result) {
        return assertInstanceOf(TickResult.Resolved.class, result).outcome();
    }

    private double progress() {
        return TestInstances.progress(instance);
    }

    @Test
    void everyKeyIsOptional() {
        assertEquals(HoldoutPayload.Config.DEFAULT, config("{}"));
    }

    @Test
    void theBeaconStandsNearTheAnchorAndOffProtectedGround() {
        sources.add(new DenyInBoxSource("box", -3, -1000, 1000, 1000));
        started();
        assertNotNull(site.placed);
        assertEquals(-4, site.placed.getX());
    }

    @Test
    void noRoomAndPeacefulAreSkipsThatPlaceNothing() {
        fake.peaceful = true;
        assertEquals("peaceful", payload.onStart(ctx(), config, payload.createState(instance, config)).skipReason());
        fake.peaceful = false;
        site.fits = false;
        assertEquals("no_room", payload.onStart(ctx(), config, payload.createState(instance, config)).skipReason());
        site.fits = true;
        sources.add(new DenyAllSource("deny"));
        assertEquals("no_room", payload.onStart(ctx(), config, payload.createState(instance, config)).skipReason());
        assertNull(site.placed);
        assertFalse(HoldoutPayload.running(instance.id()));
    }

    @Test
    void theCrewIsSentAtTheBeacon() {
        HoldoutPayload.State state = started();
        run(state, 40);
        assertEquals(4, fake.spawned.size(), "three and one for the one player");
        assertTrue(fake.work.values().stream()
                .allMatch(w -> w.kind() == ScavengerObjective.Kind.BEACON && w.pos().equals(state.beacon())));
    }

    @Test
    void holdingItForTheTimeWinsWithTheHealthThatIsLeft() {
        HoldoutPayload.State state = started();
        strike(state, 40);
        assertEquals(60, site.shown);
        assertEquals(EventOutcome.SUCCESS, outcome(run(state, 2100)));
        assertEquals(0.6D, progress(), 1.0E-6D);
        assertTrue(fake.credits.contains("survival " + player));
        payload.onCleanup(ctx(), config, state);
        assertNull(site.placed);
        assertFalse(site.broken);
    }

    @Test
    void theClockWaitsWhileNobodyIsThere() {
        HoldoutPayload.State state = started();
        fake.players.clear();
        assertFalse(run(state, 4000) instanceof TickResult.Resolved);
        assertTrue(fake.spawned.isEmpty(), "and nobody comes for it either");
        assertEquals(EventOutcome.FAILURE, payload.onTimeout(ctx(), config, state));
        assertEquals(0.0D, progress(), 1.0E-6D);
    }

    @Test
    void enoughBlowsBreakIt() {
        HoldoutPayload.State state = started();
        for (int i = 0; i < 100; i++) {
            ScavengerSquad.onWork(instance.id(), state.beacon());
        }
        assertEquals(EventOutcome.FAILURE, outcome(run(state, 1)));
        assertNull(site.placed);
        assertTrue(site.broken);
        assertEquals(0.0D, progress(), 1.0E-6D);
        assertEquals(fake.spawned.size(), fake.dismissed.size());
    }

    @Test
    void aKitMendsAndIsNotSpentOnAWholeBeacon() {
        HoldoutPayload.State state = started();
        assertFalse(HoldoutPayload.repair(instance.id(), player), "nothing to mend");
        strike(state, 60);
        assertTrue(HoldoutPayload.repair(instance.id(), player));
        assertEquals(80, state.health());
        assertTrue(HoldoutPayload.repair(instance.id(), player));
        assertEquals(100, state.health(), "never above full");
        run(state, 1);
        assertTrue(fake.credits.contains("objective " + player));
        assertFalse(HoldoutPayload.repair(null, player), "a decoration takes no kit");
        assertFalse(HoldoutPayload.repair(UUID.randomUUID(), player));
    }

    @Test
    void aBeaconTakenAwayIsLost() {
        HoldoutPayload.State state = started();
        site.placed = null;
        assertEquals(EventOutcome.FAILURE, outcome(run(state, 40)));
    }

    @Test
    void aRestartKeepsTheHealthAndTheClock() {
        HoldoutPayload.State state = started();
        strike(state, 30);
        run(state, 1000);
        CompoundTag saved = payload.saveState(state);
        assertFalse(saved.toString().contains(player.toString()));
        HoldoutPayload.resetForTests();
        HoldoutPayload.State loaded = payload.loadState(instance, config, saved);
        assertTrue(payload.onResume(ctx(), config, loaded).resumed());
        assertTrue(HoldoutPayload.running(instance.id()));
        assertEquals(70, loaded.health());
        assertEquals(state.beacon(), loaded.beacon());
        assertEquals(EventOutcome.SUCCESS, outcome(run(loaded, 1100)), "only the rest of the time is left");
        payload.onCleanup(ctx(), config, loaded);
        assertFalse(HoldoutPayload.running(instance.id()));
    }

    @Test
    void cracksFollowTheHealth() {
        assertEquals(0, DistressBeaconBlock.damageFor(200, 200));
        assertEquals(1, DistressBeaconBlock.damageFor(150, 200));
        assertEquals(2, DistressBeaconBlock.damageFor(100, 200));
        assertEquals(3, DistressBeaconBlock.damageFor(50, 200));
        assertEquals(3, DistressBeaconBlock.damageFor(0, 0));
    }
}

package za.co.neroland.neroevents.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.chain.ChainDefinition;
import za.co.neroland.neroevents.event.chain.ChainDefinitions;
import za.co.neroland.neroevents.event.chain.ChainView;
import za.co.neroland.neroevents.event.persist.EventEngineState;
import za.co.neroland.neroevents.testing.FakeWorldView;
import za.co.neroland.neroevents.testing.RecordingMilestones;
import za.co.neroland.neroevents.testing.RecordingPayloadType;

/** Stories on the real engine over fakes: branching, pauses, caps, votes, budgets and restarts. */
class ChainRunnerTest {

    private static final Identifier STORY = Identifier.fromNamespaceAndPath("neroevents_test", "story");
    private static final int ANNOUNCE = 100;
    private static final int DURATION = 200;
    private static final int PAUSE = 300;

    private TestEngine t;
    private RecordingPayloadType first;
    private RecordingPayloadType good;
    private RecordingPayloadType bad;
    private Map<Identifier, ChainDefinition> chains;
    private RecordingMilestones milestones;

    @BeforeEach
    void setUp() {
        t = new TestEngine();
        first = new RecordingPayloadType("first");
        good = new RecordingPayloadType("good");
        bad = new RecordingPayloadType("bad");
        t.define("first", first, null);
        t.define("good", good, null);
        t.define("bad", bad, null);
        chains = new LinkedHashMap<>();
        milestones = new RecordingMilestones();
        wire();
    }

    @AfterEach
    void tearDown() {
        t.close();
    }

    private void wire() {
        t.engine.chains(() -> chains);
        t.engine.milestones(milestones);
    }

    private ChainDefinition story(String extra) {
        String json = """
                {"display": {"title": "s.title", "summary": "s.summary"}, "interlude_ticks": %d, %s
                 "steps": [
                  {"id": "one", "events": ["neroevents_test:missing", "neroevents_test:first"],
                   "branches": [{"min_score": 60, "next": "good"}, {"max_score": 59, "next": "bad"}]},
                  {"id": "good", "events": ["neroevents_test:good"]},
                  {"id": "bad", "events": ["neroevents_test:bad"]}]}""".formatted(PAUSE, extra);
        List<ValidationIssue> issues = new ArrayList<>();
        ChainDefinition parsed = ChainDefinitions.parse(STORY, JsonParser.parseString(json), issues)
                .orElseThrow(() -> new AssertionError(issues));
        ChainDefinition chain = ChainDefinitions.validate(Map.of(STORY, parsed), t.defs, mod -> true, issues).get(STORY);
        assertNotNull(chain, () -> issues.toString());
        chains.put(STORY, chain);
        return chain;
    }

    private void start(ChainDefinition chain) {
        assertEquals(Optional.empty(), t.engine.startChain(chain, FakeWorldView.OVERWORLD, new BlockPos(5, 64, 5)));
    }

    private ChainView view() {
        assertEquals(1, t.engine.stories().size());
        return t.engine.stories().get(0);
    }

    /** Runs the current chapter to its end. */
    private void playChapter() {
        t.tick(ANNOUNCE + DURATION + 10);
    }

    @Test
    void aGoodFirstChapterLeadsToTheGoodEndingAtTheSamePlace() {
        first.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        start(story(""));
        assertEquals("t.title", view().chapterKey());
        assertEquals(2, view().chapters());
        t.tick(ANNOUNCE + 6);
        ChainView waiting = view();
        assertEquals(List.of(100), waiting.scores());
        assertEquals(2, waiting.chapter());
        assertEquals(null, waiting.instanceId());
        assertTrue(waiting.ticksToNext() > 0 && waiting.ticksToNext() <= PAUSE);
        assertTrue(t.engine.live().isEmpty());
        t.tick(PAUSE + 1);
        EventInstance second = t.engine.live().get(0);
        assertEquals("good", second.definition().id().getPath());
        assertEquals(new BlockPos(5, 64, 5), second.anchor());
        good.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        playChapter();
        assertTrue(t.engine.stories().isEmpty());
        assertEquals(List.of(1), milestones.endings);
        assertEquals(0, bad.count("onStart"));
    }

    @Test
    void aPoorFirstChapterLeadsToTheOtherEnding() {
        start(story("")); // the first chapter runs out: EXPIRED, no progress, score 0
        playChapter();
        assertEquals(List.of(0), view().scores());
        t.tick(PAUSE);
        assertEquals("bad", t.engine.live().get(0).definition().id().getPath());
        playChapter();
        assertEquals(List.of(2), milestones.endings);
    }

    @Test
    void aCancelledChapterEndsTheStoryWithoutAnEnding() {
        start(story(""));
        t.tick(5);
        t.engine.cancel(t.engine.live().get(0).id(), "admin");
        t.tick(3);
        assertTrue(t.engine.stories().isEmpty());
        assertTrue(milestones.endings.isEmpty());
        t.tick(PAUSE * 3);
        assertTrue(t.engine.live().isEmpty());
    }

    @Test
    void stoppingAStoryCancelsItsChapter() {
        start(story(""));
        t.tick(5);
        assertTrue(t.engine.stopChain(STORY));
        t.tick(2);
        assertTrue(t.engine.live().isEmpty());
        assertFalse(t.engine.stopChain(STORY));
    }

    @Test
    void theStoryKeepsItsEventSlotDuringThePause() {
        first.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        start(story(""));
        t.tick(ANNOUNCE + 6);
        assertTrue(t.engine.live().isEmpty());
        assertEquals(1, t.engine.snapshot().activeTotal());
    }

    @Test
    void theScheduledFirstChapterIsVotedOnAndTheRestAreNot() {
        first.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        story("\"weight\": 1000, \"conditions\": {\"allow_empty_dimension\": true},");
        t.settings.schedulerEnabled = true;
        t.settings.consentMode = ConsentMode.VOTE;
        // Only the story may be picked: every event is on cooldown.
        t.defs.keySet().forEach(id -> t.state.setCooldownUntil(id, 1_000_000L));
        t.clock.now = 600L;
        t.engine.tickOnce();
        assertEquals(1, t.engine.stories().size());
        t.tick(2);
        assertTrue(t.kinds().contains(EventSignal.Kind.VOTING_OPENED));
    }

    @Test
    void anOperatorsStoryIsNeverVotedOn() {
        t.settings.consentMode = ConsentMode.VOTE;
        start(story(""));
        t.tick(5);
        assertFalse(t.kinds().contains(EventSignal.Kind.VOTING_OPENED));
    }

    @Test
    void theChapterBudgetIsWhatTheStoryHasLeft() {
        start(story("\"chain_budget\": 70,"));
        assertEquals(70L, t.engine.live().get(0).rewardCeiling());
    }

    @Test
    void aRestartDuringThePauseGoesOnWithTheNextChapter() {
        first.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        start(story(""));
        t.tick(ANNOUNCE + 6);
        restart();
        assertEquals(List.of(100), view().scores());
        t.tick(PAUSE + 1);
        assertEquals("good", t.engine.live().get(0).definition().id().getPath());
    }

    @Test
    void aChapterLostInARestartCountsAsInterrupted() {
        start(story(""));
        t.tick(ANNOUNCE + 5);
        t.state.setInstances(List.of());
        restart();
        t.tick(1);
        assertEquals(List.of(50), view().scores());
        t.tick(PAUSE + 1);
        assertEquals("bad", t.engine.live().get(0).definition().id().getPath());
    }

    @Test
    void aStoryWhoseFileIsGoneEnds() {
        start(story(""));
        t.tick(2);
        chains.clear();
        t.tick(2);
        assertTrue(t.state.chains().isEmpty());
        assertEquals(1, t.engine.live().size(), "the event itself goes on");
    }

    @Test
    void theSameStoryNeverRunsTwice() {
        ChainDefinition chain = story("");
        start(chain);
        assertEquals(Optional.of("running"), t.engine.startChain(chain, FakeWorldView.OVERWORLD, null));
    }

    @Test
    void aCreditedParticipantOfTheEndingIsRecorded() {
        good.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        first.script = n -> TickResult.resolved(EventOutcome.SUCCESS);
        start(story(""));
        t.tick(ANNOUNCE + 6 + PAUSE);
        UUID player = new UUID(1L, 2L);
        t.engine.live().get(0).contributions().credit(player, ContributionTable.Kind.DAMAGE, 5.0D);
        playChapter();
        assertEquals(List.of(player), milestones.chainFinished);
    }

    /** Stops and starts the server: the saved state goes through its codec. */
    private void restart() {
        t.state = EventEngineState.CODEC.parse(NbtOps.INSTANCE,
                EventEngineState.CODEC.encodeStart(NbtOps.INSTANCE, t.state).getOrThrow()).getOrThrow();
        t.build();
        wire();
        t.engine.restore();
    }
}

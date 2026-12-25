package za.co.neroland.neroevents.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import za.co.neroland.nerolandcore.link.LinkActionResult;
import za.co.neroland.nerolandcore.link.LinkEvent;
import za.co.neroland.nerolandcore.link.LinkModuleInfo;

import za.co.neroland.neroevents.data.NeroEventsData;
import za.co.neroland.neroevents.event.ConsentMode;
import za.co.neroland.neroevents.event.EventCategory;
import za.co.neroland.neroevents.event.EventOrigin;
import za.co.neroland.neroevents.event.EventOutcome;
import za.co.neroland.neroevents.event.EventPhase;
import za.co.neroland.neroevents.event.EventSignal;
import za.co.neroland.neroevents.event.EventView;
import za.co.neroland.neroevents.event.chain.ChainView;
import za.co.neroland.neroevents.history.HistoryEntry;
import za.co.neroland.neroevents.reward.CrateEntry;
import za.co.neroland.neroevents.reward.RewardEvents;
import za.co.neroland.neroevents.reward.RewardLedgerEntry;
import za.co.neroland.neroevents.reward.RewardSummary;

/**
 * The link module's privacy contract on a plain JVM: no section, broadcast or notification carries a player id
 * other than as the requester's own scope; {@code me} holds the requester's rows only; a location only where the
 * console would show one; unknown sections answer empty; the push kill switch publishes nothing player-scoped; the
 * actions' limits and replays; and a failing registration leaves no eraser behind.
 */
class EventsLinkTest {

    private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
    private static final Identifier DEF = Identifier.fromNamespaceAndPath("neroevents", "core/meteor_shower");
    private static final BlockPos ANCHOR = new BlockPos(1234, 70, -5678);
    private static final EventsLinkJson.Clock CLOCK = new EventsLinkJson.Clock(400L, 1_700_000_000_000L);
    private static final Pattern DEEP_LINK = Pattern.compile(
            "^nerolink://server/\\{server}/[a-z0-9_-]{1,32}(/[A-Za-z0-9_-]{1,64}){0,2}$");

    private final UUID subject = UUID.randomUUID();
    private final UUID bystander = UUID.randomUUID();

    @AfterEach
    void tearDown() {
        EventsLinkModule.clearAll();
    }

    // --- builders -------------------------------------------------------------------------------------

    private static EventView view(UUID id, EventCategory category, EventPhase phase, boolean locationPublic,
            long startsAt) {
        return new EventView(id, id.toString().substring(0, 8), DEF, Identifier.fromNamespaceAndPath("neroevents",
                "meteor_shower"), category, category.defaultSeverity(), "event.neroevents.meteor_shower.title",
                "event.neroevents.meteor_shower.what_to_do", OVERWORLD, phase, EventOrigin.SCHEDULER, startsAt,
                startsAt + 6000L, 400L, 6, phase == EventPhase.VOTING, 12, 3, locationPublic,
                locationPublic ? ANCHOR : null, 2, 5, null, null);
    }

    private static EventsLinkJson.Shown shown(EventView view) {
        return new EventsLinkJson.Shown(view, new EventsLinkJson.RowExtras(true, 2));
    }

    private static HistoryEntry past() {
        return new HistoryEntry(UUID.randomUUID(), DEF, Identifier.fromNamespaceAndPath("neroevents", "meteor_shower"),
                EventCategory.HAZARD, OVERWORLD, EventOrigin.SCHEDULER, 1L, 2L, EventPhase.DONE,
                Optional.of(EventOutcome.SUCCESS), Optional.empty(), 3, 100L, 40L, 80L, 1, 2, 1);
    }

    private static RewardSummary summary(long credits) {
        return new RewardSummary(credits, 0L, 0, 0, 0, false, 1, 2, 500_000L);
    }

    private void assertNoPlayer(String json) {
        assertFalse(json.contains(subject.toString()), "no requester id in " + json);
        assertFalse(json.contains(bystander.toString()), "no other player's id in " + json);
    }

    // --- world sections -------------------------------------------------------------------------------

    @Test
    void worldSectionsCarryNoPlayerAndLocationOnlyWherePublic() {
        UUID open = UUID.randomUUID();
        UUID hidden = UUID.randomUUID();
        UUID raid = UUID.randomUUID();
        List<EventsLinkJson.Shown> all = List.of(
                shown(view(open, EventCategory.HAZARD, EventPhase.ACTIVE, true, 100L)),
                shown(view(hidden, EventCategory.HAZARD, EventPhase.ACTIVE, false, 100L)),
                shown(view(raid, EventCategory.RAID, EventPhase.VOTING, true, 1000L)));

        JsonObject events = EventsLinkJson.events(all, ConsentMode.VOTE, CLOCK);
        assertNoPlayer(events.toString());
        assertEquals(2, events.get("schema_version").getAsInt());
        assertEquals(2, events.getAsJsonArray("active").size());
        assertEquals(1, events.getAsJsonArray("upcoming").size());

        for (var element : events.getAsJsonArray("active")) {
            JsonObject row = element.getAsJsonObject();
            boolean isOpen = open.toString().equals(row.get("instanceId").getAsString());
            assertEquals(isOpen, row.has("location"), "location only for a public anchor");
        }
        JsonObject raidRow = events.getAsJsonArray("upcoming").get(0).getAsJsonObject();
        assertFalse(raidRow.has("location"), "a raid target never leaves the server");
        assertTrue(raidRow.has("vote"), "an open vote shows as numbers");

        JsonObject schedule = EventsLinkJson.schedule(all, List.of(past()), e -> "", CLOCK);
        assertNoPlayer(schedule.toString());
        assertTrue(schedule.has("headline"));

        JsonObject history = EventsLinkJson.history(List.of(past(), past()), 500, e -> "", CLOCK);
        assertNoPlayer(history.toString());
        assertEquals(EventsLinkJson.HISTORY_MAX, history.get("limit").getAsInt());
        assertFalse(history.toString().contains("\"x\""), "history never carries a location");
    }

    @Test
    void chainsShowTheChapterAndNeverAPlaceOrAPlayer() {
        UUID running = UUID.randomUUID();
        UUID raid = UUID.randomUUID();
        List<ChainView> stories = List.of(
                story(3, 4, List.of(88, 30), running, 0L),
                story(2, 4, List.of(55), raid, 0L),
                story(2, 3, List.of(55), null, 1000L));
        JsonObject json = EventsLinkJson.chains(stories, id -> id.equals(running)
                ? new EventsLinkJson.Stage(64, 0, 0, 5) : new EventsLinkJson.Stage(-1, 1, 3, 4), CLOCK);
        assertNoPlayer(json.toString());
        assertFalse(json.toString().contains("\"x\"") || json.toString().contains("location"), "no position");
        assertEquals(3, json.getAsJsonArray("stories").size());

        JsonObject first = json.getAsJsonArray("stories").get(0).getAsJsonObject();
        assertEquals("RUNNING", first.get("state").getAsString());
        assertEquals(3, first.getAsJsonObject("chapter").get("number").getAsInt());
        assertEquals(64, first.getAsJsonObject("beacon").get("healthPercent").getAsInt());
        assertEquals("GOOD", first.getAsJsonArray("finished").get(0).getAsJsonObject().get("band").getAsString());
        assertEquals("POOR", first.getAsJsonArray("finished").get(1).getAsJsonObject().get("band").getAsString());
        assertFalse(first.has("nextAt"));

        JsonObject second = json.getAsJsonArray("stories").get(1).getAsJsonObject();
        assertEquals(3, second.getAsJsonObject("raid").get("waves").getAsInt());
        assertFalse(second.has("beacon"));

        JsonObject paused = json.getAsJsonArray("stories").get(2).getAsJsonObject();
        assertEquals("PAUSED", paused.get("state").getAsString());
        assertEquals(CLOCK.toMs(1000L), paused.get("nextAt").getAsLong());
        assertFalse(paused.has("instanceId"));
    }

    private static ChainView story(int chapter, int chapters, List<Integer> scores, UUID instance, long nextAt) {
        UUID id = UUID.randomUUID();
        return new ChainView(id, id.toString().substring(0, 8), DEF, "story.neroevents.core.wreckfall.title",
                "story.neroevents.core.wreckfall.summary", "story.neroevents.core.wreckfall.beacon.title",
                "story.neroevents.core.wreckfall.beacon.intro", chapter, chapters, scores, false, true, OVERWORLD,
                instance, nextAt, 400L);
    }

    // --- me ---------------------------------------------------------------------------------------------

    @Test
    void meHoldsTheRequestersRowsOnly() {
        UUID mine = UUID.randomUUID();
        UUID theirs = UUID.randomUUID();
        List<RewardLedgerEntry> rows = List.of(
                new RewardLedgerEntry(Optional.of(subject), mine, DEF, summary(7L), 1L),
                new RewardLedgerEntry(Optional.of(bystander), theirs, DEF, summary(999L), 2L));
        List<EventsLinkJson.MyReward> rewards = EventsLinkJson.myRewards(rows, subject, r -> "Meteor Shower");
        assertEquals(1, rewards.size());
        assertEquals(mine, rewards.get(0).instanceId());

        EventsLinkJson.Mine me = new EventsLinkJson.Mine(true, true, false, 30, 14, rewards,
                List.of(new CrateEntry(mine, DEF, List.of(new CrateEntry.Stack(DEF, 3)), 5L, 1L)),
                List.of(new EventsLinkJson.Vote(mine, true)), List.of(mine), List.of(mine));
        JsonObject json = EventsLinkJson.me(me, CLOCK);
        assertNoPlayer(json.toString());
        assertFalse(json.toString().contains(theirs.toString()), "another player's reward row never appears");
        JsonObject row = json.getAsJsonObject("rewards").getAsJsonArray("rows").get(0).getAsJsonObject();
        assertEquals(7L, row.get("credits").getAsLong(), "the requester's own amount only");
        assertFalse(row.has("share") || row.has("rank") || row.has("sharePpm"), "no share or rank");
        assertFalse(json.getAsJsonObject("crate").has("stacksList"), "crate items are counts only");
        assertEquals(3, json.getAsJsonObject("crate").get("items").getAsInt());

        EventsLinkJson.Mine optedOut = new EventsLinkJson.Mine(true, true, true, 30, 14, rewards, List.of(),
                List.of(), List.of(), List.of());
        assertEquals(0, EventsLinkJson.me(optedOut, CLOCK).getAsJsonObject("rewards").getAsJsonArray("rows").size());
    }

    // --- snapshot provider -------------------------------------------------------------------------------

    @Test
    void unknownSectionsAndMissingServerAnswerEmpty() {
        EventsLinkSnapshots snapshots = new EventsLinkSnapshots(new EventsLinkReminders());
        assertEquals(new JsonObject(), snapshots.snapshot(subject, "players", Map.of()));
        assertEquals(new JsonObject(), snapshots.snapshot(subject, "", Map.of()));
        assertEquals(new JsonObject(), snapshots.snapshot(null, EventsLinkModule.SECTION_ME, Map.of()));
        assertEquals(EventsLinkModule.SECTIONS, snapshots.sections());
        assertEquals(EventsLinkModule.MODULE_ID, snapshots.moduleId());
    }

    @Test
    void wikiIndexAndUnsafeSlugs() {
        JsonObject index = EventsLinkSnapshots.wiki(null);
        assertTrue(index.getAsJsonArray("pages").size() > 0);
        JsonObject bad = EventsLinkSnapshots.wiki("../secret");
        assertFalse(bad.get("found").getAsBoolean());
        assertFalse(bad.has("markdown"));
    }

    // --- events and notifications -------------------------------------------------------------------------

    private static EventsLinkSettings settings(boolean push) {
        EventsLinkSettings d = EventsLinkSettings.defaults();
        return new EventsLinkSettings(push, d.pushResolved(), d.voteEnabled(), d.claimEnabled(), d.remindEnabled(),
                d.remindLeadTicks(), d.maxReminders(), d.historyDefaultLimit());
    }

    @Test
    void broadcastsCarryIdsAndCountsOnly() {
        List<LinkEvent> out = new ArrayList<>();
        EventsLinkEvents events = new EventsLinkEvents(new EventsLinkReminders(), out::add, () -> settings(true),
                () -> 1L);
        EventView v = view(UUID.randomUUID(), EventCategory.RAID, EventPhase.VOTING, true, 1000L);
        events.onSignal(new EventSignal(EventSignal.Kind.VOTE_CHANGED, v, 400L));
        events.onSignal(new EventSignal(EventSignal.Kind.SCHEDULED, v, 400L));
        assertEquals(1, out.size(), "only the kinds the app needs");
        LinkEvent e = out.get(0);
        assertTrue(e.isBroadcast());
        assertEquals(EventsLinkEvents.TOPIC, e.topic());
        assertFalse(e.payload().has(EventsLinkEvents.FIELD_NOTIFY), "a broadcast never notifies");
        assertFalse(e.payload().has("location") || e.payload().has("x"), "no coordinate in a broadcast");
    }

    @Test
    void remindersNotifyOncePerStepWithGenericText() {
        List<LinkEvent> out = new ArrayList<>();
        EventsLinkReminders reminders = new EventsLinkReminders();
        EventsLinkEvents events = new EventsLinkEvents(reminders, out::add, () -> settings(true), () -> 1L);
        UUID id = UUID.randomUUID();
        reminders.set(subject, id, true, 16);

        EventView soon = view(id, EventCategory.HAZARD, EventPhase.ANNOUNCED, true, 400L + 1200L);
        events.tick(List.of(soon));
        events.tick(List.of(soon));
        List<LinkEvent> personal = out.stream().filter(e -> !e.isBroadcast()).toList();
        assertEquals(1, personal.size(), "the starts-soon note goes once");
        LinkEvent note = personal.get(0);
        assertEquals(subject, note.playerId());
        JsonObject notify = note.payload().getAsJsonObject(EventsLinkEvents.FIELD_NOTIFY);
        assertNotNull(notify);
        assertTrue(DEEP_LINK.matcher(notify.get("deepLink").getAsString()).matches());
        assertTrue(notify.get("title").getAsString().length() <= 120);
        assertTrue(notify.get("body").getAsString().length() <= 240);
        assertEquals(java.util.Set.of("type", "instanceId", "at", EventsLinkEvents.FIELD_NOTIFY),
                note.payload().keySet(), "a notification carries the event id and its copy only");
        assertFalse(note.payload().toString().contains(bystander.toString()));

        out.clear();
        events.onSignal(new EventSignal(EventSignal.Kind.STARTED,
                view(id, EventCategory.HAZARD, EventPhase.ACTIVE, true, 400L), 400L));
        assertEquals(1, out.stream().filter(e -> !e.isBroadcast()).count(), "started note to the reminded player");
        assertFalse(reminders.holdsAnyFor(subject), "a started event forgets its reminders");
    }

    @Test
    void killSwitchPublishesNothingPlayerScoped() {
        List<LinkEvent> out = new ArrayList<>();
        EventsLinkReminders reminders = new EventsLinkReminders();
        EventsLinkEvents events = new EventsLinkEvents(reminders, out::add, () -> settings(false), () -> 1L);
        UUID id = UUID.randomUUID();
        reminders.set(subject, id, true, 16);
        EventView soon = view(id, EventCategory.HAZARD, EventPhase.ANNOUNCED, true, 400L + 1200L);
        events.tick(List.of(soon));
        events.onSignal(new EventSignal(EventSignal.Kind.CANCELLED, soon, 400L));
        events.onRewarded(new RewardEvents.RewardedBatch(soon, Map.of(subject, summary(5L))));
        assertTrue(out.stream().allMatch(LinkEvent::isBroadcast), "kill switch: broadcasts only");
    }

    @Test
    void rewardNoteNamesNoAmountAndSkipsEmptyPayouts() {
        List<LinkEvent> out = new ArrayList<>();
        EventsLinkEvents events = new EventsLinkEvents(new EventsLinkReminders(), out::add, () -> settings(true),
                () -> 1L);
        EventView done = view(UUID.randomUUID(), EventCategory.HAZARD, EventPhase.REWARDED, true, 0L);
        events.onRewarded(new RewardEvents.RewardedBatch(done,
                Map.of(subject, summary(4242L), bystander, summary(0L))));
        assertEquals(1, out.size());
        assertEquals(subject, out.get(0).playerId());
        assertEquals(java.util.Set.of("type", "instanceId", "at", EventsLinkEvents.FIELD_NOTIFY),
                out.get(0).payload().keySet(), "no amount in a notification");
        assertEquals(EventsLinkText.pushRewarded(),
                out.get(0).payload().getAsJsonObject(EventsLinkEvents.FIELD_NOTIFY).get("body").getAsString());
    }

    // --- reminders, limiter, dedup -------------------------------------------------------------------------

    @Test
    void remindersAreCappedAndForgotten() {
        EventsLinkReminders reminders = new EventsLinkReminders();
        for (int i = 0; i < 3; i++) {
            assertEquals(EventsLinkReminders.Result.ADDED, reminders.set(subject, UUID.randomUUID(), true, 3));
        }
        assertEquals(EventsLinkReminders.Result.FULL, reminders.set(subject, UUID.randomUUID(), true, 3));
        assertEquals(3, reminders.count(subject));
        UUID first = reminders.instancesFor(subject).get(0);
        assertEquals(EventsLinkReminders.Result.REMOVED, reminders.set(subject, first, false, 3));
        assertEquals(EventsLinkReminders.Result.UNCHANGED, reminders.set(subject, first, false, 3));
        reminders.retain(java.util.Set.of());
        assertFalse(reminders.holdsAnyFor(subject));
        assertTrue(reminders.isEmpty());
    }

    @Test
    void rateLimitAndReplay() {
        LinkRateLimiter limiter = LinkRateLimiter.standard();
        long now = 1_000L;
        for (int i = 0; i < 10; i++) {
            assertEquals(0L, limiter.tryAcquire(subject, EventsLinkModule.ACTION_VOTE, now));
        }
        assertTrue(limiter.tryAcquire(subject, EventsLinkModule.ACTION_VOTE, now) > 0L, "11th vote in a minute");
        assertEquals(0L, limiter.tryAcquire(bystander, EventsLinkModule.ACTION_VOTE, now), "per player");
        limiter.forget(subject);
        assertFalse(limiter.holdsAnyFor(subject));

        LinkRequestDedup dedup = new LinkRequestDedup();
        LinkActionResult first = LinkActionResult.ok(new JsonObject());
        dedup.remember(subject, EventsLinkModule.ACTION_CLAIM, "r1", first, now);
        assertEquals(first, dedup.lookup(subject, EventsLinkModule.ACTION_CLAIM, "r1", now));
        assertNull(dedup.lookup(bystander, EventsLinkModule.ACTION_CLAIM, "r1", now), "replays are per player");
        assertNull(dedup.lookup(subject, EventsLinkModule.ACTION_CLAIM, null, now));
    }

    @Test
    void actionsAreTheContractList() {
        EventsLinkActions actions = new EventsLinkActions(new EventsLinkReminders(), new LinkRequestDedup(),
                LinkRateLimiter.standard());
        assertEquals(List.of("vote", "claim_rewards", "remind"), actions.actionIds());
        assertTrue(actions.allowOffline(EventsLinkModule.ACTION_REMIND));
        assertFalse(actions.allowOffline(EventsLinkModule.ACTION_VOTE));
        assertFalse(actions.allowOffline(EventsLinkModule.ACTION_CLAIM));
        LinkActionResult unknown = actions.execute(subject, "cancel", new JsonObject());
        assertFalse(unknown.ok());
        assertEquals(LinkActionResult.Error.VALIDATION, unknown.error());
    }

    // --- registration -------------------------------------------------------------------------------------

    @Test
    void aFailingRegistrationLeavesNoEraser() {
        int before = NeroEventsData.storeCount();
        boolean ok = EventsLinkModule.init(new EventsLinkModule.Registrar() {
            @Override
            public void register(EventsLinkSnapshots snapshots, EventsLinkActions actions, LinkModuleInfo info) {
                throw new IllegalStateException("no bridge");
            }

            @Override
            public java.util.function.Consumer<LinkEvent> bus() {
                throw new IllegalStateException("no bus");
            }
        }, true);
        assertFalse(ok);
        assertEquals(before, NeroEventsData.storeCount());
        assertNull(EventsLinkModule.activeEraser);
        assertFalse(EventsLinkModule.init(null, false), "disabled by config");
    }
}

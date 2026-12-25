package za.co.neroland.neroevents.link;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.core.BlockPos;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.client.HistorySentences;
import za.co.neroland.neroevents.console.ConsolePayloads;
import za.co.neroland.neroevents.console.ConsoleRows;
import za.co.neroland.neroevents.event.ConsentMode;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.event.EventPhase;
import za.co.neroland.neroevents.event.EventView;
import za.co.neroland.neroevents.event.chain.ChainMachine;
import za.co.neroland.neroevents.event.chain.ChainView;
import za.co.neroland.neroevents.history.HistoryEntry;
import za.co.neroland.neroevents.holdout.HoldoutPayload;
import za.co.neroland.neroevents.reward.CrateEntry;
import za.co.neroland.neroevents.reward.RewardLedgerEntry;
import za.co.neroland.neroevents.scavenger.ScavengersPayload;

/**
 * The link sections as JSON, built from plain inputs so every privacy rule is tested without a server.
 *
 * <p>World sections ({@code schedule}, {@code events}, {@code active}, {@code upcoming}, {@code history}, {@code chains}) are built
 * from the engine's public {@link EventView} and the aggregate {@link HistoryEntry} only: counts, tallies as numbers,
 * and a location only where {@link ConsoleRows#locationAllowed} allows it (a raid or invasion target never). The
 * {@code me} section is built from the requester's own rows, which the caller has already selected by the
 * requester's id; nothing here receives another player's data, and no builder writes a player id, a name, a share or
 * a rank.
 */
public final class EventsLinkJson {

    /** Lines per group in the {@code schedule} section. */
    static final int SCHEDULE_LINES = 5;
    /** Rows in a board list. */
    static final int MAX_ROWS = 32;
    /** The {@code history} section's hard limit. */
    static final int HISTORY_MAX = 200;
    /** Reward rows in the {@code me} section. */
    static final int ME_REWARDS = 50;

    private EventsLinkJson() {
    }

    /** What one event row needs besides its public view. */
    public record RowExtras(boolean destructive, int quorum) {
    }

    /** Converts engine ticks to epoch milliseconds around one moment. */
    public record Clock(long nowTick, long nowMs) {
        long toMs(long tick) {
            return nowMs + (tick - nowTick) * 50L;
        }
    }

    // --- world sections ----------------------------------------------------------------------------

    /** One event as everyone may see it. */
    public static JsonObject row(EventView view, RowExtras extras, Clock clock) {
        JsonObject row = new JsonObject();
        row.addProperty("instanceId", view.instanceId().toString());
        row.addProperty("shortId", view.shortId());
        row.addProperty("definition", view.definitionId().toString());
        row.addProperty("type", view.type().toString());
        row.addProperty("category", view.category().name());
        row.addProperty("severity", ConsoleRows.severityFor(view.severity(), view.phase()).name());
        row.addProperty("title", EventsLinkText.title(view.titleKey(), view.definitionId(), view.dimension()));
        row.addProperty("name", EventsLinkText.eventName(view.titleKey(), view.definitionId()));
        row.addProperty("whatToDo", EventsLinkText.whatToDo(view.whatToDoKey()));
        row.addProperty("dimension", view.dimension().toString());
        row.addProperty("place", EventsLinkText.place(view.dimension()));
        row.addProperty("phase", view.phase().name());
        row.addProperty("origin", view.origin().name());
        row.addProperty("startsAt", clock.toMs(view.startsAt()));
        row.addProperty("endsAt", clock.toMs(view.endsAt()));
        row.addProperty("participants", Math.max(0, view.participantCount()));
        row.addProperty("destructive", extras.destructive());
        if (view.progressTotal() > 0) {
            JsonObject progress = new JsonObject();
            progress.addProperty("done", Math.max(0, view.progressDone()));
            progress.addProperty("total", view.progressTotal());
            row.add("progress", progress);
        }
        if (view.votingOpen()) {
            JsonObject vote = new JsonObject();
            vote.addProperty("yes", Math.max(0, view.yes()));
            vote.addProperty("no", Math.max(0, view.no()));
            vote.addProperty("quorum", Math.max(0, extras.quorum()));
            vote.addProperty("closesAt", clock.toMs(view.startsAt()));
            row.add("vote", vote);
        }
        if (view.outcome() != null) {
            row.addProperty("outcome", view.outcome().name());
        }
        BlockPos anchor = view.publicAnchor();
        if (ConsoleRows.locationAllowed(view) && anchor != null) {
            JsonObject location = new JsonObject();
            location.addProperty("x", anchor.getX());
            location.addProperty("y", anchor.getY());
            location.addProperty("z", anchor.getZ());
            row.add("location", location);
        }
        return row;
    }

    /** One entry of an event list: the view plus its extras. */
    public record Shown(EventView view, RowExtras extras) {
    }

    /** Running events, most urgent first. */
    public static List<Shown> active(Collection<Shown> all) {
        List<Shown> out = new ArrayList<>();
        for (Shown s : all) {
            if (s.view().phase() == EventPhase.ACTIVE) {
                out.add(s);
            }
        }
        out.sort((a, b) -> ConsoleRows.URGENCY.compare(a.view(), b.view()));
        return out;
    }

    /** Announced and voting events, soonest first. */
    public static List<Shown> upcoming(Collection<Shown> all) {
        List<Shown> out = new ArrayList<>();
        for (Shown s : all) {
            EventPhase phase = s.view().phase();
            if (phase == EventPhase.ANNOUNCED || phase == EventPhase.VOTING) {
                out.add(s);
            }
        }
        out.sort((a, b) -> Long.compare(a.view().startsAt(), b.view().startsAt()));
        return out;
    }

    static JsonArray rows(List<Shown> shown, Clock clock) {
        JsonArray out = new JsonArray();
        for (Shown s : shown) {
            if (out.size() >= MAX_ROWS) {
                break;
            }
            out.add(row(s.view(), s.extras(), clock));
        }
        return out;
    }

    /** {@code events}: the live board (consent mode, running and announced events). */
    public static JsonObject events(Collection<Shown> all, ConsentMode consent, Clock clock) {
        JsonObject root = base(clock);
        root.addProperty("consent", consent.name());
        root.add("active", rows(active(all), clock));
        root.add("upcoming", rows(upcoming(all), clock));
        return root;
    }

    /** {@code active} or {@code upcoming}: one of the two lists. */
    public static JsonObject list(List<Shown> shown, Clock clock) {
        JsonObject root = base(clock);
        root.add("events", rows(shown, clock));
        return root;
    }

    /** {@code schedule}: "Live now", "Coming up" and "Recently", at most five lines each, and a headline. */
    public static JsonObject schedule(Collection<Shown> all, List<HistoryEntry> recent, TitleKeys titles,
            Clock clock) {
        List<Shown> live = active(all);
        List<Shown> soon = upcoming(all);
        JsonArray liveLines = new JsonArray();
        for (Shown s : live) {
            if (liveLines.size() >= SCHEDULE_LINES) {
                break;
            }
            EventView v = s.view();
            liveLines.add(EventsLinkText.line(EventsLinkText.title(v.titleKey(), v.definitionId(), v.dimension()),
                    EventsLinkText.timeLeft(v.endsAt() - v.now())));
        }
        JsonArray soonLines = new JsonArray();
        for (Shown s : soon) {
            if (soonLines.size() >= SCHEDULE_LINES) {
                break;
            }
            EventView v = s.view();
            soonLines.add(EventsLinkText.line(EventsLinkText.title(v.titleKey(), v.definitionId(), v.dimension()),
                    EventsLinkText.startsIn(v.startsAt() - v.now())));
        }
        JsonArray recentLines = new JsonArray();
        for (HistoryEntry entry : recent) {
            if (recentLines.size() >= SCHEDULE_LINES) {
                break;
            }
            recentLines.add(sentence(entry, titles.of(entry), clock.nowMs()));
        }
        long next = soon.isEmpty() ? -1L : Math.max(0L, soon.get(0).view().startsAt() - soon.get(0).view().now());
        JsonObject root = base(clock);
        root.addProperty("headline", EventsLinkText.headline(live.size(), soon.size(), next));
        root.add("live", liveLines);
        root.add("coming", soonLines);
        root.add("recent", recentLines);
        return root;
    }

    /** {@code history}: the newest {@code limit} past events as counts and totals plus one sentence each. */
    public static JsonObject history(List<HistoryEntry> entries, int limit, TitleKeys titles, Clock clock) {
        JsonArray rows = new JsonArray();
        int cap = Math.max(1, Math.min(HISTORY_MAX, limit));
        for (HistoryEntry entry : entries) {
            if (rows.size() >= cap) {
                break;
            }
            JsonObject row = new JsonObject();
            row.addProperty("instanceId", entry.instanceId().toString());
            row.addProperty("definition", entry.definitionId().toString());
            row.addProperty("type", entry.type().toString());
            row.addProperty("category", entry.category().name());
            row.addProperty("dimension", entry.dimension().toString());
            row.addProperty("place", EventsLinkText.place(entry.dimension()));
            row.addProperty("origin", entry.origin().name());
            row.addProperty("terminal", entry.terminal().name());
            entry.outcome().ifPresent(o -> row.addProperty("outcome", o.name()));
            row.addProperty("startedAt", entry.startedAt());
            row.addProperty("endedAt", entry.endedAt());
            row.addProperty("participants", Math.max(0, entry.participantCount()));
            row.addProperty("rewardsValue", Math.max(0L, entry.rewardsTotalValue()));
            row.addProperty("currencyPaid", Math.max(0L, entry.currencyPaid()));
            row.addProperty("xpGranted", Math.max(0L, entry.xpGranted()));
            row.addProperty("itemStacks", Math.max(0, entry.itemStacks()));
            row.addProperty("votesYes", Math.max(0, entry.votesYes()));
            row.addProperty("votesNo", Math.max(0, entry.votesNo()));
            row.addProperty("sentence", sentence(entry, titles.of(entry), clock.nowMs()));
            rows.add(row);
        }
        JsonObject root = base(clock);
        root.addProperty("limit", cap);
        root.add("events", rows);
        return root;
    }

    /** What a running chapter's event adds to a story: -1 and 0 mean "not that kind of event". */
    public record Stage(int beaconPercent, int wave, int waves, int scavengers) {

        static final Stage NONE = new Stage(-1, 0, 0, 0);

        static Stage of(EventInstance instance) {
            if (instance.payloadState() instanceof HoldoutPayload.State beacon) {
                return new Stage(ConsoleRows.percent(beacon.health(), beacon.maxHealth()), 0, 0,
                        beacon.squad().alive().size());
            }
            if (instance.payloadState() instanceof ScavengersPayload.State raid) {
                EventView view = instance.view(0L);
                return new Stage(-1, Math.max(0, view.progressDone()), Math.max(0, view.progressTotal()),
                        raid.squad().alive().size());
            }
            return NONE;
        }
    }

    /** {@code chains}: the stories running now, with the chapter each one is at. No position and no player. */
    public static JsonObject chains(List<ChainView> stories, Function<UUID, Stage> stages, Clock clock) {
        JsonArray rows = new JsonArray();
        for (ChainView story : stories) {
            if (rows.size() >= MAX_ROWS) {
                break;
            }
            JsonObject row = new JsonObject();
            row.addProperty("storyId", story.id().toString());
            row.addProperty("shortId", story.shortId());
            row.addProperty("definition", story.chainId().toString());
            row.addProperty("title", EventsLinkText.eventName(story.titleKey(), story.chainId()));
            row.addProperty("summary", EventsLinkText.whatToDo(story.summaryKey()));
            row.addProperty("dimension", story.dimension().toString());
            row.addProperty("place", EventsLinkText.place(story.dimension()));
            row.addProperty("destructive", story.destructive());
            row.addProperty("state", story.instanceId() != null ? "RUNNING" : "PAUSED");
            JsonObject chapter = new JsonObject();
            chapter.addProperty("number", story.chapter());
            chapter.addProperty("total", story.chapters());
            chapter.addProperty("title", EventsLinkText.eventName(story.chapterKey(), story.chainId()));
            chapter.addProperty("intro", EventsLinkText.whatToDo(story.introKey()));
            chapter.addProperty("ending", story.ending());
            row.add("chapter", chapter);
            JsonArray finished = new JsonArray();
            for (int score : story.scores()) {
                JsonObject one = new JsonObject();
                one.addProperty("score", score);
                one.addProperty("band", ChainMachine.band(score).name());
                finished.add(one);
            }
            row.add("finished", finished);
            if (story.instanceId() == null) {
                row.addProperty("nextAt", clock.toMs(story.nextAt()));
            } else {
                row.addProperty("instanceId", story.instanceId().toString());
                Stage stage = stages.apply(story.instanceId());
                if (stage.beaconPercent() >= 0) {
                    JsonObject beacon = new JsonObject();
                    beacon.addProperty("healthPercent", stage.beaconPercent());
                    beacon.addProperty("scavengers", stage.scavengers());
                    row.add("beacon", beacon);
                } else if (stage.waves() > 0) {
                    JsonObject raid = new JsonObject();
                    raid.addProperty("wave", stage.wave());
                    raid.addProperty("waves", stage.waves());
                    raid.addProperty("scavengers", stage.scavengers());
                    row.add("raid", raid);
                }
            }
            rows.add(row);
        }
        JsonObject root = base(clock);
        root.add("stories", rows);
        return root;
    }

    /** The title translation key of a past event's definition ("" when the definition is gone). */
    @FunctionalInterface
    public interface TitleKeys {
        String of(HistoryEntry entry);
    }

    /** "A meteor shower hit Cindara 2 hours ago — 6 players took part." */
    static String sentence(HistoryEntry entry, String titleKey, long nowMs) {
        HistorySentences.Sentence s = HistorySentences.sentence(new ConsolePayloads.HistoryRow(entry.type().getPath(),
                titleKey == null ? "" : titleKey, entry.dimension(), (byte) entry.terminal().ordinal(),
                (byte) entry.outcome().map(Enum::ordinal).orElse(-1).intValue(),
                Math.max(0L, (nowMs - entry.endedAt()) / 1000L), entry.participantCount()));
        return EventsLinkText.render(s);
    }

    // --- the requester's own section ---------------------------------------------------------------

    /** One reward row as the requester's own {@code me} section shows it. */
    public record MyReward(UUID instanceId, String definition, String name, long credits, long xp, int items,
            int reputationLines, long at) {
    }

    /** What the requester's {@code me} section is built from; every field is already theirs only. */
    public record Mine(boolean online, boolean ledgerEnabled, boolean optedOut, int ledgerDays, int crateDays,
            List<MyReward> rewards, List<CrateEntry> crate, List<Vote> votes, List<UUID> reminders,
            List<UUID> takingPart) {
    }

    /** The requester's own choice on one open vote. */
    public record Vote(UUID instanceId, boolean yes) {
    }

    /** The requester's own ledger rows as {@link MyReward}s, newest first (rank and share left out). */
    public static List<MyReward> myRewards(List<RewardLedgerEntry> ownRows, UUID requester,
            java.util.function.Function<RewardLedgerEntry, String> names) {
        List<MyReward> out = new ArrayList<>();
        for (int i = ownRows.size() - 1; i >= 0 && out.size() < ME_REWARDS; i--) {
            RewardLedgerEntry row = ownRows.get(i);
            if (!row.isFor(requester)) {
                continue; // belt and braces: the caller selected by id already
            }
            out.add(new MyReward(row.instanceId(), row.definitionId().toString(), names.apply(row),
                    row.summary().currencyPaid(), row.summary().xpGranted(), row.summary().itemCount(),
                    row.summary().reputationLines(), row.at()));
        }
        return out;
    }

    /** {@code me}: the requester's own rewards, crate counts, opt-out, votes, reminders and taking part. */
    public static JsonObject me(Mine mine, Clock clock) {
        JsonObject root = base(clock);
        root.addProperty("player_online", mine.online());

        JsonObject rewards = new JsonObject();
        rewards.addProperty("enabled", mine.ledgerEnabled());
        rewards.addProperty("optedOut", mine.optedOut());
        rewards.addProperty("retentionDays", mine.ledgerDays());
        JsonArray rows = new JsonArray();
        if (mine.ledgerEnabled() && !mine.optedOut()) {
            for (MyReward r : mine.rewards()) {
                if (rows.size() >= ME_REWARDS) {
                    break;
                }
                JsonObject row = new JsonObject();
                row.addProperty("instanceId", r.instanceId().toString());
                row.addProperty("definition", r.definition());
                row.addProperty("name", r.name());
                row.addProperty("credits", Math.max(0L, r.credits()));
                row.addProperty("xp", Math.max(0L, r.xp()));
                row.addProperty("items", Math.max(0, r.items()));
                row.addProperty("reputationChanges", Math.max(0, r.reputationLines()));
                row.addProperty("at", r.at());
                rows.add(row);
            }
        }
        rewards.add("rows", rows);
        root.add("rewards", rewards);

        int stacks = 0;
        int items = 0;
        long xp = 0L;
        for (CrateEntry entry : mine.crate()) {
            stacks += entry.items().size();
            items += entry.itemCount();
            xp += Math.max(0L, entry.xp());
        }
        JsonObject crate = new JsonObject();
        crate.addProperty("entries", mine.crate().size());
        crate.addProperty("stacks", stacks);
        crate.addProperty("items", items);
        crate.addProperty("xp", xp);
        crate.addProperty("retentionDays", mine.crateDays());
        root.add("crate", crate);

        JsonArray votes = new JsonArray();
        for (Vote v : mine.votes()) {
            JsonObject vote = new JsonObject();
            vote.addProperty("instanceId", v.instanceId().toString());
            vote.addProperty("choice", v.yes() ? "yes" : "no");
            votes.add(vote);
        }
        root.add("votes", votes);
        root.add("reminders", ids(mine.reminders()));
        root.add("takingPart", ids(mine.takingPart()));
        return root;
    }

    private static JsonArray ids(List<UUID> instances) {
        JsonArray out = new JsonArray();
        for (UUID id : instances) {
            out.add(id.toString());
        }
        return out;
    }

    // --- broadcast deltas ---------------------------------------------------------------------------

    /**
     * A live-topic broadcast for one lifecycle step: the event's ids and counts only (who, how anyone voted and
     * where a target is never appear). The app re-reads the {@code events} section for the rest.
     */
    public static JsonObject delta(String kind, EventView view, Clock clock) {
        JsonObject payload = new JsonObject();
        payload.addProperty("type", kind);
        payload.addProperty("instanceId", view.instanceId().toString());
        payload.addProperty("shortId", view.shortId());
        payload.addProperty("definition", view.definitionId().toString());
        payload.addProperty("phase", view.phase().name());
        payload.addProperty("participants", Math.max(0, view.participantCount()));
        if (view.votingOpen()) {
            payload.addProperty("yes", Math.max(0, view.yes()));
            payload.addProperty("no", Math.max(0, view.no()));
        }
        if (view.progressTotal() > 0) {
            payload.addProperty("done", Math.max(0, view.progressDone()));
            payload.addProperty("total", view.progressTotal());
        }
        payload.addProperty("at", clock.nowMs());
        return payload;
    }

    // --- shared -------------------------------------------------------------------------------------

    static JsonObject base(Clock clock) {
        JsonObject root = new JsonObject();
        root.addProperty("schema_version", EventsLinkModule.SCHEMA_VERSION);
        root.addProperty("asOf", clock.nowMs());
        return root;
    }

    /** The requester's own vote on an instance, if they cast one. */
    static Optional<Vote> voteOf(UUID instance, Optional<Boolean> choice) {
        return choice.map(yes -> new Vote(instance, yes));
    }

    static @Nullable Integer parseInt(@Nullable String value) {
        if (value == null || value.isBlank() || value.length() > 6) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

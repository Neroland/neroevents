package za.co.neroland.neroevents.link;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.link.LinkSnapshotProvider;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.compat.CompatServer;
import za.co.neroland.neroevents.console.ConsoleRows;
import za.co.neroland.neroevents.event.EventDefinition;
import za.co.neroland.neroevents.event.EventEngine;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.history.EventHistoryState;
import za.co.neroland.neroevents.history.HistoryEntry;
import za.co.neroland.neroevents.privacy.PrivacyOptOuts;
import za.co.neroland.neroevents.reward.CrateEntry;
import za.co.neroland.neroevents.reward.RewardConfig;
import za.co.neroland.neroevents.reward.RewardCrateState;
import za.co.neroland.neroevents.reward.RewardLedgerEntry;
import za.co.neroland.neroevents.reward.RewardLedgerState;

/**
 * The link sections. World sections read the engine's public views and the aggregate history; {@code me} reads only
 * rows selected by the requester's own id. The JSON itself is built by {@link EventsLinkJson}, where the privacy
 * rules are tested. An unknown section, no running server or any failure answers an empty object.
 */
final class EventsLinkSnapshots implements LinkSnapshotProvider {

    private final EventsLinkReminders reminders;

    EventsLinkSnapshots(EventsLinkReminders reminders) {
        this.reminders = reminders;
    }

    @Override
    public String moduleId() {
        return EventsLinkModule.MODULE_ID;
    }

    @Override
    public int schemaVersion() {
        return EventsLinkModule.SCHEMA_VERSION;
    }

    @Override
    public List<String> sections() {
        return EventsLinkModule.SECTIONS;
    }

    @Override
    public JsonObject snapshot(UUID playerId, String section, Map<String, String> params) {
        if (playerId == null || section == null || !EventsLinkModule.SECTIONS.contains(section)) {
            return new JsonObject();
        }
        try {
            if (EventsLinkModule.SECTION_WIKI.equals(section)) {
                return wiki(params == null ? null : params.get("page"));
            }
            MinecraftServer server = CompatServer.current();
            EventEngine engine = EventEngine.current();
            if (server == null || engine == null) {
                return new JsonObject();
            }
            EventsLinkJson.Clock clock = new EventsLinkJson.Clock(engine.now(), System.currentTimeMillis());
            return switch (section) {
                case EventsLinkModule.SECTION_SCHEDULE -> EventsLinkJson.schedule(shown(engine, server),
                        EventHistoryState.get(server).latest(EventsLinkJson.SCHEDULE_LINES), titles(engine), clock);
                case EventsLinkModule.SECTION_EVENTS -> EventsLinkJson.events(shown(engine, server),
                        engine.effectiveConsent(), clock);
                case EventsLinkModule.SECTION_ACTIVE -> EventsLinkJson.list(
                        EventsLinkJson.active(shown(engine, server)), clock);
                case EventsLinkModule.SECTION_UPCOMING -> EventsLinkJson.list(
                        EventsLinkJson.upcoming(shown(engine, server)), clock);
                case EventsLinkModule.SECTION_HISTORY -> history(server, engine, params, clock);
                case EventsLinkModule.SECTION_CHAINS -> EventsLinkJson.chains(engine.stories(),
                        EventsLinkSnapshots::stage, clock);
                case EventsLinkModule.SECTION_ME -> me(server, engine, playerId, clock);
                default -> new JsonObject();
            };
        } catch (RuntimeException | LinkageError e) {
            NeroEventsCommon.LOGGER.warn("[NeroEvents] Link section {} failed ({}).", section,
                    e.getClass().getName());
            return new JsonObject();
        }
    }

    // --- world sections -----------------------------------------------------------------------------

    /** Every live event the console would show, with its public extras. */
    private static List<EventsLinkJson.Shown> shown(EventEngine engine, MinecraftServer server) {
        long now = engine.now();
        int quorum = ConsoleRows.quorum(engine.settings().voteQuorumPlayers, engine.settings().voteQuorumFraction,
                server.getPlayerCount());
        List<EventsLinkJson.Shown> out = new ArrayList<>();
        for (EventInstance instance : engine.live()) {
            if (!ConsoleRows.shown(instance.phase())) {
                continue;
            }
            out.add(new EventsLinkJson.Shown(instance.view(now),
                    new EventsLinkJson.RowExtras(instance.definition().destructive(), quorum)));
            if (out.size() >= EventsLinkJson.MAX_ROWS) {
                break;
            }
        }
        return out;
    }

    /** What a running chapter's event adds: the beacon's health or the scavengers' wave. World data only. */
    private static EventsLinkJson.Stage stage(UUID instanceId) {
        EventEngine engine = EventEngine.current();
        if (engine != null) {
            for (EventInstance instance : engine.live()) {
                if (instance.id().equals(instanceId)) {
                    return EventsLinkJson.Stage.of(instance);
                }
            }
        }
        return EventsLinkJson.Stage.NONE;
    }

    private static EventsLinkJson.TitleKeys titles(EventEngine engine) {
        Map<Identifier, EventDefinition> defs = engine.definitions();
        return entry -> {
            EventDefinition def = defs.get(entry.definitionId());
            return def == null ? "" : def.display().title();
        };
    }

    private static JsonObject history(MinecraftServer server, EventEngine engine, @Nullable Map<String, String> params,
            EventsLinkJson.Clock clock) {
        Integer asked = EventsLinkJson.parseInt(params == null ? null : params.get("limit"));
        int limit = asked == null ? EventsLinkSettings.fromConfig().historyDefaultLimit() : asked;
        limit = Math.max(1, Math.min(EventsLinkJson.HISTORY_MAX, limit));
        List<HistoryEntry> entries = EventHistoryState.get(server).latest(limit);
        return EventsLinkJson.history(entries, limit, titles(engine), clock);
    }

    // --- the requester's own section -----------------------------------------------------------------

    private JsonObject me(MinecraftServer server, EventEngine engine, UUID requester, EventsLinkJson.Clock clock) {
        RewardConfig cfg = RewardConfig.fromConfig();
        boolean optedOut = PrivacyOptOuts.get(server).isOptedOut(requester);
        Map<Identifier, EventDefinition> defs = engine.definitions();

        List<EventsLinkJson.MyReward> rewards = List.of();
        if (cfg.rewardLedgerEnabled && !optedOut) {
            List<RewardLedgerEntry> own = RewardLedgerState.get(server).rowsFor(requester);
            rewards = EventsLinkJson.myRewards(own, requester, row -> {
                EventDefinition def = defs.get(row.definitionId());
                return EventsLinkText.eventName(def == null ? null : def.display().title(), row.definitionId());
            });
        }

        List<CrateEntry> crate = new ArrayList<>(RewardCrateState.get(server).entriesFor(requester));
        engine.crates().ifPresent(c -> crate.addAll(c.sessionEntries(requester)));

        List<EventsLinkJson.Vote> votes = new ArrayList<>();
        List<UUID> takingPart = new ArrayList<>();
        for (EventInstance instance : engine.live()) {
            if (instance.votes().open()) {
                Optional<EventsLinkJson.Vote> vote = EventsLinkJson.voteOf(instance.id(),
                        instance.votes().choiceOf(requester));
                vote.ifPresent(votes::add);
            }
            if (instance.phase().live() && instance.contributions().holds(requester)) {
                takingPart.add(instance.id());
            }
        }

        boolean online = server.getPlayerList().getPlayer(requester) != null;
        EventsLinkJson.Mine mine = new EventsLinkJson.Mine(online, cfg.rewardLedgerEnabled, optedOut,
                cfg.ledgerDays(), cfg.crateDays(), rewards, crate, votes, reminders.instancesFor(requester),
                takingPart);
        return EventsLinkJson.me(mine, clock);
    }

    // --- wiki ------------------------------------------------------------------------------------------

    /** The bundled wiki: the page index, or one page's Markdown ({@code ?page=<slug>}). */
    static JsonObject wiki(@Nullable String page) {
        JsonObject root = new JsonObject();
        root.addProperty("schema_version", EventsLinkModule.SCHEMA_VERSION);
        root.addProperty("asOf", System.currentTimeMillis());
        if (page == null || page.isBlank()) {
            JsonArray pages = new JsonArray();
            for (WikiLibrary.Page p : WikiLibrary.pages()) {
                JsonObject row = new JsonObject();
                row.addProperty("slug", p.slug());
                row.addProperty("title", p.title());
                pages.add(row);
            }
            root.add("pages", pages);
            return root;
        }
        Optional<String> content = WikiLibrary.isSafeSlug(page) ? WikiLibrary.content(page) : Optional.empty();
        root.addProperty("slug", page.length() > 64 ? page.substring(0, 64) : page);
        root.addProperty("found", content.isPresent());
        content.ifPresent(markdown -> {
            root.addProperty("title", WikiLibrary.titleOf(page));
            root.addProperty("markdown", markdown);
        });
        return root;
    }
}

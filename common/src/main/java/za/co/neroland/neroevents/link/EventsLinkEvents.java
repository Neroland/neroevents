package za.co.neroland.neroevents.link;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import com.google.gson.JsonObject;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.link.LinkEvent;

import za.co.neroland.neroevents.event.EventPhase;
import za.co.neroland.neroevents.event.EventSignal;
import za.co.neroland.neroevents.event.EventView;
import za.co.neroland.neroevents.reward.RewardEvents;
import za.co.neroland.neroevents.reward.RewardSummary;

/**
 * NeroEvents' live link events, topic {@code neroevents.events}.
 *
 * <ul>
 *   <li><b>Broadcasts</b> — one per lifecycle step (announced, voting opened or closed, vote changed, started,
 *       progress, resolved, called off, skipped, over) carrying the event's ids and counts only
 *       ({@link EventsLinkJson#delta}). A broadcast never notifies a phone; it only refreshes open apps. Vote and
 *       progress changes come at most once per instance per second (the engine coalesces them).</li>
 *   <li><b>Notifications</b> — player-scoped, and only to players the event concerns: a "starts soon" note
 *       ({@code linkRemindLeadTicks} before the start), "started" and "called off" for an event the player asked to
 *       be reminded about, and "it ended and you earned something" for a player the payout named. The text is the
 *       event's name, the place and a timing phrase ({@link EventsLinkText}), with a deep link to that event; never
 *       another player, a coordinate, a vote or an amount. Each step notifies at most once per player.</li>
 * </ul>
 *
 * <p>NeroLink turns every player-scoped event into a phone notification for a player who opted into NeroEvents'
 * notifications, so a player-scoped event is published only when it is meant to notify, and never with
 * {@code pushNotificationsEnabled=false} (the kill switch publishes nothing player-scoped at all). Nothing here is
 * stored: the reminders live in {@link EventsLinkReminders} (memory only, erased by the {@code "link"} step).
 */
final class EventsLinkEvents {

    static final String TOPIC = "events";
    static final String FIELD_NOTIFY = "_notify";
    /** The bridge substitutes its relay id here. */
    static final String SERVER_PLACEHOLDER = "{server}";
    static final String APP_SEGMENT = "events";

    static final String REMINDER_SOON = "REMINDER_SOON";
    static final String REMINDER_STARTED = "REMINDER_STARTED";
    static final String REMINDER_CALLED_OFF = "REMINDER_CALLED_OFF";
    static final String REWARDED = "REWARDED";

    private final EventsLinkReminders reminders;
    private final Consumer<LinkEvent> bus;
    private final Supplier<EventsLinkSettings> settings;
    private final LongSupplier wallClock;

    EventsLinkEvents(EventsLinkReminders reminders, Consumer<LinkEvent> bus, Supplier<EventsLinkSettings> settings,
            LongSupplier wallClock) {
        this.reminders = reminders;
        this.bus = bus;
        this.settings = settings;
        this.wallClock = wallClock;
    }

    // --- lifecycle signals --------------------------------------------------------------------------

    /** Listener on the engine's {@code EventSignals} bus. */
    void onSignal(EventSignal signal) {
        if (signal == null || signal.view() == null) {
            return;
        }
        EventView view = signal.view();
        String kind = deltaKind(signal.kind());
        if (kind != null) {
            EventsLinkJson.Clock clock = new EventsLinkJson.Clock(view.now(), wallClock.getAsLong());
            bus.accept(LinkEvent.broadcast(EventsLinkModule.MODULE_ID, TOPIC, EventsLinkJson.delta(kind, view, clock)));
        }
        switch (signal.kind()) {
            case STARTED -> {
                notifyReminded(view, REMINDER_STARTED, EventsLinkText.pushStarted());
                reminders.forgetInstance(view.instanceId());
            }
            case CANCELLED, SKIPPED -> {
                notifyReminded(view, REMINDER_CALLED_OFF, EventsLinkText.pushCalledOff());
                reminders.forgetInstance(view.instanceId());
            }
            case RESOLVED, CLEANED, DONE -> reminders.forgetInstance(view.instanceId());
            default -> {
                // nothing for reminders
            }
        }
    }

    /** The broadcast kind for a signal, or null for one the app does not need. */
    static @Nullable String deltaKind(EventSignal.Kind kind) {
        return switch (kind) {
            case ANNOUNCED, VOTING_OPENED, VOTE_CHANGED, VOTE_CLOSED, STARTED, PROGRESS, RESOLVED, CANCELLED, SKIPPED,
                    DONE -> kind.name();
            default -> null;
        };
    }

    private void notifyReminded(EventView view, String type, String body) {
        EventsLinkSettings s = settings.get();
        List<UUID> players = reminders.playersFor(view.instanceId());
        if (!s.pushEnabled() || players.isEmpty()) {
            return;
        }
        for (UUID player : players) {
            publish(player, type, view, body);
        }
    }

    // --- the tick: "starts soon" ----------------------------------------------------------------------

    /**
     * Sends the "starts soon" note for every reminded, upcoming event within the lead time, and drops reminders for
     * events that are no longer live. Called about once a second with the engine's live events.
     */
    void tick(List<EventView> live) {
        if (reminders.isEmpty()) {
            return;
        }
        Set<UUID> ids = new HashSet<>();
        for (EventView view : live) {
            ids.add(view.instanceId());
        }
        reminders.retain(ids);
        EventsLinkSettings s = settings.get();
        for (EventView view : live) {
            if (!view.phase().upcoming()) {
                continue;
            }
            long left = view.startsAt() - view.now();
            if (left <= 0L || left > Math.max(1, s.remindLeadTicks())) {
                continue;
            }
            List<UUID> due = reminders.takeSoonFor(view.instanceId());
            if (!s.pushEnabled()) {
                continue; // marked as sent: the kill switch drops the note, it does not delay it
            }
            for (UUID player : due) {
                publish(player, REMINDER_SOON, view, EventsLinkText.pushSoon(left));
            }
        }
    }

    // --- rewards ------------------------------------------------------------------------------------

    /** Listener on {@link RewardEvents}: "it ended and you earned something" to each rewarded player. */
    void onRewarded(RewardEvents.RewardedBatch batch) {
        EventsLinkSettings s = settings.get();
        if (batch == null || !s.pushEnabled() || !s.pushResolved()) {
            return;
        }
        for (var entry : batch.perPlayer().entrySet()) {
            if (earned(entry.getValue())) {
                publish(entry.getKey(), REWARDED, batch.view(), EventsLinkText.pushRewarded());
            }
        }
    }

    static boolean earned(@Nullable RewardSummary summary) {
        return summary != null && (summary.currencyPaid() > 0L || summary.xpGranted() > 0L
                || summary.itemCount() > 0 || summary.reputationLines() > 0);
    }

    // --- shared ---------------------------------------------------------------------------------------

    /** One notification: the instance id, a type, and the {@code _notify} copy (title, body, deep link). */
    private void publish(UUID player, String type, EventView view, String body) {
        JsonObject payload = new JsonObject();
        payload.addProperty("type", type);
        payload.addProperty("instanceId", view.instanceId().toString());
        payload.addProperty("at", wallClock.getAsLong());
        payload.add(FIELD_NOTIFY, notifyCopy(view, body));
        bus.accept(LinkEvent.forPlayer(EventsLinkModule.MODULE_ID, TOPIC, player, payload));
    }

    /** The {@code _notify} object: "Meteor Shower on Cindara" / "Starts in 2 min." / a link to the event. */
    static JsonObject notifyCopy(EventView view, String body) {
        JsonObject n = new JsonObject();
        n.addProperty("title", EventsLinkText.clip(
                EventsLinkText.title(view.titleKey(), view.definitionId(), view.dimension()), 120));
        n.addProperty("body", EventsLinkText.clip(body, 240));
        n.addProperty("deepLink", deepLink(view.instanceId()));
        return n;
    }

    static String deepLink(UUID instance) {
        return "nerolink://server/" + SERVER_PLACEHOLDER + "/" + APP_SEGMENT + "/" + instance;
    }

    /** Whether {@code phase} is one a reminder can still be asked for. */
    static boolean remindable(EventPhase phase) {
        return phase == EventPhase.SCHEDULED || phase == EventPhase.ANNOUNCED || phase == EventPhase.VOTING;
    }
}

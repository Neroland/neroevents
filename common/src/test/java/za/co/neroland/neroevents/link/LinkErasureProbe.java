package za.co.neroland.neroevents.link;

import java.util.UUID;

import com.google.gson.JsonObject;

import za.co.neroland.nerolandcore.link.LinkActionResult;

import za.co.neroland.neroevents.data.NeroEventsData;

/** Test access for erasure conformance: seeds the link module's in-memory state and probes it. */
public final class LinkErasureProbe {

    private LinkErasureProbe() {
    }

    /** The {@code "link"} store eraser, as the module registers it. */
    public static NeroEventsData.StoreEraser eraser() {
        return EventsLinkModule.eraser();
    }

    /** Gives each player a reminder, a remembered request id and a rate-limit window. */
    public static void seed(UUID instanceId, UUID... players) {
        long now = System.currentTimeMillis();
        for (UUID player : players) {
            EventsLinkModule.REMINDERS.set(player, instanceId, true, EventsLinkReminders.HARD_CAP);
            EventsLinkModule.DEDUP.remember(player, EventsLinkModule.ACTION_REMIND, "req-1",
                    LinkActionResult.ok(new JsonObject()), now);
            EventsLinkModule.LIMITER.tryAcquire(player, EventsLinkModule.ACTION_REMIND, now);
        }
    }

    public static boolean holds(UUID player) {
        return EventsLinkModule.holdsAnyFor(player);
    }

    public static void clear() {
        EventsLinkModule.clearAll();
    }
}

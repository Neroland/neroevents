package za.co.neroland.neroevents.link;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which events each player asked the app to remind them about, and whether the "starts soon" note already went.
 * In memory only: never saved, never logged, forgotten when the event starts, ends or is called off, when the server
 * stops, and for one player by the {@code "link"} erasure step. At most {@link #MAX_PLAYERS} players (the least
 * recently touched goes first) and the configured number of events each (never more than {@link #HARD_CAP}).
 */
final class EventsLinkReminders {

    static final int HARD_CAP = 16;
    static final int MAX_PLAYERS = 4096;

    enum Result { ADDED, REMOVED, UNCHANGED, FULL }

    /** player → (instance id → "starts soon" already sent). Access-ordered for eviction. */
    private final LinkedHashMap<UUID, LinkedHashMap<UUID, Boolean>> byPlayer = new LinkedHashMap<>(16, 0.75f, true);

    /** Turns a reminder on or off for one player and one event. */
    synchronized Result set(UUID player, UUID instance, boolean enabled, int max) {
        if (player == null || instance == null) {
            return Result.UNCHANGED;
        }
        LinkedHashMap<UUID, Boolean> mine = byPlayer.get(player);
        if (!enabled) {
            if (mine == null || mine.remove(instance) == null) {
                return Result.UNCHANGED;
            }
            if (mine.isEmpty()) {
                byPlayer.remove(player);
            }
            return Result.REMOVED;
        }
        if (mine != null && mine.containsKey(instance)) {
            return Result.UNCHANGED;
        }
        int cap = Math.max(1, Math.min(HARD_CAP, max));
        if (mine != null && mine.size() >= cap) {
            return Result.FULL;
        }
        if (mine == null) {
            while (byPlayer.size() >= MAX_PLAYERS) {
                Iterator<UUID> oldest = byPlayer.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
            mine = new LinkedHashMap<>();
            byPlayer.put(player, mine);
        }
        mine.put(instance, Boolean.FALSE);
        return Result.ADDED;
    }

    /** The events {@code player} asked about, oldest first. */
    synchronized List<UUID> instancesFor(UUID player) {
        LinkedHashMap<UUID, Boolean> mine = byPlayer.get(player);
        return mine == null ? List.of() : List.copyOf(mine.keySet());
    }

    synchronized int count(UUID player) {
        LinkedHashMap<UUID, Boolean> mine = byPlayer.get(player);
        return mine == null ? 0 : mine.size();
    }

    /** The players reminded about {@code instance}. */
    synchronized List<UUID> playersFor(UUID instance) {
        List<UUID> out = new ArrayList<>();
        for (Map.Entry<UUID, LinkedHashMap<UUID, Boolean>> e : byPlayer.entrySet()) {
            if (e.getValue().containsKey(instance)) {
                out.add(e.getKey());
            }
        }
        return out;
    }

    /**
     * The players reminded about {@code instance} who have not had its "starts soon" note yet; marks them as having
     * had it.
     */
    synchronized List<UUID> takeSoonFor(UUID instance) {
        List<UUID> out = new ArrayList<>();
        for (Map.Entry<UUID, LinkedHashMap<UUID, Boolean>> e : byPlayer.entrySet()) {
            Boolean sent = e.getValue().get(instance);
            if (sent != null && !sent) {
                e.getValue().put(instance, Boolean.TRUE);
                out.add(e.getKey());
            }
        }
        return out;
    }

    /** Forgets every reminder for {@code instance}. */
    synchronized void forgetInstance(UUID instance) {
        Iterator<Map.Entry<UUID, LinkedHashMap<UUID, Boolean>>> it = byPlayer.entrySet().iterator();
        while (it.hasNext()) {
            LinkedHashMap<UUID, Boolean> mine = it.next().getValue();
            mine.remove(instance);
            if (mine.isEmpty()) {
                it.remove();
            }
        }
    }

    /** Keeps only reminders for instances in {@code live}. */
    synchronized void retain(Set<UUID> live) {
        Iterator<Map.Entry<UUID, LinkedHashMap<UUID, Boolean>>> it = byPlayer.entrySet().iterator();
        while (it.hasNext()) {
            LinkedHashMap<UUID, Boolean> mine = it.next().getValue();
            mine.keySet().retainAll(live);
            if (mine.isEmpty()) {
                it.remove();
            }
        }
    }

    synchronized boolean isEmpty() {
        return byPlayer.isEmpty();
    }

    synchronized void forget(UUID player) {
        byPlayer.remove(player);
    }

    synchronized boolean holdsAnyFor(UUID player) {
        LinkedHashMap<UUID, Boolean> mine = byPlayer.get(player);
        return mine != null && !mine.isEmpty();
    }

    synchronized void clear() {
        byPlayer.clear();
    }
}

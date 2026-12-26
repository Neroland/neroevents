package za.co.neroland.neroevents.client;

import java.util.List;

import za.co.neroland.neroevents.console.ConsolePayloads.HudEntry;
import za.co.neroland.neroevents.console.ConsolePayloads.HudState;
import za.co.neroland.neroevents.console.ConsolePayloads.StoryRow;

/**
 * The client's mirror of the last {@link HudState}: what the HUD draws, plus the local countdown between two
 * pushes and the "dismissed until the next phase change" flag. References no client-only class, so the payload
 * handler can be declared on both sides. Wiped on disconnect.
 */
public final class ClientHudState {

    /** A HUD older than this (no push arrived) is treated as gone. */
    public static final int STALE_TICKS = 200;

    private static List<HudEntry> entries = List.of();
    private static List<StoryRow> stories = List.of();
    private static long clientTicks;
    private static long receivedAt;
    private static String phaseSignature = "";
    private static boolean dismissed;

    private ClientHudState() {
    }

    /** The packet handler (client thread). */
    public static synchronized void onState(HudState state) {
        entries = state.entries();
        stories = state.stories();
        receivedAt = clientTicks;
        String signature = signature(state);
        if (!signature.equals(phaseSignature)) {
            phaseSignature = signature;
            dismissed = false; // the dismiss key hides the HUD only until the next phase change
        }
    }

    /** Which events are shown in which phase, and which chapter each story is at: a change of it is "the next phase change". */
    static String signature(HudState state) {
        StringBuilder out = new StringBuilder();
        for (HudEntry entry : state.entries()) {
            out.append(entry.key()).append(':').append(entry.phase()).append(';');
        }
        for (StoryRow story : state.stories()) {
            out.append('s').append(story.key()).append(':').append(story.chapter()).append(story.running()).append(';');
        }
        return out.toString();
    }

    /** One running client tick (counts the local countdown; drops a stale HUD). */
    public static synchronized void tick() {
        tick(false);
    }

    /**
     * One client tick. While {@code paused} (a single-player game with the pause menu open) the integrated server
     * stops ticking and pushes nothing, so the local clock stops too: the countdown freezes and the HUD is not
     * dropped as stale, and both carry on where they were when the game resumes.
     */
    public static synchronized void tick(boolean paused) {
        if (paused) {
            return;
        }
        clientTicks++;
        if (clientTicks - receivedAt > STALE_TICKS) {
            entries = List.of();
            stories = List.of();
        }
    }

    /** The entries to draw, most urgent first (empty while dismissed). */
    public static synchronized List<HudEntry> visible() {
        return dismissed ? List.of() : entries;
    }

    /** The stories to draw (empty while dismissed). */
    public static synchronized List<StoryRow> visibleStories() {
        return dismissed ? List.of() : stories;
    }

    /** Every entry regardless of the dismiss flag. */
    public static synchronized List<HudEntry> entries() {
        return entries;
    }

    /** Ticks since the last push (the HUD subtracts this from {@code ticksLeft} and adds it to {@code phaseAge}). */
    public static synchronized int sinceUpdate() {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, clientTicks - receivedAt));
    }

    /** The dismiss key: hide until the next phase change. */
    public static synchronized void dismiss() {
        if (!entries.isEmpty() || !stories.isEmpty()) {
            dismissed = true;
        }
    }

    public static synchronized boolean dismissed() {
        return dismissed;
    }

    /** Forgets everything (disconnect). */
    public static synchronized void clear() {
        entries = List.of();
        stories = List.of();
        phaseSignature = "";
        dismissed = false;
        receivedAt = clientTicks;
    }
}

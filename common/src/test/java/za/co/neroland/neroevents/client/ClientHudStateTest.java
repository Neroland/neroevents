package za.co.neroland.neroevents.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import za.co.neroland.neroevents.console.ConsolePayloads.HudEntry;
import za.co.neroland.neroevents.console.ConsolePayloads.HudState;

/** The HUD's local countdown: runs with the game, freezes while a single-player game is paused. */
class ClientHudStateTest {

    @BeforeEach
    @AfterEach
    void reset() {
        ClientHudState.clear();
    }

    private static HudState state() {
        HudEntry entry = new HudEntry(1, (byte) 0, "t", "d", "o", Identifier.withDefaultNamespace("overworld"),
                (byte) 2, 1200, 0, false, 0, 0, 0, 0, -1, -1, "", false, BlockPos.ZERO);
        return new HudState(List.of(entry), List.of());
    }

    private static void ticks(int n, boolean paused) {
        for (int i = 0; i < n; i++) {
            ClientHudState.tick(paused);
        }
    }

    @Test
    void countsDownWhileRunning() {
        ClientHudState.onState(state());
        ticks(20, false);
        assertEquals(20, ClientHudState.sinceUpdate());
    }

    @Test
    void freezesWhilePaused() {
        ClientHudState.onState(state());
        ticks(15, false);
        ticks(1000, true);
        assertEquals(15, ClientHudState.sinceUpdate(), "the countdown does not move while paused");
        assertFalse(ClientHudState.entries().isEmpty(), "a long pause does not drop the HUD as stale");
        ticks(5, false);
        assertEquals(20, ClientHudState.sinceUpdate(), "it carries on where it stopped");
    }

    @Test
    void stillDropsAStaleHudWhileRunning() {
        ClientHudState.onState(state());
        ticks(ClientHudState.STALE_TICKS + 1, false);
        assertTrue(ClientHudState.entries().isEmpty());
    }
}

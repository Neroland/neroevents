package za.co.neroland.neroevents.telemetry;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The telemetry filter walks a throwable's cause and suppressed graph. Such graphs can be cyclic (an
 * exception suppressed by its own cause); the walk must end instead of overflowing the stack.
 */
class TouchesNeroEventsTest {

    private static RuntimeException foreign(String message) {
        RuntimeException e = new RuntimeException(message);
        e.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("com.example.Other", "run", "Other.java", 1) });
        return e;
    }

    @Test
    void cyclicSuppressedGraphEnds() {
        RuntimeException outer = foreign("outer");
        RuntimeException cause = foreign("cause");
        outer.initCause(cause);
        cause.addSuppressed(outer);
        assertFalse(NeroEventsTelemetry.touchesNeroEvents(outer));
    }

    @Test
    void findsOwnFrameBehindACycle() {
        RuntimeException outer = foreign("outer");
        RuntimeException cause = foreign("cause");
        RuntimeException ours = new RuntimeException("ours");
        ours.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("za.co.neroland.neroevents.Example", "run", "Example.java", 1) });
        outer.initCause(cause);
        cause.addSuppressed(outer);
        cause.addSuppressed(ours);
        assertTrue(NeroEventsTelemetry.touchesNeroEvents(outer));
    }

    @Test
    void wideGraphIsBounded() {
        RuntimeException root = foreign("root");
        for (int i = 0; i < NeroEventsTelemetry.MAX_THROWABLES * 4; i++) {
            RuntimeException child = foreign("child");
            child.addSuppressed(root);
            root.addSuppressed(child);
        }
        assertFalse(NeroEventsTelemetry.touchesNeroEvents(root));
    }
}

package za.co.neroland.neroevents.event;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** The {@code eventsDisabled} matching rules: full id, path, name or kind. */
class EventsDisabledTest {

    private static final Identifier SHOWER = Identifier.fromNamespaceAndPath("neroevents", "core/meteor_shower");
    private static final Identifier STORM = Identifier.fromNamespaceAndPath("neroevents", "core/meteor_shower_space");
    private static final Identifier DROP = Identifier.fromNamespaceAndPath("neroevents", "core/supply_drop");
    private static final Identifier METEOR_TYPE = Identifier.fromNamespaceAndPath("neroevents", "meteor_shower");
    private static final Identifier DROP_TYPE = Identifier.fromNamespaceAndPath("neroevents", "supply_drop");

    private static boolean off(String raw, Identifier id, Identifier type) {
        return EngineSettings.switchedOff(EngineSettings.parseWords(raw), id, type);
    }

    @Test
    void emptyTurnsNothingOff() {
        assertFalse(off("", SHOWER, METEOR_TYPE));
    }

    @Test
    void fullIdAndPathMatchOneEvent() {
        assertTrue(off("neroevents:core/meteor_shower", SHOWER, METEOR_TYPE));
        assertTrue(off("core/meteor_shower", SHOWER, METEOR_TYPE));
        assertFalse(off("core/meteor_shower", DROP, DROP_TYPE));
    }

    @Test
    void shortNameMatchesTheEventAndItsKind() {
        assertTrue(off("meteor_shower", SHOWER, METEOR_TYPE));
        // The Meteor Storm is the same kind, so the short name covers it too.
        assertTrue(off("meteor_shower", STORM, METEOR_TYPE));
        assertFalse(off("meteor_shower", DROP, DROP_TYPE));
    }

    @Test
    void nameOfOneEventLeavesItsSiblingsAlone() {
        assertTrue(off("meteor_shower_space", STORM, METEOR_TYPE));
        assertFalse(off("meteor_shower_space", SHOWER, METEOR_TYPE));
    }

    @Test
    void kindIdMatchesEveryEventOfThatKind() {
        assertTrue(off("neroevents:meteor_shower", STORM, METEOR_TYPE));
        assertFalse(off("neroevents:meteor_shower", DROP, DROP_TYPE));
    }

    @Test
    void entriesAreTrimmedAndCaseInsensitive() {
        assertTrue(off(" Supply_Drop , unknown_thing ", DROP, DROP_TYPE));
        assertFalse(off("minecraft:meteor_shower", SHOWER, METEOR_TYPE));
    }
}

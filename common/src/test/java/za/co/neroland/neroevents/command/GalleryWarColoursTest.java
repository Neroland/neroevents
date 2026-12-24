package za.co.neroland.neroevents.command;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import za.co.neroland.neroevents.war.WarColours;

/** The two sides of the gallery's war beacons can be told apart, from each other and from an unowned beacon. */
class GalleryWarColoursTest {

    @Test
    void theTwoSidesLookDifferent() {
        int a = GalleryShowcase.colourA();
        int b = GalleryShowcase.colourB();
        assertTrue(distance(a, b) > 150, () -> Integer.toHexString(a) + " and " + Integer.toHexString(b));
        assertTrue(distance(a, WarColours.UNOWNED) > 90, () -> Integer.toHexString(a) + " looks unowned");
        assertTrue(distance(b, WarColours.UNOWNED) > 90, () -> Integer.toHexString(b) + " looks unowned");
    }

    private static int distance(int a, int b) {
        return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF))
                + Math.abs((a & 0xFF) - (b & 0xFF));
    }
}

package za.co.neroland.neroevents.client.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import za.co.neroland.neroevents.client.EventColours;
import za.co.neroland.neroevents.console.ConsolePayloads.StoryRow;
import za.co.neroland.neroevents.event.chain.ChainMachine;

/**
 * A story's progress as a row of dots, one per chapter: finished chapters filled in the colour of how they went,
 * the current one with a bright ring (and a bright heart while it runs), the ones to come as hollow rings, all
 * strung on one line. Shared by the console's Stories tab and the HUD's story strip. CLIENT-ONLY.
 */
public final class StoryDots {

    /** A dot is a 7x7 round cell; the line between two dots is {@link #LINK} long. */
    public static final int SIZE = 7;
    private static final int LINK = 5;

    private StoryDots() {
    }

    /** How many dots a story shows. */
    public static int count(StoryRow story) {
        return Math.max(Math.max(1, story.chapters()), Math.max(story.chapter(), story.scores().size()));
    }

    public static int width(StoryRow story) {
        int n = count(story);
        return n * SIZE + (n - 1) * LINK;
    }

    public static void draw(GuiGraphicsExtractor g, StoryRow story, int x, int y) {
        int n = count(story);
        int current = Math.max(1, story.chapter()) - 1;
        for (int i = 0; i < n; i++) {
            int dx = x + i * (SIZE + LINK);
            if (i > 0) {
                g.fill(dx - LINK, y + 3, dx, y + 4, i <= current ? EventColours.EDGE_HOT : EventColours.EDGE);
            }
            if (i < story.scores().size()) {
                int colour = EventColours.opaque(EventColours.band(ChainMachine.band(story.scores().get(i))));
                disc(g, dx, y, colour);
            } else if (i == current) {
                disc(g, dx, y, EventColours.TITLE);
                g.fill(dx + 1, y + 1, dx + 6, y + 6, EventColours.INK);
                if (story.running()) {
                    g.fill(dx + 2, y + 2, dx + 5, y + 5, EventColours.TITLE);
                }
            } else {
                disc(g, dx, y, EventColours.EDGE_HOT);
                g.fill(dx + 1, y + 1, dx + 6, y + 6, EventColours.INK);
            }
        }
    }

    private static void disc(GuiGraphicsExtractor g, int x, int y, int argb) {
        g.fill(x + 1, y, x + 6, y + 7, argb);
        g.fill(x, y + 1, x + 7, y + 6, argb);
    }
}

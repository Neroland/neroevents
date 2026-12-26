package za.co.neroland.neroevents.event.chain;

import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.Identifier;

/**
 * What anyone may see of a running story. No position and no player.
 *
 * @param chapterKey  translation key of the running or awaited chapter's name
 * @param introKey    translation key of that chapter's opening line, or empty
 * @param chapter     its number, from 1
 * @param chapters    how many chapters there are at most on the way the story has taken
 * @param scores      the finished chapters' scores, in order
 * @param ending      the chapter is an ending
 * @param destructive any chapter could change the land
 * @param instanceId  the running chapter's event, or {@code null} during a pause
 * @param nextAt      during a pause, when the next chapter is announced
 */
public record ChainView(UUID id, String shortId, Identifier chainId, String titleKey, String summaryKey,
        String chapterKey, String introKey, int chapter, int chapters, List<Integer> scores, boolean ending,
        boolean destructive, Identifier dimension, @Nullable UUID instanceId, long nextAt, long now) {

    public ChainView {
        scores = List.copyOf(scores);
    }

    /** Ticks until the next chapter is announced; 0 while one is running. */
    public long ticksToNext() {
        return instanceId != null ? 0L : Math.max(0L, nextAt - now);
    }
}

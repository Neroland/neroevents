package za.co.neroland.neroevents.event.chain;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.event.EventOutcome;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Branch;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Step;

/**
 * The pure rules of a story: how well a chapter went (0 to 100, from the event's outcome and its last progress,
 * never from who did what) and which chapter comes next.
 */
public final class ChainMachine {

    /** How a chapter went, in words: below 40, below 70, and the rest. */
    public enum Band {
        POOR, FAIR, GOOD;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final int INTERRUPTED_SCORE = 50;

    private ChainMachine() {
    }

    /**
     * The chapter score. A success is 60 or more and a natural end is judged the same way; an expired event is
     * at most 40; a failure or an escape at most 20. An event cut short, by a restart for one, is 50. With no
     * progress reported, a success is 100, a natural end 60 and the rest 0.
     */
    public static int score(@Nullable EventOutcome outcome, int done, int total) {
        double fraction = total <= 0 ? 0.0D : Math.max(0.0D, Math.min(1.0D, (double) done / total));
        if (outcome == null) {
            return INTERRUPTED_SCORE;
        }
        return switch (outcome) {
            case SUCCESS -> total <= 0 ? 100 : (int) Math.round(60.0D + 40.0D * fraction);
            case ENDED -> (int) Math.round(60.0D + 40.0D * fraction);
            case EXPIRED -> (int) Math.round(40.0D * fraction);
            case FAILURE, ESCAPED -> (int) Math.round(20.0D * fraction);
            case ENDED_EARLY, INTERRUPTED -> INTERRUPTED_SCORE;
        };
    }

    public static Band band(int score) {
        return score < 40 ? Band.POOR : score < 70 ? Band.FAIR : Band.GOOD;
    }

    /** The first branch that matches, as a chapter; empty when the story ends here. */
    public static Optional<Step> next(ChainDefinition chain, Step from, @Nullable EventOutcome outcome, int score) {
        String key = outcome == null ? EventOutcome.INTERRUPTED.key() : outcome.key();
        for (Branch branch : from.branches()) {
            if (score >= branch.minScore() && score <= branch.maxScore()
                    && (branch.outcomes().isEmpty() || branch.outcomes().contains(key))) {
                return Optional.ofNullable(chain.step(branch.next()));
            }
        }
        return Optional.empty();
    }

    /** How many chapters the longest way from here has, this one included (for the row of dots). */
    public static int longestFrom(ChainDefinition chain, Step from) {
        int longest = 0;
        for (Branch branch : from.branches()) {
            Step next = chain.step(branch.next());
            // Branches only ever go forward (checked at load), so this ends.
            if (next != null && chain.indexOf(next.id()) > chain.indexOf(from.id())) {
                longest = Math.max(longest, longestFrom(chain, next));
            }
        }
        return longest + 1;
    }

    /** Which ending a chapter is, counted from 1 in file order; 0 when it is not an ending. */
    public static int endingIndex(ChainDefinition chain, String stepId) {
        int index = 0;
        for (Step step : chain.steps()) {
            if (step.ending()) {
                index++;
                if (step.id().equals(stepId)) {
                    return index;
                }
            }
        }
        return 0;
    }
}

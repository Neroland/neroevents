package za.co.neroland.neroevents.event.chain;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.DefinitionFields;
import za.co.neroland.neroevents.event.EventConditions;

/**
 * One story: a chain of events where each chapter picks the next one from how the last one went. Loaded from
 * {@code data/<namespace>/neroevents/chains/<path>.json} (id {@code <namespace>:<path>}). Immutable.
 *
 * <p>{@link #CODEC} decodes the JSON as written ({@link Raw}); {@link ChainDefinitions} turns it into a
 * definition, resets out-of-range optional fields with a warning and drops the file when a rule is broken.
 *
 * @param chainBudget   the most reward value all chapters together may pay, in value units
 * @param destructive   whether any event any chapter could use changes the land (worked out at load)
 * @param steps         the chapters in file order; the first one starts the story
 */
public record ChainDefinition(Identifier id, Display display, int weight, long cooldownTicks, long chainBudget,
        boolean enabled, boolean consentExempt, boolean calmExempt, EventConditions conditions, boolean destructive,
        List<Step> steps) {

    public static final int DEFAULT_WEIGHT = 3;
    public static final long DEFAULT_COOLDOWN_TICKS = 216000L;
    public static final long DEFAULT_CHAIN_BUDGET = 1500L;
    public static final int DEFAULT_INTERLUDE_TICKS = 2400;
    public static final int MIN_INTERLUDE_TICKS = 200;
    public static final int MAX_INTERLUDE_TICKS = 12000;
    public static final int MAX_STEPS = 6;
    public static final int MAX_BRANCHES = 4;

    /** Every top-level key a chain file understands. */
    public static final Set<String> KEYS = Set.of("display", "weight", "cooldown_ticks", "chain_budget",
            "interlude_ticks", "enabled", "consent_exempt", "calm_exempt", "conditions", "steps");

    public ChainDefinition {
        steps = List.copyOf(steps);
    }

    /** Translation keys for the story's title and its one-line summary. */
    public record Display(String title, String summary) {

        public static final Set<String> KEYS = Set.of("title", "summary");

        public static final Codec<Display> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                DefinitionFields.optional(Codec.STRING, "title", "").forGetter(Display::title),
                DefinitionFields.optional(Codec.STRING, "summary", "").forGetter(Display::summary)
        ).apply(inst, Display::new));
    }

    /**
     * One way out of a chapter. Every condition that is present must hold; the first branch that matches wins.
     *
     * @param outcomes outcome keys ({@code success}, {@code failure}, ...); empty = any
     * @param minScore lowest chapter score, 0 to 100
     * @param maxScore highest chapter score, 0 to 100
     * @param next     the id of a later chapter
     */
    public record Branch(List<String> outcomes, int minScore, int maxScore, String next) {

        public static final Set<String> KEYS = Set.of("outcomes", "min_score", "max_score", "next");

        public static final Codec<Branch> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                DefinitionFields.optional(Codec.STRING.listOf(), "outcomes", List.of()).forGetter(Branch::outcomes),
                DefinitionFields.optional(Codec.INT, "min_score", 0).forGetter(Branch::minScore),
                DefinitionFields.optional(Codec.INT, "max_score", 100).forGetter(Branch::maxScore),
                Codec.STRING.fieldOf("next").forGetter(Branch::next)
        ).apply(inst, Branch::new));

        public Branch {
            outcomes = List.copyOf(outcomes);
        }
    }

    /**
     * One chapter.
     *
     * @param id             unique in the chain, lower-case
     * @param events         event definition ids in order of preference; only the loaded ones are kept
     * @param title          translation key of the chapter's name; empty = the event's own title
     * @param intro          translation key broadcast when the story moves on to this chapter; empty = none
     * @param interludeTicks the pause before this chapter is announced
     * @param branches       where the story goes next; none = this chapter is an ending
     */
    public record Step(String id, List<Identifier> events, String title, String intro, int interludeTicks,
            List<Branch> branches) {

        public static final Set<String> KEYS = Set.of("id", "events", "title", "intro", "interlude_ticks", "branches");

        public Step {
            events = List.copyOf(events);
            branches = List.copyOf(branches);
        }

        public boolean ending() {
            return branches.isEmpty();
        }
    }

    /** A chapter as written: the pause falls back to the chain's own. */
    public record RawStep(String id, List<Identifier> events, String title, String intro,
            Optional<Integer> interludeTicks, List<Branch> branches) {

        public static final Codec<RawStep> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("id").forGetter(RawStep::id),
                Identifier.CODEC.listOf().fieldOf("events").forGetter(RawStep::events),
                DefinitionFields.optional(Codec.STRING, "title", "").forGetter(RawStep::title),
                DefinitionFields.optional(Codec.STRING, "intro", "").forGetter(RawStep::intro),
                DefinitionFields.optional(Codec.INT, "interlude_ticks").forGetter(RawStep::interludeTicks),
                DefinitionFields.optional(Branch.CODEC.listOf(), "branches", List.of()).forGetter(RawStep::branches)
        ).apply(inst, RawStep::new));
    }

    /** The JSON as written, before normalisation. */
    public record Raw(Display display, int weight, long cooldownTicks, long chainBudget, int interludeTicks,
            boolean enabled, boolean consentExempt, boolean calmExempt, EventConditions conditions,
            List<RawStep> steps) {
    }

    /** The chain schema (snake_case keys). */
    public static final Codec<Raw> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            DefinitionFields.optional(Display.CODEC, "display", new Display("", "")).forGetter(Raw::display),
            DefinitionFields.optional(Codec.INT, "weight", DEFAULT_WEIGHT).forGetter(Raw::weight),
            DefinitionFields.optional(Codec.LONG, "cooldown_ticks", DEFAULT_COOLDOWN_TICKS).forGetter(Raw::cooldownTicks),
            DefinitionFields.optional(Codec.LONG, "chain_budget", DEFAULT_CHAIN_BUDGET).forGetter(Raw::chainBudget),
            DefinitionFields.optional(Codec.INT, "interlude_ticks", DEFAULT_INTERLUDE_TICKS).forGetter(Raw::interludeTicks),
            DefinitionFields.optional(Codec.BOOL, "enabled", true).forGetter(Raw::enabled),
            DefinitionFields.optional(Codec.BOOL, "consent_exempt", false).forGetter(Raw::consentExempt),
            DefinitionFields.optional(Codec.BOOL, "calm_exempt", false).forGetter(Raw::calmExempt),
            DefinitionFields.optional(EventConditions.CODEC, "conditions", EventConditions.DEFAULT).forGetter(Raw::conditions),
            RawStep.CODEC.listOf().fieldOf("steps").forGetter(Raw::steps)
    ).apply(inst, Raw::new));

    public Step first() {
        return steps.get(0);
    }

    /** The chapter with this id, or {@code null}. */
    public @Nullable Step step(String stepId) {
        for (Step step : steps) {
            if (step.id().equals(stepId)) {
                return step;
            }
        }
        return null;
    }

    /** The chapter's place in the file, or -1. */
    public int indexOf(String stepId) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).id().equals(stepId)) {
                return i;
            }
        }
        return -1;
    }

    ChainDefinition withSteps(List<Step> newSteps, boolean anyDestructive, boolean exempt) {
        return new ChainDefinition(id, display, weight, cooldownTicks, chainBudget, enabled, exempt, calmExempt,
                conditions, anyDestructive, newSteps);
    }
}

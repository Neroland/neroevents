package za.co.neroland.neroevents.event.chain;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.event.EventConditions;
import za.co.neroland.neroevents.event.EventDefinition;
import za.co.neroland.neroevents.event.EventOutcome;
import za.co.neroland.neroevents.event.ValidationIssue;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Branch;
import za.co.neroland.neroevents.event.chain.ChainDefinition.RawStep;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Step;

/**
 * Reads and checks chain files. {@code EventDefinitions} calls it right after it has loaded the events, so a
 * chapter's events are known. Like event files, a broken chain is dropped with one warning that names the key,
 * and an out-of-range optional field is reset; nothing here ever crashes on bad content.
 */
public final class ChainDefinitions {

    public static final String DIRECTORY = "neroevents/chains";
    private static final String EXTENSION = ".json";
    /** How many chains are kept (by id). */
    public static final int MAX_CHAINS = 64;
    private static final Pattern STEP_ID = Pattern.compile("[a-z0-9_]{1,32}");

    private ChainDefinitions() {
    }

    /** Every chain file, decoded but not yet checked against the loaded events. */
    public static Map<Identifier, ChainDefinition> read(ResourceManager resources, List<ValidationIssue> out) {
        Map<Identifier, ChainDefinition> parsed = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Resource> file
                : resources.listResources(DIRECTORY, path -> path.getPath().endsWith(EXTENSION)).entrySet()) {
            String path = file.getKey().getPath();
            Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(),
                    path.substring(DIRECTORY.length() + 1, path.length() - EXTENSION.length()));
            try (BufferedReader reader = file.getValue().openAsReader()) {
                parse(id, JsonParser.parseReader(reader), out).ifPresent(chain -> parsed.put(id, chain));
            } catch (Exception e) {
                drop(out, id, "file", "could not be read (" + e.getClass().getSimpleName() + ")");
            }
        }
        return parsed;
    }

    /** Decodes one file and checks everything that does not need the loaded events. */
    public static Optional<ChainDefinition> parse(Identifier id, JsonElement json, List<ValidationIssue> out) {
        if (json == null || !json.isJsonObject()) {
            return drop(out, id, "file", "not a JSON object");
        }
        JsonObject obj = json.getAsJsonObject();
        warnUnknown(out, id, obj, "", ChainDefinition.KEYS);
        warnSection(out, id, obj, "display", ChainDefinition.Display.KEYS);
        warnSection(out, id, obj, "conditions", EventConditions.KEYS);
        warnSteps(out, id, obj);
        List<String> errors = new ArrayList<>(1);
        DataResult<ChainDefinition.Raw> decoded = ChainDefinition.CODEC.parse(JsonOps.INSTANCE, obj);
        decoded.error().ifPresent(err -> errors.add(err.message()));
        Optional<ChainDefinition.Raw> raw = decoded.result();
        if (!errors.isEmpty() || raw.isEmpty()) {
            return drop(out, id, "codec", errors.isEmpty() ? "not a readable chain" : errors.get(0));
        }
        return normalise(id, raw.get(), out);
    }

    private static Optional<ChainDefinition> normalise(Identifier id, ChainDefinition.Raw raw,
            List<ValidationIssue> out) {
        if (raw.display().title().isBlank()) {
            return drop(out, id, "display.title", "missing or blank");
        }
        if (raw.display().summary().isBlank()) {
            return drop(out, id, "display.summary", "missing or blank");
        }
        if (raw.weight() < 0 || raw.weight() > 1000) {
            return drop(out, id, "weight", "must be 0 to 1000");
        }
        long cooldown = raw.cooldownTicks();
        if (cooldown < 0L) {
            ignore(out, id, "cooldown_ticks", "must be >= 0", Long.toString(ChainDefinition.DEFAULT_COOLDOWN_TICKS));
            cooldown = ChainDefinition.DEFAULT_COOLDOWN_TICKS;
        }
        long budget = raw.chainBudget();
        if (budget < 0L || budget > 100_000L) {
            ignore(out, id, "chain_budget", "must be 0 to 100000", Long.toString(ChainDefinition.DEFAULT_CHAIN_BUDGET));
            budget = ChainDefinition.DEFAULT_CHAIN_BUDGET;
        }
        int interlude = interlude(out, id, "interlude_ticks", raw.interludeTicks(),
                ChainDefinition.DEFAULT_INTERLUDE_TICKS);
        EventConditions conditions = raw.conditions();
        if (!conditions.dimensions().isEmpty() && conditions.dimensionTag().isPresent()) {
            return drop(out, id, "conditions.dimensions", "dimensions and dimension_tag cannot both be set");
        }
        if (raw.steps().isEmpty() || raw.steps().size() > ChainDefinition.MAX_STEPS) {
            return drop(out, id, "steps", "must be 1 to " + ChainDefinition.MAX_STEPS + " steps");
        }
        List<String> order = new ArrayList<>();
        for (RawStep step : raw.steps()) {
            if (!STEP_ID.matcher(step.id()).matches()) {
                return drop(out, id, "steps.id", "'" + step.id() + "' must be 1 to 32 of a-z, 0-9 and _");
            }
            if (order.contains(step.id())) {
                return drop(out, id, "steps.id", "'" + step.id() + "' is used twice");
            }
            order.add(step.id());
        }
        List<Step> steps = new ArrayList<>();
        for (RawStep step : raw.steps()) {
            String at = "steps." + step.id();
            if (step.events().isEmpty()) {
                return drop(out, id, at + ".events", "is empty");
            }
            if (step.branches().size() > ChainDefinition.MAX_BRANCHES) {
                return drop(out, id, at + ".branches", "at most " + ChainDefinition.MAX_BRANCHES + " branches");
            }
            for (Branch branch : step.branches()) {
                Optional<String> problem = branchProblem(branch, order, step.id());
                if (problem.isPresent()) {
                    return drop(out, id, at + ".branches", problem.get());
                }
            }
            steps.add(new Step(step.id(), step.events(), step.title(), step.intro(),
                    interlude(out, id, at + ".interlude_ticks", step.interludeTicks().orElse(interlude), interlude),
                    step.branches()));
        }
        warnUnreachable(out, id, steps);
        return Optional.of(new ChainDefinition(id, raw.display(), raw.weight(), cooldown, budget, raw.enabled(),
                raw.consentExempt(), raw.calmExempt(), conditions, false, steps));
    }

    private static int interlude(List<ValidationIssue> out, Identifier id, String key, int value, int fallback) {
        if (value < ChainDefinition.MIN_INTERLUDE_TICKS || value > ChainDefinition.MAX_INTERLUDE_TICKS) {
            ignore(out, id, key, "must be " + ChainDefinition.MIN_INTERLUDE_TICKS + " to "
                    + ChainDefinition.MAX_INTERLUDE_TICKS, Integer.toString(fallback));
            return fallback;
        }
        return value;
    }

    private static Optional<String> branchProblem(Branch branch, List<String> order, String from) {
        int target = order.indexOf(branch.next());
        if (target < 0) {
            return Optional.of("next '" + branch.next() + "' is not a step");
        }
        if (target <= order.indexOf(from)) {
            return Optional.of("next '" + branch.next() + "' must be a later step");
        }
        if (branch.minScore() < 0 || branch.maxScore() > 100 || branch.minScore() > branch.maxScore()) {
            return Optional.of("min_score and max_score must be 0 to 100, lowest first");
        }
        for (String outcome : branch.outcomes()) {
            if (!knownOutcome(outcome)) {
                return Optional.of("unknown outcome '" + outcome + "'");
            }
        }
        return Optional.empty();
    }

    private static boolean knownOutcome(String key) {
        for (EventOutcome outcome : EventOutcome.values()) {
            if (outcome.key().equals(key)) {
                return true;
            }
        }
        return false;
    }

    private static void warnUnreachable(List<ValidationIssue> out, Identifier id, List<Step> steps) {
        Set<String> reached = new HashSet<>();
        reached.add(steps.get(0).id());
        for (Step step : steps) { // branches only go forward, so one pass is enough
            if (reached.contains(step.id())) {
                step.branches().forEach(branch -> reached.add(branch.next()));
            } else {
                ignore(out, id, "steps." + step.id(), "no branch leads here", "kept");
            }
        }
    }

    /**
     * Checks the chains against the loaded events: keeps only a chapter's loaded candidates, drops a chain with
     * a chapter that has none or that needs a missing mod, and never lets a chain that could change the land skip
     * the vote. At most {@value #MAX_CHAINS} are kept, by id.
     */
    public static Map<Identifier, ChainDefinition> validate(Map<Identifier, ChainDefinition> parsed,
            Map<Identifier, EventDefinition> events, Predicate<String> modLoaded, List<ValidationIssue> out) {
        Map<Identifier, ChainDefinition> result = new LinkedHashMap<>();
        for (ChainDefinition chain : new TreeMap<>(parsed).values()) {
            if (result.size() >= MAX_CHAINS) {
                drop(out, chain.id(), "id", "chain cap (" + MAX_CHAINS + ") reached");
                continue;
            }
            check(chain, events, modLoaded, out).ifPresent(ok -> result.put(ok.id(), ok));
        }
        return Collections.unmodifiableMap(result);
    }

    private static Optional<ChainDefinition> check(ChainDefinition chain, Map<Identifier, EventDefinition> events,
            Predicate<String> modLoaded, List<ValidationIssue> out) {
        for (String mod : chain.conditions().requiresMods()) {
            if (!modLoaded.test(mod)) {
                return drop(out, chain.id(), "conditions.requires_mods", "requires mod " + mod);
            }
        }
        List<Step> steps = new ArrayList<>();
        boolean destructive = false;
        for (Step step : chain.steps()) {
            List<Identifier> usable = new ArrayList<>();
            for (Identifier event : step.events()) {
                EventDefinition def = events.get(event);
                if (def != null) {
                    usable.add(event);
                    destructive |= def.destructive();
                }
            }
            if (usable.isEmpty()) {
                return drop(out, chain.id(), "steps." + step.id() + ".events", "none of its events is loaded");
            }
            steps.add(new Step(step.id(), usable, step.title(), step.intro(), step.interludeTicks(), step.branches()));
        }
        boolean exempt = chain.consentExempt();
        if (exempt && destructive) {
            ignore(out, chain.id(), "consent_exempt", "a chain that can change the land is always voted on", "false");
            exempt = false;
        }
        for (Identifier event : steps.get(0).events()) {
            if (!exempt && events.get(event).announceTicks() == 0) {
                ignore(out, chain.id(), "steps." + steps.get(0).id(), event + " has announce_ticks 0, which leaves no "
                        + "time to vote", "kept");
            }
        }
        return Optional.of(chain.withSteps(steps, destructive, exempt));
    }

    // --- issue plumbing -------------------------------------------------------------------------------

    private static void warnSteps(List<ValidationIssue> out, Identifier id, JsonObject obj) {
        if (!(obj.get("steps") instanceof JsonArray steps)) {
            return;
        }
        for (JsonElement element : steps) {
            if (element instanceof JsonObject step) {
                warnUnknown(out, id, step, "steps.", Step.KEYS);
                if (step.get("branches") instanceof JsonArray branches) {
                    for (JsonElement branch : branches) {
                        if (branch instanceof JsonObject b) {
                            warnUnknown(out, id, b, "steps.branches.", Branch.KEYS);
                        }
                    }
                }
            }
        }
    }

    private static void warnSection(List<ValidationIssue> out, Identifier id, JsonObject obj, String section,
            Set<String> known) {
        if (obj.get(section) instanceof JsonObject inner) {
            warnUnknown(out, id, inner, section + ".", known);
        }
    }

    private static void warnUnknown(List<ValidationIssue> out, Identifier id, JsonObject obj, String prefix,
            Set<String> known) {
        for (String key : obj.keySet()) {
            if (!known.contains(key)) {
                ignore(out, id, prefix + key, "unknown key", "ignored");
            }
        }
    }

    private static <T> Optional<T> drop(List<ValidationIssue> out, Identifier id, String key, String reason) {
        NeroEventsCommon.LOGGER.warn("[NeroEvents] Skipping chain {}: {} — {}", id, key, reason);
        out.add(ValidationIssue.dropped(id, key, reason));
        return Optional.empty();
    }

    private static void ignore(List<ValidationIssue> out, Identifier id, String key, String reason, String using) {
        NeroEventsCommon.LOGGER.warn("[NeroEvents] Chain {}: {} — {}; using {}", id, key, reason, using);
        out.add(ValidationIssue.ignored(id, key, reason));
    }
}

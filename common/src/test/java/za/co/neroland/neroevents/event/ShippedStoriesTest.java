package za.co.neroland.neroevents.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.chain.ChainDefinition;
import za.co.neroland.neroevents.event.chain.ChainDefinitions;
import za.co.neroland.neroevents.holdout.HoldoutPayload;
import za.co.neroland.neroevents.reward.ValueTable;
import za.co.neroland.neroevents.scavenger.ScavengersPayload;
import za.co.neroland.neroevents.testing.RecordingPayloadType;

/** The shipped stories and events: all load without a complaint, stay inside their budgets and have their text. */
class ShippedStoriesTest {

    private static final String DATA = "common/src/main/resources/data/neroevents/neroevents/";

    private final List<ValidationIssue> issues = new ArrayList<>();

    @BeforeEach
    void setUp() {
        PayloadTypes.resetForTests();
    }

    @AfterEach
    void tearDown() {
        PayloadTypes.resetForTests();
    }

    private static Path root() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.isDirectory(dir.resolve(DATA))) {
            dir = dir.getParent();
        }
        assertTrue(dir != null, "repository root");
        return dir;
    }

    private static Map<Identifier, JsonElement> files(String folder) throws IOException {
        Path base = root().resolve(DATA + folder);
        Map<Identifier, JsonElement> out = new TreeMap<>();
        try (Stream<Path> found = Files.walk(base)) {
            for (Path file : found.filter(p -> p.toString().endsWith(".json")).toList()) {
                String path = base.relativize(file).toString().replace('\\', '/').replace(".json", "");
                out.put(Identifier.fromNamespaceAndPath("neroevents", path),
                        JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)));
            }
        }
        return out;
    }

    private Map<Identifier, EventDefinition> events() throws IOException {
        Map<Identifier, JsonElement> files = files("events");
        PayloadTypes.register(new ScavengersPayload());
        PayloadTypes.register(new HoldoutPayload());
        for (JsonElement json : files.values()) {
            Identifier type = Identifier.parse(json.getAsJsonObject().get("type").getAsString());
            if (PayloadTypes.get(type).isEmpty()) {
                PayloadTypes.register(new RecordingPayloadType(type));
            }
        }
        Map<Identifier, EventDefinition> parsed = new TreeMap<>();
        files.forEach((id, json) -> EventDefinitions.parse(id, json, issues).ifPresent(def -> parsed.put(id, def)));
        Map<Identifier, EventDefinition> loaded = EventDefinitions.validate(parsed, item -> true, mod -> true,
                PayloadTypes::get, issues);
        assertEquals(files.keySet(), new TreeSet<>(loaded.keySet()), issues.toString());
        return loaded;
    }

    private Map<Identifier, ChainDefinition> stories(Map<Identifier, EventDefinition> events) throws IOException {
        Map<Identifier, JsonElement> files = files("chains");
        Map<Identifier, ChainDefinition> parsed = new TreeMap<>();
        files.forEach((id, json) -> ChainDefinitions.parse(id, json, issues).ifPresent(c -> parsed.put(id, c)));
        Map<Identifier, ChainDefinition> loaded = ChainDefinitions.validate(parsed, events, mod -> true, issues);
        assertEquals(files.keySet(), new TreeSet<>(loaded.keySet()), issues.toString());
        return loaded;
    }

    @Test
    void everyShippedStoryLoadsWithoutAComplaint() throws IOException {
        assertEquals(6, stories(events()).size());
        assertTrue(issues.stream().noneMatch(ValidationIssue::dropped), issues.toString());
        Map<Identifier, JsonElement> files = files("chains");
        assertTrue(issues.stream().noneMatch(i -> files.containsKey(i.id())), issues.toString());
    }

    @Test
    void rewardsFitTheEventBudgetAndTheStoryBudget() throws IOException {
        Map<Identifier, EventDefinition> events = events();
        for (EventDefinition def : events.values()) {
            assertTrue(def.rewards().lines().stream().mapToLong(ShippedStoriesTest::value).sum() <= def.rewards().budget(),
                    def.id() + " offers more than its budget");
        }
        for (ChainDefinition story : stories(events).values()) {
            long worst = story.steps().isEmpty() ? 0L : worst(story, story.steps().get(0), events);
            assertTrue(worst <= story.chainBudget(), story.id() + " can pay " + worst + " of " + story.chainBudget());
        }
    }

    private static long value(RewardSpec.RewardLine line) {
        return switch (line.kind()) {
            case CURRENCY -> line.amount();
            case XP -> ValueTable.DEFAULT.xpValue(line.amount());
            case ITEM -> line.count() * line.value().orElse(ValueTable.DEFAULT.itemDefaultValue());
            case REPUTATION -> 0L;
        };
    }

    private static long worst(ChainDefinition story, ChainDefinition.Step step, Map<Identifier, EventDefinition> events) {
        long own = step.events().stream().mapToLong(e -> events.get(e).rewards().budget()).max().orElse(0L);
        long next = step.branches().stream()
                .mapToLong(b -> worst(story, story.steps().stream().filter(s -> s.id().equals(b.next())).findFirst()
                        .orElseThrow(), events))
                .max().orElse(0L);
        return own + next;
    }

    @Test
    void everyTextExists() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                root().resolve("common/src/main/resources/assets/neroevents/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        Map<Identifier, EventDefinition> events = events();
        List<String> missing = new ArrayList<>();
        for (EventDefinition def : events.values()) {
            for (String key : List.of(def.display().title(), def.display().whatToDo())) {
                if (!lang.has(key)) {
                    missing.add(key);
                }
            }
        }
        for (ChainDefinition story : stories(events).values()) {
            List<String> keys = new ArrayList<>(List.of(story.display().title(), story.display().summary()));
            for (ChainDefinition.Step step : story.steps()) {
                keys.add(step.title());
                keys.add(step.intro());
            }
            keys.stream().filter(key -> !key.isEmpty() && !lang.has(key)).forEach(missing::add);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void storyOnlyEventsAreNeverDrawnOnTheirOwn() throws IOException {
        Map<Identifier, EventDefinition> events = events();
        for (String path : List.of("core/scavengers", "core/distress_beacon", "core/wreck_stripped",
                "core/rescue_drop", "core/salvage_drop", "economy/salvage_glut", "economy/salvage_shortage")) {
            EventDefinition def = events.get(Identifier.fromNamespaceAndPath("neroevents", path));
            assertEquals(0, def.weight(), path);
            assertFalse(def.destructive() && def.consentExempt(), path);
        }
    }
}

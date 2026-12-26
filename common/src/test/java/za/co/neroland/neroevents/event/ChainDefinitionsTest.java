package za.co.neroland.neroevents.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.event.chain.ChainDefinition;
import za.co.neroland.neroevents.event.chain.ChainDefinitions;
import za.co.neroland.neroevents.event.chain.ChainMachine;
import za.co.neroland.neroevents.testing.RecordingPayloadType;

/** Chain files: what is accepted, what is dropped and why, and the pure scoring rules. */
class ChainDefinitionsTest {

    private static final Identifier ID = Identifier.fromNamespaceAndPath("neroevents_test", "story");

    private static Optional<ChainDefinition> parse(String steps, String extra, List<ValidationIssue> issues) {
        return ChainDefinitions.parse(ID, JsonParser.parseString("""
                {"display": {"title": "t", "summary": "s"}, %s "steps": %s}""".formatted(extra, steps)), issues);
    }

    private static final String TWO = """
            [{"id": "a", "events": ["neroevents_test:a"], "branches": [{"next": "b"}]},
             {"id": "b", "events": ["neroevents_test:b"]}]""";

    @Test
    void defaultsAreFilledIn() {
        ChainDefinition chain = parse(TWO, "", new ArrayList<>()).orElseThrow();
        assertEquals(3, chain.weight());
        assertEquals(216000L, chain.cooldownTicks());
        assertEquals(1500L, chain.chainBudget());
        assertEquals(2400, chain.steps().get(1).interludeTicks());
        assertTrue(chain.steps().get(1).ending());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[]",
        "[{\"id\": \"A B\", \"events\": [\"x:a\"]}]",
        "[{\"id\": \"a\", \"events\": []}]",
        "[{\"id\": \"a\", \"events\": [\"x:a\"]}, {\"id\": \"a\", \"events\": [\"x:a\"]}]",
        "[{\"id\": \"a\", \"events\": [\"x:a\"], \"branches\": [{\"next\": \"nowhere\"}]}]",
        "[{\"id\": \"a\", \"events\": [\"x:a\"], \"branches\": [{\"next\": \"a\"}]}]",
        "[{\"id\": \"a\", \"events\": [\"x:a\"], \"branches\": [{\"next\": \"b\", \"outcomes\": [\"maybe\"]}]},"
                + " {\"id\": \"b\", \"events\": [\"x:a\"]}]",
        "[{\"id\": \"a\", \"events\": [\"x:a\"], \"branches\": [{\"next\": \"b\", \"min_score\": 80, \"max_score\": 20}]},"
                + " {\"id\": \"b\", \"events\": [\"x:a\"]}]"
    })
    void aBrokenChainIsDroppedWithAReason(String steps) {
        List<ValidationIssue> issues = new ArrayList<>();
        assertTrue(parse(steps, "", issues).isEmpty());
        assertEquals(1, issues.stream().filter(ValidationIssue::dropped).count());
    }

    @Test
    void anOutOfRangePauseIsResetWithAWarning() {
        List<ValidationIssue> issues = new ArrayList<>();
        assertEquals(2400, parse(TWO, "\"interlude_ticks\": 5,", issues).orElseThrow().steps().get(1).interludeTicks());
        assertEquals(1, issues.size());
        assertFalse(issues.get(0).dropped());
    }

    @Test
    void aStepWithNoLoadedEventDropsTheChainAndADestructiveOneIsAlwaysVotedOn() {
        try (TestEngine t = new TestEngine()) {
            t.define("a", new RecordingPayloadType("a"), "{\"destructive\": true}");
            ChainDefinition chain = parse(TWO, "\"consent_exempt\": true,", new ArrayList<>()).orElseThrow();
            List<ValidationIssue> issues = new ArrayList<>();
            assertTrue(ChainDefinitions.validate(Map.of(ID, chain), t.defs, mod -> true, issues).isEmpty());
            assertEquals("steps.b.events", issues.get(0).key());
            t.define("b", new RecordingPayloadType("b"), null);
            ChainDefinition ok = ChainDefinitions.validate(Map.of(ID, chain), t.defs, mod -> true, issues).get(ID);
            assertTrue(ok.destructive());
            assertFalse(ok.consentExempt());
        }
    }

    @ParameterizedTest
    @CsvSource({"SUCCESS,0,0,100", "SUCCESS,1,4,70", "SUCCESS,4,4,100", "ENDED,0,0,60", "EXPIRED,2,4,20",
        "EXPIRED,0,0,0", "FAILURE,4,4,20", "ESCAPED,0,4,0", "INTERRUPTED,3,4,50", "ENDED_EARLY,0,0,50"})
    void scores(EventOutcome outcome, int done, int total, int expected) {
        assertEquals(expected, ChainMachine.score(outcome, done, total));
    }
}

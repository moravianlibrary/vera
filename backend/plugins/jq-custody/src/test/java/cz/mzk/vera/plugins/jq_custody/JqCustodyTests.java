package cz.mzk.vera.plugins.jq_custody;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.custody.PlaceAnswer;
import cz.mzk.vera.plugin.custody.PlaceInput;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Request;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class JqCustodyTests {
    private static final Request REQUEST = new Request("r1", "00000009-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000001", Instant.parse("2026-01-01T00:00:00Z"),
            "reason", "b1", "00000006-0000-7000-8000-000000000003", "Moravica", null, "Pending");
    private static final Document DOCUMENT = new Document("00000009-0000-7000-8000-000000000001", "MZK01-001", null,
            "A title", "Periodical", null);

    @Property(tries = 100)
    void mutatedRecordedExpressionAnswersHaveAPluginOutcome(@ForAll("expressionMutations") String expression) {
        try {
            evaluate(expression, "00000004-0000-7000-8000-000000000001");
        } catch (cz.mzk.vera.plugin.custody.CustodyRefused refused) {
            assertEquals("plugin.config_invalid", refused.code());
        }
    }

    @Provide net.jqwik.api.Arbitrary<String> expressionMutations() {
        String answer = ".document.type == \"Periodical\"";
        return Arbitraries.integers().between(0, 4).map(kind -> switch (kind) {
            case 0 -> answer.substring(0, answer.length() / 2);
            case 1 -> answer.substring(0, answer.length() - 1) + "!";
            case 2 -> "";
            case 3 -> "not JSON";
            default -> answer.repeat(1000);
        });
    }

    @Test
    void trueConditionAnswersThePickedCustody() {
        PlaceAnswer answer = evaluate(".document.type == \"Periodical\"", "00000004-0000-7000-8000-000000000001");

        assertEquals(java.util.List.of("00000004-0000-7000-8000-000000000001"), answer.custodies());
    }

    @Test
    void falseConditionAnswersNoCustody() {
        PlaceAnswer answer = evaluate(".document.type == \"Map\"", "00000004-0000-7000-8000-000000000001");

        assertEquals(java.util.List.of(), answer.custodies());
    }

    @Test
    void projectNameIsAvailableAsProjectAndRecordIsNull() {
        PlaceAnswer project = evaluate(".request.project == \"Moravica\"", "00000004-0000-7000-8000-000000000003");
        PlaceAnswer record = evaluate(".record == null", "00000004-0000-7000-8000-000000000001");

        assertEquals(java.util.List.of("00000004-0000-7000-8000-000000000003"), project.custodies());
        assertEquals(java.util.List.of("00000004-0000-7000-8000-000000000001"), record.custodies());
    }

    @Test
    void missingPickedCustodyNeverPlaces() {
        PlaceAnswer answer = evaluate("true", null);

        assertEquals(java.util.List.of(), answer.custodies());
    }

    @Test
    void invalidExpressionIsARefusedPluginOutcome() {
        assertThrows(cz.mzk.vera.plugin.custody.CustodyRefused.class, () ->
                evaluate(".document.type ==", "00000004-0000-7000-8000-000000000001"));
    }

    private PlaceAnswer evaluate(String expression, String custodyId) {
        return new JqCustody().place(new TestContext(Map.of("expr", expression)),
                new PlaceInput(REQUEST, DOCUMENT, custodyId));
    }

    private record TestContext(Map<String, String> configuration) implements PluginContext {
        @Override
        public String instanceId() { return "00000010-0000-7000-8000-000000000025"; }
        @Override
        public Map<String, String> secrets() { return Map.of(); }
        @Override
        public PluginHttp http() { throw new AssertionError("JqCustody must not make HTTP calls"); }
        @Override
        public System.Logger logger() { return System.getLogger("test"); }
        @Override
        public Clock clock() { return Clock.systemUTC(); }
        @Override
        public LocalPasswords localPasswords() { throw new AssertionError("JqCustody must not check passwords"); }
    }
}

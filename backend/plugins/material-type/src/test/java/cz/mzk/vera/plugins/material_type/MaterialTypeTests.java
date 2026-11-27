package cz.mzk.vera.plugins.material_type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.classifier.SuggestInput;
import cz.mzk.vera.plugin.classifier.Suggestion;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Request;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Arbitraries;

class MaterialTypeTests {
    @Property(tries = 200)
    void arbitraryTableTextHasAPluginOutcome(@ForAll("tableText") String table) {
        var document = new Document("00000009-0000-7000-8000-000000000001", null, null, "Title", "book", null);
        new MaterialType().suggest(new TestContext(Map.of("table", table)), new SuggestInput(
                new Request("r1", "00000009-0000-7000-8000-000000000001", null, null, null, null, null, null, null, null), document));
    }

    @Provide net.jqwik.api.Arbitrary<String> tableText() { return Arbitraries.strings().ascii().ofMinLength(0).ofMaxLength(500); }

    @Test
    void mapsCaseInsensitiveTypesWithEitherArrowAndProvidesAReason() {
        PluginContext context = new TestContext(Map.of("table", "periodical->00000005-0000-7000-8000-000000000022\nmap->00000005-0000-7000-8000-000000000004"));
        Optional<Suggestion> answer = new MaterialType().suggest(context,
                new SuggestInput(new Request("r1", "00000009-0000-7000-8000-000000000001", null, null, null, null, null, null, null, null),
                        new Document("00000009-0000-7000-8000-000000000001", null, null, "Title", "PERIODICAL", null)));

        assertTrue(answer.isPresent());
        assertEquals("00000005-0000-7000-8000-000000000022", answer.get().category().id());
        assertEquals("Document type: PERIODICAL", answer.get().why().get("en"));
    }

    @Test
    void returnsNoSuggestionForAnUnmappedType() {
        Optional<Suggestion> answer = new MaterialType().suggest(new TestContext(Map.of("table", "map->00000005-0000-7000-8000-000000000004")),
                new SuggestInput(new Request("r1", "00000009-0000-7000-8000-000000000001", null, null, null, null, null, null, null, null),
                        new Document("00000009-0000-7000-8000-000000000001", null, null, "Title", "Periodical", null)));

        assertTrue(answer.isEmpty());
    }

    private record TestContext(Map<String, String> configuration) implements PluginContext {
        @Override
        public String instanceId() {
            return "00000010-0000-7000-8000-000000000031";
        }

        @Override
        public Map<String, String> secrets() {
            return Map.of();
        }

        @Override
        public cz.mzk.vera.plugin.PluginHttp http() {
            throw new AssertionError("MaterialType must not make HTTP calls");
        }

        @Override
        public System.Logger logger() {
            return System.getLogger("test");
        }

        @Override
        public Clock clock() {
            return Clock.systemUTC();
        }

        @Override
        public cz.mzk.vera.plugin.LocalPasswords localPasswords() {
            throw new AssertionError("MaterialType must not check local passwords");
        }
    }
}

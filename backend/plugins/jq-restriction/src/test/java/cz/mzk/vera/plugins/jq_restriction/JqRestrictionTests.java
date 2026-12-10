package cz.mzk.vera.plugins.jq_restriction;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.restriction.RestrictionCheckInput;
import cz.mzk.vera.plugin.records.Document;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JqRestrictionTests {
    private final JqRestriction plugin = new JqRestriction();
    private final Document document = new Document("d", "MZK01-001", null, "Title", "Monograph", null);

    @Test void matchingConditionReturnsFinding() {
        var answer = plugin.check(context(Map.of("condition", "(.properties.holding_note // []) | any(test(\"nelze\\\\s*digi\"; \"i\"))", "internal_text_cs", "Interní", "internal_text_en", "Internal", "public_text_cs", "Veřejné", "public_text_en", "Public")), input(List.of("dar; nelze digi.")));
        assertThat(answer.findings()).singleElement().satisfies(finding -> {
            assertThat(finding.rule()).isEqualTo("jq"); assertThat(finding.forbidden()).isTrue();
            assertThat(finding.why()).containsEntry("cs", "Interní").containsEntry("en", "Internal");
            assertThat(finding.publicText()).containsEntry("cs", "Veřejné").containsEntry("en", "Public");
        });
    }

    @Test void noMatchAndMissingPropertyReturnNone() {
        var context = context(Map.of("condition", "(.properties.holding_note // []) | any(test(\"nelze\\\\s*digi\"; \"i\"))"));
        assertThat(plugin.check(context, input(List.of("dar"))).findings()).isEmpty();
        assertThat(plugin.check(context, input(List.of())).findings()).isEmpty();
    }

    @Test void badJqIsRejectedOnSave() {
        assertThat(plugin.check(Map.of("condition", ".document.type =="))).hasSize(1);
    }

    private RestrictionCheckInput input(List<String> notes) {
        return new RestrictionCheckInput(document, List.of(new RestrictionCheckInput.PropertyValue("holding_note", notes)));
    }
    private PluginContext context(Map<String, String> configuration) {
        return new PluginContext() {
            public String instanceId() { return "test"; }
            public Map<String, String> configuration() { return configuration; }
            public Map<String, String> secrets() { return Map.of(); }
            public PluginHttp http() { throw new AssertionError(); }
            public System.Logger logger() { return System.getLogger("test"); }
            public Clock clock() { return Clock.systemUTC(); }
            public LocalPasswords localPasswords() { throw new AssertionError(); }
        };
    }
}

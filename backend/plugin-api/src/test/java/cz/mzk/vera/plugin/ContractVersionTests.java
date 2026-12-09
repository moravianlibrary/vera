package cz.mzk.vera.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import cz.mzk.vera.plugin.catalog.ChangesAnswer;
import cz.mzk.vera.plugin.catalog.SyncAnswer;
import cz.mzk.vera.plugin.restriction.RestrictionCheckAnswer;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContractVersionTests {
    @Test void catalogAnswersConstructWithoutReplacements() {
        ChangesAnswer changes = new ChangesAnswer(List.of("catalog-1"), null);
        SyncAnswer sync = new SyncAnswer(List.of(), List.of(), null, false);
        assertEquals(List.of(), changes.replaced());
        assertEquals(List.of(), sync.replaced());
    }

    @Test void restrictionFindingsConstructWithoutPublicText() {
        RestrictionCheckAnswer.Finding finding = new RestrictionCheckAnswer.Finding("rule", true, null, "why");
        assertNull(finding.publicText());
    }

    @Test void acceptsThisContractAndRefusesANewerMinorOrAnotherMajor() {
        assertTrue(ContractVersion.accepts("1.0"));
        assertTrue(ContractVersion.accepts("1.0.3"));
        assertFalse(ContractVersion.accepts("1.1"));
        assertFalse(ContractVersion.accepts("0.9"));
        assertFalse(ContractVersion.accepts("2.0"));
        assertFalse(ContractVersion.accepts("1"));
    }
}

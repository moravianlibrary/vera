package cz.mzk.vera.iterations;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.domain.entities.Defect;
import java.util.List;
import org.junit.jupiter.api.Test;

// A recheck's event counts the defects that went, whatever it newly found.
class RecheckGoneCountTests {
    private static Defect defect(String key) {
        return new Defect(key, "instance", "rule", "subject", "2026-12-14");
    }

    @Test
    void aRecheckThatFindsMoreDefectsCountsNoneGone() {
        assertThat(IterationReviewCommands.goneCount(List.of(), List.of(defect("a"), defect("b")))).isZero();
    }

    @Test
    void goneCountsOnlyTheDefectsNoLongerFound() {
        assertThat(IterationReviewCommands.goneCount(List.of(defect("a"), defect("b")), List.of(defect("b"), defect("c"))))
                .isEqualTo(1);
    }
}

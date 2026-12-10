package cz.mzk.vera.plugin.validation;

import java.util.List;
import java.util.Map;

// PLG-api-kinds: Validation.
public record ValidationCheckAnswer(List<Defect> defects) {
    public record Defect(String rule, String field, Map<String, String> publicText,
            Map<String, String> internalText, String link) {
        public Defect(String rule, String field, Map<String, String> publicText,
                Map<String, String> internalText) {
            this(rule, field, publicText, internalText, null);
        }

        public Defect(String rule, String field, String detail) {
            this(rule, field, Map.of("en", detail), Map.of("en", detail), null);
        }
    }
}

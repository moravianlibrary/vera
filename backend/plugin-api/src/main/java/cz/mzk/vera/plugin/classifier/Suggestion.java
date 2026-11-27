package cz.mzk.vera.plugin.classifier;

import cz.mzk.vera.plugin.records.Category;
import java.util.Map;

// PLG-api-kinds: Classifier.
public record Suggestion(Category category, Map<String, String> why) {
    public Suggestion(Category category, String why) {
        this(category, Map.of("en", why));
    }
}

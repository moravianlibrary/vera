package cz.mzk.vera.plugin.input;

import java.util.List;
import java.util.Map;

// PLG-api-kinds: Input.
public record ReadPhotoAnswer(Map<String, String> seen, List<Value> values, List<Candidate> candidates) {
    public ReadPhotoAnswer(String seen, List<Value> values, List<Candidate> candidates) {
        this(Map.of("en", seen), values, candidates);
    }
    public record Value(Map<String, String> label, String value, double confidence) {
        public Value(String label, String value, double confidence) {
            this(Map.of("en", label), value, confidence);
        }
    }
    public record Candidate(String catalogId, String title, Map<String, String> why) {
        public Candidate(String catalogId, String title, String why) {
            this(catalogId, title, Map.of("en", why));
        }
    }
}

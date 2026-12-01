package cz.mzk.vera.plugin;

import java.util.Map;

// PLG-config-check: what is wrong with one field, as a map of language to text with English.
public record ConfigurationError(String key, Map<String, String> message) {
    public ConfigurationError {
        message = Map.copyOf(message);
    }
}

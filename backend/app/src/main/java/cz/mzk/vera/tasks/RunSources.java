package cz.mzk.vera.tasks;

import java.util.LinkedHashMap;
import java.util.Map;

final class RunSources {
    private RunSources() {}

    static Map<String, Object> machine(Object value) {
        if (!(value instanceof Map<?, ?> from) || from.get("path") == null) return Map.of();
        String path = from.get("path").toString();
        String root = path.split("[/?]", 3)[1];
        String entry = switch (root) {
            case "my-documents" -> "my-documents";
            case "documents", "requests", "lists", "projects", "categories", "mixes", "intentions", "tasks", "schedules", "access", "plugins", "properties", "hooks", "watchlists", "announcement" -> root;
            case "review" -> "validations";
            default -> "documents";
        };
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("entry", entry);
        result.put("path", path);
        return result;
    }
}

package cz.mzk.vera.tasks;

import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Run titles stay structured in the existing text column; plain text rows predate this shape.
public final class RunTitles {
    private RunTitles() {}

    public static String of(String kind, Map<String, String> names, JsonMapper json) {
        return json.writeValueAsString(Map.of("kind", kind, "names", names));
    }

    static String logText(String stored, JsonMapper json) {
        if (!stored.startsWith("{")) return stored;
        JsonNode value = json.readTree(stored);
        String kind = value.path("kind").asString("other");
        String name = value.path("names").path("en").asString();
        return switch (kind) {
            case "manual" -> name + " — run by hand";
            case "placing" -> "Placing open proposals again";
            case "recheck" -> "Rechecking documents";
            default -> name;
        };
    }
}

package cz.mzk.vera.pluginhost;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

// EXPORT-records: the records an export profile instance offers. Its package declares what it can
// take; VERA's settings on the instance may narrow that, so a scanning export is offered only on
// a digitization list. No settings offer everything declared.
public final class ExportRecords {
    private ExportRecords() {
    }

    public static List<String> offered(JsonNode version, JsonNode settings) {
        List<String> declared = new ArrayList<>();
        version.path("declares").path("exportRecords").forEach(item -> {
            if (item.isString()) declared.add(item.asString());
        });
        JsonNode narrowed = settings == null ? null : settings.path("records");
        if (narrowed == null || !narrowed.isArray()) return declared;
        List<String> chosen = new ArrayList<>();
        narrowed.forEach(item -> chosen.add(item.asString()));
        return declared.stream().filter(chosen::contains).toList();
    }
}

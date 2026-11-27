package cz.mzk.vera.plugin.export;

import java.util.List;
import java.util.Map;

// PLG-api-kinds: Export profile.
public record ExportInput(List<Column> columns, List<Map<String, Object>> rows, Map<String, String> options) {
    public record Column(String field, String heading) { }
}

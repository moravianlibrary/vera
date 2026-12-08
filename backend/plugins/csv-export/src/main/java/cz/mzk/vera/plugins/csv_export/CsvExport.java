package cz.mzk.vera.plugins.csv_export;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.export.ExportAnswer;
import cz.mzk.vera.plugin.export.ExportInput;
import cz.mzk.vera.plugin.export.ExportProfile;
import java.nio.charset.StandardCharsets;
import java.util.Map;

// PLG-api-kinds: Export profile.
public final class CsvExport implements ExportProfile {
    @Override
    public ExportAnswer export(PluginContext context, ExportInput input) {
        StringBuilder output = new StringBuilder("\uFEFF");
        output.append(String.join(",", input.columns().stream().map(column -> cell(column.heading())).toList())).append("\r\n");
        for (Map<String, Object> row : input.rows()) {
            output.append(String.join(",", input.columns().stream()
                    .map(column -> cell(row.get(column.field()))).toList())).append("\r\n");
        }
        return new ExportAnswer("export.csv", "text/csv; charset=utf-8", output.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String cell(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}

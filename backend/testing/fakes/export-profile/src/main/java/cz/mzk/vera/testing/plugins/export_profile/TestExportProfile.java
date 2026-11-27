package cz.mzk.vera.testing.plugins.export_profile;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.export.ExportAnswer;
import cz.mzk.vera.plugin.export.ExportInput;
import cz.mzk.vera.plugin.export.ExportProfile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

// PLG-api-kinds: Export profile.
public final class TestExportProfile implements ExportProfile {
    @Override
    public ExportAnswer export(PluginContext context, ExportInput input) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append(String.join(",", input.columns().stream()
                .map(column -> escape(column.heading())).toList())).append('\n');
        for (Map<String, Object> row : input.rows()) {
            csv.append(String.join(",", input.columns().stream()
                    .map(column -> escape(row.get(column.field()))).toList())).append('\n');
        }
        return new ExportAnswer("export.csv", "text/csv; charset=utf-8", csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String escape(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}

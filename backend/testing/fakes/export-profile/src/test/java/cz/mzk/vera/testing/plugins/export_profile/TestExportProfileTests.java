package cz.mzk.vera.testing.plugins.export_profile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cz.mzk.vera.plugin.export.ExportInput;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TestExportProfileTests {
    @Test
    void emitsUtf8CsvWithBomAndEscapesCells() {
        var answer = new TestExportProfile().export(null, new ExportInput(
                List.of(new ExportInput.Column("document.title", "Title")),
                List.of(Map.of("document.title", "Lidové, noviny")), Map.of()));

        assertEquals("\uFEFF\"Title\"\n\"Lidové, noviny\"\n", new String(answer.content(), StandardCharsets.UTF_8));
        assertEquals("text/csv; charset=utf-8", answer.type());
    }
}

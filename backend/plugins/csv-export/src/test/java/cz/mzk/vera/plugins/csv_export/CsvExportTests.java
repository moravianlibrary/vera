package cz.mzk.vera.plugins.csv_export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cz.mzk.vera.plugin.export.ExportInput;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CsvExportTests {
    @Test
    void writesBomHeadingsAndEscapedUtf8Rows() {
        var answer = new CsvExport().export(null, new ExportInput(
                List.of(new ExportInput.Column("title", "Název")),
                List.of(Map.of("title", "Lidové, noviny")), Map.of()));
        assertEquals("\uFEFF\"Název\"\r\n\"Lidové, noviny\"\r\n", new String(answer.content(), StandardCharsets.UTF_8));
        assertEquals("text/csv; charset=utf-8", answer.type());
    }

    @Test
    void sortsTheScanningProfileByShelfMark() {
        var answer = new CsvExport().export(null, new ExportInput(
                List.of(new ExportInput.Column("iteration.shelfMark", "Shelf mark")),
                List.of(Map.of("iteration.shelfMark", "B"), Map.of("iteration.shelfMark", "A")),
                Map.of("options", "sort=iteration.shelfMark")));
        assertEquals("\uFEFF\"Shelf mark\"\r\n\"A\"\r\n\"B\"\r\n",
                new String(answer.content(), StandardCharsets.UTF_8));
    }
}

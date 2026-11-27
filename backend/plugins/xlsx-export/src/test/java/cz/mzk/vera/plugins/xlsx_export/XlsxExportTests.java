package cz.mzk.vera.plugins.xlsx_export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cz.mzk.vera.plugin.export.ExportInput;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class XlsxExportTests {
    @Test
    void writesConfiguredHeadingsAndValues() throws Exception {
        var answer = new XlsxExport().export(null, new ExportInput(
                List.of(new ExportInput.Column("title", "Title")), List.of(Map.of("title", "Book")), Map.of()));
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(answer.content()))) {
            assertEquals("Title", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("Book", workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }
    }
}

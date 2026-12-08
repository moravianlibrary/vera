package cz.mzk.vera.plugins.xlsx_export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cz.mzk.vera.plugin.export.ExportInput;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class XlsxExportTests {
    @Test
    void writesConfiguredHeadingsAndValues() throws Exception {
        Map<String, Object> row = new HashMap<>();
        row.put("title", "Kniha & <spol.> \u0001");
        row.put("pages", 320);
        row.put("note", null);
        var answer = new XlsxExport().export(null, new ExportInput(List.of(
                new ExportInput.Column("title", "Title"), new ExportInput.Column("pages", "Pages"),
                new ExportInput.Column("note", "Note")), List.of(row), Map.of()));
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(answer.content()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("Title", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Kniha & <spol.> ", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(320.0, sheet.getRow(1).getCell(1).getNumericCellValue());
            assertEquals("", sheet.getRow(1).getCell(2).getStringCellValue());
        }
    }

    @Test
    void preservesTheRowOrderPreparedByTheExportJob() throws Exception {
        var answer = new XlsxExport().export(null, new ExportInput(
                List.of(new ExportInput.Column("catalogId", "Catalog ID")),
                List.of(Map.of("catalogId", "A"), Map.of("catalogId", "B")), Map.of()));
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(answer.content()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("Catalog ID", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("A", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("B", sheet.getRow(2).getCell(0).getStringCellValue());
        }
    }

    @Test
    void namesColumnsPastZ() {
        assertEquals("A", XlsxExport.columnName(0));
        assertEquals("Z", XlsxExport.columnName(25));
        assertEquals("AA", XlsxExport.columnName(26));
        assertEquals("BA", XlsxExport.columnName(52));
    }

    // The plugin loader gives a plugin only its own JAR: any library class it names fails at run time.
    @Test
    void usesNothingOutsideTheJdkAndThePluginApi() throws Exception {
        var source = XlsxExport.class.getProtectionDomain().getCodeSource().getLocation();
        var location = java.nio.file.Path.of(source.toURI());
        byte[] bytes = location.toFile().isDirectory()
                ? java.nio.file.Files.readAllBytes(location.resolve("cz/mzk/vera/plugins/xlsx_export/XlsxExport.class"))
                : readFromJar(location);
        String constants = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(!constants.contains("org/apache"), "XlsxExport refers to a library class");
    }

    private static byte[] readFromJar(java.nio.file.Path jar) throws Exception {
        try (var archive = new JarFile(jar.toFile())) {
            return archive.getInputStream(archive.getJarEntry("cz/mzk/vera/plugins/xlsx_export/XlsxExport.class"))
                    .readAllBytes();
        }
    }
}

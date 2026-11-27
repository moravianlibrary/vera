package cz.mzk.vera.plugins.xlsx_export;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.export.ExportAnswer;
import cz.mzk.vera.plugin.export.ExportInput;
import cz.mzk.vera.plugin.export.ExportProfile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

// PLG-api-kinds: Export profile.
public final class XlsxExport implements ExportProfile {
    @Override
    public ExportAnswer export(PluginContext context, ExportInput input) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Export");
            var header = sheet.createRow(0);
            for (int column = 0; column < input.columns().size(); column++) {
                header.createCell(column).setCellValue(input.columns().get(column).heading());
            }
            for (int index = 0; index < input.rows().size(); index++) {
                Map<String, Object> values = input.rows().get(index);
                var row = sheet.createRow(index + 1);
                for (int column = 0; column < input.columns().size(); column++) {
                    Object value = values.get(input.columns().get(column).field());
                    row.createCell(column).setCellValue(value == null ? "" : String.valueOf(value));
                }
            }
            workbook.write(bytes);
            return new ExportAnswer("export.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create XLSX export", exception);
        }
    }
}

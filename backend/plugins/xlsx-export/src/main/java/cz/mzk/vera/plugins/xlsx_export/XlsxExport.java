package cz.mzk.vera.plugins.xlsx_export;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.export.ExportAnswer;
import cz.mzk.vera.plugin.export.ExportInput;
import cz.mzk.vera.plugin.export.ExportProfile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// PLG-api-kinds: Export profile.
// The workbook is written by hand: a plugin JAR carries no libraries, and one sheet of text
// and numbers needs only five small XML parts.
public final class XlsxExport implements ExportProfile {
    @Override
    public ExportAnswer export(PluginContext context, ExportInput input) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            put(zip, "[Content_Types].xml", CONTENT_TYPES);
            put(zip, "_rels/.rels", ROOT_RELATIONS);
            put(zip, "xl/workbook.xml", WORKBOOK);
            put(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELATIONS);
            put(zip, "xl/worksheets/sheet1.xml", sheet(input));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create XLSX export", exception);
        }
        return new ExportAnswer("export.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes.toByteArray());
    }

    private static String sheet(ExportInput input) {
        List<ExportInput.Column> columns = input.columns();
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        xml.append("<row r=\"1\">");
        for (int column = 0; column < columns.size(); column++) {
            cell(xml, column, 1, columns.get(column).heading());
        }
        xml.append("</row>");
        for (int index = 0; index < input.rows().size(); index++) {
            Map<String, Object> values = input.rows().get(index);
            int row = index + 2;
            xml.append("<row r=\"").append(row).append("\">");
            for (int column = 0; column < columns.size(); column++) {
                cell(xml, column, row, values.get(columns.get(column).field()));
            }
            xml.append("</row>");
        }
        return xml.append("</sheetData></worksheet>").toString();
    }

    private static void cell(StringBuilder xml, int column, int row, Object value) {
        String reference = columnName(column) + row;
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            xml.append("<c r=\"").append(reference).append("\"><v>").append(number).append("</v></c>");
            return;
        }
        String text = value == null ? "" : String.valueOf(value);
        xml.append("<c r=\"").append(reference).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                .append(escape(text)).append("</t></is></c>");
    }

    static String columnName(int column) {
        StringBuilder name = new StringBuilder();
        for (int rest = column + 1; rest > 0; rest = (rest - 1) / 26) {
            name.insert(0, (char) ('A' + (rest - 1) % 26));
        }
        return name.toString();
    }

    // XML 1.0 cannot carry most control characters even escaped; they are dropped.
    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length());
        text.codePoints().forEach(point -> {
            switch (point) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                default -> {
                    if (point >= 0x20 || point == '\t' || point == '\n' || point == '\r') {
                        if (point != 0xFFFE && point != 0xFFFF) {
                            escaped.appendCodePoint(point);
                        }
                    }
                }
            }
        });
        return escaped.toString();
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static final String CONTENT_TYPES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
            + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
            + "</Types>";

    private static final String ROOT_RELATIONS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
            + "</Relationships>";

    private static final String WORKBOOK = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
            + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
            + "<sheets><sheet name=\"Export\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>";

    private static final String WORKBOOK_RELATIONS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
            + "</Relationships>";
}

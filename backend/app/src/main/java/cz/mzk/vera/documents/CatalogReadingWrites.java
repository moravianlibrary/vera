package cz.mzk.vera.documents;

import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static org.jooq.impl.DSL.max;

import cz.mzk.vera.plugin.catalog.ReadAnswer;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CatalogReadingWrites {
    private final JsonMapper json;

    public CatalogReadingWrites(JsonMapper json) {
        this.json = json;
    }

    public void write(DSLContext tx, String documentId, String unitValue, JsonNode source, int tier,
            ReadAnswer answer, OffsetDateTime observedAt) {
        Map<String, Object> fields = answer.fields();
        String title = text(fields.get("title"));
        String type = text(fields.get("materialType"));
        String shelfMark = shelfMark(fields, unitValue);
        Integer pageCount = pageCount(fields.get("pageCount"));
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("title", title);
        values.put("material_type", type);
        values.put("shelf_mark", shelfMark);
        values.put("page_count", pageCount);
        // The adapter's own property map (e.g. holding notes), for the document's unit when it has one.
        Map<String, Object> declared = unitValue == null ? answer.properties()
                : answer.propertiesByUnit() == null ? null : answer.propertiesByUnit().get(unitValue);
        if (declared != null) values.putAll(declared);

        var document = tx.selectFrom(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        tx.update(DOCUMENTS)
                .set(DOCUMENTS.TITLE, title == null ? document.getTitle() : title)
                .set(DOCUMENTS.TYPE, type == null ? document.getType() : type)
                .set(DOCUMENTS.SHELF_MARK, shelfMark == null ? document.getShelfMark() : shelfMark)
                .where(DOCUMENTS.ID.eq(documentId)).execute();

        int nextKeyPosition = tx.selectCount().from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId)).fetchOne(0, int.class);
        String sourceJson = json.writeValueAsString(source);
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (entry.getValue() == null) continue;
            var rows = tx.selectFrom(DOCUMENT_PROPERTY_SOURCES)
                    .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId))
                    .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq(entry.getKey())).fetch();
            int position = rows.stream().filter(row -> source.equals(json.readTree(row.getSource().data())))
                    .mapToInt(row -> row.getPosition()).findFirst()
                    .orElseGet(() -> rows.stream().mapToInt(row -> row.getPosition()).max().orElse(-1) + 1);
            int keyPosition = rows.isEmpty() ? nextKeyPosition++ : rows.getFirst().getKeyPosition();
            tx.insertInto(DOCUMENT_PROPERTY_SOURCES).set(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID, documentId)
                    .set(DOCUMENT_PROPERTY_SOURCES.KEY, entry.getKey())
                    .set(DOCUMENT_PROPERTY_SOURCES.KEY_POSITION, keyPosition)
                    .set(DOCUMENT_PROPERTY_SOURCES.POSITION, position)
                    .set(DOCUMENT_PROPERTY_SOURCES.SOURCE, JSONB.valueOf(sourceJson))
                    .set(DOCUMENT_PROPERTY_SOURCES.TIER, tier)
                    .set(DOCUMENT_PROPERTY_SOURCES.VALUE, JSONB.valueOf(json.writeValueAsString(entry.getValue())))
                    .set(DOCUMENT_PROPERTY_SOURCES.OBSERVED_AT, observedAt)
                    .onDuplicateKeyUpdate()
                    .set(DOCUMENT_PROPERTY_SOURCES.VALUE, JSONB.valueOf(json.writeValueAsString(entry.getValue())))
                    .set(DOCUMENT_PROPERTY_SOURCES.OBSERVED_AT, observedAt).execute();
        }
        if (pageCount != null) {
            tx.deleteFrom(DOCUMENT_PAGE_SOURCES).where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)
                    .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog"))).execute();
            Integer lastPosition = tx.select(max(DOCUMENT_PAGE_SOURCES.POSITION)).from(DOCUMENT_PAGE_SOURCES)
                    .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)).fetchOne(0, Integer.class);
            int position = lastPosition == null ? 0 : lastPosition + 1;
            tx.insertInto(DOCUMENT_PAGE_SOURCES).set(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID, documentId)
                    .set(DOCUMENT_PAGE_SOURCES.POSITION, position).set(DOCUMENT_PAGE_SOURCES.SOURCE, "catalog")
                    .set(DOCUMENT_PAGE_SOURCES.TIER, 50).set(DOCUMENT_PAGE_SOURCES.VALUE, pageCount)
                    .set(DOCUMENT_PAGE_SOURCES.OBSERVED_AT, observedAt).execute();
        }
    }

    private String shelfMark(Map<String, Object> fields, String unitValue) {
        Object marksValue = fields.get("shelfMarks");
        if (marksValue instanceof Map<?, ?> marks) {
            for (Map.Entry<?, ?> entry : marks.entrySet()) {
                if (Objects.equals(unitValue, text(entry.getValue()))) return String.valueOf(entry.getKey());
            }
        }
        return text(fields.get("shelfMark"));
    }

    private String text(Object value) {
        return value instanceof String text ? text : null;
    }

    private Integer pageCount(Object value) {
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text && text.matches("\\d+")) return Integer.parseInt(text);
        return null;
    }
}

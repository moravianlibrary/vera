package cz.mzk.vera.pluginhost;

import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.PROJECTS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;

import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Request;
import org.jooq.DSLContext;
import org.jooq.Record;

// PLG-api-kinds; ACCESS-custody-by-plugins: share the request and document plugin projection.
public record RequestPluginInput(Request request, Document document) {
    public static RequestPluginInput read(DSLContext dsl, String requestId) {
        Record row = dsl.select(REQUESTS.ID, REQUESTS.DOCUMENT_ID, REQUESTS.REQUESTER_ID,
                        REQUESTS.AT, REQUESTS.REASON, REQUESTS.BATCH_ID, REQUESTS.PROJECT_ID,
                        REQUESTS.CHECKED_AT, REQUESTS.DECISION, PROJECTS.NAME,
                        DOCUMENTS.ID, DOCUMENTS.CATALOG_ID, DOCUMENTS.UNIT_TYPE,
                        DOCUMENTS.UNIT_VALUE, DOCUMENTS.TITLE, DOCUMENTS.TYPE, DOCUMENTS.SHELF_MARK)
                .from(REQUESTS.join(DOCUMENTS).on(REQUESTS.DOCUMENT_ID.eq(DOCUMENTS.ID))
                        .leftJoin(PROJECTS).on(REQUESTS.PROJECT_ID.eq(PROJECTS.ID)))
                .where(REQUESTS.ID.eq(requestId))
                .fetchOne();
        if (row == null) {
            throw new IllegalArgumentException("Unknown request " + requestId);
        }
        return fromRow(row, requestId);
    }

    public static RequestPluginInput readNewestForDocument(DSLContext dsl, String documentId) {
        String requestId = dsl.select(REQUESTS.ID).from(REQUESTS)
                .where(REQUESTS.DOCUMENT_ID.eq(documentId))
                .orderBy(REQUESTS.AT.desc(), REQUESTS.ID.desc()).limit(1).fetchOne(REQUESTS.ID);
        if (requestId != null) return read(dsl, requestId);
        Record row = dsl.select(DOCUMENTS.ID, DOCUMENTS.CATALOG_ID, DOCUMENTS.UNIT_TYPE,
                        DOCUMENTS.UNIT_VALUE, DOCUMENTS.TITLE, DOCUMENTS.TYPE, DOCUMENTS.SHELF_MARK)
                .from(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId)).fetchOne();
        if (row == null) return null;
        return new RequestPluginInput(new Request(null, null, null, null, null, null, null, null, null, null),
                document(row));
    }

    private static RequestPluginInput fromRow(Record row, String requestId) {
        Document document = document(row);
        Request request = new Request(row.get(REQUESTS.ID), row.get(REQUESTS.DOCUMENT_ID),
                row.get(REQUESTS.REQUESTER_ID), row.get(REQUESTS.AT).toInstant(),
                row.get(REQUESTS.REASON), row.get(REQUESTS.BATCH_ID), row.get(REQUESTS.PROJECT_ID),
                row.get(PROJECTS.NAME), row.get(REQUESTS.CHECKED_AT) == null ? null
                        : row.get(REQUESTS.CHECKED_AT).toInstant(), row.get(REQUESTS.DECISION));
        return new RequestPluginInput(request, document);
    }

    private static Document document(Record row) {
        Document.Unit unit = row.get(DOCUMENTS.UNIT_TYPE) == null ? null
                : new Document.Unit(row.get(DOCUMENTS.UNIT_TYPE), row.get(DOCUMENTS.UNIT_VALUE));
        return new Document(row.get(DOCUMENTS.ID), row.get(DOCUMENTS.CATALOG_ID), unit,
                row.get(DOCUMENTS.TITLE), row.get(DOCUMENTS.TYPE), row.get(DOCUMENTS.SHELF_MARK));
    }
}

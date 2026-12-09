package cz.mzk.vera.watchlists;

import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.RUNS;

import org.jooq.DSLContext;

final class WatchlistRecordTitles {
    private final DSLContext dsl;

    WatchlistRecordTitles(DSLContext dsl) {
        this.dsl = dsl;
    }

    String title(String view, String id) {
        String documentId = switch (view) {
            case "documents", "my-documents" -> id;
            case "requests" -> dsl.select(REQUESTS.DOCUMENT_ID).from(REQUESTS).where(REQUESTS.ID.eq(id))
                    .fetchOne(REQUESTS.DOCUMENT_ID);
            case "validations" -> dsl.select(ITERATIONS.DOCUMENT_ID).from(ITERATIONS).where(ITERATIONS.ID.eq(id))
                    .fetchOne(ITERATIONS.DOCUMENT_ID);
            default -> null;
        };
        if (documentId != null) {
            String title = dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId))
                    .fetchOne(DOCUMENTS.TITLE);
            if (title != null) return title;
        }
        if ("lists".equals(view)) {
            String name = dsl.select(DIGITIZATION_LISTS.NAME).from(DIGITIZATION_LISTS)
                    .where(DIGITIZATION_LISTS.ID.eq(id)).fetchOne(DIGITIZATION_LISTS.NAME);
            if (name != null) return name;
        }
        if ("tasks".equals(view)) {
            String name = dsl.select(RUNS.CORE_NAME).from(RUNS).where(RUNS.ID.eq(id)).fetchOne(RUNS.CORE_NAME);
            if (name != null) return name;
        }
        return id;
    }
}

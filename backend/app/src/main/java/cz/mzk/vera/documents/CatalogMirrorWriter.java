package cz.mzk.vera.documents;

import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_KEYS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.max;

import cz.mzk.vera.plugin.catalog.ReadAnswer;
import cz.mzk.vera.plugin.catalog.SyncAnswer;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CatalogMirrorWriter {
    private final JsonMapper json;

    public CatalogMirrorWriter(JsonMapper json) {
        this.json = json;
    }

    public void refresh(DSLContext tx, String instanceId, ReadAnswer answer, OffsetDateTime now) {
        if (answer.mirror() == null || answer.source() == null || answer.sourceFormat() == null) return;
        JSONB versions = tx.select(PLUGIN_IMPLEMENTATIONS.VERSIONS).from(PLUGIN_INSTANCES)
                .join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                .where(PLUGIN_INSTANCES.ID.eq(instanceId)).fetchOne(PLUGIN_IMPLEMENTATIONS.VERSIONS);
        if (versions == null || json.readTree(versions.data()).valueStream().noneMatch(version ->
                version.path("declares").path("operations").valueStream()
                        .anyMatch(operation -> "sync".equals(operation.asString())))) {
            return;
        }
        write(tx, instanceId, answer.mirror(), now);
    }

    public void write(DSLContext tx, String instanceId, SyncAnswer.Keep keep, OffsetDateTime now) {
        int position = tx.select(coalesce(max(CATALOG_MIRROR.POSITION), -1).add(1)).from(CATALOG_MIRROR)
                .where(CATALOG_MIRROR.INSTANCE_ID.eq(instanceId)).fetchOne(0, int.class);
        Object recordType = keep.record() == null ? null : keep.record().get("type");
        String type = recordType instanceof String named && !named.isBlank() ? named : "Unknown";
        tx.insertInto(CATALOG_MIRROR).set(CATALOG_MIRROR.INSTANCE_ID, instanceId)
                .set(CATALOG_MIRROR.CATALOG_ID, keep.catalogId()).set(CATALOG_MIRROR.TITLE, keep.title())
                .set(CATALOG_MIRROR.TYPE, type)
                .set(CATALOG_MIRROR.UNITS, JSONB.valueOf(json.writeValueAsString(keep.units())))
                .set(CATALOG_MIRROR.RECORD, JSONB.valueOf(json.writeValueAsString(keep.record())))
                .set(CATALOG_MIRROR.field("source", String.class), keep.source())
                .set(CATALOG_MIRROR.field("source_format", String.class), keep.sourceFormat())
                .set(CATALOG_MIRROR.FETCHED_AT, now).set(CATALOG_MIRROR.POSITION, position)
                .onConflict(CATALOG_MIRROR.INSTANCE_ID, CATALOG_MIRROR.CATALOG_ID).doUpdate()
                .set(CATALOG_MIRROR.TITLE, keep.title()).set(CATALOG_MIRROR.TYPE, type)
                .set(CATALOG_MIRROR.UNITS, JSONB.valueOf(json.writeValueAsString(keep.units())))
                .set(CATALOG_MIRROR.RECORD, JSONB.valueOf(json.writeValueAsString(keep.record())))
                .set(CATALOG_MIRROR.field("source", String.class), keep.source())
                .set(CATALOG_MIRROR.field("source_format", String.class), keep.sourceFormat())
                .set(CATALOG_MIRROR.FETCHED_AT, now).setNull(CATALOG_MIRROR.DROPPED_AT).execute();
        tx.deleteFrom(CATALOG_MIRROR_KEYS).where(CATALOG_MIRROR_KEYS.INSTANCE_ID.eq(instanceId)
                .and(CATALOG_MIRROR_KEYS.CATALOG_ID.eq(keep.catalogId()))).execute();
        int keyPosition = 0;
        for (String identifier : keep.identifiers()) {
            keyPosition = addKey(tx, instanceId, keep.catalogId(), "identifier", identifier, null, keyPosition);
        }
        for (String kind : List.of("barcode", "shelfMark")) {
            Object values = keep.record() == null ? null : keep.record().get(kind + "s");
            if (values instanceof Map<?, ?> byValue) {
                for (Map.Entry<?, ?> entry : byValue.entrySet()) {
                    keyPosition = addKey(tx, instanceId, keep.catalogId(), kind, String.valueOf(entry.getKey()),
                            entry.getValue() == null ? null : String.valueOf(entry.getValue()), keyPosition);
                }
            }
        }
    }

    private int addKey(DSLContext tx, String instanceId, String catalogId, String kind, String value, String unit,
            int position) {
        String normalized = switch (kind) {
            case "identifier" -> value.replace("-", "").toLowerCase(Locale.ROOT);
            case "shelfMark" -> value.trim().toUpperCase(Locale.ROOT);
            default -> value;
        };
        tx.insertInto(CATALOG_MIRROR_KEYS).set(CATALOG_MIRROR_KEYS.INSTANCE_ID, instanceId)
                .set(CATALOG_MIRROR_KEYS.CATALOG_ID, catalogId).set(CATALOG_MIRROR_KEYS.KIND, kind)
                .set(CATALOG_MIRROR_KEYS.VALUE, value).set(CATALOG_MIRROR_KEYS.NORMALIZED, normalized)
                .set(CATALOG_MIRROR_KEYS.UNIT, unit).set(CATALOG_MIRROR_KEYS.POSITION, position).execute();
        return position + 1;
    }
}

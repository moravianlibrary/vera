package cz.mzk.vera.exports;

import static cz.mzk.vera.db.tables.Tables.DIGITIZATION_LISTS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.PROPERTY_DEFINITIONS;
import static cz.mzk.vera.db.tables.Tables.RUN_FILES;
import static cz.mzk.vera.db.tables.Tables.RUN_LOG;
import static cz.mzk.vera.db.tables.Tables.RUNS;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_KEYS;

import cz.mzk.vera.documents.Audience;
import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.events.EventInput;
import cz.mzk.vera.events.EventRecorder;
import cz.mzk.vera.ids.Ids;
import cz.mzk.vera.jobs.Job;
import cz.mzk.vera.jobs.JobKind;
import cz.mzk.vera.plugin.export.ExportAnswer;
import cz.mzk.vera.plugin.export.ExportInput;
import cz.mzk.vera.plugin.export.ExportProfile;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginOutcome;
import cz.mzk.vera.plugins.ExportFieldCatalog;
import cz.mzk.vera.web.RequestLanguage;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// An export run stores the plugin's result with the run.
@Component
final class ExportRunJob implements JobKind<ExportRunJob.Found> {
    private final DSLContext dsl;
    private final DocumentQueries documents;
    private final PluginCalls plugins;
    private final EventRecorder events;
    private final Clock clock;
    private final JsonMapper json;

    ExportRunJob(DSLContext dsl, DocumentQueries documents, PluginCalls plugins,
            EventRecorder events, Clock clock, JsonMapper json) {
        this.dsl = dsl;
        this.documents = documents;
        this.plugins = plugins;
        this.events = events;
        this.clock = clock;
        this.json = json;
    }

    @Override
    public String name() { return "export.run"; }

    @Override
    public Found call(Job job) {
        JsonNode payload = job.payload();
        String runId = payload.path("runId").asString();
        String profileId = payload.path("profileId").asString();
        String userId = payload.path("userId").asString();
        List<String> ids = new ArrayList<>();
        payload.path("documentIds").forEach(value -> ids.add(value.asString()));
        int rowCount = payload.path("rowCount").asInt(ids.size());
        Record instance = dsl.select(PLUGIN_INSTANCES.IS_ENABLED, PLUGIN_INSTANCES.IS_DELETED)
                .from(PLUGIN_INSTANCES).where(PLUGIN_INSTANCES.ID.eq(profileId)).fetchOne();
        if (instance == null || !instance.get(PLUGIN_INSTANCES.IS_ENABLED)
                || instance.get(PLUGIN_INSTANCES.IS_DELETED)) return Found.failed("The export profile is disabled.");
        List<Map<String, Object>> records = documents.exportRecords(ids, userId);
        List<ExportInput.Column> columns = new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        List<String> leftOut = new ArrayList<>();
        PluginOutcome<ExportAnswer> outcome = plugins.call(profileId, ExportProfile.class, "export",
                (profile, context) -> {
                    List<String> fields = new ArrayList<>();
                    for (String line : context.configuration().getOrDefault("columns", "").split("\\R")) {
                        if (line.isBlank()) continue;
                        String[] cells = line.split("->", -1);
                        String field = cells[0].trim();
                        String heading = cells.length > 1 ? cells[1].trim() : "";
                        fields.add(field);
                        columns.add(new ExportInput.Column(field, heading.isBlank() ? fieldLabel(field) : heading));
                    }
                    boolean staff = documents.audienceOf(userId) == Audience.STAFF;
                    for (String field : fields) {
                        if (!staff && isStaffField(field)) leftOut.add(field);
                    }
                    for (Map<String, Object> record : records) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (String field : fields) {
                            row.put(field, !staff && isStaffField(field) ? null : value(field, record));
                        }
                        rows.add(row);
                    }
                    while (rows.size() < rowCount) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        fields.forEach(field -> row.put(field, null));
                        rows.add(row);
                    }
                    String sortBy = context.configuration().getOrDefault("sortBy", "");
                    if (!sortBy.isBlank()) {
                        rows.sort(java.util.Comparator.comparing(row -> String.valueOf(row.getOrDefault(sortBy, ""))));
                    }
                    return profile.export(context, new ExportInput(columns, rows, Map.of("sortField", sortBy)));
                });
        if (outcome instanceof PluginOutcome.Answered<ExportAnswer> answer) {
            return Found.done(answer.answer(), leftOut.isEmpty() ? null
                    : "Fields left out: " + String.join(", ", leftOut));
        }
        if (outcome instanceof PluginOutcome.Refused<ExportAnswer> refused) {
            return Found.failed(refused.code() + ": " + refused.message());
        }
        if (outcome instanceof PluginOutcome.Unavailable<ExportAnswer> unavailable) {
            return Found.failed(unavailable.detail());
        }
        return Found.failed("The export profile did not answer.");
    }

    @Override
    public void apply(DSLContext tx, Job job, Found found) {
        String runId = job.payload().path("runId").asString();
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        Record run = tx.selectFrom(RUNS).where(RUNS.ID.eq(runId)).fetchOne();
        if (run == null || !"Running".equals(run.get(RUNS.STATE))) return;
        if (found.answer() == null) {
            tx.update(RUNS).set(RUNS.STATE, "Failed").set(RUNS.FAILURE, found.failure())
                    .set(RUNS.FINISHED_AT, now).set(RUNS.DONE_COUNT, run.get(RUNS.ITEM_COUNT))
                    .where(RUNS.ID.eq(runId)).execute();
            tx.insertInto(RUN_LOG).set(RUN_LOG.RUN_ID, runId).set(RUN_LOG.AT, now)
                    .set(RUN_LOG.TEXT, found.failure()).set(RUN_LOG.IS_ERROR, true)
                    .set(RUN_LOG.POSITION, 1).execute();
            events.fire(new EventInput(EventCode.RUN_FAILED, "run", runId, null,
                    new EventInput.System(), Ids.next(), now.toInstant(), json.createObjectNode(),
                    new EventInput.Reason(found.failure(), null)));
            return;
        }
        ExportAnswer answer = found.answer();
        String fileId = Ids.next();
        tx.insertInto(RUN_FILES).set(RUN_FILES.ID, fileId).set(RUN_FILES.RUN_ID, runId)
                .set(RUN_FILES.NAME, answer.name()).set(RUN_FILES.SIZE, (long) answer.content().length)
                .set(RUN_FILES.TYPE, answer.type()).set(RUN_FILES.CONTENT, answer.content()).execute();
        tx.update(RUNS).set(RUNS.STATE, "Done").set(RUNS.FINISHED_AT, now)
                .set(RUNS.DONE_COUNT, run.get(RUNS.ITEM_COUNT)).set(RUNS.NOTE, found.note())
                .where(RUNS.ID.eq(runId)).execute();
        events.fire(new EventInput(EventCode.RUN_FINISHED, "run", runId, null,
                new EventInput.System(), Ids.next(), now.toInstant(), json.createObjectNode(), null));
    }

    private boolean isStaffField(String field) {
        if (field.startsWith("property.")) {
            String key = field.substring("property.".length());
            String visibility = dsl.select(PROPERTY_DEFINITIONS.VISIBILITY).from(PROPERTY_DEFINITIONS)
                    .where(PROPERTY_DEFINITIONS.KEY.eq(key)).fetchOne(PROPERTY_DEFINITIONS.VISIBILITY);
            return "staff".equals(visibility);
        }
        return field.startsWith("iteration.") || field.equals("document.unit") || field.equals("document.barcode") || field.equals("list.number") || field.equals("request.askerCount");
    }

    private String fieldLabel(String field) {
        if (field.startsWith("property.")) {
            var names = dsl.select(PROPERTY_DEFINITIONS.NAMES).from(PROPERTY_DEFINITIONS)
                    .where(PROPERTY_DEFINITIONS.KEY.eq(field.substring("property.".length())))
                    .fetchOne(PROPERTY_DEFINITIONS.NAMES);
            return names == null ? field : json.readTree(names.data()).path(RequestLanguage.current()).asString(field);
        }
        return ExportFieldCatalog.builtIns().stream().filter(candidate -> candidate.name().equals(field))
                .findFirst().map(candidate -> "cs".equals(RequestLanguage.current()) ? candidate.cs() : candidate.en())
                .orElse(field);
    }

    @SuppressWarnings("unchecked")
    private Object value(String field, Map<String, Object> record) {
        Map<String, Object> document = (Map<String, Object>) record.get("document");
        if (field.equals("document.title")) return document.get("title");
        if (field.equals("document.catalogId")) return document.get("catalogId");
        if (field.equals("document.unit")) {
            Map<String, Object> unit = (Map<String, Object>) document.get("unit");
            return unit == null ? null : unit.get("value");
        }
        if (field.equals("document.barcode")) {
            Map<String, Object> unit = (Map<String, Object>) document.get("unit");
            if (unit == null) return null;
            if ("barcode".equals(unit.get("type"))) return unit.get("value");
            List<String> barcodes = dsl.selectDistinct(CATALOG_MIRROR_KEYS.VALUE).from(CATALOG_MIRROR_KEYS)
                    .where(CATALOG_MIRROR_KEYS.CATALOG_ID.eq((String) document.get("catalogId"))
                            .and(CATALOG_MIRROR_KEYS.KIND.eq("barcode"))
                            .and(CATALOG_MIRROR_KEYS.UNIT.eq((String) unit.get("value"))))
                    .fetch(CATALOG_MIRROR_KEYS.VALUE);
            return barcodes.size() == 1 ? barcodes.getFirst() : null;
        }
        if (field.startsWith("property.")) return propertyValue(document, field.substring("property.".length()));
        if (field.startsWith("iteration.")) {
            List<Map<String, Object>> iterations = (List<Map<String, Object>>) record.get("iterations");
            if (iterations == null || iterations.isEmpty()) return null;
            Map<String, Object> iteration = iterations.getLast();
            return switch (field) {
                case "iteration.shelfMark" -> document.get("shelfMark");
                case "iteration.pages" -> propertyValue(iteration, "page_count");
                case "iteration.category" -> iteration.get("categoryId");
                case "iteration.priority" -> iteration.get("priority");
                case "iteration.project" -> iteration.get("projectId");
                case "iteration.status" -> iteration.get("progress");
                default -> null;
            };
        }
        if (field.equals("request.number") || field.equals("request.askerCount")) {
            List<Map<String, Object>> requests = (List<Map<String, Object>>) record.get("requests");
            if (requests == null || requests.isEmpty()) return null;
            if (field.equals("request.number")) return requests.getFirst().get("number");
            return requests.size();
        }
        if (field.equals("list.number")) {
            List<Map<String, Object>> iterations = (List<Map<String, Object>>) record.get("iterations");
            if (iterations == null || iterations.isEmpty()) return null;
            Object listId = iterations.getLast().get("listId");
            return listId == null ? null : dsl.select(DIGITIZATION_LISTS.NUMBER).from(DIGITIZATION_LISTS)
                    .where(DIGITIZATION_LISTS.ID.eq((String) listId)).fetchOne(DIGITIZATION_LISTS.NUMBER);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Object propertyValue(Map<String, Object> owner, String key) {
        if (owner == null || !(owner.get("properties") instanceof List<?> properties)) return null;
        for (Object item : properties) {
            Map<String, Object> property = (Map<String, Object>) item;
            if (!key.equals(property.get("key"))) continue;
            List<Map<String, Object>> sources = (List<Map<String, Object>>) property.get("sources");
            return sources.isEmpty() ? null : sources.getLast().get("value");
        }
        return null;
    }

    private List<String> split(String value) {
        if (value == null || value.isBlank()) return List.of();
        return java.util.Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    record Found(ExportAnswer answer, String failure, String note) {
        static Found done(ExportAnswer answer, String note) { return new Found(answer, null, note); }
        static Found failed(String message) { return new Found(null, message, null); }
    }
}

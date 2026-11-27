package cz.mzk.vera.exports;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.RUN_LOG;
import static cz.mzk.vera.db.tables.Tables.RUNS;

import cz.mzk.vera.access.ActResult;
import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.requests.RequestQueries;
import cz.mzk.vera.validations.ValidationQueries;
import cz.mzk.vera.tasks.TasksQueries;
import cz.mzk.vera.lists.ListsQueries;
import cz.mzk.vera.jobs.Jobs;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.tasks.TasksQueries;
import cz.mzk.vera.web.RequestLanguage;
import cz.mzk.vera.domain.Names;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.Record;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Exporting documents reads the same reachable set as the Documents view.
@Component
class ExportCommands {
    private final DSLContext dsl;
    private final DocumentQueries documents;
    private final ExportRowLimit rowLimit;
    private final Jobs jobs;
    private final TasksQueries tasks;
    private final RequestQueries requests;
    private final ValidationQueries validations;
    private final ListsQueries lists;
    private final Clock clock;
    private final JsonMapper json;

    ExportCommands(DSLContext dsl, DocumentQueries documents, ExportRowLimit rowLimit, Jobs jobs,
            TasksQueries tasks, RequestQueries requests, ValidationQueries validations, ListsQueries lists,
            Clock clock, JsonMapper json) {
        this.dsl = dsl;
        this.documents = documents;
        this.rowLimit = rowLimit;
        this.jobs = jobs;
        this.tasks = tasks;
        this.requests = requests;
        this.validations = validations;
        this.lists = lists;
        this.clock = clock;
        this.json = json;
    }

    @Transactional
    ActResult start(Caller caller, Request request) {
        if (request.source() == null || !List.of("documents", "requests", "validations", "tasks", "list")
                .contains(request.source().kind())) {
            return ActResult.refused(422, "This export source is not supported", "export.profile_kind");
        }
        Record profile = dsl.select(PLUGIN_INSTANCES.ID, PLUGIN_INSTANCES.NAMES,
                        PLUGIN_INSTANCES.IS_ENABLED, PLUGIN_INSTANCES.IS_DELETED,
                        PLUGIN_IMPLEMENTATIONS.KIND, PLUGIN_IMPLEMENTATIONS.VERSIONS)
                .from(PLUGIN_INSTANCES).join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                .where(PLUGIN_INSTANCES.ID.eq(request.profileId().toString())).fetchOne();
        if (profile == null || !profile.get(PLUGIN_INSTANCES.IS_ENABLED)
                || profile.get(PLUGIN_INSTANCES.IS_DELETED)) return ActResult.unknown("export profile");
        if (!"ExportProfile".equals(profile.get(PLUGIN_IMPLEMENTATIONS.KIND))) {
            return ActResult.refused(422, "This profile does not export documents", "export.profile_kind");
        }
        JsonNode version = profileVersion(profile.get(PLUGIN_IMPLEMENTATIONS.VERSIONS));
        String declaredKind = "list".equals(request.source().kind()) ? "listMembers" : request.source().kind();
        if (!version.path("declares").path("exportRecords").isArray()
                || !contains(version.path("declares").path("exportRecords"), declaredKind)) {
            return ActResult.refused(422, "This profile does not export " + declaredKind, "export.profile_kind");
        }

        List<String> requested = request.source().ids() == null ? null
                : request.source().ids().stream().map(Object::toString).toList();
        Map<String, String> parameters = queryParameters(request.source().query());
        List<String> ids;
        List<String> documentIds;
        switch (request.source().kind()) {
            case "documents" -> {
                ids = documents.resolveExportIds(requested, parameters, caller.userId());
                documentIds = ids;
            }
            case "requests" -> {
                ids = requests.exportDocumentIds(requested, parameters, caller.userId());
                documentIds = ids;
            }
            case "validations" -> {
                ids = validations.exportDocumentIds(requested, parameters, caller.userId());
                documentIds = ids;
            }
            case "tasks" -> {
                ids = tasks.exportIds(requested, parameters, caller.userId());
                documentIds = List.of();
            }
            case "list" -> {
                Map<String, Object> detail = lists.detail(request.source().listId().toString(), caller.userId());
                if (detail == null) return ActResult.unknown("list");
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> members = (List<Map<String, Object>>) detail.get("members");
                ids = members.stream().map(member -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> document = (Map<String, Object>) member.get("document");
                    return (String) document.get("id");
                }).toList();
                documentIds = ids;
            }
            default -> throw new IllegalStateException("Unsupported export source");
        }
        Integer limit = rowLimit.of(caller.userId());
        if (limit != null && ids.size() > limit) {
            return ActResult.refused(422, "Export has %d rows; your limit is %d".formatted(ids.size(), limit),
                    "export.too_large");
        }

        String id = cz.mzk.vera.ids.Ids.next();
        long number = (Long) dsl.fetchValue("select nextval('run_numbers')");
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        JsonNode names = json.readTree(profile.get(PLUGIN_INSTANCES.NAMES).data());
        Map<String, String> localized = new LinkedHashMap<>();
        names.properties().forEach(entry -> localized.put(entry.getKey(), entry.getValue().asString()));
        String what = Names.nameIn(localized, RequestLanguage.current());
        Map<String, Object> trigger = Map.of("kind", "manual", "from", startedFrom(request.source()));
        dsl.insertInto(RUNS).set(RUNS.ID, id).set(RUNS.NUMBER, number).set(RUNS.WHAT, what)
                .set(RUNS.INSTANCE_ID, request.profileId().toString()).set(RUNS.CORE_NAME, (String) null)
                .set(RUNS.TRIGGER, JSONB.valueOf(json.writeValueAsString(trigger)))
                .set(RUNS.STARTED_BY, caller.userId()).set(RUNS.STATE, "Running").set(RUNS.STARTED_AT, now)
                .set(RUNS.ITEM_COUNT, ids.size()).set(RUNS.DONE_COUNT, 0).set(RUNS.CHANGES, JSONB.valueOf("[]"))
                .execute();
        dsl.insertInto(RUN_LOG).set(RUN_LOG.RUN_ID, id).set(RUN_LOG.AT, now)
                .set(RUN_LOG.TEXT, "T-%d started — %s".formatted(number, what))
                .set(RUN_LOG.IS_ERROR, false).set(RUN_LOG.POSITION, 0).execute();
        jobs.enqueue(dsl, "export.run", clock.instant(), Map.of("runId", id,
                "profileId", request.profileId().toString(), "userId", caller.userId(),
                "documentIds", documentIds, "rowCount", ids.size()));
        return ActResult.ok(tasks.run(dsl.selectFrom(RUNS).where(RUNS.ID.eq(id)).fetchOne(), clock.instant()));
    }

    private JsonNode profileVersion(org.jooq.JSONB versions) {
        JsonNode all = json.readTree(versions.data());
        return all.isArray() && !all.isEmpty() ? all.get(0) : json.createObjectNode();
    }

    private boolean contains(JsonNode values, String value) {
        for (JsonNode item : values) if (item.isString() && item.asString().equals(value)) return true;
        return false;
    }

    private Map<String, String> queryParameters(String query) {
        if (query == null || query.isBlank()) return Map.of();
        Map<String, String> parameters = new LinkedHashMap<>();
        org.springframework.web.util.UriComponentsBuilder.fromUriString("/?" + query).build()
                .getQueryParams().forEach((key, values) -> {
                    if (!values.isEmpty()) parameters.put(key, values.getFirst());
                });
        return parameters;
    }

    record Request(java.util.UUID profileId, Source source) { }
    // The page the export was started from, as other manual runs name theirs.
    private static Map<String, Object> startedFrom(Source source) {
        return switch (source.kind()) {
            case "requests" -> Map.of("label", "Requests", "path", "/requests");
            case "validations" -> Map.of("label", "Documents Validations", "path", "/review/documents");
            case "tasks" -> Map.of("label", "Tasks", "path", "/tasks");
            case "list" -> Map.of("label", "Digitization Lists", "path", "/lists/" + source.listId());
            default -> Map.of("label", "Documents", "path", "/documents");
        };
    }

    record Source(String kind, List<java.util.UUID> ids, String query, java.util.UUID listId) { }
}

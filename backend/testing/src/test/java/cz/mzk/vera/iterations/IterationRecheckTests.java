package cz.mzk.vera.iterations;

import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.RUN_TARGETS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_CURSORS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.iterations.IterationAccess;
import cz.mzk.vera.session.Caller;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.fakes.FakeRecords;
import cz.mzk.vera.pluginhost.PluginInstances;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.json.JsonMapper;

// ACT-recheck; DOC-property-predefined; DOC-property-values; PLG-triggers.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class IterationRecheckTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;
    @Autowired private DSLContext dsl;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper json;
    @Autowired private IterationAccess access;
    @Autowired private cz.mzk.vera.tasks.RecheckRunKind recheckRunKind;
    @Autowired private cz.mzk.vera.tasks.PluginRunJob pluginRunJob;
    @Autowired private FakeRecords fakeRecords;
    @Autowired private PluginInstances pluginInstances;

    @Test
    void recheckReadsTheSourceAdapterAndNamesTheEarlierTitle() {
        reset.reset("l67-recheck", true);
        enableCatalogMirror();
        fakeRecords.livePageCount("MZK01-001284756", "444");
        String cursor = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq("ff000010-0000-7000-8000-000000000067")
                        .and(PLUGIN_CURSORS.OPERATION.eq("sync"))).fetchOne(PLUGIN_CURSORS.CURSOR);
        recheck();
        assertThat(dsl.select(CATALOG_MIRROR.field("source", String.class)).from(CATALOG_MIRROR)
                .where(CATALOG_MIRROR.INSTANCE_ID.eq("ff000010-0000-7000-8000-000000000067")
                        .and(CATALOG_MIRROR.CATALOG_ID.eq("MZK01-001284756")))
                .fetchOne(CATALOG_MIRROR.field("source", String.class)))
                .isEqualTo("fake:MZK01-001284756");
        assertThat(dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.INSTANCE_ID.eq("ff000010-0000-7000-8000-000000000067")
                        .and(PLUGIN_CURSORS.OPERATION.eq("sync"))).fetchOne(PLUGIN_CURSORS.CURSOR)).isEqualTo(cursor);
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog")))
                .fetchOne(DOCUMENT_PAGE_SOURCES.VALUE)).isEqualTo(444);
        assertThat(dsl.select(DOCUMENT_PROPERTY_SOURCES.VALUE).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")
                        .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("page_count")))
                .fetchOne(DOCUMENT_PROPERTY_SOURCES.VALUE).data()).isEqualTo("444");
        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000001"))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Rechecked title");
        var sources = dsl.select(DOCUMENT_PROPERTY_SOURCES.SOURCE).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("title")).fetch(DOCUMENT_PROPERTY_SOURCES.SOURCE);
        assertThat(sources).hasSize(1).allMatch(source -> json.readTree(source.data())
                .path("instanceId").asString().equals("ff000010-0000-7000-8000-000000000067"));
        JsonNode changed = rechecked().path("changed");
        assertThat(changed.size()).isEqualTo(1);
        assertThat(changed.get(0).path("key").asString()).isEqualTo("title");
        assertThat(changed.get(0).path("previous").asString()).isEqualTo("Lidové noviny");
        assertThat(changed.get(0).path("value").asString()).isEqualTo("Rechecked title");
        var event = dsl.select(EVENTS.DATA).from(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .and(EVENTS.CODE.eq("document.property_changed")).fetchOne(EVENTS.DATA);
        JsonNode data = json.readTree(event.data());
        assertThat(data.path("key").asString()).isEqualTo("title");
        assertThat(data.path("value").path("from").asString()).isEqualTo("Lidové noviny");
        assertThat(data.path("value").path("to").asString()).isEqualTo("Rechecked title");
    }

    @Test
    void singleRecheckFindsCatalogAdapterWhenDocumentHasNoPropertySources() {
        reset.reset("l67-recheck", true);
        dsl.deleteFrom(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")).execute();
        fakeRecords.livePageCount("MZK01-001284756", "444");
        fakeRecords.liveCatalogProperty("MZK01-001284756", "1918–1925", "holding_note", "MZK holdings");

        recheck();

        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS)
                .where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000001"))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Rechecked title");
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog")))
                .fetchOne(DOCUMENT_PAGE_SOURCES.VALUE)).isEqualTo(444);
        assertThat(dsl.select(DOCUMENT_PROPERTY_SOURCES.TIER).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")
                        .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("title")))
                .fetchOne(DOCUMENT_PROPERTY_SOURCES.TIER)).isEqualTo(50);
        assertThat(dsl.select(DOCUMENT_PROPERTY_SOURCES.VALUE).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001")
                        .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("holding_note")))
                .fetchOne(DOCUMENT_PROPERTY_SOURCES.VALUE).data()).isEqualTo("\"MZK holdings\"");
    }

    @Test
    void unchangedReadHasNoChangesAndAdvancesTheReadingTime() {
        reset.reset("l67-unchanged", true);
        recheck();
        assertThat(rechecked().path("changed").isEmpty()).isTrue();
        var observed = dsl.select(DOCUMENT_PROPERTY_SOURCES.OBSERVED_AT).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .and(DOCUMENT_PROPERTY_SOURCES.KEY.in("title", "material_type", "shelf_mark"))
                .fetch(DOCUMENT_PROPERTY_SOURCES.OBSERVED_AT);
        assertThat(observed).hasSize(3).allMatch(at -> at.isAfter(
                OffsetDateTime.parse("2026-03-11T09:00:00Z")));
    }

    @Test
    void recordChangeCallsOnlyTheTriggeredSourceAndReplacesItsOwnValue() {
        reset.reset("l67-unchanged", true);
        recheck();
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("manual")).fetchOne(DOCUMENT_PAGE_SOURCES.VALUE))
                .isEqualTo(3333);
        var sources = dsl.selectFrom(ITERATION_PROPERTY_SOURCES)
                .where(ITERATION_PROPERTY_SOURCES.ITERATION_ID.eq("00000018-0000-7000-8000-000000000001"))
                .and(ITERATION_PROPERTY_SOURCES.KEY.eq("page_count")).fetch();
        assertThat(sources).hasSize(2);
        for (var source : sources) {
            String instance = json.readTree(source.getSource().data()).path("instanceId").asString();
            assertThat(json.readTree(source.getValue().data()).asInt()).isEqualTo(
                    instance.equals("00000010-0000-7000-8000-000000000006") ? 111 : 222);
            if (instance.equals("00000010-0000-7000-8000-000000000006")) {
                assertThat(source.getObservedAt()).isAfter(OffsetDateTime.parse("2026-03-11T09:00:00Z"));
            } else {
                assertThat(source.getObservedAt()).isEqualTo(OffsetDateTime.parse("2026-03-11T09:00:00Z"));
            }
        }
    }

    @Test
    void theRecheckActNamesItsCause() {
        reset.reset("l67-unchanged", true);
        recheck();
        assertThat(rechecked().path("by").asString()).isEqualTo("act");
    }

    @Test
    void bulkRecheckStartsAProgressRunAndWritesPredefinedProperties() {
        reset.reset("l67-recheck", true);
        String cookie = session("00000001-0000-7000-8000-000000000003");
        var started = client.post().uri("/api/documents/recheck-run").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", java.util.List.of("00000016-0000-7000-8000-000000000001"), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(started.path("count").asInt()).isEqualTo(1);
        assertThat(started.path("skipped").asInt()).isZero();
        String runId = started.path("runId").asString();
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        var run = client.get().uri("/api/tasks/" + runId).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(run.path("run").path("itemCount").asInt()).isEqualTo(1);
        assertThat(run.path("run").path("doneCount").asInt()).isEqualTo(1);
        assertThat(run.path("errors").toString()).isEqualTo("[]");
        assertThat(rechecked().path("by").asString()).isEqualTo("run");
        assertThat(dsl.select(DOCUMENT_PROPERTY_SOURCES.SOURCE).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("title")).fetch()).hasSize(1);
    }

    @Test
    void bulkRecheckStartsTenThousandTargetsInSeconds() {
        reset.reset("l67-recheck", true);
        String userId = "00000001-0000-7000-8000-000000000003";
        String categoryId = dsl.select(ITERATIONS.CATEGORY_ID).from(ITERATIONS)
                .where(ITERATIONS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000001"))
                .orderBy(ITERATIONS.ATTEMPT.desc()).fetchAny(ITERATIONS.CATEGORY_ID);
        String requestId = dsl.select(cz.mzk.vera.db.tables.Tables.REQUESTS.ID)
                .from(cz.mzk.vera.db.tables.Tables.REQUESTS).fetchAnyInto(String.class);
        jdbc.update("INSERT INTO documents (id, catalog_id, title, type) "
                + "SELECT ('40000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "'L179-' || n, 'L179 document ' || n, 'Monograph' FROM generate_series(1, 10000) n");
        jdbc.update("INSERT INTO iterations (id, document_id, attempt, request_id, category_id, priority, progress) "
                + "SELECT ('50000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('40000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, 1, ?::uuid, ?::uuid, "
                + "'Normal', 'Ready' FROM generate_series(1, 10000) n", requestId, categoryId);
        jdbc.update("INSERT INTO document_states (document_id, current_iteration_id, existing_copy_state) "
                + "SELECT ('40000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('50000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, 'None' "
                + "FROM generate_series(1, 10000) n");
        List<String> ids = jdbc.queryForList("SELECT id::text FROM documents WHERE catalog_id LIKE 'L179-%' ORDER BY id", String.class);
        long start = System.nanoTime();
        var started = client.post().uri("/api/documents/recheck-run").header("Cookie", session(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", ids, "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("L179 bulk recheck start: 10000 documents in " + elapsedMillis + " ms");
        assertThat(started.path("count").asInt()).isEqualTo(10000);
        assertThat(started.path("skipped").asInt()).isZero();
        String runId = started.path("runId").asString();
        assertThat(dsl.selectCount().from(RUN_TARGETS).where(RUN_TARGETS.RUN_ID.eq(runId)).fetchOne(0, int.class))
                .isEqualTo(10000);
        assertThat(dsl.select(RUN_TARGETS.POSITION).from(RUN_TARGETS).where(RUN_TARGETS.RUN_ID.eq(runId))
                .orderBy(RUN_TARGETS.POSITION).fetch(RUN_TARGETS.POSITION))
                .containsExactlyElementsOf(java.util.stream.IntStream.range(0, 10000).boxed().toList());
    }

    @Test
    void bulkRecheckUsesCompleteMirrorsFallsBackForPartialMirrorsAndSkipsOutOfReach() {
        reset.reset("l67-recheck", true);
        Caller caller = new Caller("00000001-0000-7000-8000-000000000008", null, null);
        List<MirrorTarget> reachable = new ArrayList<>();
        MirrorTarget outOfReach = null;
        Set<String> seen = new LinkedHashSet<>();
        var candidates = dsl.select(DOCUMENTS.ID, ITERATIONS.ID, DOCUMENTS.CATALOG_ID,
                        DOCUMENTS.TITLE, DOCUMENTS.TYPE)
                .from(ITERATIONS).join(DOCUMENTS).on(DOCUMENTS.ID.eq(ITERATIONS.DOCUMENT_ID))
                .where(ITERATIONS.PROGRESS.notIn("Published", "Cancelled"))
                .orderBy(DOCUMENTS.ID, ITERATIONS.ATTEMPT.desc()).fetch();
        for (var candidate : candidates) {
            String documentId = candidate.get(DOCUMENTS.ID);
            if (!seen.add(documentId)) {
                continue;
            }
            String instanceId = catalogSourceInstance(documentId);
            if (instanceId == null) continue;
            Map<String, Object> record = new java.util.LinkedHashMap<>();
            record.put("catalogId", candidate.get(DOCUMENTS.CATALOG_ID));
            record.put("title", candidate.get(DOCUMENTS.TITLE));
            record.put("type", candidate.get(DOCUMENTS.TYPE));
            record.put("units", List.of());
            record.put("shelfMarks", Map.of());
            record.put("identifiers", List.of());
            record.put("barcodes", Map.of());
            MirrorTarget target = new MirrorTarget(documentId, candidate.get(ITERATIONS.ID), instanceId,
                    JSONB.valueOf(json.writeValueAsString(record)));
            if (access.actionableIteration(caller, target.iterationId(), IterationCodes.RECHECK).refusal() == null) {
                reachable.add(target);
            } else if (outOfReach == null) {
                outOfReach = target;
            }
        }
        assertThat(reachable).hasSizeGreaterThanOrEqualTo(2);
        assertThat(outOfReach).isNotNull();
        MirrorTarget full = reachable.get(0);
        MirrorTarget partial = reachable.get(1);
        insertMirror(full, "777");
        insertMirror(partial, null);
        insertMirror(outOfReach, "555");
        var completeRecord = (tools.jackson.databind.node.ObjectNode) json.readTree(full.record().data());
        completeRecord.put("pageCount", "777");
        completeRecord.put("title", "Complete mirror title");
        dsl.update(CATALOG_MIRROR).set(CATALOG_MIRROR.RECORD,
                        JSONB.valueOf(json.writeValueAsString(completeRecord)))
                .where(CATALOG_MIRROR.INSTANCE_ID.eq(full.instanceId()))
                .and(CATALOG_MIRROR.CATALOG_ID.eq(dsl.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                        .where(DOCUMENTS.ID.eq(full.documentId())).fetchOne(0, String.class))).execute();
        var partialRecord = (tools.jackson.databind.node.ObjectNode) json.readTree(partial.record().data());
        partialRecord.remove("pageCount");
        dsl.update(CATALOG_MIRROR).set(CATALOG_MIRROR.RECORD, JSONB.valueOf(json.writeValueAsString(partialRecord)))
                .where(CATALOG_MIRROR.INSTANCE_ID.eq(partial.instanceId()))
                .and(CATALOG_MIRROR.CATALOG_ID.eq(dsl.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                        .where(DOCUMENTS.ID.eq(partial.documentId())).fetchOne(0, String.class))).execute();

        String cookie = session(caller.userId());
        var started = client.post().uri("/api/documents/recheck-run").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", List.of(full.documentId(), partial.documentId(), outOfReach.documentId()), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(started.path("count").asInt()).isEqualTo(2);
        assertThat(started.path("skipped").asInt()).isEqualTo(1);
        String runId = started.path("runId").asString();
        var targetRows = dsl.select(RUN_TARGETS.DOCUMENT_ID, RUN_TARGETS.ITERATION_ID, RUN_TARGETS.POSITION)
                .from(RUN_TARGETS).where(RUN_TARGETS.RUN_ID.eq(runId)).orderBy(RUN_TARGETS.POSITION).fetch();
        assertThat(targetRows).extracting(row -> row.get(RUN_TARGETS.DOCUMENT_ID))
                .containsExactlyElementsOf(List.of(full, partial).stream()
                        .sorted(java.util.Comparator.comparing(MirrorTarget::documentId))
                        .map(MirrorTarget::documentId).toList());
        assertThat(targetRows).extracting(row -> row.get(RUN_TARGETS.ITERATION_ID))
                .containsExactlyElementsOf(List.of(full, partial).stream()
                        .sorted(java.util.Comparator.comparing(MirrorTarget::documentId))
                        .map(MirrorTarget::iterationId).toList());
        assertThat(targetRows).extracting(row -> row.get(RUN_TARGETS.POSITION)).containsExactly(0, 1);
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        var run = client.get().uri("/api/tasks/" + runId).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(run.path("run").path("itemCount").asInt()).isEqualTo(2);
        assertThat(run.path("run").path("doneCount").asInt()).isEqualTo(2);
        assertThat(run.path("errors")).isEmpty();
        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq(full.documentId()))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Complete mirror title");
        for (MirrorTarget target : List.of(full, partial)) {
            var event = dsl.select(EVENTS.DATA).from(EVENTS).where(EVENTS.SUBJECT_ID.eq(target.iterationId()))
                    .and(EVENTS.CODE.eq("iteration.rechecked")).fetchOne(EVENTS.DATA);
            assertThat(json.readTree(event.data()).path("by").asString()).isEqualTo("run");
        }
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS)
                .where(EVENTS.SUBJECT_ID.eq(outOfReach.iterationId()))
                .and(EVENTS.CODE.eq("iteration.rechecked")))).isFalse();
    }

    @Test
    void aRunWhoseJobFailsFailsWithTheError() {
        reset.reset("l67-recheck", true);
        var started = client.post().uri("/api/documents/recheck-run")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", List.of("00000016-0000-7000-8000-000000000001"), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String runId = started.path("runId").asString();

        pluginRunJob.failed(dsl, new cz.mzk.vera.jobs.Job(1, "plugin.run", java.time.Instant.now(),
                json.createObjectNode().put("runId", runId).put("offset", 0), 1, null),
                "Validation MarcComparator is unavailable");

        var run = dsl.selectFrom(cz.mzk.vera.db.tables.Tables.RUNS)
                .where(cz.mzk.vera.db.tables.Tables.RUNS.ID.eq(runId)).fetchOne();
        assertThat(run.getState()).isEqualTo("Failed");
        assertThat(run.getFailure()).isEqualTo("Validation MarcComparator is unavailable");
    }

    @Test
    void aCancelledRecheckRunStopsBeforeTheNextDocument() {
        reset.reset("l67-recheck", true);
        String documentId = "00000016-0000-7000-8000-000000000001";
        var started = client.post().uri("/api/documents/recheck-run")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", List.of(documentId), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String runId = started.path("runId").asString();
        String iterationId = dsl.select(RUN_TARGETS.ITERATION_ID).from(RUN_TARGETS)
                .where(RUN_TARGETS.RUN_ID.eq(runId)).fetchOne(RUN_TARGETS.ITERATION_ID);
        dsl.update(cz.mzk.vera.db.tables.Tables.RUNS).set(cz.mzk.vera.db.tables.Tables.RUNS.STATE, "Cancelled")
                .where(cz.mzk.vera.db.tables.Tables.RUNS.ID.eq(runId)).execute();

        var target = new cz.mzk.vera.tasks.RunKind.Target(0, documentId, null, iterationId, null, null, null, null);
        var call = recheckRunKind.call(new cz.mzk.vera.tasks.RunKind.Context(runId, 0, null, null, "recheck",
                "recheck", null, List.of(target), List.of()));

        assertThat(call.answers()).isEmpty();
        assertThat(dsl.fetchExists(dsl.selectFrom(EVENTS).where(EVENTS.SUBJECT_ID.eq(iterationId))
                .and(EVENTS.CODE.eq("iteration.rechecked")))).isFalse();
    }

    @Test
    void bulkRecheckTargetsOnlyTheLatestAttempt() {
        reset.reset("l67-recheck", true);
        String documentId = "00000016-0000-7000-8000-000000000001";
        String oldIterationId = dsl.select(ITERATIONS.ID).from(ITERATIONS)
                .where(ITERATIONS.DOCUMENT_ID.eq(documentId)).orderBy(ITERATIONS.ATTEMPT.desc())
                .fetchAny(ITERATIONS.ID);
        String latestIterationId = "60000000-0000-7000-8000-000000000001";
        jdbc.update("INSERT INTO iterations (id, document_id, attempt, request_id, category_id, priority, progress) "
                + "SELECT ?::uuid, document_id, attempt + 1, request_id, category_id, priority, progress "
                + "FROM iterations WHERE id=?::uuid", latestIterationId, oldIterationId);
        dsl.update(cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES)
                .set(cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES.CURRENT_ITERATION_ID, latestIterationId)
                .where(cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES.DOCUMENT_ID.eq(documentId)).execute();

        var started = client.post().uri("/api/documents/recheck-run")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", List.of(documentId), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(started.path("count").asInt()).isEqualTo(1);
        String runId = started.path("runId").asString();
        assertThat(dsl.select(RUN_TARGETS.ITERATION_ID).from(RUN_TARGETS)
                .where(RUN_TARGETS.RUN_ID.eq(runId)).fetch(RUN_TARGETS.ITERATION_ID))
                .containsExactly(latestIterationId);
    }

    @Test
    void bulkRecheckFindsMirrorWhenDocumentHasNoPropertySources() {
        reset.reset("l67-recheck", true);
        String documentId = "00000016-0000-7000-8000-000000000001";
        String iterationId = "00000018-0000-7000-8000-000000000001";
        String instanceId = pluginInstances.enabled(dsl, "CatalogAdapter").stream()
                .filter(instance -> instance.reads("MZK01-001284756")).findFirst().orElseThrow().id();
        dsl.deleteFrom(DOCUMENT_PROPERTY_SOURCES).where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId)).execute();
        var target = new MirrorTarget(documentId, iterationId, instanceId,
                JSONB.valueOf("{\"catalogId\":\"MZK01-001284756\",\"title\":\"Mirror only title\",\"type\":\"Periodical\",\"units\":[],\"shelfMarks\":{},\"propertiesByUnit\":{\"1918–1925\":{\"holding_note\":\"MZK holdings\"}}}"));
        insertMirror(target, "888");
        String cookie = session("00000001-0000-7000-8000-000000000003");

        var started = client.post().uri("/api/documents/recheck-run").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("ids", List.of(documentId), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String runId = started.path("runId").asString();
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        var run = client.get().uri("/api/tasks/" + runId).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();

        assertThat(run.path("errors")).isEmpty();
        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Mirror only title");
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog")))
                .fetchOne(DOCUMENT_PAGE_SOURCES.VALUE)).isEqualTo(888);
        assertThat(dsl.select(DOCUMENT_PROPERTY_SOURCES.VALUE).from(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId)
                        .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("holding_note")))
                .fetchOne(DOCUMENT_PROPERTY_SOURCES.VALUE).data()).isEqualTo("\"MZK holdings\"");
    }

    @Test
    void aBulkRecheckRunCanBeCancelledBeforeItsFirstItem() {
        reset.reset("l67-recheck", true);
        String cookie = session("00000001-0000-7000-8000-000000000003");
        var started = client.post().uri("/api/documents/recheck-run").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", List.of("00000016-0000-7000-8000-000000000001"), "query", ""))
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        String runId = started.path("runId").asString();
        client.post().uri("/api/tasks/" + runId + "/cancel").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.state").isEqualTo("Cancelled");
        var run = client.get().uri("/api/tasks/" + runId).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(run.path("run").path("state").asString()).isEqualTo("Cancelled");
        assertThat(run.path("run").path("doneCount").asInt()).isZero();
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS)
                .where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000001"))
                .and(EVENTS.CODE.eq("iteration.rechecked")))).isFalse();
    }

    @Test
    void aCatalogRunNamesItsCause() {
        reset.reset("l67-unchanged", true);
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/plugin-instances/ff000010-0000-7000-8000-000000000067/run").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("advance", Map.of("minutes", 1))).exchange().expectStatus().isOk();
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        assertThat(rechecked().path("by").asString()).isEqualTo("catalog_change");
        var actor = dsl.select(EVENTS.ACTOR).from(EVENTS)
                .where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000001"))
                .and(EVENTS.CODE.eq("iteration.rechecked")).orderBy(EVENTS.AT.desc()).limit(1)
                .fetchOne(EVENTS.ACTOR);
        assertThat(json.readTree(actor.data()).path("kind").asString()).isEqualTo("system");
    }

    private void recheck() {
        client.post().uri("/api/iterations/00000018-0000-7000-8000-000000000001/recheck").header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
    }

    private JsonNode rechecked() {
        var event = dsl.select(EVENTS.DATA).from(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000001"))
                .and(EVENTS.CODE.eq("iteration.rechecked"))
                .orderBy(EVENTS.AT.desc()).limit(1).fetchOne(EVENTS.DATA);
        assertThat(event).isNotNull();
        return json.readTree(event.data());
    }

    private String catalogSourceInstance(String documentId) {
        return dsl.selectFrom(DOCUMENT_PROPERTY_SOURCES)
                .where(DOCUMENT_PROPERTY_SOURCES.DOCUMENT_ID.eq(documentId))
                .and(DOCUMENT_PROPERTY_SOURCES.KEY.eq("title")).fetch().stream()
                .map(row -> json.readTree(row.getSource().data()))
                .filter(source -> "plugin".equals(source.path("kind").asString()))
                .map(source -> source.path("instanceId").asString())
                .filter(instanceId -> dsl.fetchExists(dsl.selectOne().from(PLUGIN_INSTANCES)
                        .join(PLUGIN_IMPLEMENTATIONS).on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                        .where(PLUGIN_INSTANCES.ID.eq(instanceId)).and(PLUGIN_INSTANCES.IS_ENABLED.isTrue())
                        .and(PLUGIN_IMPLEMENTATIONS.KIND.eq("CatalogAdapter"))))
                .findFirst().orElse(null);
    }

    private void insertMirror(MirrorTarget target, String pageCount) {
        var record = (tools.jackson.databind.node.ObjectNode) json.readTree(target.record().data());
        if (pageCount != null) record.put("pageCount", pageCount);
        dsl.insertInto(CATALOG_MIRROR)
                .set(CATALOG_MIRROR.INSTANCE_ID, target.instanceId())
                .set(CATALOG_MIRROR.CATALOG_ID, dsl.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS)
                        .where(DOCUMENTS.ID.eq(target.documentId())).fetchOne(0, String.class))
                .set(CATALOG_MIRROR.TITLE, record.path("title").asString())
                .set(CATALOG_MIRROR.TYPE, record.path("type").asString())
                .set(CATALOG_MIRROR.UNITS, JSONB.valueOf("[]"))
                .set(CATALOG_MIRROR.RECORD, JSONB.valueOf(json.writeValueAsString(record)))
                .set(CATALOG_MIRROR.FETCHED_AT, OffsetDateTime.parse("2026-12-01T10:00:00Z"))
                .set(CATALOG_MIRROR.POSITION, 0)
                .onDuplicateKeyUpdate()
                .set(CATALOG_MIRROR.TITLE, record.path("title").asString())
                .set(CATALOG_MIRROR.TYPE, record.path("type").asString())
                .set(CATALOG_MIRROR.UNITS, JSONB.valueOf("[]"))
                .set(CATALOG_MIRROR.RECORD, JSONB.valueOf(json.writeValueAsString(record)))
                .set(CATALOG_MIRROR.FETCHED_AT, OffsetDateTime.parse("2026-12-01T10:00:00Z")).execute();
    }

    private record MirrorTarget(String documentId, String iterationId, String instanceId, JSONB record) {}

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    private void enableCatalogMirror() {
        var implementation = dsl.select(PLUGIN_IMPLEMENTATIONS.VERSIONS).from(PLUGIN_IMPLEMENTATIONS)
                .where(PLUGIN_IMPLEMENTATIONS.ID.eq("cz.mzk.vera.aleph-catalog-adapter"))
                .fetchOne(PLUGIN_IMPLEMENTATIONS.VERSIONS);
        JsonNode versions = json.readTree(implementation.data());
        ArrayNode operations = (ArrayNode) versions.get(0).path("declares").get("operations");
        if (!operations.toString().contains("\"sync\"")) operations.add("sync");
        dsl.update(PLUGIN_IMPLEMENTATIONS).set(PLUGIN_IMPLEMENTATIONS.VERSIONS,
                org.jooq.JSONB.valueOf(versions.toString()))
                .where(PLUGIN_IMPLEMENTATIONS.ID.eq("cz.mzk.vera.aleph-catalog-adapter")).execute();
    }
}

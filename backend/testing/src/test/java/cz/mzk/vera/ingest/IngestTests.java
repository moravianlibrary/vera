package cz.mzk.vera.ingest;

import static cz.mzk.vera.db.tables.Tables.DOCUMENT_REGISTRY_RECORDS;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_KEYS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_DEFECTS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_PROPERTY_SOURCES;
import static cz.mzk.vera.db.tables.Tables.JOBS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_CURSORS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.documents.PluginAnswerWrites;
import cz.mzk.vera.plugin.registry.LookupAnswer;
import cz.mzk.vera.testing.fakes.FakeIngest;
import cz.mzk.vera.testing.fakes.FakeRecords;
import cz.mzk.vera.testing.seeds.SeedReader;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

// LC-ITER-ingest; B5; STAT-defect-key; STAT-gates.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class IngestTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService reset;
    @Autowired
    private DSLContext dsl;
    @Autowired
    private IngestQueue ingestQueue;
    @Autowired
    private FakeIngest fakeIngest;
    @Autowired
    private FakeRecords fakeRecords;
    @Autowired
    private SeedReader seeds;
    @Autowired
    private JsonMapper json;
    @Autowired private PluginAnswerWrites answerWrites;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void approvingASeededRequestQueuesAndRunsIngest() throws Exception {
        Map<String, Object> approval = new java.util.LinkedHashMap<>();
        approval.put("categoryId", "00000005-0000-7000-8000-000000000021");
        approval.put("priority", "Normal");
        approval.put("rescanNote", null);
        post("/api/requests/00000016-0000-7000-8000-000000000020/approve", "00000001-0000-7000-8000-000000000008", approval, 200);
        String iterationId = dsl.select(ITERATIONS.ID).from(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000020"))
                .fetchOne(ITERATIONS.ID);
        assertThat(dsl.fetchCount(JOBS, JOBS.KIND.eq("ingest").and(JOBS.STATE.eq("due")))).isEqualTo(1);
        runJobs();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId))
                .fetchOne(ITERATIONS.PROGRESS)).withFailMessage("ingest error: %s",
                        dsl.select(ITERATIONS.INGEST_FAILURE_ERROR).from(ITERATIONS)
                                .where(ITERATIONS.ID.eq(iterationId)).fetchOne(ITERATIONS.INGEST_FAILURE_ERROR))
                .isEqualTo("Ready");
        assertThat(dsl.fetchCount(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq(iterationId))).isZero();
        assertThat(dsl.fetchCount(DOCUMENT_REGISTRY_RECORDS,
                DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000020"))).isGreaterThan(0);
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq(iterationId)
                .and(EVENTS.CODE.eq("iteration.ingested"))))).isTrue();
    }

    @Test
    void registryAnswersUseDeclaredRawStatesAndTheInstanceName() {
        reset.reset("l67-unchanged", true);
        var registry = dsl.select(PLUGIN_INSTANCES.ID, PLUGIN_INSTANCES.NAME,
                        PLUGIN_INSTANCES.IMPLEMENTATION_ID, PLUGIN_INSTANCES.VERSION,
                        PLUGIN_IMPLEMENTATIONS.VERSIONS)
                .from(PLUGIN_INSTANCES)
                .join(PLUGIN_IMPLEMENTATIONS).on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                .where(PLUGIN_IMPLEMENTATIONS.KIND.eq("Registry"))
                .and(PLUGIN_INSTANCES.IS_ENABLED.isTrue()).fetch().getFirst();
        JsonNode versions = json.readTree(registry.get(PLUGIN_IMPLEMENTATIONS.VERSIONS).data());
        var declarations = (tools.jackson.databind.node.ObjectNode) versions.get(0).path("declares");
        ArrayNode rawStates = json.createArrayNode();
        for (String[] state : List.of(new String[] {"plánováno", "Planned"},
                new String[] {"zpracování", "InProgress"}, new String[] {"dokončeno", "Digitized"},
                new String[] {"(absent)", "NotFound"})) {
            rawStates.addObject().put("raw", state[0]).put("state", state[1]).put("isExistingCopy", true);
        }
        declarations.set("rawStates", rawStates);
        dsl.update(PLUGIN_IMPLEMENTATIONS).set(PLUGIN_IMPLEMENTATIONS.VERSIONS,
                        org.jooq.JSONB.valueOf(versions.toString()))
                .where(PLUGIN_IMPLEMENTATIONS.ID.eq(registry.get(PLUGIN_INSTANCES.IMPLEMENTATION_ID))).execute();
        String documentId = "00000016-0000-7000-8000-000000000001";
        String instanceId = registry.get(PLUGIN_INSTANCES.ID);
        String instanceName = registry.get(PLUGIN_INSTANCES.NAME);
        dsl.transaction(configuration -> answerWrites.registry(org.jooq.impl.DSL.using(configuration),
                documentId, instanceId, instanceName, new LookupAnswer(List.of(
                new LookupAnswer.RegistryRecord("plánováno", null),
                new LookupAnswer.RegistryRecord("zpracování", null),
                new LookupAnswer.RegistryRecord("dokončeno", "https://example.test/done"),
                new LookupAnswer.RegistryRecord("(absent)", null),
                new LookupAnswer.RegistryRecord("future-state", null)))));

        var records = dsl.select(DOCUMENT_REGISTRY_RECORDS.REGISTRY, DOCUMENT_REGISTRY_RECORDS.STATE,
                        DOCUMENT_REGISTRY_RECORDS.RAW_STATE)
                .from(DOCUMENT_REGISTRY_RECORDS).where(DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq(documentId))
                .and(DOCUMENT_REGISTRY_RECORDS.REGISTRY.eq(instanceName))
                .orderBy(DOCUMENT_REGISTRY_RECORDS.POSITION).fetch();
        assertThat(records).extracting(row -> row.get(DOCUMENT_REGISTRY_RECORDS.STATE))
                .containsExactly("Planned", "InProgress", "Digitized", "NotFound", "Unmapped");
        assertThat(records).extracting(row -> row.get(DOCUMENT_REGISTRY_RECORDS.REGISTRY))
                .containsOnly(instanceName);
    }

    @Test
    void ingestSkipsAPropertySourceWithoutOnIngest() throws Exception {
        submitNew("l67-ingest");
        runJobs();
        String iterationId = iterationFor("MZK03-000778120");
        assertThat(dsl.fetchCount(ITERATION_PROPERTY_SOURCES,
                ITERATION_PROPERTY_SOURCES.ITERATION_ID.eq(iterationId)
                        .and(ITERATION_PROPERTY_SOURCES.KEY.eq("page_count")))).isZero();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId))
                .fetchOne(ITERATIONS.PROGRESS)).isNotEqualTo("IngestFailed");
        assertThat(dsl.select(CATALOG_MIRROR.field("source", String.class)).from(CATALOG_MIRROR)
                .where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120"))
                .fetchOne(CATALOG_MIRROR.field("source", String.class))).isNull();
    }

    @Test
    void ingestReadsLiveWithoutAMirrorAndRefreshesStaleMirrorFields() throws Exception {
        submitNew("l67-ingest");
        enableCatalogMirror();
        fakeRecords.livePageCount("MZK03-000778120", "77");
        String documentId = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq("MZK03-000778120")).fetchOne(DOCUMENTS.ID);
        String cursor = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.OPERATION.eq("sync")).fetchOne(PLUGIN_CURSORS.CURSOR);
        dsl.deleteFrom(CATALOG_MIRROR_KEYS).where(CATALOG_MIRROR_KEYS.CATALOG_ID.eq("MZK03-000778120")).execute();
        dsl.deleteFrom(CATALOG_MIRROR).where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120")).execute();
        runJobs();
        assertThat(dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.OPERATION.eq("sync")).fetchOne(PLUGIN_CURSORS.CURSOR)).isEqualTo(cursor);
        var created = dsl.select(CATALOG_MIRROR.TITLE, CATALOG_MIRROR.RECORD,
                CATALOG_MIRROR.field("source", String.class), CATALOG_MIRROR.field("source_format", String.class))
                .from(CATALOG_MIRROR).where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120")).fetchOne();
        assertThat(created).isNotNull();
        assertThat(created.get(CATALOG_MIRROR.field("source", String.class))).isEqualTo("fake:MZK03-000778120");
        assertThat(created.get(CATALOG_MIRROR.field("source_format", String.class))).isEqualTo("fake");
        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Live catalog title");
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog")))
                .fetchOne(DOCUMENT_PAGE_SOURCES.VALUE)).isEqualTo(77);

        submitNew("l67-ingest");
        enableCatalogMirror();
        fakeRecords.livePageCount("MZK03-000778120", "77");
        documentId = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq("MZK03-000778120")).fetchOne(DOCUMENTS.ID);
        dsl.update(CATALOG_MIRROR).set(CATALOG_MIRROR.TITLE, "Stale title")
                .where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120")).execute();
        dsl.update(CATALOG_MIRROR).set(CATALOG_MIRROR.RECORD,
                org.jooq.JSONB.valueOf("{\"title\":\"Stale title\",\"pageCount\":\"1\"}"))
                .where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120")).execute();
        dsl.update(DOCUMENTS).set(DOCUMENTS.TITLE, "Stale document title")
                .where(DOCUMENTS.ID.eq(documentId)).execute();
        cursor = dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.OPERATION.eq("sync")).fetchOne(PLUGIN_CURSORS.CURSOR);
        runJobs();
        assertThat(dsl.select(PLUGIN_CURSORS.CURSOR).from(PLUGIN_CURSORS)
                .where(PLUGIN_CURSORS.OPERATION.eq("sync")).fetchOne(PLUGIN_CURSORS.CURSOR)).isEqualTo(cursor);
        assertThat(dsl.select(CATALOG_MIRROR.TITLE).from(CATALOG_MIRROR)
                .where(CATALOG_MIRROR.CATALOG_ID.eq("MZK03-000778120")).fetchOne(CATALOG_MIRROR.TITLE))
                .isEqualTo("Live catalog title");
        assertThat(dsl.select(DOCUMENTS.TITLE).from(DOCUMENTS).where(DOCUMENTS.ID.eq(documentId))
                .fetchOne(DOCUMENTS.TITLE)).isEqualTo("Live catalog title");
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentId)
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog")))
                .fetchOne(DOCUMENT_PAGE_SOURCES.VALUE)).isEqualTo(77);
    }

    @Test
    void refusedApprovalQueuesNoIngestJob() {
        int before = dsl.fetchCount(JOBS, JOBS.KIND.eq("ingest"));
        Map<String, Object> approval = new java.util.LinkedHashMap<>();
        approval.put("categoryId", "00000005-0000-7000-8000-000000000021");
        approval.put("priority", "Normal");
        approval.put("rescanNote", null);
        post("/api/requests/00000016-0000-7000-8000-000000000022/approve", "00000001-0000-7000-8000-000000000008", approval, 403);
        assertThat(dsl.fetchCount(JOBS, JOBS.KIND.eq("ingest"))).isEqualTo(before);
    }

    @Test
    void approveNowWithoutAnIngestEntryHasNoFindingsAndBecomesReady() throws Exception {
        submitNew("base");
        runJobs();
        String iterationId = iterationFor("MZK03-000778120");
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId))
                .fetchOne(ITERATIONS.PROGRESS)).isEqualTo("Ready");
        assertThat(dsl.fetchCount(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq(iterationId))).isZero();
    }

    @Test
    void approveNowUsesTheCatalogsIngestEntry() throws Exception {
        submitNew("bk4h-ingest-answer");
        runJobs();
        String iterationId = iterationFor("MZK03-000778120");
        assertThat(dsl.fetchExists(dsl.selectOne().from(ITERATION_DEFECTS)
                .where(ITERATION_DEFECTS.ITERATION_ID.eq(iterationId))
                .and(ITERATION_DEFECTS.KEY.eq("00000010-0000-7000-8000-000000000009:R88:title")))).isTrue();
        assertThat(dsl.fetchExists(dsl.selectOne().from(ITERATION_PROPERTY_SOURCES)
                .where(ITERATION_PROPERTY_SOURCES.ITERATION_ID.eq(iterationId)
                        .and(ITERATION_PROPERTY_SOURCES.KEY.eq("page_count"))))).isTrue();
        assertThat(dsl.fetchExists(dsl.selectOne().from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq(documentFor(iterationId))
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("catalog"))
                        .and(DOCUMENT_PAGE_SOURCES.VALUE.eq(23))))).isTrue();
        OffsetDateTime firstSeen = OffsetDateTime.parse("2020-01-01T00:00:00Z");
        dsl.update(ITERATION_DEFECTS).set(ITERATION_DEFECTS.FIRST_SEEN_AT, firstSeen)
                .where(ITERATION_DEFECTS.ITERATION_ID.eq(iterationId)).execute();
        dsl.update(ITERATIONS).set(ITERATIONS.PROGRESS, "Enqueued").where(ITERATIONS.ID.eq(iterationId)).execute();
        ingestQueue.queue(dsl, iterationId);
        runJobs();
        assertThat(dsl.select(ITERATION_DEFECTS.FIRST_SEEN_AT).from(ITERATION_DEFECTS)
                .where(ITERATION_DEFECTS.ITERATION_ID.eq(iterationId)
                        .and(ITERATION_DEFECTS.KEY.eq("00000010-0000-7000-8000-000000000009:R88:title")))
                .fetchOne(ITERATION_DEFECTS.FIRST_SEEN_AT)).isEqualTo(firstSeen);
    }

    @ParameterizedTest
    @CsvSource({
        "unavailable,bk4h-ingest-unavailable",
        "timeout,bk4h-ingest-timeout",
        "malformed,bk4h-ingest-malformed"
    })
    void failedPluginCallsKeepTheirErrorAndCanBeRetried(String fault, String seed) throws Exception {
        reset.reset(seed, true);
        approveD20();
        String iterationId = dsl.select(ITERATIONS.ID).from(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000020"))
                .fetchOne(ITERATIONS.ID);
        int defectsBefore = dsl.fetchCount(ITERATION_DEFECTS,
                ITERATION_DEFECTS.ITERATION_ID.eq(iterationId));
        int registryBefore = dsl.fetchCount(DOCUMENT_REGISTRY_RECORDS,
                DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000020"));
        runJobs();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId))
                .fetchOne(ITERATIONS.PROGRESS)).isEqualTo("IngestFailed");
        assertThat(dsl.select(ITERATIONS.INGEST_FAILURE_ERROR).from(ITERATIONS)
                .where(ITERATIONS.ID.eq(iterationId)).fetchOne(ITERATIONS.INGEST_FAILURE_ERROR))
                .as("fault: %s", fault).contains("Kramerius");
        assertThat(dsl.fetchCount(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq(iterationId)))
                .isEqualTo(defectsBefore);
        assertThat(dsl.fetchCount(DOCUMENT_REGISTRY_RECORDS,
                DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000020"))).isEqualTo(registryBefore);
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq(iterationId)
                .and(EVENTS.CODE.eq("iteration.ingest_failed"))))).isTrue();
        fakeIngest.reset(seeds.read("base"));
        dsl.update(ITERATIONS).set(ITERATIONS.PROGRESS, "Enqueued").where(ITERATIONS.ID.eq(iterationId)).execute();
        ingestQueue.queue(dsl, iterationId);
        runJobs();
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq(iterationId)
                .and(EVENTS.CODE.eq("iteration.ingested"))))).isTrue();
    }

    @Test
    void staleAttemptDoesNotWriteIngestResults() {
        var iteration = dsl.selectFrom(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000025")).fetchOne();
        dsl.update(ITERATIONS).set(ITERATIONS.PROGRESS, "Ready").where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000025")).execute();
        int defects = dsl.fetchCount(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq("00000018-0000-7000-8000-000000000025"));
        int records = dsl.fetchCount(DOCUMENT_REGISTRY_RECORDS,
                DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq(iteration.getDocumentId()));
        ingestQueue.queue(dsl, "00000018-0000-7000-8000-000000000025");
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        assertThat(dsl.fetchCount(ITERATION_DEFECTS, ITERATION_DEFECTS.ITERATION_ID.eq("00000018-0000-7000-8000-000000000025")))
                .isEqualTo(defects);
        assertThat(dsl.fetchCount(DOCUMENT_REGISTRY_RECORDS,
                DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.eq(iteration.getDocumentId()))).isEqualTo(records);
    }

    private void runJobs() throws Exception {
        String response = client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        JsonNode report = json.readTree(response);
        assertThat(report.path("failed").asInt()).isZero();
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

    private void submitNew(String seed) {
        reset.reset(seed, true);
        Map<String, Object> item = new java.util.LinkedHashMap<>();
        item.put("type", "catalogId");
        item.put("value", "MZK03-000778120");
        item.put("unit", null);
        item.put("reason", null);
        Map<String, Object> draft = new java.util.LinkedHashMap<>();
        draft.put("items", java.util.List.of(item));
        draft.put("reason", null);
        draft.put("projectId", null);
        draft.put("batchName", null);
        draft.put("approval", Map.of("categoryId", "00000005-0000-7000-8000-000000000021", "priority", "Normal"));
        draft.put("entrySourceId", null);
        client.post().uri("/api/proposals").contentType(MediaType.APPLICATION_JSON)
                .header("Cookie", session("00000001-0000-7000-8000-000000000008")).body(draft).exchange().expectStatus().isCreated();
    }

    private void approveD20() {
        Map<String, Object> approval = new java.util.LinkedHashMap<>();
        approval.put("categoryId", "00000005-0000-7000-8000-000000000021");
        approval.put("priority", "Normal");
        approval.put("rescanNote", null);
        post("/api/requests/00000016-0000-7000-8000-000000000020/approve", "00000001-0000-7000-8000-000000000008", approval, 200);
    }

    private String iterationFor(String catalogId) {
        String documentId = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq(catalogId)).fetchOne(DOCUMENTS.ID);
        return dsl.select(ITERATIONS.ID).from(ITERATIONS).where(ITERATIONS.DOCUMENT_ID.eq(documentId))
                .fetchOne(ITERATIONS.ID);
    }

    private String documentFor(String iterationId) {
        return dsl.select(ITERATIONS.DOCUMENT_ID).from(ITERATIONS).where(ITERATIONS.ID.eq(iterationId))
                .fetchOne(ITERATIONS.DOCUMENT_ID);
    }

    private void post(String path, String userId, Object body, int status) {
        client.post().uri(URI.create(path)).contentType(MediaType.APPLICATION_JSON)
                .header("Cookie", session(userId)).body(body).exchange().expectStatus().isEqualTo(status);
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

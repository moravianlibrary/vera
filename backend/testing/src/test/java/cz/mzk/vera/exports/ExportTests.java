package cz.mzk.vera.exports;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.jobs.JobRunner;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// EXPORT-documents: start document exports from the same scoped selection as Documents.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ExportTests {
    private static final String PROFILE = "00000010-0000-7000-8000-000000000099";
    private static final String IMPLEMENTATION = "cz.mzk.vera.test-export-profile";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;
    @Autowired private DSLContext dsl;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JobRunner runner;
    private final ObjectMapper mapper = new ObjectMapper();
    private String adminCookie;
    private String readerCookie;

    @BeforeEach
    void resetBase() {
        reset.reset("base", true);
        dsl.insertInto(PLUGIN_IMPLEMENTATIONS)
                .set(PLUGIN_IMPLEMENTATIONS.ID, IMPLEMENTATION)
                .set(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID, IMPLEMENTATION)
                .set(PLUGIN_IMPLEMENTATIONS.NAME, "TestExportProfile")
                .set(PLUGIN_IMPLEMENTATIONS.KIND, "ExportProfile")
                .set(PLUGIN_IMPLEMENTATIONS.POSITION, 99)
                .set(PLUGIN_IMPLEMENTATIONS.VERSIONS, JSONB.valueOf("""
                        [{"version":"1.0.0","contractVersion":"1.0","declares":{"exportRecords":["documents","requests","validations","tasks","listMembers"]}}]
                        """))
                .execute();
        dsl.insertInto(PLUGIN_INSTANCES)
                .set(PLUGIN_INSTANCES.ID, PROFILE)
                .set(PLUGIN_INSTANCES.NAME, "Test document export")
                .set(PLUGIN_INSTANCES.NAMES, JSONB.valueOf("{\"en\":\"Test document export\",\"cs\":\"Testovací export\"}"))
                .set(PLUGIN_INSTANCES.IMPLEMENTATION_ID, IMPLEMENTATION)
                .set(PLUGIN_INSTANCES.CONFIGURATION, JSONB.valueOf(
                        "{\"records\":\"documents\",\"columns\":\"document.title->Title\\niteration.priority->Priority\","
                                + "\"sortBy\":\"\"}"))
                .set(PLUGIN_INSTANCES.SETTINGS, (JSONB) null)
                .set(PLUGIN_INSTANCES.TRIGGERS, JSONB.valueOf("[]"))
                .set(PLUGIN_INSTANCES.IS_ENABLED, true)
                .set(PLUGIN_INSTANCES.IS_DELETED, false)
                .set(PLUGIN_INSTANCES.CREATED_AT, java.time.OffsetDateTime.parse("2026-06-25T08:40:00Z"))
                .set(PLUGIN_INSTANCES.POSITION, 99)
                .execute();
        jdbc.update("INSERT INTO role_grants(role_id,position,permission) "
                + "SELECT 'reader', coalesce(max(position)+1,0), 'task.read_own' FROM role_grants WHERE role_id='reader'");
        adminCookie = session("00000001-0000-7000-8000-000000000003");
        readerCookie = session("00000001-0000-7000-8000-000000000005");
    }

    @Test
    void startsAnExportForSelectedDocumentIdsAndDownloadsItsFile() throws Exception {
        List<String> ids = documentIds(adminCookie, 2);
        JsonNode run = start(adminCookie, Map.of("kind", "documents", "ids", ids));
        assertThat(run.path("state").asString()).isEqualTo("Running");
        assertThat(run.path("what").path("kind").asString()).isEqualTo("export");
        assertThat(run.path("what").path("names").path("cs").asString()).isEqualTo("Testovací export");
        assertThat(run.path("trigger").path("from").path("entry").asString()).isEqualTo("documents");
        assertThat(run.path("itemCount").asInt()).isEqualTo(2);

        runner.runDue();
        JsonNode detail = get("/api/tasks/" + run.path("id").asString(), adminCookie);
        assertThat(detail.path("run").path("state").asString()).isEqualTo("Done");
        JsonNode file = detail.path("files").get(0);
        byte[] bytes = client.get().uri("/api/tasks/" + run.path("id").asString() + "/files/"
                        + file.path("id").asString()).header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(byte[].class).returnResult().getResponseBody();
        assertThat(new String(bytes, StandardCharsets.UTF_8)).contains("\"Title\",\"Priority\"");
    }

    @Test
    void appliesColumnHeadingsAndSortsByTheSelectedField() throws Exception {
        jdbc.update("UPDATE plugin_instances SET configuration=?::jsonb WHERE id=?",
                "{\"records\":\"documents\",\"columns\":\"document.catalogId->\\ndocument.title->Title\","
                        + "\"sortBy\":\"document.catalogId\"}", PROFILE);
        List<String> ids = documentIds(adminCookie, 2);
        JsonNode run = start(adminCookie, Map.of("kind", "documents", "ids", ids));
        runner.runDue();
        JsonNode detail = get("/api/tasks/" + run.path("id").asString(), adminCookie);
        JsonNode file = detail.path("files").get(0);
        byte[] bytes = client.get().uri("/api/tasks/" + run.path("id").asString() + "/files/"
                        + file.path("id").asString()).header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(byte[].class).returnResult().getResponseBody();
        String[] rows = new String(bytes, StandardCharsets.UTF_8).replace("\uFEFF", "").strip().split("\\R");
        assertThat(rows[0]).isEqualTo("\"ID katalogu\",\"Title\"");
        assertThat(List.of(rows).subList(1, rows.length)).isSorted();
    }

    @Test
    void exportsBarcodeUnitsAndUnambiguousMirroredBarcodes() throws Exception {
        String id = documentIds(adminCookie, 1).getFirst();
        jdbc.update("UPDATE plugin_instances SET configuration=?::jsonb WHERE id=?",
                "{\"records\":\"documents\",\"columns\":\"document.barcode->Barcode\\ndocument.unit->Volume\",\"sortBy\":\"\"}", PROFILE);
        jdbc.update("UPDATE documents SET unit_type='barcode',unit_value='BARCODE-123' WHERE id=?", id);
        assertThat(exportCsv(id)).contains("\"BARCODE-123\",\"BARCODE-123\"");

        String catalogId = "MZK03-000112877";
        String instanceId = jdbc.queryForObject(
                "SELECT instance_id FROM catalog_mirror WHERE catalog_id=? ORDER BY instance_id LIMIT 1",
                String.class, catalogId);
        jdbc.update("UPDATE documents SET catalog_id=?,unit_type='volume-name',unit_value='1939' WHERE id=?",
                catalogId, id);
        jdbc.update("INSERT INTO catalog_mirror_keys(instance_id,catalog_id,kind,value,normalized,unit,position) "
                        + "VALUES (?,?,'barcode','MIRROR-1939','mirror-1939','1939',99)",
                instanceId, catalogId);
        assertThat(exportCsv(id)).contains("\"MIRROR-1939\",\"1939\"");
        jdbc.update("INSERT INTO catalog_mirror_keys(instance_id,catalog_id,kind,value,normalized,unit,position) "
                        + "VALUES (?,?,'barcode','MIRROR-1939-ALT','mirror-1939-alt','1939',100)",
                instanceId, catalogId);
        assertThat(exportCsv(id)).contains("\"\",\"1939\"");

        jdbc.update("UPDATE documents SET unit_value='missing-volume' WHERE id=?", id);
        assertThat(exportCsv(id)).contains("\"\",\"missing-volume\"");
    }

    private String exportCsv(String id) throws Exception {
        JsonNode run = start(adminCookie, Map.of("kind", "documents", "ids", List.of(id)));
        runner.runDue();
        JsonNode detail = get("/api/tasks/" + run.path("id").asString(), adminCookie);
        JsonNode file = detail.path("files").get(0);
        byte[] bytes = client.get().uri("/api/tasks/" + run.path("id").asString() + "/files/"
                        + file.path("id").asString()).header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(byte[].class).returnResult().getResponseBody();
        return new String(bytes, StandardCharsets.UTF_8).replace("\uFEFF", "");
    }

    @Test
    void resolvesAFilterThroughTheDocumentsView() throws Exception {
        JsonNode documents = get("/api/documents?progress=Ready&limit=10", adminCookie);
        JsonNode run = start(adminCookie, Map.of("kind", "documents", "query", "progress=Ready"));
        assertThat(run.path("itemCount").asInt()).isEqualTo(documents.path("total").asInt());
    }

    @Test
    void leavesStaffFieldsEmptyForAReader() throws Exception {
        String id = documentIds(readerCookie, 1).getFirst();
        JsonNode run = start(readerCookie, Map.of("kind", "documents", "ids", List.of(id)));
        runner.runDue();
        JsonNode detail = get("/api/tasks/" + run.path("id").asString(), readerCookie);
        assertThat(detail.path("run").path("note").asString()).contains("iteration.priority");
        JsonNode file = detail.path("files").get(0);
        byte[] bytes = client.get().uri("/api/tasks/" + run.path("id").asString() + "/files/"
                        + file.path("id").asString()).header("Cookie", readerCookie)
                .exchange().expectStatus().isOk().expectBody(byte[].class).returnResult().getResponseBody();
        assertThat(new String(bytes, StandardCharsets.UTF_8)).contains(",\"\"");
    }

    @Test
    void refusesAnExportOverTheHeldRoleLimit() throws Exception {
        jdbc.update("UPDATE roles SET export_row_limit=1");
        List<String> ids = documentIds(adminCookie, 2);
        client.post().uri("/api/exports").header("Cookie", adminCookie).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("profileId", PROFILE, "source", Map.of("kind", "documents", "ids", ids)))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("export.too_large");
    }

    @Test
    void refusesAProfileThatDoesNotDeclareDocuments() {
        jdbc.update("UPDATE plugin_implementations SET versions=jsonb_set(versions, '{0,declares,exportRecords}', '[\"tasks\"]') WHERE id=?",
                IMPLEMENTATION);
        client.post().uri("/api/exports").header("Cookie", adminCookie).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("profileId", PROFILE, "source", Map.of("kind", "documents")))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("export.profile_kind");
    }

    // EXPORT-records: VERA's settings on the instance narrow what its package declares.
    @Test
    void refusesARecordItsSettingsDoNotOffer() throws Exception {
        jdbc.update("UPDATE plugin_instances SET settings='{\"kind\":\"ExportProfile\",\"records\":[\"listMembers\"]}' WHERE id=?",
                PROFILE);
        client.post().uri("/api/exports").header("Cookie", adminCookie).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("profileId", PROFILE, "source", Map.of("kind", "documents")))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("export.profile_kind");
        JsonNode profile = null;
        for (JsonNode summary : get("/api/plugin-instances", adminCookie)) {
            if (PROFILE.equals(summary.path("id").asString())) profile = summary;
        }
        assertThat(profile).isNotNull();
        assertThat(profile.path("exportRecords").toString()).isEqualTo("[\"listMembers\"]");
    }

    @Test
    void startsExportsForRequestsValidationsTasksAndListMembers() throws Exception {
        JsonNode requestPage = get("/api/requests?limit=10", adminCookie);
        String documentId = requestPage.path("items").get(0).path("record").path("document").path("id").asString();
        assertThat(start(adminCookie, Map.of("kind", "requests", "ids", List.of(documentId)))
                .path("itemCount").asInt()).isEqualTo(1);

        JsonNode validationPage = get("/api/validations?limit=10", adminCookie);
        String iterationId = validationPage.path("items").get(0).path("iteration").path("id").asString();
        assertThat(start(adminCookie, Map.of("kind", "validations", "ids", List.of(iterationId)))
                .path("itemCount").asInt()).isEqualTo(1);

        JsonNode tasksPage = get("/api/tasks", adminCookie);
        String runId = tasksPage.path("finished").get(0).path("id").asString();
        assertThat(start(adminCookie, Map.of("kind", "tasks", "ids", List.of(runId)))
                .path("itemCount").asInt()).isEqualTo(1);

        JsonNode listPage = get("/api/lists", adminCookie);
        String listId = null;
        JsonNode listDetail = null;
        for (JsonNode list : listPage) {
            JsonNode detail = get("/api/digitization-lists/" + list.path("id").asString(), adminCookie);
            if (detail.path("members").size() > 0) {
                listId = list.path("id").asString();
                listDetail = detail;
                break;
            }
        }
        assertThat(listId).isNotNull();
        assertThat(listDetail).isNotNull();
        int memberCount = listDetail.path("members").size();
        assertThat(memberCount).isPositive();
        assertThat(start(adminCookie, Map.of("kind", "list", "listId", listId))
                .path("itemCount").asInt()).isEqualTo(memberCount);
    }

    private JsonNode start(String cookie, Map<String, Object> source) throws Exception {
        String response = client.post().uri("/api/exports").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("profileId", PROFILE, "source", source))
                .exchange().expectStatus().isAccepted().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(response);
    }

    private List<String> documentIds(String cookie, int count) throws Exception {
        JsonNode page = get("/api/documents?limit=10", cookie);
        return java.util.stream.StreamSupport.stream(page.path("items").spliterator(), false)
                .limit(count).map(item -> item.path("document").path("id").asString()).toList();
    }

    private JsonNode get(String path, String cookie) throws Exception {
        String body = client.get().uri(URI.create(path)).header("Cookie", cookie).exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(body);
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

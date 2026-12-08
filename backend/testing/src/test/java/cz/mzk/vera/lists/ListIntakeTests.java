package cz.mzk.vera.lists;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.documents.DocumentQueries;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.jooq.DSLContext;
import org.jooq.ExecuteContext;
import org.jooq.ExecuteListener;
import org.jooq.ExecuteListenerProvider;
import org.jooq.impl.DefaultExecuteListenerProvider;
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

// LC-LIST-pool: assess intake with the same current-attempt eligibility as the pool.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ListIntakeTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DSLContext dsl;
    @Autowired private DocumentQueries documents;
    @Autowired private ListIntakeQueries intakeQueries;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void loadBase() { reset.reset("base", true); }

    @Test
    void assessesIdsAndDocumentsFiltersAndGroupsExclusions() throws Exception {
        String cookie = session();
        JsonNode pool = get("/api/digitization-lists/pool?limit=200", cookie);
        String gate = document("i.progress = 'Ready' AND i.list_id IS NULL AND i.cancellation_cause IS NULL");
        jdbc.update("UPDATE iteration_states SET is_restricted = true WHERE iteration_id = "
                + "(SELECT current_iteration_id FROM document_states WHERE document_id = ?)", gate);
        String ready = null;
        for (JsonNode item : pool.path("items")) {
            String candidate = item.path("document").path("id").asString();
            if (!gate.equals(candidate)) { ready = candidate; break; }
        }
        assertThat(ready).isNotNull();
        String notReady = document("i.progress <> 'Ready' AND i.list_id IS NULL AND i.cancellation_cause IS NULL");
        String onThis = document("i.list_id = '00000015-0000-7000-8000-000002026014'");
        String onAnother = document("i.list_id = '00000015-0000-7000-8000-000002026015'");
        JsonNode answer = intake(cookie, "00000015-0000-7000-8000-000002026014", Map.of(
                "kind", "ids", "documentIds", List.of(ready, notReady, gate, onThis, onAnother)));
        assertThat(answer.path("total").asInt()).isEqualTo(5);
        assertThat(answer.path("takeable").asInt()).isEqualTo(1);
        assertThat(answer.path("takeableIterationIds").size()).isEqualTo(1);
        assertThat(reasonCount(answer, "not_ready")).isEqualTo(1);
        assertThat(reasonCount(answer, "gate")).isEqualTo(1);
        assertThat(reasonCount(answer, "on_this_list")).isEqualTo(1);
        assertThat(reasonCount(answer, "on_another_list")).isEqualTo(1);

        JsonNode documents = get("/api/documents?progress=Ready&limit=200", cookie);
        JsonNode filtered = intake(cookie, null, Map.of("kind", "filter", "query", "progress=Ready"));
        assertThat(filtered.path("total").asInt()).isEqualTo(documents.path("total").asInt());
    }

    @Test
    void reportsLimitAndOmitsTakeableIdsWhenOverLimit() throws Exception {
        jdbc.update("UPDATE roles SET list_item_limit = 1 WHERE id = 'dig-curator'");
        String cookie = session();
        JsonNode pool = get("/api/digitization-lists/pool?limit=2", cookie);
        List<String> ids = List.of(
                pool.path("items").get(0).path("document").path("id").asString(),
                pool.path("items").get(1).path("document").path("id").asString());
        JsonNode answer = intake(cookie, null, Map.of("kind", "ids", "documentIds", ids));
        assertThat(answer.path("limit").asInt()).isEqualTo(1);
        assertThat(answer.path("overLimit").asBoolean()).isTrue();
        assertThat(answer.path("takeable").asInt()).isEqualTo(2);
        assertThat(answer.path("takeableIterationIds")).isEmpty();
    }

    @Test
    void refusesIntakeIntoDoneList() throws Exception {
        String cookie = session();
        var response = client.post().uri("/api/digitization-lists/intake")
                .header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("listId", "00000015-0000-7000-8000-000002026012",
                        "selection", Map.of("kind", "filter", "query", ""))).exchange();
        response.expectStatus().isEqualTo(409);
        assertThat(response.expectBody(String.class).returnResult().getResponseBody()).contains("list.done");
    }

    @Test
    void largeIntakesAndExportsUseFewerThanFiftyQueries() throws Exception {
        List<String> ids = insertReadyDocuments(2000);
        String userId = "00000001-0000-7000-8000-000000000002";
        AtomicInteger queries = new AtomicInteger();
        ExecuteListener listener = new ExecuteListener() {
            @Override
            public void executeStart(ExecuteContext context) {
                queries.incrementAndGet();
            }
        };
        ExecuteListenerProvider[] original = dsl.configuration().executeListenerProviders();
        ExecuteListenerProvider[] instrumented = Arrays.copyOf(original, original.length + 1);
        instrumented[original.length] = new DefaultExecuteListenerProvider(listener);
        try {
            dsl.configuration().set(instrumented);
            ListIntakeQueries.IntakeResult byFilter = intakeQueries.intake(userId,
                    new ListIntakeQueries.IntakeRequest(null,
                            new ListIntakeQueries.IntakeSelection("filter", List.of()),
                            Map.of("progress", "Ready")));
            assertThat(queries.get()).isLessThan(50);
            assertThat((Integer) byFilter.body().get("total")).isGreaterThanOrEqualTo(2000);

            queries.set(0);
            ListIntakeQueries.IntakeResult byIds = intakeQueries.intake(userId,
                    new ListIntakeQueries.IntakeRequest(null,
                            new ListIntakeQueries.IntakeSelection("ids", ids), Map.of()));
            assertThat(queries.get()).isLessThan(50);
            assertThat(byIds.body().get("total")).isEqualTo(2000);

            queries.set(0);
            List<String> exportIds = documents.resolveExportIds(ids, Map.of(),
                    userId);
            List<Map<String, Object>> records = documents.exportRecords(exportIds,
                    userId);
            assertThat(queries.get()).isLessThan(50);
            assertThat(records).hasSize(2000);
        } finally {
            dsl.configuration().set(original);
        }
    }

    private List<String> insertReadyDocuments(int count) {
        jdbc.update("INSERT INTO documents (id, catalog_id, title, type) "
                + "SELECT ('10000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "'L128-' || n, 'L128 volume ' || n, 'Monograph' FROM generate_series(1, ?) n", count);
        jdbc.update("INSERT INTO requests (id, document_id, requester_id, at, batch_id, decision) "
                + "SELECT ('20000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('10000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "'00000001-0000-7000-8000-000000000002', now(), "
                + "(SELECT id FROM batches ORDER BY id LIMIT 1), 'Approved' FROM generate_series(1, ?) n", count);
        jdbc.update("INSERT INTO iterations (id, document_id, attempt, request_id, category_id, priority, progress) "
                + "SELECT ('30000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('10000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, 1, "
                + "('20000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "(SELECT id FROM categories ORDER BY id LIMIT 1), 'Normal', 'Ready' "
                + "FROM generate_series(1, ?) n", count);
        jdbc.update("INSERT INTO document_states (document_id, current_iteration_id, existing_copy_state) "
                + "SELECT ('10000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('30000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, 'None' "
                + "FROM generate_series(1, ?) n", count);
        jdbc.update("INSERT INTO iteration_states (iteration_id, document_id, status, validation, is_restricted) "
                + "SELECT ('30000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "('10000000-0000-7000-8000-' || lpad(n::text, 12, '0'))::uuid, "
                + "'Ready', 'NotRequired', false FROM generate_series(1, ?) n", count);
        return jdbc.queryForList("SELECT id FROM documents WHERE catalog_id LIKE 'L128-%' ORDER BY catalog_id", String.class);
    }

    private JsonNode intake(String cookie, String listId, Map<String, Object> selection) throws Exception {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("listId", listId);
        body.put("selection", selection);
        String text = client.post().uri("/api/digitization-lists/intake").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(text);
    }

    private int reasonCount(JsonNode answer, String reason) {
        for (JsonNode entry : answer.path("notTaken")) {
            if (reason.equals(entry.path("reason").asString())) return entry.path("count").asInt();
        }
        return 0;
    }

    private String document(String condition) {
        return jdbc.queryForObject("SELECT d.id FROM documents d JOIN document_states ds ON ds.document_id=d.id "
                + "JOIN iterations i ON i.id=ds.current_iteration_id JOIN iteration_states s ON s.iteration_id=i.id "
                + "WHERE " + condition + " LIMIT 1", String.class);
    }

    private String session() {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", "00000001-0000-7000-8000-000000000002"))
                .exchange().expectStatus().isOk().expectBody().returnResult().getResponseHeaders()
                .getFirst("Set-Cookie").split(";", 2)[0];
    }

    private JsonNode get(String path, String cookie) throws Exception {
        String body = client.get().uri(URI.create(path)).header("Cookie", cookie).exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(body);
    }
}

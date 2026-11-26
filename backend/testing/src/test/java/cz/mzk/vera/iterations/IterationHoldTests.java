package cz.mzk.vera.iterations;

import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATIONS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_DEFECTS;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.util.Map;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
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

// ACT-cancel; ACT-resume; ACT-overrule; ACT-page-count; ACT-recheck.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class IterationHoldTests {
    @Container
    @ServiceConnection
    static final org.testcontainers.postgresql.PostgreSQLContainer POSTGRES =
            new org.testcontainers.postgresql.PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;
    @Autowired private DSLContext dsl;

    @BeforeEach
    void loadBase() { reset.reset("base", true); }

    @Test
    void entersPageCountClearsPagesAndWritesPageCountEvent() throws Exception {
        var response = post("/api/iterations/00000018-0000-7000-8000-000000000011/page-count", "00000001-0000-7000-8000-000000000008", Map.of("pages", 312), 200);
        assertThat(response.path("clearedKeys").toString()).contains("00000010-0000-7000-8000-000000000009:R01:pages");
        assertThat(response.path("review").isNull()).isTrue();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000011"))
                .fetchOne(0, String.class)).isEqualTo("Ready");
        assertThat(dsl.select(DOCUMENT_PAGE_SOURCES.VALUE).from(DOCUMENT_PAGE_SOURCES)
                .where(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID.eq("00000016-0000-7000-8000-000000000011")
                        .and(DOCUMENT_PAGE_SOURCES.SOURCE.eq("manual")))
                .fetchOne(0, Integer.class)).isEqualTo(312);
        assertThat(dsl.selectCount().from(ITERATION_DEFECTS).where(ITERATION_DEFECTS.ITERATION_ID.eq("00000018-0000-7000-8000-000000000011"))
                .fetchOne(0, int.class)).isZero();
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000011")
                .and(EVENTS.CODE.eq("iteration.page_count_entered"))))).isTrue();
    }

    @Test
    void rechecksCatalogRepairsAndMovesEnqueuedToReadyWhenLastDefectClears() throws Exception {
        reset.reset("bk4h-recheck", true);
        var response = post("/api/iterations/00000018-0000-7000-8000-000000000010/recheck", "00000001-0000-7000-8000-000000000003", Map.of(), 200);
        assertThat(response.path("clearedKeys").toString()).contains("00000010-0000-7000-8000-000000000009:R03:245$a");
        assertThat(response.path("progress").asString()).isEqualTo("Ready");
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000010"))
                .fetchOne(0, String.class)).isEqualTo("Ready");
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000010")
                .and(EVENTS.CODE.eq("iteration.rechecked"))))).isTrue();
    }

    @Test
    void cancellationHoldsProgressAndClearsListThenResumeReturnsToPool() throws Exception {
        var cancelled = post("/api/iterations/00000018-0000-7000-8000-000000000025/cancel", "00000001-0000-7000-8000-000000000008",
                Map.of("publicText", "Not available now.", "internalText", "Scanner unavailable."), 200);
        assertThat(cancelled.path("askerCount").asInt()).isEqualTo(1);
        assertThat(dsl.select(ITERATIONS.CANCELLATION_CAUSE).from(ITERATIONS)
                .where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000025")).fetchOne(0, String.class)).isEqualTo("Decided");
        assertThat(dsl.select(ITERATIONS.LIST_ID).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000025"))
                .fetchOne(0, String.class)).isNull();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000025"))
                .fetchOne(0, String.class)).isEqualTo("Enqueued");
        var cancelledEvent = dsl.selectFrom(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000025")
                .and(EVENTS.CODE.eq("iteration.cancelled"))).fetchOne();
        assertThat(cancelledEvent.getData().data()).contains("Regional weeklies");
        post("/api/iterations/00000018-0000-7000-8000-000000000009/resume", "00000001-0000-7000-8000-000000000003", Map.of(), 200);
        assertThat(dsl.select(ITERATIONS.CANCELLATION_CAUSE).from(ITERATIONS)
                .where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000009")).fetchOne(0, String.class)).isNull();
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000009"))
                .fetchOne(0, String.class)).isEqualTo("Ready");
    }

    @Test
    void overrulesRestrictionAndKeepsScannedProgressFixed() throws Exception {
        var response = post("/api/iterations/00000018-0000-7000-8000-000000000014/overrule", "00000001-0000-7000-8000-000000000003", Map.of("note", "Rights cleared."), 200);
        assertThat(response.path("progress").asString()).isEqualTo("Enqueued");
        assertThat(dsl.select(ITERATIONS.OVERRIDE_NOTE).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000014"))
                .fetchOne(0, String.class)).isEqualTo("Rights cleared.");
        assertThat(dsl.fetchExists(dsl.selectOne().from(EVENTS).where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000014")
                .and(EVENTS.CODE.eq("iteration.restriction_overruled"))))).isTrue();
    }

    @Test
    void eachActRequiresASessionAndRefusalsDoNotWrite() {
        int eventsBefore = dsl.selectCount().from(EVENTS).fetchOne(0, int.class);
        postNoSession("/api/iterations/00000018-0000-7000-8000-000000000011/page-count", Map.of("pages", 312));
        postNoSession("/api/iterations/00000018-0000-7000-8000-000000000011/recheck", Map.of());
        Map<String, Object> cancelBody = new java.util.LinkedHashMap<>();
        cancelBody.put("publicText", "Not available.");
        cancelBody.put("internalText", null);
        postNoSession("/api/iterations/00000018-0000-7000-8000-000000000025/cancel", cancelBody);
        postNoSession("/api/iterations/00000018-0000-7000-8000-000000000009/resume", Map.of());
        postNoSession("/api/iterations/00000018-0000-7000-8000-000000000014/overrule", Map.of("note", "Rights cleared."));
        assertThat(dsl.selectCount().from(EVENTS).fetchOne(0, int.class)).isEqualTo(eventsBefore);
    }

    @Test
    void refusesInvalidStatesWithoutChangingRowsOrEvents() throws Exception {
        int eventsBefore = dsl.selectCount().from(EVENTS).fetchOne(0, int.class);
        post("/api/iterations/00000018-0000-7000-8000-000000000009/cancel", "00000001-0000-7000-8000-000000000003",
                Map.of("publicText", "Not available.", "internalText", "Because."), 409);
        post("/api/iterations/00000018-0000-7000-8000-000000000011/overrule", "00000001-0000-7000-8000-000000000003", Map.of("note", "Rights."), 409);
        post("/api/iterations/00000018-0000-7000-8000-000000000011/resume", "00000001-0000-7000-8000-000000000003", Map.of(), 409);
        post("/api/iterations/00000018-0000-7000-8000-000000000012/page-count", "00000001-0000-7000-8000-000000000003", Map.of("pages", 312), 409);
        post("/api/iterations/00000018-0000-7000-8000-000000000012/page-count", "00000001-0000-7000-8000-000000000002", Map.of("pages", 312), 403);
        post("/api/iterations/00000018-0000-7000-8000-000000000011/page-count", "00000001-0000-7000-8000-000000000008", Map.of("pages", 0), 422);
        post("/api/iterations/00000018-0000-7000-8000-000000000000/recheck", "00000001-0000-7000-8000-000000000003", Map.of(), 409);
        assertThat(dsl.selectCount().from(EVENTS).fetchOne(0, int.class)).isEqualTo(eventsBefore);
    }

    @Test
    void recheckNeverMovesScannedProgressBackAndKeepsCancelledProgressHeld() throws Exception {
        var scanned = post("/api/iterations/00000018-0000-7000-8000-000000000012/recheck", "00000001-0000-7000-8000-000000000003", Map.of(), 200);
        assertThat(scanned.path("progress").asString()).isEqualTo("Digitized");
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000012"))
                .fetchOne(0, String.class)).isEqualTo("Digitized");
        var cancelled = post("/api/iterations/00000018-0000-7000-8000-000000000009/recheck", "00000001-0000-7000-8000-000000000003", Map.of(), 200);
        assertThat(cancelled.path("progress").asString()).isEqualTo("Ready");
        assertThat(dsl.select(ITERATIONS.PROGRESS).from(ITERATIONS).where(ITERATIONS.ID.eq("00000018-0000-7000-8000-000000000009"))
                .fetchOne(0, String.class)).isEqualTo("Ready");
    }

    private tools.jackson.databind.JsonNode post(String path, String user, Object body, int status)
            throws Exception {
        String cookie = session(user);
        String response = client.post().uri(URI.create(path)).contentType(MediaType.APPLICATION_JSON)
                .header("Cookie", cookie).body(body).exchange().expectStatus().isEqualTo(status)
                .expectBody(String.class).returnResult().getResponseBody();
        return response == null ? new tools.jackson.databind.ObjectMapper().nullNode()
                : new tools.jackson.databind.ObjectMapper().readTree(response);
    }

    private void postNoSession(String path, Object body) {
        client.post().uri(URI.create(path)).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().expectStatus().isUnauthorized();
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

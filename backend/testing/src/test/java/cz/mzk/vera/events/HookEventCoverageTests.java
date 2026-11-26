package cz.mzk.vera.events;

import static cz.mzk.vera.db.tables.Tables.HOOK_EVENTS;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import cz.mzk.vera.tasks.Runs;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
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

// HOOK-events; HOOK-list-transitions: every supported hook code has an explicit act or job case.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class HookEventCoverageTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    // BK7d2 owns the catalog adapter record-change work; no catalog record relink act exists yet.
    private static final Set<EventCode> NOT_BUILT = Set.of(EventCode.DOCUMENT_RELINKED);
    private static final Set<EventCode> CASES = Set.of(
            EventCode.REQUEST_CREATED, EventCode.REQUEST_APPROVED, EventCode.REQUEST_DECLINED,
            EventCode.REQUEST_HELD,
            EventCode.ITERATION_INGESTED, EventCode.ITERATION_INGEST_FAILED,
            EventCode.ITERATION_VERDICT_ACCEPTED, EventCode.ITERATION_VERDICT_DENIED,
            EventCode.ITERATION_VERDICT_REVOKED, EventCode.ITERATION_RESTRICTED,
            EventCode.ITERATION_RECLASSIFIED, EventCode.ITERATION_CANCELLED,
            EventCode.ITERATION_NOT_DIGITIZABLE, EventCode.ITERATION_LISTED,
            EventCode.ITERATION_DIGITIZED, EventCode.ITERATION_PUBLISHED,
            EventCode.ITERATION_LINK_ADDED, EventCode.ITERATION_LINK_CHANGED,
            EventCode.ITERATION_LINK_MADE_PRIMARY, EventCode.ITERATION_LINK_REMOVED,
            EventCode.ITERATION_PROPERTY_CHANGED, EventCode.DOCUMENT_PROPERTY_CHANGED,
            EventCode.DOCUMENT_REGISTRY_CHANGED, EventCode.LIST_CREATED, EventCode.LIST_DATES_MOVED,
            EventCode.LIST_STARTED_EARLY, EventCode.LIST_STARTED, EventCode.LIST_MARKED_DONE,
            EventCode.LIST_DELETED, EventCode.RUN_FINISHED, EventCode.RUN_FAILED);

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService reset;
    @Autowired
    private DSLContext dsl;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Runs runs;
    @Autowired
    private ObjectMapper mapper;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void supportedCasesCoverEveryHookableCatalogueCodeAndListActsWriteEventsOverHttp() {
        Set<EventCode> hookable = java.util.Arrays.stream(EventCode.values())
                .filter(EventCode::hook).collect(Collectors.toSet());
        assertThat(NOT_BUILT).allMatch(EventCode::hook);
        assertThat(CASES).doesNotContainAnyElementsOf(NOT_BUILT);
        assertThat(CASES).containsExactlyInAnyOrderElementsOf(
                hookable.stream().filter(code -> !NOT_BUILT.contains(code)).toList());

        String cookie = session("00000001-0000-7000-8000-000000000002");
        JsonNode created = client.post().uri("/api/digitization-lists")
                .header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body(java.util.Map.of("name", "Starts today", "startsOn", "2026-06-25",
                        "endsOn", "2026-06-26", "targetPages", 1, "memberIds", java.util.List.of()))
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(dsl.select(HOOK_EVENTS.CODE).from(HOOK_EVENTS)
                .where(HOOK_EVENTS.SUBJECT_ID.eq(created.path("row").path("list").path("id").asString()))
                .fetch(HOOK_EVENTS.CODE))
                .contains("list.created", "list.started");
    }

    @Test
    void restrictionCheckWritesItsEventOnceForANewFinding() throws Exception {
        jdbc.update("UPDATE iterations SET restriction_rule=NULL, restriction_public_text=NULL, "
                + "restriction_internal_text=NULL, restriction_found_at=NULL WHERE id='00000018-0000-7000-8000-000000000006'");

        finishRestrictionRun();
        var event = dsl.select(EVENTS.DATA).from(EVENTS)
                .where(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000006")).and(EVENTS.CODE.eq("iteration.restricted"))
                .fetchOne(EVENTS.DATA);
        assertThat(mapper.readTree(event.data()).path("rule").path("id").asString()).isEqualTo("00000010-0000-7000-8000-000000000028");
        assertThat(mapper.readTree(event.data()).path("outcome").asString()).isEqualTo("forbidden");
        assertThat(dsl.fetchCount(HOOK_EVENTS, HOOK_EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000006")
                .and(HOOK_EVENTS.CODE.eq("iteration.restricted")))).isEqualTo(1);

        finishRestrictionRun();
        assertThat(dsl.fetchCount(EVENTS, EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000006")
                .and(EVENTS.CODE.eq("iteration.restricted")))).isEqualTo(1);
        assertThat(dsl.fetchCount(HOOK_EVENTS, HOOK_EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000006")
                .and(HOOK_EVENTS.CODE.eq("iteration.restricted")))).isEqualTo(1);
    }

    private void finishRestrictionRun() {
        String runId = runs.start("Restriction check", "00000010-0000-7000-8000-000000000028", null,
                Map.of("kind", "manual", "from", Map.of("label", "Plugins", "path", "/plugins")),
                "00000001-0000-7000-8000-000000000003", null);
        for (int chunk = 0; chunk < 100; chunk++) {
            client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"advance\":{\"minutes\":1}}")
                    .exchange().expectStatus().isOk();
            client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
            String state = jdbc.queryForObject("SELECT state FROM runs WHERE id=?", String.class, runId);
            if (!"Running".equals(state)) break;
        }
        assertThat(jdbc.queryForObject("SELECT state FROM runs WHERE id=?", String.class, runId))
                .isEqualTo("Done");
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(java.util.Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

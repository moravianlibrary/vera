package cz.mzk.vera.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_LINKS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_CURSORS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.RUNS;

import cz.mzk.vera.testing.Recorded;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.fakes.FakeRecords;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import cz.mzk.vera.tasks.Runs;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// TASK-read; TASK-retention; ACT-run-cancel.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class TasksTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService reset;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private Runs runs;
    @Autowired
    private FakeRecords fakeRecords;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void taskReadsMatchTheBaseTasksRecording() throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-tasks.json").toFile());
        for (JsonNode scenario : recording.path("scenarios")) {
            for (JsonNode call : scenario.path("calls")) {
                String method = call.path("method").asString();
                String path = call.path("path").asString();
                if (!method.equals("GET")) {
                    break;
                }
                if (!isTaskRead(path)) {
                    continue;
                }
                String cookie = session(call.path("as").asString());
                var response = client.get().uri(URI.create(path)).header("Cookie", cookie)
                        .exchange().expectBody(String.class).returnResult();
                assertThat(response.getStatus().value()).as(scenario.path("name").asString() + " " + path)
                        .isEqualTo(call.path("status").asInt());
                if (call.has("text")) {
                    assertThat(response.getResponseBody()).as(path).isEqualTo(call.path("text").asString());
                } else {
                    JsonNode actual = mapper.readTree(response.getResponseBody());
                    if (call.path("status").asInt() == 200) {
                        assertJson(Recorded.resolve(call.path("body"), actual), actual, path);
                    } else if (call.path("body").has("detail")) {
                        assertThat(actual.path("detail").asString()).as(path)
                                .isEqualTo(call.path("body").path("detail").asString());
                    }
                }
            }
        }
    }

    @Test
    void indexSupportsEachFilterFacetAndAnInclusiveDayRange() throws Exception {
        JsonNode running = get("/api/tasks?state=Running", "00000001-0000-7000-8000-000000000003");
        assertThat(running.path("running").size()).isEqualTo(2);
        assertThat(get("/api/tasks?trigger=schedule", "00000001-0000-7000-8000-000000000003").path("facets").path("triggers").toString())
                .contains("schedule");
        assertThat(get("/api/tasks?plugin=00000010-0000-7000-8000-000000000004", "00000001-0000-7000-8000-000000000003").path("facets").path("instanceIds").toString())
                .contains("00000010-0000-7000-8000-000000000004");
        assertThat(get("/api/tasks?by=00000001-0000-7000-8000-000000000008", "00000001-0000-7000-8000-000000000003").path("facets").path("startedBy").toString())
                .contains("00000001-0000-7000-8000-000000000008");
        JsonNode day = get("/api/tasks?started=2026-06-25..2026-06-25", "00000001-0000-7000-8000-000000000003");
        assertThat(day.path("running").size() + day.path("finished").size()).isEqualTo(6);
        assertThat(get("/api/tasks?q=Kramerius", "00000001-0000-7000-8000-000000000003").path("finished").toString()).contains("Kramerius");
        JsonNode own = get("/api/tasks", "00000001-0000-7000-8000-000000000008");
        assertThat(own.path("visibleCount").asInt()).isEqualTo(2);
        assertThat(own.path("running").get(0).path("id").asString()).isEqualTo("00000013-0000-7000-8000-000000009915");
        assertThat(own.path("schedules").isNull()).isTrue();
        JsonNode ownByMe = get("/api/tasks?by=me", "00000001-0000-7000-8000-000000000008");
        assertThat(ownByMe.path("running").size() + ownByMe.path("finished").size()).isEqualTo(2);
        assertThat(ownByMe.path("running").toString() + ownByMe.path("finished").toString())
                .contains("00000001-0000-7000-8000-000000000008");
        JsonNode adminByMe = get("/api/tasks?by=me", "00000001-0000-7000-8000-000000000003");
        assertThat(adminByMe.path("running").toString() + adminByMe.path("finished").toString())
                .contains("00000001-0000-7000-8000-000000000003")
                .doesNotContain("00000001-0000-7000-8000-000000000008");
    }

    @Test
    void seededRunningAndFinishedRunDetailsAndLogsAreStored() throws Exception {
        JsonNode running = get("/api/tasks/00000013-0000-7000-8000-000000009916", "00000001-0000-7000-8000-000000000003");
        assertThat(running.path("run").path("doneCount").asInt()).isEqualTo(88);
        assertThat(running.path("items").size()).isEqualTo(6);
        JsonNode runningLog = running.path("log");
        assertThat(runningLog.get(runningLog.size() - 1).path("text").asString()).isEqualTo("… running");
        JsonNode finished = get("/api/tasks/00000013-0000-7000-8000-000000009905", "00000001-0000-7000-8000-000000000003");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM run_targets WHERE run_id='00000013-0000-7000-8000-000000009905'", Integer.class))
                .isEqualTo(9);
        assertThat(finished.path("errors").size()).isEqualTo(3);
        JsonNode finishedLog = finished.path("log");
        assertThat(finishedLog.get(finishedLog.size() - 1).path("text").asString())
                .isEqualTo("finished — done with errors");
        JsonNode skipped = get("/api/tasks/00000013-0000-7000-8000-000000009914", "00000001-0000-7000-8000-000000000003");
        assertThat(skipped.path("log").size()).isEqualTo(2);
        assertThat(skipped.path("log").get(1).path("text").asString())
                .startsWith("skipped — ");
        String text = client.get().uri("/api/tasks/00000013-0000-7000-8000-000000009916/log").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(text).contains("T-9916 started", "… running");
    }

    @Test
    void itemsCsvStreamsAllItemsOrOnlyErrorsAndUsesTaskReadPermission() throws Exception {
        String runId = "00000013-0000-7000-8000-000000009905";
        jdbc.update("DELETE FROM run_items WHERE run_id=?", runId);
        jdbc.update("DELETE FROM run_targets WHERE run_id=?", runId);
        jdbc.update("DELETE FROM run_errors WHERE run_id=?", runId);
        List<String> documents = jdbc.queryForList("SELECT id FROM documents ORDER BY id LIMIT 10", String.class);
        assertThat(documents).hasSize(10);
        for (int i = 0; i < documents.size(); i++) {
            String iteration = jdbc.query("SELECT id FROM iterations WHERE document_id=? ORDER BY attempt DESC LIMIT 1",
                    rs -> rs.next() ? rs.getString(1) : null, documents.get(i));
            jdbc.update("INSERT INTO run_targets(run_id, position, document_id, iteration_id) VALUES (?, ?, ?, ?)",
                    runId, i, documents.get(i), iteration);
            if (i < 10) {
                jdbc.update("INSERT INTO run_errors(run_id, iteration_id, message, at_item, position) VALUES (?, ?, ?, ?, ?)",
                        runId, iteration, "Test error " + i, i == 8 ? 1 : i + 1, i);
            }
        }
        jdbc.update("UPDATE runs SET done_count=10 WHERE id=?", runId);
        byte[] all = client.get().uri("/api/tasks/" + runId + "/items.csv")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Accept-Language", "en")
                .exchange().expectStatus().isOk().expectHeader().contentTypeCompatibleWith("text/csv")
                .expectHeader().valueEquals("Content-Disposition", "attachment; filename=\"T-9905-items.csv\"")
                .expectBody(byte[].class).returnResult().getResponseBody();
        String csv = new String(all, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(all).startsWith((byte) 0xef, (byte) 0xbb, (byte) 0xbf);
        assertThat(csv.lines()).hasSize(11);
        assertThat(csv).contains("Catalog ID", "Outcome", "/documents/");

        String errors = client.get().uri("/api/tasks/" + runId + "/items.csv?only=errors")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        int errorCount = jdbc.queryForObject("SELECT count(*) FROM run_errors WHERE run_id=?",
                Integer.class, runId);
        assertThat(errors.lines()).hasSize(errorCount + 1);
        JsonNode detail = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(detail.path("errors").size()).isEqualTo(6);
        assertThat(detail.path("errors").toString()).contains("Test error 5").doesNotContain("Test error 6");
        assertThat(errors).contains("Test error 8");
        client.get().uri("/api/tasks/" + runId + "/items.csv")
                .header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isNotFound();
    }

    @Test
    void ordinaryRunsExpireAtDaysAndFailedRunsAtFailedDays() throws Exception {
        int before = get("/api/tasks", "00000001-0000-7000-8000-000000000003").path("visibleCount").asInt();
        jdbc.update("UPDATE runs SET started_at='2026-03-01T00:00:00Z' WHERE id='00000013-0000-7000-8000-000000009912'");
        jdbc.update("UPDATE runs SET started_at='2025-07-01T00:00:00Z' WHERE id='00000013-0000-7000-8000-000000009897'");
        JsonNode index = get("/api/tasks", "00000001-0000-7000-8000-000000000003");
        assertThat(index.path("visibleCount").asInt()).isEqualTo(before - 1);
        assertThat(client.get().uri("/api/tasks/00000013-0000-7000-8000-000000009912").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isNotFound()).isNotNull();
        assertThat(client.get().uri("/api/tasks/00000013-0000-7000-8000-000000009897").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk()).isNotNull();
    }

    @Test
    void retentionActUpdatesTheStoredValueAndRefusesShorterFailureRetention() throws Exception {
        client.put().uri("/api/tasks/retention").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("days", 60, "failedDays", 120))
                .exchange().expectStatus().isOk().expectBody().json("{\"days\":60,\"failedDays\":120}");
        client.put().uri("/api/tasks/retention").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("days", 120, "failedDays", 90))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("retention.failed_shorter");
        jdbc.update("DELETE FROM role_grants WHERE permission='task.schedule'");
        client.put().uri("/api/tasks/retention").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("days", 60, "failedDays", 120))
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void cancelWritesTheCancelledStateNoteAndLogAndReturnsEachRefusal() throws Exception {
        client.post().uri("/api/tasks/00000013-0000-7000-8000-000000009915/cancel").header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.state").isEqualTo("Cancelled")
                .jsonPath("$.note").isEqualTo("Stopped after 7 of 12; what it had already done stays.")
                .jsonPath("$.cancelledBy").isEqualTo("00000001-0000-7000-8000-000000000008");
        String log = client.get().uri("/api/tasks/00000013-0000-7000-8000-000000009915/log").header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(log).contains("cancelled by Kateřina Novotná");
        assertThat(log).contains("7 of 12 processed", "finished — cancelled");
        assertThat(log.split("7 of 12 processed", -1)).hasSize(2);
        int done = jdbc.queryForObject("SELECT done_count FROM runs WHERE id=?",
                Integer.class, "00000013-0000-7000-8000-000000009915");
        int items = jdbc.queryForObject("SELECT item_count FROM runs WHERE id=?",
                Integer.class, "00000013-0000-7000-8000-000000009915");
        String note = jdbc.queryForObject("SELECT note FROM runs WHERE id=?",
                String.class, "00000013-0000-7000-8000-000000009915");
        assertThat(note).isEqualTo("Stopped after " + done + " of " + items
                + "; what it had already done stays.");
        client.post().uri("/api/tasks/T-missing/cancel").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isNotFound();
        client.post().uri("/api/tasks/00000013-0000-7000-8000-000000009905/cancel").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("task.not_running");
        jdbc.update("DELETE FROM role_grants WHERE permission='task.cancel'");
        client.post().uri("/api/tasks/00000013-0000-7000-8000-000000009916/cancel").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isForbidden();
    }

    @Test
    void failedRegistryRunAgainWorksItsFixedSetInChunks() throws Exception {
        String runId = startAgain("Registry");
        JsonNode initial = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        int itemCount = initial.path("run").path("itemCount").asInt();
        assertThat(itemCount).isGreaterThan(25);
        jdbc.update("INSERT INTO run_targets(run_id,position,document_id,iteration_id) "
                        + "SELECT ?, ? + extra.n - 1, seed.document_id, seed.iteration_id "
                        + "FROM generate_series(1, ?) extra(n) CROSS JOIN (SELECT document_id,iteration_id "
                        + "FROM run_targets WHERE run_id=? ORDER BY position LIMIT 1) seed",
                runId, itemCount, 75 - itemCount, runId);
        jdbc.update("UPDATE runs SET item_count=75 WHERE id=?", runId);
        assertThat(initial.path("run").path("state").asString()).isEqualTo("Running");
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode afterFirstChunk = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(afterFirstChunk.path("run").path("doneCount").asInt()).isEqualTo(25);
        assertThat(jdbc.queryForObject("SELECT items_per_minute FROM runs WHERE id=?", Double.class, runId))
                .isNull();
        assertThat(afterFirstChunk.path("run").path("secondsLeft").isNull()).isTrue();
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body("{\"advance\":{\"minutes\":1}}")
                .exchange().expectStatus().isOk();
        JsonNode afterSecondChunk = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(afterSecondChunk.path("run").path("doneCount").asInt()).isEqualTo(50);
        assertThat(jdbc.queryForObject("SELECT items_per_minute FROM runs WHERE id=?", Double.class, runId))
                .isEqualTo(50);
        assertThat(afterSecondChunk.path("run").path("secondsLeft").asInt()).isPositive();
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body("{\"advance\":{\"minutes\":1}}")
                .exchange().expectStatus().isOk();
        JsonNode finished = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(finished.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(finished.path("run").path("doneCount").asInt()).isEqualTo(75);
        assertThat(finished.path("run").path("changes").get(0).path("label").asString())
                .contains("registry states");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM document_registry_records", Integer.class))
                .isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT items_per_minute FROM runs WHERE id=?", Double.class, runId))
                .isPositive();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_events WHERE code='run.finished' "
                + "AND subject_id=?", Integer.class, runId)).isEqualTo(1);
    }

    @Test
    void registryRunUpdatesTheStateTheListsFilterOn() throws Exception {
        String runId = startAgain("Registry");
        jdbc.update("UPDATE document_states SET existing_copy_state='CheckFailed' WHERE document_id IN "
                + "(SELECT document_id FROM run_targets WHERE run_id=?)", runId);
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        finishRun(runId);
        Integer stale = jdbc.queryForObject("SELECT count(*) FROM document_states WHERE existing_copy_state='CheckFailed' "
                + "AND document_id IN (SELECT document_id FROM run_targets WHERE run_id=?)", Integer.class, runId);
        Integer targets = jdbc.queryForObject("SELECT count(DISTINCT document_id) FROM run_targets WHERE run_id=?",
                Integer.class, runId);
        assertThat(stale).isLessThan(targets);
    }

    @Test
    void validationRunStoresDefects() throws Exception {
        String runId = startAgain("Validation");
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode finished = finishRun(runId);
        assertThat(finished.path("run").path("state").asString()).isIn("Done", "DoneWithErrors");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects", Integer.class))
                .isGreaterThan(0);
    }

    @Test
    void propertySourceRunWritesValuesForItsMissingPropertySet() throws Exception {
        String runId = startAgain("PropertySource");
        int itemCount = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003").path("run").path("itemCount").asInt();
        assertThat(itemCount).isGreaterThan(0);
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode finished = finishRun(runId);
        assertThat(finished.path("run").path("doneCount").asInt()).isEqualTo(itemCount);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_property_sources", Integer.class))
                .isGreaterThan(0);
    }

    @Test
    void unavailableInstanceFailsTheRun() throws Exception {
        String runId = startAgain("Registry");
        String instanceId = jdbc.queryForObject("SELECT instance_id FROM runs WHERE id=?", String.class, runId);
        jdbc.update("UPDATE plugin_implementations SET descriptor_id='missing-test-plugin' "
                + "WHERE id=(SELECT implementation_id FROM plugin_instances WHERE id=?)", instanceId);
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode failed = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(failed.path("run").path("state").asString()).isEqualTo("Failed");
        assertThat(failed.path("run").path("failure").asString()).isEqualTo("The source did not answer.");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_events WHERE code='run.failed' "
                + "AND subject_id=?", Integer.class, runId)).isEqualTo(1);
    }

    @Test
    void switchedOffInstanceFailsWithThePluginMessage() throws Exception {
        String runId = startAgain("Registry");
        String instanceId = jdbc.queryForObject("SELECT instance_id FROM runs WHERE id=?", String.class, runId);
        jdbc.update("UPDATE plugin_instances SET is_enabled=false WHERE id=?", instanceId);
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode failed = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        assertThat(failed.path("run").path("state").asString()).isEqualTo("Failed");
        assertThat(failed.path("run").path("failure").asString()).isEqualTo("The plugin was switched off.");
    }

    @Test
    void catalogSyncKeepsPagesRechecksHeldDocumentsResumesAndDoesNotAdvanceOnFailure() throws Exception {
        useThreeCatalogRecords();
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        fakeRecords.failCatalogPage("00000010-0000-7000-8000-000000000001", 1);
        String firstRun = startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog sync");
        runOneJob();
        runOneJob();
        assertThat(jdbc.queryForObject("SELECT cursor FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND operation='sync'", String.class)).isEqualTo("1");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE instance_id='00000010-0000-7000-8000-000000000001'", Integer.class))
                .isGreaterThan(0);
        JsonNode failed = finishRun(firstRun);
        assertThat(failed.path("run").path("state").asString()).isEqualTo("Failed");
        assertThat(failed.path("run").path("mirror").path("stored").asInt()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT mirror_stored FROM runs WHERE id=?", Integer.class, firstRun))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE subject_kind='iteration' "
                + "AND subject_id='00000018-0000-7000-8000-000000000008' AND code='iteration.rechecked'", Integer.class)).isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT cursor FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND operation='sync'", String.class)).isEqualTo("1");

        fakeRecords.clearCatalogFailure("00000010-0000-7000-8000-000000000001");
        String resumedRun = startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog sync again");
        JsonNode done = finishRun(resumedRun);
        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE instance_id='00000010-0000-7000-8000-000000000001'", Integer.class))
                .isGreaterThan(2);
        assertThat(done.path("run").path("mirror").path("stored").asInt()).isEqualTo(1);
    }

    @Test
    void catalogSyncCountsKeptAndDroppedRecordsAcrossPages() throws Exception {
        useThreeCatalogRecords();
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        String runId = startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog sync");
        JsonNode done = finishRun(runId);
        assertThat(done.path("run").path("mirror").path("stored").asInt()).isEqualTo(3);
        assertThat(done.path("run").path("mirror").path("dropped").asInt()).isZero();
    }

    @Test
    void catalogMirrorRereadAndCountsUseSourceIndexes() {
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SET enable_seqscan = off");
                assertThat(explain(statement, "SELECT catalog_id FROM catalog_mirror "
                        + "WHERE instance_id='00000010-0000-7000-8000-000000000001' AND source IS NOT NULL "
                        + "AND catalog_id > '' ORDER BY catalog_id LIMIT 200"))
                        .contains("catalog_mirror_with_source");
                assertThat(explain(statement, "SELECT count(*) FROM catalog_mirror "
                        + "WHERE instance_id='00000010-0000-7000-8000-000000000001' AND source IS NOT NULL"))
                        .contains("catalog_mirror_with_source");
                assertThat(explain(statement, "SELECT count(*) FROM catalog_mirror "
                        + "WHERE instance_id='00000010-0000-7000-8000-000000000001' AND source IS NULL"))
                        .contains("catalog_mirror_without_source");
            } finally {
                try (var statement = connection.createStatement()) {
                    statement.execute("RESET enable_seqscan");
                }
            }
            return null;
        });
    }

    @Test
    void catalogMirrorRereadCountsSourceRowsAcrossBatches() throws Exception {
        String instanceId = "00000010-0000-7000-8000-000000000001";
        String source = "<record xmlns=\"http://www.loc.gov/MARC21/slim\"><leader>00000nam a2200000 i 4500</leader>"
                + "<controlfield tag=\"001\">L173</controlfield><datafield tag=\"245\"><subfield code=\"a\">Title</subfield>"
                + "</datafield></record>";
        jdbc.update("UPDATE catalog_mirror SET source=?, source_format='marcxml' WHERE instance_id=?",
                source, instanceId);
        jdbc.update("INSERT INTO catalog_mirror(instance_id,catalog_id,title,type,record,fetched_at,position,source,source_format) "
                        + "SELECT ?, 'L173-' || lpad(n::text,4,'0'), 'Title', 'Monograph', '{}'::jsonb, "
                        + "'2026-06-25T08:40:00Z'::timestamptz, 10000+n, "
                        + "CASE WHEN n <= 201 THEN ? ELSE NULL END, "
                        + "CASE WHEN n <= 201 THEN 'marcxml' ELSE NULL END FROM generate_series(1,204) n",
                instanceId, source);
        declareOperation(instanceId, "reparse");
        int sourceRows = jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE instance_id=? AND source IS NOT NULL",
                Integer.class, instanceId);
        int noSourceRows = jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE instance_id=? AND source IS NULL",
                Integer.class, instanceId);
        assertThat(sourceRows).isGreaterThan(200);
        assertThat(noSourceRows).isEqualTo(3);

        String body = client.post().uri("/api/plugin-instances/" + instanceId + "/reparse-mirror")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        String runId = mapper.readTree(body).path("id").asString();
        assertThat(runId).isNotBlank();
        JsonNode done = finishRun(runId);
        assertThat(done.path("run").path("state").asString())
                .as("run failure: " + done.path("run").path("failure").asString()).isEqualTo("Done");
        assertThat(done.path("run").path("itemCount").asInt()).isEqualTo(sourceRows);
        assertThat(done.path("run").path("doneCount").asInt()).isEqualTo(sourceRows);
        assertThat(jdbc.queryForObject("SELECT item_count FROM runs WHERE id=?", Integer.class, runId))
                .isEqualTo(sourceRows);
        assertThat(jdbc.queryForObject("SELECT done_count FROM runs WHERE id=?", Integer.class, runId))
                .isEqualTo(sourceRows);
        assertThat(jdbc.queryForObject("SELECT changes->0->>'label' FROM runs WHERE id=?", String.class, runId))
                .isEqualTo(sourceRows + " records reread; 3 without source — fetched next time");
    }

    private String explain(java.sql.Statement statement, String query) throws java.sql.SQLException {
        List<String> plan = new java.util.ArrayList<>();
        try (var result = statement.executeQuery("EXPLAIN " + query)) {
            while (result.next()) plan.add(result.getString(1));
        }
        return String.join("\n", plan);
    }

    @Test
    void syncingDetailShowsTheStoredMirrorTimeAndOtherKindsHaveNoMirror() throws Exception {
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog freshness");
        runOneJob();
        JsonNode index = get("/api/plugins", "00000001-0000-7000-8000-000000000003");
        JsonNode catalog = pluginDetail(index, "00000010-0000-7000-8000-000000000001");
        // The detail no longer counts the mirror (it read a whole catalog's mirror on every load).
        assertThat(catalog.path("mirror").has("records")).isFalse();
        assertThat(catalog.path("mirror").path("syncedAt").asString()).isEqualTo("2026-06-25T08:40:00.000Z");
        assertThat(catalog.path("canReset").asBoolean()).isTrue();
        assertThat(pluginDetail(index, "00000010-0000-7000-8000-000000000008").path("mirror").isNull()).isTrue();
        assertThat(pluginDetail(index, "00000010-0000-7000-8000-000000000012").path("mirror").isNull()).isTrue();
    }

    @Test
    void resetClearsTheHarvestCursorSoTheNextRunReadsItsFirstPage() throws Exception {
        jdbc.update("INSERT INTO plugin_cursors(instance_id,operation,cursor) VALUES ('00000010-0000-7000-8000-000000000008','harvest','1')");
        resetPlugin("00000010-0000-7000-8000-000000000008");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000008'",
                Integer.class)).isZero();
        advanceClock();
        String runId = startPluginRun("00000010-0000-7000-8000-000000000008", "Harvest after reset");
        JsonNode done = finishRun(runId);
        assertThat(done.path("run").path("state").asString()).isIn("Done", "DoneWithErrors");
        assertThat(done.path("run").path("itemCount").asInt()).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_outbox WHERE record->>'code'='plugin_instance.reset'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void resetRebuildKeepsOldRecordsSearchableUntilTheLastPageThenDropsThem() throws Exception {
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        jdbc.update("INSERT INTO catalog_mirror(instance_id,catalog_id,title,type,record,fetched_at,position) "
                + "VALUES ('00000010-0000-7000-8000-000000000001','MZK01-retired','Retired catalog record','Unknown','{}'::jsonb,"
                + "'2026-06-24T08:40:00Z',999)");
        resetPlugin("00000010-0000-7000-8000-000000000001");
        assertThat(get("/api/proposals/catalog-search?q=Retired&catalog=00000010-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000003").toString())
                .contains("MZK01-retired");
        advanceClock();
        String runId = startPluginRun("00000010-0000-7000-8000-000000000001", "Rebuild catalog");
        runOneJob();
        assertThat(get("/api/proposals/catalog-search?q=Retired&catalog=00000010-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000003").toString())
                .contains("MZK01-retired");
        assertThat(jdbc.queryForObject("SELECT rebuild_after IS NOT NULL FROM plugin_instances WHERE id='00000010-0000-7000-8000-000000000001'",
                Boolean.class)).isTrue();
        JsonNode done = finishRun(runId);
        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(get("/api/proposals/catalog-search?q=Retired&catalog=00000010-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000003").toString())
                .doesNotContain("MZK01-retired");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND catalog_id='MZK01-retired'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT rebuild_after IS NULL FROM plugin_instances WHERE id='00000010-0000-7000-8000-000000000001'",
                Boolean.class)).isTrue();
    }

    // PLG-api-mirror: after a pass the held records are read again; one the catalog no longer has
    // stays in the mirror for its document, out of search and lookups.
    @Test
    void aPassReadsHeldRecordsAgainAndKeepsADroppedOneForItsDocument() throws Exception {
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        String goneId = "MZK01-001284756";
        String goneDocument = jdbc.queryForObject("SELECT id FROM documents WHERE catalog_id=?", String.class, goneId);
        String keptDocument = jdbc.queryForObject("SELECT id FROM documents WHERE catalog_id='MZK01-001452200'",
                String.class);
        jdbc.update("INSERT INTO catalog_mirror(instance_id,catalog_id,title,type,record,fetched_at,position) "
                + "VALUES ('00000010-0000-7000-8000-000000000001',?,'Withdrawn from the catalog','Monograph','{}'::jsonb,'2026-06-24T08:40:00Z',998)",
                goneId);
        jdbc.update("INSERT INTO catalog_mirror_keys(instance_id,catalog_id,kind,value,normalized,position) "
                + "VALUES ('00000010-0000-7000-8000-000000000001',?,'barcode','2610999999','2610999999',0)", goneId);

        JsonNode done = finishRun(startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog sync with held check"));

        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(jdbc.queryForObject("SELECT catalog_state->>'kind' FROM documents WHERE id=?", String.class,
                goneDocument)).isEqualTo("gone");
        assertThat(jdbc.queryForObject("SELECT catalog_state FROM documents WHERE id=?", String.class,
                keptDocument)).isNull();
        assertThat(jdbc.queryForObject("SELECT dropped_at IS NOT NULL FROM catalog_mirror WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND catalog_id=?", Boolean.class, goneId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror_keys WHERE catalog_id=?",
                Integer.class, goneId)).isZero();
        assertThat(get("/api/proposals/catalog-search?q=Withdrawn&catalog=00000010-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000003").toString())
                .doesNotContain(goneId);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND operation='sync:held'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT type FROM catalog_mirror WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND catalog_id='MZK01-001277001'", String.class)).isEqualTo("Periodical");
    }

    @Test
    void heldCheckFindsGoneDocumentsWithoutMirrorRowsAndDoesNotDuplicateTheirDefect() throws Exception {
        String instance = "00000010-0000-7000-8000-000000000001";
        String document = "00000016-0000-7000-8000-000000000035";
        String missing = "MZK01-999999998";
        declareOperation(instance, "sync");
        jdbc.update("UPDATE documents SET catalog_id=?, catalog_state='{\"kind\":\"gone\"}'::jsonb WHERE id=?",
                missing, document);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE catalog_id=?", Integer.class,
                missing)).isZero();
        finishRun(startPluginRun(instance, "Held missing catalog record"));
        assertThat(jdbc.queryForObject("SELECT catalog_state->>'kind' FROM documents WHERE id=?", String.class,
                document)).isEqualTo("gone");
        String iteration = jdbc.queryForObject("SELECT id FROM iterations WHERE document_id=? "
                + "ORDER BY attempt DESC LIMIT 1", String.class, document);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id=? AND d.rule_code='catalog-record-gone'", Integer.class, document))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT d.subject FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id=? AND d.rule_code='catalog-record-gone'", String.class, document))
                .isEqualTo(missing);
        JsonNode validations = get("/api/validations?defect=" + instance,
                "00000001-0000-7000-8000-000000000003");
        assertThat(validations.path("items").toString()).contains(document);
        assertThat(validations.path("facets").path("instances").toString()).contains(instance);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog_mirror WHERE catalog_id=?", Integer.class,
                missing)).isZero();
        int historyBefore = jdbc.queryForObject("SELECT count(*) FROM events WHERE subject_id=?", Integer.class, iteration);
        finishRun(startPluginRun(instance, "Held missing catalog record again"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id=? AND d.rule_code='catalog-record-gone'", Integer.class, document))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE subject_id=?", Integer.class, iteration))
                .isEqualTo(historyBefore);
    }

    @Test
    void heldCheckClearsGoneStateWhenTheRecordReadsAgain() throws Exception {
        String instance = "00000010-0000-7000-8000-000000000001";
        String document = jdbc.queryForObject("SELECT id FROM documents WHERE catalog_id='MZK01-001452200'", String.class);
        declareOperation(instance, "sync");
        jdbc.update("UPDATE documents SET catalog_state='{\"kind\":\"gone\"}'::jsonb WHERE id=?", document);
        finishRun(startPluginRun(instance, "Held restored catalog record"));
        assertThat(jdbc.queryForObject("SELECT catalog_state FROM documents WHERE id=?", String.class, document)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id=? AND d.rule_code LIKE 'catalog-record-%'", Integer.class, document)).isZero();
    }

    @Test
    void unavailableHeldReadStopsBeforeMarkingTheDocumentGone() throws Exception {
        String instance = "00000010-0000-7000-8000-000000000001";
        String document = "00000016-0000-7000-8000-000000000035";
        jdbc.update("UPDATE documents SET catalog_id='MZK01-999999996', catalog_state=NULL WHERE id=?", document);
        jdbc.update("UPDATE plugin_instances SET configuration=jsonb_set(configuration, '{base_url}', "
                + "'\"http://127.0.0.1:1/OAI\"'::jsonb) WHERE id=?", instance);
        jdbc.update("INSERT INTO plugin_cursors(instance_id,operation,cursor) VALUES (?, 'sync:held', '') "
                + "ON CONFLICT(instance_id,operation) DO UPDATE SET cursor=''", instance);
        JsonNode failed = finishRun(startPluginRun(instance, "Unavailable held record"));
        assertThat(failed.path("run").path("state").asString()).isEqualTo("Failed");
        assertThat(jdbc.queryForObject("SELECT catalog_state FROM documents WHERE id=?", String.class, document)).isNull();
        assertThat(jdbc.queryForObject("SELECT cursor FROM plugin_cursors WHERE instance_id=? "
                + "AND operation='sync:held'", String.class, instance)).isEmpty();
    }

    private JsonNode pluginDetail(JsonNode index, String id) {
        for (JsonNode instance : index.path("instances")) {
            if (id.equals(instance.path("id").asString())) {
                return instance;
            }
        }
        throw new AssertionError("No plugin instance " + id);
    }

    private void resetPlugin(String instanceId) {
        client.post().uri("/api/plugin-instances/" + instanceId + "/reset").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
    }

    private void advanceClock() {
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body("{\"advance\":{\"minutes\":1}}")
                .exchange().expectStatus().isOk();
    }

    @Test
    void catalogChangesOnlyRechecksHeldDocumentsAmongChanges() throws Exception {
        declareOperation("00000010-0000-7000-8000-000000000001", "changes");
        String runId = startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog changes");
        JsonNode done = finishRun(runId);
        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000001' "
                + "AND operation='changes'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE subject_kind='iteration' "
                + "AND subject_id='00000018-0000-7000-8000-000000000008' AND code='iteration.rechecked'", Integer.class)).isGreaterThan(0);
    }

    @Test
    void catalogRunRelinksReplacementsMarksConflictsAndDropsAndKeepsRequestsAndIterations() throws Exception {
        reset.reset("l78d-catalog-replacements", true);
        declareOperation("00000010-0000-7000-8000-000000000001", "sync");
        int d1Requests = jdbc.queryForObject("SELECT count(*) FROM requests WHERE document_id='00000016-0000-7000-8000-000000000001'", Integer.class);
        int d1Iterations = jdbc.queryForObject("SELECT count(*) FROM iterations WHERE document_id='00000016-0000-7000-8000-000000000001'", Integer.class);
        JsonNode done = finishRun(startPluginRun("00000010-0000-7000-8000-000000000001", "Catalog replacement"));
        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");

        assertThat(jdbc.queryForObject("SELECT catalog_id FROM documents WHERE id='00000016-0000-7000-8000-000000000001'", String.class))
                .isEqualTo("MZK01-001777777");
        assertThat(jdbc.queryForObject("SELECT catalog_state FROM documents WHERE id='00000016-0000-7000-8000-000000000001'", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT catalog_state->>'kind' FROM documents WHERE id='00000016-0000-7000-8000-000000000002'", String.class))
                .isEqualTo("replaced");
        assertThat(jdbc.queryForObject("SELECT catalog_state->>'documentId' FROM documents WHERE id='00000016-0000-7000-8000-000000000007'",
                String.class)).isEqualTo("00000016-0000-7000-8000-000000000035");
        assertThat(jdbc.queryForObject("SELECT catalog_state->>'kind' FROM documents WHERE id='00000016-0000-7000-8000-000000000003'", String.class))
                .isEqualTo("gone");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id='00000016-0000-7000-8000-000000000002' AND d.rule_code='catalog-record-replaced'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT d.subject FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id='00000016-0000-7000-8000-000000000002' AND d.rule_code='catalog-record-replaced'", String.class))
                .isEqualTo(jdbc.queryForObject("SELECT catalog_id FROM documents WHERE id='00000016-0000-7000-8000-000000000002'",
                        String.class));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id='00000016-0000-7000-8000-000000000003' AND d.rule_code='catalog-record-gone'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM requests WHERE document_id='00000016-0000-7000-8000-000000000001'", Integer.class))
                .isEqualTo(d1Requests);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iterations WHERE document_id='00000016-0000-7000-8000-000000000001'", Integer.class))
                .isEqualTo(d1Iterations);
        JsonNode actor = mapper.readTree(jdbc.queryForObject("SELECT actor::text FROM events WHERE subject_kind="
                + "'document' AND subject_id='00000016-0000-7000-8000-000000000001' AND code='document.relinked'", String.class));
        assertThat(actor.path("kind").asString()).isEqualTo("system");
        JsonNode cause = mapper.readTree(jdbc.queryForObject("SELECT cause::text FROM hook_events WHERE code="
                + "'document.relinked' AND subject_id='00000016-0000-7000-8000-000000000001'", String.class));
        assertThat(cause.path("kind").asString()).isEqualTo("run");
        assertThat(cause.path("run").path("id").asString()).isEqualTo(done.path("run").path("id").asString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE subject_kind='iteration' "
                + "AND subject_id='00000018-0000-7000-8000-000000000001' AND code='iteration.rechecked'", Integer.class)).isGreaterThan(0);
    }

    @Test
    void pi8HarvestProposesAsItsAgentAndPi29EmptyHarvestFinishesWithNoItems() throws Exception {
        String harvestRun = startPluginRun("00000010-0000-7000-8000-000000000008", "Periodical gaps");
        JsonNode harvested = finishRun(harvestRun);
        assertThat(harvested.path("run").path("state").asString()).isIn("Done", "DoneWithErrors");
        assertThat(jdbc.queryForObject("SELECT cursor FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000008' "
                + "AND operation='harvest'", String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_cursors WHERE instance_id='00000010-0000-7000-8000-000000000008' "
                + "AND operation='harvest'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT item_count FROM runs WHERE id=?", Integer.class, harvestRun))
                .isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT done_count FROM runs WHERE id=?", Integer.class, harvestRun))
                .isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM batches WHERE submitted_by="
                + "(SELECT id FROM users WHERE kind='agent' AND name='Periodical gaps')", Integer.class))
                .isGreaterThan(0);

        String emptyRun = startPluginRun("00000010-0000-7000-8000-000000000029", "Kramerius sweep");
        JsonNode empty = finishRun(emptyRun);
        assertThat(empty.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(empty.path("run").path("itemCount").asInt()).isZero();
        assertThat(empty.path("run").path("doneCount").asInt()).isZero();
    }

    @Test
    void pi33AddsDetectedLinksAsA3WithHistoryAndDoesNotRemoveOrRepeatThem() throws Exception {
        List<String> linksBefore = jdbc.queryForList("SELECT id FROM iteration_links", String.class);
        String firstRun = startPluginRun("00000010-0000-7000-8000-000000000033", "Publication detection");
        JsonNode first = finishRun(firstRun);
        assertThat(first.path("run").path("state").asString()).isEqualTo("Done");
        List<String> linksAfterFirst = jdbc.queryForList("SELECT id FROM iteration_links", String.class);
        assertThat(linksAfterFirst).containsAll(linksBefore).hasSizeGreaterThan(linksBefore.size());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_links WHERE set_by IS NULL "
                + "AND instance_id='00000010-0000-7000-8000-000000000033'", Integer.class))
                .isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE code IN "
                + "('iteration.published','iteration.link_added') AND actor->>'kind'='system' "
                + "AND data->'link'->>'instanceId'='00000010-0000-7000-8000-000000000033'", Integer.class))
                .isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE code='iteration.published' "
                + "AND actor->>'kind'='system' AND data->'link'->>'instanceId'="
                + "'00000010-0000-7000-8000-000000000033'", Integer.class)).isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM request_states s JOIN iterations i "
                + "ON i.request_id=s.request_id JOIN iteration_links l ON l.iteration_id=i.id "
                + "WHERE l.instance_id='00000010-0000-7000-8000-000000000033' AND s.is_asker "
                + "AND s.public_status='Available'", Integer.class)).isGreaterThan(0);
        int linksAfter = linksAfterFirst.size();

        JsonNode second = finishRun(startPluginRun("00000010-0000-7000-8000-000000000033", "Publication detection again"));
        assertThat(second.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_links", Integer.class)).isEqualTo(linksAfter);
    }

    @Test
    void placingRunReappliesPlacementsToEveryOpenProposal() throws Exception {
        int open = jdbc.queryForObject("SELECT count(*) FROM requests WHERE decision='Pending'", Integer.class);
        String requestId = jdbc.queryForObject("SELECT id FROM requests WHERE decision='Pending' "
                + "ORDER BY at,id LIMIT 1", String.class);
        jdbc.update("DELETE FROM request_placements WHERE request_id=?", requestId);
        // Runs.startPlacing is the small test-only path; the worker itself is reached over HTTP.
        String runId = runs.startPlacing("00000001-0000-7000-8000-000000000003", Map.of("label", "Custody", "path", "/access"));
        assertThat(jdbc.queryForObject("SELECT item_count FROM runs WHERE id=?", Integer.class, runId)).isEqualTo(open);
        assertThat(jdbc.queryForObject("SELECT what FROM runs WHERE id=?", String.class, runId)).contains("\"kind\":\"placing\"");
        assertThat(jdbc.queryForObject("SELECT trigger->'from'->>'entry' FROM runs WHERE id=?", String.class, runId)).isEqualTo("access");
        JsonNode done = finishRun(runId);
        assertThat(jdbc.queryForObject("SELECT core_name FROM runs WHERE id=?", String.class, runId))
                .isEqualTo("VERA");
        assertThat(done.path("run").path("state").asString()).isEqualTo("Done");
        assertThat(done.path("run").path("doneCount").asInt()).isEqualTo(open);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM request_placements WHERE request_id=?", Integer.class,
                requestId)).isGreaterThan(0);
    }

    private String startPluginRun(String instanceId, String what) {
        return runs.start(what, instanceId, null,
                Map.of("kind", "manual", "from", Map.of("label", "Plugins", "path", "/plugins")),
                "00000001-0000-7000-8000-000000000003", null);
    }

    private void useThreeCatalogRecords() throws Exception {
        JsonNode seed = mapper.readTree(Path.of("../../seeds/base.json").toFile());
        ObjectNode fakes = (ObjectNode) seed.path("fakes");
        ArrayNode records = (ArrayNode) fakes.path("catalogRecords");
        while (records.size() > 3) {
            records.remove(records.size() - 1);
        }
        fakeRecords.reset(seed);
    }

    private void declareOperation(String instanceId, String operation) {
        jdbc.update("UPDATE plugin_implementations SET versions=jsonb_set(versions, "
                + "'{0,declares,operations}', to_jsonb(ARRAY[?]::text[])) WHERE id="
                + "(SELECT implementation_id FROM plugin_instances WHERE id=?)", operation, instanceId);
    }

    private void runOneJob() {
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
    }

    @Test
    void recordedCatalogRerunStartsWithAnEmptySet() throws Exception {
        JsonNode started = mapper.readTree(client.post().uri("/api/tasks/00000013-0000-7000-8000-000000009897/rerun")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(started.path("id").asString()).matches("[0-9a-f-]{36}");
        assertThat(started.path("itemCount").asInt()).isZero();
        assertThat(started.path("doneCount").asInt()).isZero();
        assertThat(started.path("secondsLeft").isNull()).isTrue();
        assertThat(started.path("rerunOf").asString()).isEqualTo("00000013-0000-7000-8000-000000009897");
    }

    @Test
    void cancelledRunStopsAtTheNextChunk() throws Exception {
        String runId = startAgain("Registry");
        jdbc.update("UPDATE runs SET state='Cancelled', finished_at='2026-06-25T08:40:00Z' WHERE id=?", runId);
        int before = jdbc.queryForObject("SELECT count(*) FROM document_registry_records", Integer.class);
        jdbc.update("INSERT INTO jobs(kind,due_at,state,attempt,payload) "
                        + "VALUES ('plugin.run','2026-06-25T08:40:00Z','due',0,?::jsonb)",
                "{\"runId\":\"" + runId + "\",\"offset\":25}");
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM document_registry_records", Integer.class))
                .isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT state FROM runs WHERE id=?", String.class, runId))
                .isEqualTo("Cancelled");
    }

    @Test
    void rerunReturnsNotFoundForMissingRun() {
        client.post().uri("/api/tasks/not-there/rerun").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isNotFound();
    }

    @Test
    void rerunRefusesCoreRuns() {
        client.post().uri("/api/tasks/00000013-0000-7000-8000-000000009905/rerun").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("task.not_rerunnable");
    }

    @Test
    void rerunRefusesWhenCallerCannotRunThePlugin() {
        String id = insertFailedRun("Registry");
        jdbc.update("DELETE FROM role_grants WHERE permission='plugin.run'");
        client.post().uri("/api/tasks/" + id + "/rerun").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isForbidden();
    }

    private String startAgain(String kind) throws Exception {
        String failedId = insertFailedRun(kind);
        String body = client.post().uri("/api/tasks/" + failedId + "/rerun")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON).body(Map.of())
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        JsonNode started = mapper.readTree(body);
        assertThat(started.path("rerunOf").asString()).isEqualTo(failedId);
        return started.path("id").asString();
    }

    private JsonNode finishRun(String runId) throws Exception {
        JsonNode found = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        for (int chunk = 0; chunk < 50 && "Running".equals(found.path("run").path("state").asString()); chunk++) {
            client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"advance\":{\"minutes\":1}}")
                    .exchange().expectStatus().isOk();
            found = get("/api/tasks/" + runId, "00000001-0000-7000-8000-000000000003");
        }
        return found;
    }

    private String insertFailedRun(String kind) {
        String instanceId = jdbc.queryForObject("SELECT pi.id FROM plugin_instances pi "
                        + "JOIN plugin_implementations p ON p.id=pi.implementation_id "
                        + "WHERE p.kind=? AND pi.is_enabled AND NOT pi.is_deleted ORDER BY pi.position LIMIT 1",
                String.class, kind);
        String id = "00000013-0000-7000-8000-000000099999";
        jdbc.update("INSERT INTO runs(id,what,instance_id,trigger,started_by,state,started_at,item_count,done_count,"
                        + "changes,failure) VALUES(?, 'BK7d test run', ?, '{\"kind\":\"manual\",\"from\":{"
                        + "\"label\":\"Tasks\",\"path\":\"/tasks\"}}'::jsonb, '00000001-0000-7000-8000-000000000001', 'Failed', "
                        + "'2026-06-25T08:00:00Z', 0, 0, '[]'::jsonb, 'Plugin did not answer')",
                id, instanceId);
        return id;
    }

    private boolean isTaskRead(String path) {
        return path.equals("/api/tasks") || path.startsWith("/api/tasks?")
                || path.equals("/api/tasks/running") || path.matches("/api/tasks/[^/]+")
                || path.matches("/api/tasks/[^/]+/log");
    }

    private JsonNode get(String path, String userId) throws Exception {
        String body = client.get().uri(path).header("Cookie", session(userId)).exchange().expectStatus()
                .isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(body);
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    private void assertJson(JsonNode expected, JsonNode actual, String path) {
        if (expected.isObject()) {
            assertThat(actual.isObject()).as(path).isTrue();
            assertThat(actual.size()).as(path).isEqualTo(expected.size());
            expected.properties().forEach(entry -> assertJson(entry.getValue(), actual.path(entry.getKey()),
                    path + "." + entry.getKey()));
        } else if (expected.isArray()) {
            assertThat(actual.size()).as(path).isEqualTo(expected.size());
            for (int index = 0; index < expected.size(); index++) {
                assertJson(expected.get(index), actual.get(index), path + "[" + index + "]");
            }
        } else if (expected.isNumber() && actual.isNumber()) {
            assertThat(actual.asDouble()).as(path).isEqualTo(expected.asDouble());
        } else {
            String expectedValue = expected.isString()
                    ? expected.asString().replace("defect=pi9", "defect=00000010-0000-7000-8000-000000000009")
                    : null;
            assertThat(actual).as(path).isEqualTo(expectedValue == null ? expected : mapper.valueToTree(expectedValue));
        }
    }
}

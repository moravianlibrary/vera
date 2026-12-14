package cz.mzk.vera.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.Recorded;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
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

// ENT-schedule; L26; ACT-schedule-save; ACT-schedule-pause; ACT-schedule-run.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class SchedulesTests {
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
    private DSLContext dsl;
    @Autowired
    private ScheduleQueue scheduleQueue;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void readsScheduleTimelineLikeTheRecordingIncludingRepeats() throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-schedules.json").toFile());
        JsonNode expected = recording.path("scenarios").get(0).path("calls").get(0).path("body");
        JsonNode actual = mapper.readTree(client.get().uri(URI.create("/api/schedules?range=day"))
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).header("Accept-Language", "en").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(actual).isEqualTo(Recorded.resolve(expected, actual));
        assertThat(actual.path("schedules").get(7).path("source").path("kind").asString())
                .isEqualTo("repeat");
    }

    @Test
    void readsCzechScheduleNamesAndKeepsTheWrittenNames() throws Exception {
        JsonNode actual = mapper.readTree(client.get().uri(URI.create("/api/schedules?range=day"))
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).header("Accept-Language", "cs").exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(actual.path("schedules").get(0).path("name").asString())
                .isEqualTo("MZK Aleph — synchronizace katalogu");
        assertThat(actual.path("schedules").get(0).path("names").path("en").asString())
                .isEqualTo("MZK Aleph — catalog resync");
        assertThat(actual.path("schedules").get(7).path("name").asString())
                .isEqualTo("Měsíční výstup — next period");
    }

    @Test
    void createsSavesDeletesPausesResumesAndRunsNowWithAuditCodes() throws Exception {
        String created = post("/api/schedules", "{\"instanceId\":\"00000010-0000-7000-8000-000000000004\",\"names\":{\"cs\":\"Denní Kramerius\",\"en\":\"Daily Kramerius\"},"
                + "\"cadence\":{\"every\":\"day\",\"at\":\"03:15\"},\"overlap\":\"skip\"}");
        JsonNode row = mapper.readTree(created);
        String id = row.path("id").asString();
        assertThat(row.path("names").path("cs").asString()).isEqualTo("Denní Kramerius");
        assertThat(row.path("names").path("en").asString()).isEqualTo("Daily Kramerius");
        assertThat(row.path("nextAt").asString()).isNotBlank();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind='schedule.fire'", Integer.class))
                .isEqualTo(1);

        String changed = put("/api/schedules/" + id, "{\"names\":{\"cs\":\"Denně upraveno\",\"en\":\"Daily refreshed\"},"
                + "\"cadence\":{\"every\":\"day\",\"at\":\"04:15\"},\"overlap\":\"wait\"}");
        assertThat(mapper.readTree(changed).path("name").asString()).isEqualTo("Daily refreshed");
        String paused = post("/api/schedules/" + id + "/pause", "{\"reason\":\"Maintenance\"}");
        assertThat(mapper.readTree(paused).path("nextAt").isNull()).isTrue();
        client.post().uri("/api/schedules/" + id + "/pause").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{\"reason\":\"Again\"}")
                .exchange().expectStatus().isEqualTo(409).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.already_paused");
        client.post().uri("/api/schedules/" + id + "/run").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.trigger.kind").isEqualTo("manual")
                .jsonPath("$.trigger.from.entry").isEqualTo("schedules")
                .jsonPath("$.what.kind").isEqualTo("schedule")
                .jsonPath("$.what.names.en").isEqualTo("Daily refreshed");
        post("/api/schedules/" + id + "/resume", "{}");
        client.post().uri("/api/schedules/" + id + "/resume").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("schedule.not_paused");
        client.delete().uri("/api/schedules/" + id).header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isNoContent();
        assertThat(jdbc.queryForList("SELECT record->>'code' FROM audit_outbox ORDER BY id", String.class))
                .contains("schedule.created", "schedule.changed", "schedule.paused", "schedule.resumed",
                        "schedule.deleted");
    }

    @Test
    void manualRunFromScheduleBecomesLastRunButOtherManualRunDoesNot() throws Exception {
        String scheduleId = "00000012-0000-7000-8000-000000000003";
        String userId = "00000001-0000-7000-8000-000000000003";
        String runBody = post("/api/schedules/" + scheduleId + "/run", "{}");
        JsonNode run = mapper.readTree(runBody);
        String runId = run.path("id").asString();
        assertThat(run.path("trigger").path("scheduleId").asString()).isEqualTo(scheduleId);
        assertThat(run.path("state").asString()).isEqualTo("Running");
        assertThat(scheduleRow(scheduleId).path("lastRun").path("id").asString()).isEqualTo(runId);
        assertThat(scheduleRow(scheduleId).path("lastRun").path("state").asString()).isEqualTo("Running");
        String saved = put("/api/schedules/" + scheduleId,
                "{\"names\":{\"cs\":\"RDCZ — aktualizace registru\",\"en\":\"RDCZ — registry refresh\"},"
                        + "\"cadence\":{\"every\":\"hours\",\"interval\":6,\"ignored\":true},\"overlap\":\"skip\"}");
        JsonNode savedSchedule = mapper.readTree(saved);
        assertThat(savedSchedule.path("lastRun").path("id").asString()).isEqualTo(runId);
        assertThat(savedSchedule.path("cadence").has("ignored")).isFalse();

        jdbc.update("UPDATE runs SET trigger=jsonb_build_object('kind','manual','from',"
                + "jsonb_build_object('entry','schedules','path',?::text)) WHERE id=?",
                "/schedules?s=" + scheduleId, runId);
        assertThat(scheduleRow(scheduleId).path("lastRun").path("id").asString()).isEqualTo(runId);

        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000004/run")
                .header("Cookie", session(userId)).contentType(MediaType.APPLICATION_JSON).body("{}")
                .exchange().expectStatus().isOk();
        assertThat(scheduleRow(scheduleId).path("lastRun").path("id").asString()).isEqualTo(runId);
    }

    @Test
    void refusesInvalidCadencesAndUnSchedulablePlugins() {
        String prefix = "{\"instanceId\":\"%s\",\"names\":{\"cs\":\"Pokus\",\"en\":\"Attempt\"},\"cadence\":%s,"
                + "\"overlap\":\"skip\"}";
        client.post().uri("/api/schedules").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(prefix.formatted("00000010-0000-7000-8000-000000000004", "{\"every\":\"quarter\",\"at\":\"00:00\"}"))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.quarterly_not_allowed");
        client.post().uri("/api/schedules").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(prefix.formatted("00000010-0000-7000-8000-000000000004", "{\"every\":\"minutes\",\"interval\":1}"))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.too_often");
        client.post().uri("/api/schedules").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(prefix.formatted("00000010-0000-7000-8000-000000000024", "{\"every\":\"day\",\"at\":\"03:00\"}"))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.not_schedulable");
        client.put().uri("/api/schedules/00000012-0000-7000-8000-000000000002").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"cs\":\"Pokus\",\"en\":\"Attempt\"},\"cadence\":{\"every\":\"minutes\",\"interval\":1},"
                        + "\"overlap\":\"skip\"}")
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.too_often");
        client.put().uri("/api/schedules/00000012-0000-7000-8000-000000000002").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"cs\":\"Pokus\",\"en\":\"Attempt\"},\"cadence\":{\"every\":\"quarter\",\"at\":\"00:00\"},"
                        + "\"overlap\":\"skip\"}")
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.quarterly_not_allowed");
    }

    @Test
    void scheduleRunNowCountsOnlyDocumentsStillInPlay() {
        client.post().uri("/api/schedules/00000012-0000-7000-8000-000000000003/run").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.itemCount").isEqualTo(41);
    }

    @Test
    void refusesUnknownSchedulesAndPeopleWithoutTheNeededPermission() {
        client.post().uri("/api/schedules").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"instanceId\":\"00000010-0000-7000-8000-000000000099\",\"names\":{\"cs\":\"Pokus\",\"en\":\"Attempt\"},"
                        + "\"cadence\":{\"every\":\"day\",\"at\":\"03:00\"},\"overlap\":\"skip\"}")
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("schedule.not_schedulable");
        client.post().uri("/api/schedules/missing/pause").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{\"reason\":\"No schedule\"}")
                .exchange().expectStatus().isNotFound();
        client.delete().uri("/api/schedules/missing").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isNotFound();
        client.post().uri("/api/schedules").header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"instanceId\":\"00000010-0000-7000-8000-000000000004\",\"names\":{\"cs\":\"Pokus\",\"en\":\"Attempt\"},"
                        + "\"cadence\":{\"every\":\"day\",\"at\":\"03:00\"},\"overlap\":\"skip\"}")
                .exchange().expectStatus().isForbidden();
        client.post().uri("/api/schedules/00000012-0000-7000-8000-000000000001/run").header("Cookie", session("00000001-0000-7000-8000-000000000008"))
                .contentType(MediaType.APPLICATION_JSON).body("{}").exchange().expectStatus().isForbidden();
    }

    @Test
    void scheduleFireStartsARunAndQueuesItsNextOccurrence() {
        queueSeededSchedule("00000012-0000-7000-8000-000000000003");
        moveClock("2026-06-25T10:00:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000003' "
                + "AND started_at='2026-06-25T10:00:00Z'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind='schedule.fire' "
                + "AND payload->>'scheduleId'='00000012-0000-7000-8000-000000000003' AND due_at='2026-06-25T16:00:00Z'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void stalePausedScheduleFireDoesNothingAndResumeQueuesTheNextOne() {
        queueSeededSchedule("00000012-0000-7000-8000-000000000003");
        client.post().uri("/api/schedules/00000012-0000-7000-8000-000000000003/pause").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body("{\"reason\":\"Hold\"}")
                .exchange().expectStatus().isOk();
        moveClock("2026-06-25T10:00:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000003' "
                + "AND started_at='2026-06-25T10:00:00Z'", Integer.class)).isZero();
        post("/api/schedules/00000012-0000-7000-8000-000000000003/resume", "{}");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind='schedule.fire' "
                + "AND payload->>'scheduleId'='00000012-0000-7000-8000-000000000003' AND due_at='2026-06-25T16:00:00Z'", Integer.class))
                .isEqualTo(1);
        moveClock("2026-06-25T16:00:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000003' "
                + "AND started_at='2026-06-25T16:00:00Z'", Integer.class)).isEqualTo(1);
    }

    @Test
    void skipOverlapWritesSkippedRunAndWaitAllowsTheRun() {
        queueSeededSchedule("00000012-0000-7000-8000-000000000002");
        queueSeededSchedule("00000012-0000-7000-8000-000000000004");
        moveClock("2026-06-25T09:00:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000002' "
                + "AND started_at='2026-06-25T09:00:00Z' AND state='Skipped' "
                + "AND note='The previous run was still going.'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM run_log WHERE run_id IN "
                + "(SELECT id FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000002' "
                + "AND started_at='2026-06-25T09:00:00Z') AND text='skipped — "
                + "The previous run was still going.'", Integer.class)).isEqualTo(1);

        jdbc.update("UPDATE schedules SET overlap='wait' WHERE id='00000012-0000-7000-8000-000000000004'");
        jdbc.update("UPDATE runs SET state='Running',finished_at=NULL WHERE id='00000013-0000-7000-8000-000000009905'");
        jdbc.update("UPDATE runs SET state='Done',finished_at='2026-06-25T08:41:00Z' WHERE id='00000013-0000-7000-8000-000000009915'");
        moveClock("2026-06-26T00:00:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000004' "
                + "AND started_at='2026-06-26T00:00:00Z'", Integer.class)).isZero();
        jdbc.update("UPDATE runs SET state='DoneWithErrors',finished_at='2026-06-25T00:21:40Z' "
                + "WHERE id='00000013-0000-7000-8000-000000009905'");
        moveClock("2026-06-26T00:01:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'='00000012-0000-7000-8000-000000000004' "
                + "AND started_at='2026-06-26T00:01:00Z'", Integer.class)).isEqualTo(1);
    }

    @Test
    void dailyScheduleKeepsItsWallClockTimeAcrossDaylightSaving() throws Exception {
        jdbc.update("DELETE FROM jobs WHERE kind='schedule.fire'");
        jdbc.update("DELETE FROM schedules");
        jdbc.update("UPDATE runs SET state='Done',finished_at='2026-06-25T08:41:00Z' WHERE id='00000013-0000-7000-8000-000000009916'");
        moveClock("2026-10-24T04:15:00Z");
        String row = post("/api/schedules", "{\"instanceId\":\"00000010-0000-7000-8000-000000000004\",\"names\":{\"cs\":\"Letní čas\",\"en\":\"DST test\"},"
                + "\"cadence\":{\"every\":\"day\",\"at\":\"06:15\"},\"overlap\":\"wait\"}");
        String id = mapper.readTree(row).path("id").asString();
        moveClock("2026-10-25T05:15:00Z");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE trigger->>'scheduleId'=? "
                + "AND started_at='2026-10-25T05:15:00Z'", Integer.class, id)).isEqualTo(1);
    }

    private String post(String path, String body) {
        return client.post().uri(path).header("Cookie", session("00000001-0000-7000-8000-000000000003")).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
    }

    private String put(String path, String body) {
        return client.put().uri(path).header("Cookie", session("00000001-0000-7000-8000-000000000003")).header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
    }

    private JsonNode scheduleRow(String id) throws Exception {
        JsonNode index = mapper.readTree(client.get().uri("/api/schedules?range=day")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        for (JsonNode row : index.path("schedules")) {
            if (id.equals(row.path("id").asString())) return row;
        }
        throw new AssertionError("Schedule was missing from the index: " + id);
    }

    private String session(String userId) {
        String header = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        return header.substring(0, header.indexOf(';'));
    }

    private void moveClock(String at) {
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("at", at, "frozen", true)).exchange().expectStatus().isOk();
    }

    private void queueSeededSchedule(String id) {
        String cadence = jdbc.queryForObject("SELECT cadence::text FROM schedules WHERE id=?", String.class, id);
        scheduleQueue.queue(dsl, id, scheduleQueue.cadence(cadence), Instant.parse("2026-06-25T08:40:00Z"));
    }
}

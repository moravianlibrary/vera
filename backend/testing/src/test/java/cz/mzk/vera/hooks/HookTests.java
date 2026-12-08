package cz.mzk.vera.hooks;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.fakes.FakeRecords;
import cz.mzk.vera.testing.seeds.SeedReader;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import cz.mzk.vera.domain.events.EventCode;
import cz.mzk.vera.events.EventInput;
import cz.mzk.vera.events.EventRecorder;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import java.time.Clock;
import java.net.URI;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

// HOOK-model; HOOK-retry; HOOK-delivery-states; ACT-hook-save; ACT-hook-pause.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class HookTests {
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
    private EventRecorder events;
    @Autowired
    private Clock clock;
    @Autowired
    private JsonMapper json;
    @Autowired
    private FakeRecords fakeRecords;
    @Autowired
    private SeedReader seedReader;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void hookReadsMatchTheRecording() throws Exception {
        runScenario("reads");
    }

    @Test
    void channelTestReportsAnswerRefusalAndUnavailability() throws Exception {
        String recipient = "hook-test-result@example.test";
        var answered = testChannel(recipient);
        assertThat(answered.path("sent").asBoolean()).isTrue();
        assertThat(answered.path("detail").asString()).isEqualTo("Test delivered");
        assertThat(answered.path("durationMs").asLong()).isGreaterThanOrEqualTo(0);

        JsonNode seed = seedReader.read("base");
        ObjectNode rejected = (ObjectNode) seed.deepCopy();
        rejected.withObject("faults").withObject("deliveryChannel").putArray("rejectedRecipients").add(recipient);
        fakeRecords.reset(rejected);
        var refused = testChannel(recipient);
        assertThat(refused.path("sent").asBoolean()).isFalse();
        assertThat(refused.path("detail").asString()).isEqualTo("Recipient rejected.");

        ObjectNode unavailable = (ObjectNode) seed.deepCopy();
        unavailable.withObject("faults").withObject("deliveryChannel").putArray("unavailableInstances")
                .add("00000010-0000-7000-8000-000000000016");
        fakeRecords.reset(unavailable);
        var unavailableResult = testChannel(recipient);
        assertThat(unavailableResult.path("sent").asBoolean()).isFalse();
        assertThat(unavailableResult.path("detail").asString()).isEqualTo("Delivery channel unavailable.");
    }

    @Test
    void lifecycleAndDeliveryActsMatchTheRecordingAndWriteConfigurationAudit() throws Exception {
        runScenario("admin-hook-lifecycle-and-delivery-actions");
        assertThat(auditCodes()).contains("hook.created", "hook.changed", "hook.paused", "hook.resumed",
                "hook.deleted");
    }

    @Test
    void hookRefusalsMatchTheRecordingWithoutConfigurationWrites() throws Exception {
        runScenario("hook-refusals");
    }

    @Test
    void retryOfExhaustedDeliveryMatchesTheRecording() throws Exception {
        runScenario("admin-retries-an-exhausted-delivery");
        assertThat(jdbc.queryForObject("SELECT detail FROM hook_attempts WHERE delivery_id='00000023-0000-7000-8000-000000000014' "
                + "ORDER BY position DESC LIMIT 1", String.class))
                .isEqualTo("connect ETIMEDOUT ops.internal:443");
    }

    @Test
    void exponentialRetryWaitsOneTwoAndFourMinutesThenGivesUp() throws Exception {
        runScenario("admin-retries-an-exhausted-delivery");
        advanceMinutes(1);
        runJobs();
        assertDelivery("waiting", 2);
        advanceMinutes(2);
        runJobs();
        assertDelivery("waiting", 3);
        advanceMinutes(4);
        runJobs();
        assertDelivery("waiting", 4);
        advanceMinutes(8);
        runJobs();
        assertDelivery("gave_up", 5);
    }

    @Test
    void fixedRetryWaitsFiveMinutes() throws Exception {
        runScenario("admin-retries-an-exhausted-delivery");
        jdbc.update("UPDATE hooks SET retry=?::jsonb WHERE id='00000020-0000-7000-8000-aaaaaaaaaa03'",
                "{\"attempts\":3,\"backoff\":\"fixed\"}");
        advanceMinutes(1);
        runJobs();
        assertDelivery("waiting", 2);
        advanceMinutes(4);
        runJobs();
        assertDelivery("waiting", 2);
        advanceMinutes(1);
        runJobs();
        assertDelivery("gave_up", 3);
    }

    @Test
    void discardOfExhaustedDeliveryMatchesTheRecording() throws Exception {
        runScenario("admin-discards-an-exhausted-delivery");
    }

    @Test
    void recordedListEventMatchesAndSendsThroughTheChannelJob() throws Exception {
        String hookId = createHook("Test list hook", null, Map.of());
        createList("Hook event list");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE hook_id=?", String.class, hookId))
                .isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT payload->>'schema' FROM outbox WHERE recipient='#hook-tests'",
                String.class)).isEqualTo("vera.hook/1");
        assertThat(jdbc.queryForObject("SELECT payload ? 'manageUrl' FROM outbox WHERE recipient='#hook-tests'",
                Boolean.class)).isFalse();
    }

    @Test
    void exportProfileDeliversTheListFileAsAMailAttachment() throws Exception {
        configureTestExportProfile();
        String hookId = createExportHook("00000010-0000-7000-8000-000000000099",
                "00000010-0000-7000-8000-000000000016");
        String iterationId = jdbc.queryForObject("SELECT id FROM iterations WHERE list_id IS NULL ORDER BY id LIMIT 1",
                String.class);
        createListWithMember("Hook export list", iterationId);
        runJobs();
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE hook_id=?", String.class, hookId))
                .isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT payload->'attachments'->0->>'name' FROM outbox WHERE recipient='hooks@example.test'",
                String.class)).isEqualTo("export.csv");
        assertThat(jdbc.queryForObject("SELECT payload->'attachments'->0->>'content' FROM outbox WHERE recipient='hooks@example.test'",
                String.class)).isNotBlank();
    }

    @Test
    void exportProfileRefusesAChannelThatDoesNotTakeFiles() throws Exception {
        configureTestExportProfile();
        Map<String, Object> draft = draft(Map.of());
        draft.put("events", List.of("list.created"));
        draft.put("channelId", "00000010-0000-7000-8000-000000000018");
        draft.put("recipient", "#hook-tests");
        draft.put("exportProfileId", "00000010-0000-7000-8000-000000000099");
        client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("hook.channel_files");
    }

    @Test
    void twoListEventsWithinTheBatchWindowMakeOneDelivery() {
        String hookId = createHook("Batched list hook", Map.of("waitMinutes", 1,
                "maxMinutes", 5, "by", "all"), Map.of());
        createList("First batched list");
        createList("Second batched list");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT jsonb_array_length(events) FROM hook_deliveries WHERE hook_id=?",
                Integer.class, hookId)).isEqualTo(2);
    }

    @Test
    void pausedHookAndDisabledChannelHoldDeliveriesUntilResumed() {
        String adminCookie = session("00000001-0000-7000-8000-000000000003");
        String hookId = createHook("Held list hook", null, Map.of());
        client.post().uri("/api/hooks/" + hookId + "/pause").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("reason", "test pause"))
                .exchange().expectStatus().isOk();
        createList("List while paused");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isZero();
        client.post().uri("/api/hooks/" + hookId + "/resume").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        jdbc.update("UPDATE plugin_instances SET is_enabled=false WHERE id='00000010-0000-7000-8000-000000000018'");
        createList("List while channel disabled");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE hook_id=?", String.class, hookId))
                .isEqualTo("waiting");
        assertThat(jdbc.queryForObject("SELECT attempts FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isZero();
        jdbc.update("UPDATE plugin_instances SET is_enabled=true WHERE id='00000010-0000-7000-8000-000000000018'");
        client.post().uri("/api/hooks/" + hookId + "/pause").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("reason", "channel enabled"))
                .exchange().expectStatus().isOk();
        client.post().uri("/api/hooks/" + hookId + "/resume").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        runJobs();
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE hook_id=?", String.class, hookId))
                .isEqualTo("sent");
    }

    @Test
    void documentsConditionMatchesCategorySubtreeAndRejectsOutside() throws Exception {
        String hookId = createHook("Filtered document hook", null,
                Map.of("documents", Map.of("category", "00000005-0000-7000-8000-000000000002")));
        String insideIteration = jdbc.queryForObject("WITH RECURSIVE descendants(id) AS ("
                + "SELECT '00000005-0000-7000-8000-000000000002'::uuid UNION ALL SELECT c.id FROM categories c JOIN descendants d ON c.parent_id=d.id) "
                + "SELECT i.id FROM iterations i JOIN descendants d ON d.id=i.category_id "
                + "ORDER BY i.id LIMIT 1", String.class);
        String outsideIteration = jdbc.queryForObject("WITH RECURSIVE descendants(id) AS ("
                + "SELECT '00000005-0000-7000-8000-000000000002'::uuid UNION ALL SELECT c.id FROM categories c JOIN descendants d ON c.parent_id=d.id) "
                + "SELECT i.id FROM iterations i WHERE i.category_id NOT IN (SELECT id FROM descendants) "
                + "ORDER BY i.id LIMIT 1", String.class);
        record(EventCode.ITERATION_PUBLISHED, "iteration", insideIteration, "condition-inside");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(1);
        jdbc.update("DELETE FROM hook_deliveries WHERE hook_id=?", hookId);
        record(EventCode.ITERATION_PUBLISHED, "iteration", outsideIteration, "condition-outside");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isZero();
    }

    @Test
    void documentsConditionMatchesARecordEventOnTheDocument() throws Exception {
        String hookId = createHook("Filtered record hook", null,
                Map.of("documents", Map.of("category", "00000005-0000-7000-8000-000000000002")));
        jdbc.update("UPDATE hooks SET events='[\"document.relinked\"]'::jsonb WHERE id=?", hookId);
        String insideDocument = jdbc.queryForObject("WITH RECURSIVE descendants(id) AS ("
                + "SELECT '00000005-0000-7000-8000-000000000002'::uuid UNION ALL SELECT c.id FROM categories c JOIN descendants d ON c.parent_id=d.id) "
                + "SELECT i.document_id FROM iterations i JOIN descendants d ON d.id=i.category_id "
                + "ORDER BY i.id LIMIT 1", String.class);
        record(EventCode.DOCUMENT_RELINKED, "document", insideDocument, "condition-record");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(1);
    }

    @Test
    void requestConditionMatchesDeclinedRequests() throws Exception {
        String hookId = createHook("Declined request hook", null,
                Map.of("requests", Map.of("decision", "Denied")));
        String requestId = jdbc.queryForObject("SELECT id FROM requests WHERE decision='Denied' ORDER BY id LIMIT 1",
                String.class);
        record(EventCode.REQUEST_DECLINED, "request", requestId, "00000024-0000-7000-8000-000000000001");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(1);
    }

    @Test
    void emptyConditionsTakeEverySelectedEvent() throws Exception {
        String hookId = createHook("Unfiltered hook", null, Map.of());
        createList("Unfiltered list");
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(1);
    }

    @Test
    void unknownConditionParameterIsRefused() {
        Map<String, Object> invalid = draft(Map.of("tasks", Map.of("unknown", "value")));
        client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(invalid).exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("hook.condition_invalid");
    }

    @Test
    void documentsConditionAcceptsAPropertyFilter() {
        String property = jdbc.queryForObject("SELECT key FROM property_definitions ORDER BY key LIMIT 1",
                String.class);
        String hookId = createHook("Property document hook", null,
                Map.of("documents", Map.of("p." + property + ".none", "1")));
        assertThat(hookId).isNotBlank();
    }

    @Test
    void conditionWithoutAnEventOfItsKindIsRefused() {
        Map<String, Object> invalid = draft(Map.of("lists", Map.of("state", "Planned")));
        invalid.put("events", List.of("request.created"));
        client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(invalid).exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("hook.condition_kind");
    }

    private void record(EventCode code, String kind, String subjectId, String correlation) throws Exception {
        String data = code == EventCode.REQUEST_DECLINED ? "{\"batchSize\":null}"
                : code == EventCode.DOCUMENT_RELINKED ? "{\"catalogId\":{\"from\":\"old\",\"to\":\"new\"}}"
                : "{\"link\":{\"id\":\"00000025-0000-7000-8000-000000000001\",\"url\":\"https://example.test/item\"}}";
        events.record(new EventInput(code, kind, subjectId, null, new EventInput.System(), correlation,
                clock.instant(), json.readTree(data), null));
    }

    @Test
    void userAddressedDeliveryIsSuppressedByRecipientPreference() {
        Map<String, Object> request = jdbc.queryForMap("SELECT id, requester_id FROM requests ORDER BY id LIMIT 1");
        String requestId = request.get("id").toString();
        String requesterId = request.get("requester_id").toString();
        client.patch().uri("/api/session/settings").header("Cookie", session(requesterId))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("notifications",
                        Map.of("doNotSend", true, "hooks", Map.of())))
                .exchange().expectStatus().isOk();
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("name", "User-addressed hook");
        draft.put("events", List.of("request.declined"));
        draft.put("conditions", Map.of());
        draft.put("channelId", "00000010-0000-7000-8000-000000000016");
        draft.put("recipient", "ignored@example.test");
        draft.put("message", "");
        draft.put("batch", null);
        draft.put("retry", Map.of("attempts", 1, "backoff", "fixed"));
        draft.put("recipientPreference", Map.of("label", "Requests", "defaultEnabled", true));
        String hookId = client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
        events.record(new EventInput(EventCode.REQUEST_DECLINED, "request", requestId, null,
                new EventInput.System(), "hook-suppression-test", clock.instant(),
                json.readTree("{\"batchSize\":null}"), null));
        runJobs();
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE hook_id=?", String.class, hookId))
                .isEqualTo("suppressed");
    }

    @Test
    void publishedIterationAddressesDistinctAskersByTheirEmailAndRespectsEachPreference() {
        String iterationId = dsl.select(cz.mzk.vera.db.tables.Tables.ITERATIONS.ID)
                .from(cz.mzk.vera.db.tables.Tables.ITERATIONS).orderBy(cz.mzk.vera.db.tables.Tables.ITERATIONS.ID)
                .limit(1).fetchOne(cz.mzk.vera.db.tables.Tables.ITERATIONS.ID);
        List<Map<String, Object>> recipients = jdbc.queryForList("SELECT id,email FROM users WHERE email IS NOT NULL ORDER BY id LIMIT 2");
        assertThat(recipients).hasSize(2);
        String firstUser = recipients.get(0).get("id").toString();
        String secondUser = recipients.get(1).get("id").toString();
        String approvedRequest = jdbc.queryForObject("SELECT id FROM requests ORDER BY id LIMIT 1", String.class);
        String duplicateRequest = jdbc.queryForObject("SELECT id FROM requests WHERE id<>? ORDER BY id LIMIT 1",
                String.class, approvedRequest);
        jdbc.update("UPDATE requests SET requester_id=?,iteration_id=?,tracks_iteration_id=NULL WHERE id=?",
                firstUser, iterationId, approvedRequest);
        jdbc.update("UPDATE requests SET requester_id=?,decision='Duplicate',iteration_relation='Tracks',iteration_id=NULL,tracks_iteration_id=? WHERE id=?",
                secondUser, iterationId, duplicateRequest);
        String noEmailUser = jdbc.queryForObject("SELECT id FROM users WHERE email IS NULL ORDER BY id LIMIT 1", String.class);
        String noEmailRequest = jdbc.queryForObject("SELECT id FROM requests WHERE id NOT IN (?,?) ORDER BY id LIMIT 1",
                String.class, approvedRequest, duplicateRequest);
        jdbc.update("UPDATE requests SET requester_id=? WHERE id=?", noEmailUser, noEmailRequest);
        client.patch().uri("/api/session/settings").header("Cookie", session(secondUser))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("notifications",
                        Map.of("doNotSend", true, "hooks", Map.of())))
                .exchange().expectStatus().isOk();
        Map<String, Object> draft = draft(Map.of());
        draft.put("name", "Iteration askers");
        draft.put("events", List.of("iteration.published"));
        draft.put("channelId", "00000010-0000-7000-8000-000000000016");
        draft.put("recipient", "ignored@example.test");
        draft.put("recipientPreference", Map.of("label", "Requests", "defaultEnabled", true));
        String hookId = client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
        events.record(new EventInput(EventCode.ITERATION_PUBLISHED, "iteration", iterationId, null,
                new EventInput.System(), "hook-iteration-askers-test", clock.instant(),
                json.readTree("{\"link\":{\"id\":\"" + iterationId + "\",\"url\":\"https://example.test/item\"}}"), null));
        runJobs();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hook_deliveries WHERE hook_id=?", Integer.class, hookId))
                .isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT state FROM hook_deliveries WHERE hook_id=? ORDER BY recipient", String.class, hookId))
                .containsExactlyInAnyOrder("sent", "suppressed");
    }

    @Test
    void userAddressedHookEnvelopeCarriesItsStoredAbsoluteManageLink() throws Exception {
        Map<String, Object> request = jdbc.queryForMap("SELECT r.id, r.requester_id FROM requests r JOIN users u ON u.id=r.requester_id "
                + "WHERE u.email IS NOT NULL ORDER BY r.id LIMIT 1");
        String requestId = request.get("id").toString();
        client.patch().uri("/api/session/settings").header("Cookie", session(request.get("requester_id").toString()))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("notifications",
                        Map.of("doNotSend", false, "noHookEmail", false, "hooks", Map.of())))
                .exchange().expectStatus().isOk();
        jdbc.update("UPDATE user_settings SET settings=settings || '{\"language\":\"en\"}'::jsonb WHERE user_id=?",
                request.get("requester_id").toString());
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("name", "User-addressed hook link");
        draft.put("events", List.of("request.declined"));
        draft.put("conditions", Map.of());
        draft.put("channelId", "00000010-0000-7000-8000-000000000017");
        draft.put("recipient", "ignored@example.test");
        draft.put("message", "");
        draft.put("batch", null);
        draft.put("retry", Map.of("attempts", 1, "backoff", "fixed"));
        draft.put("recipientPreference", Map.of("label", "Requests", "defaultEnabled", true));
        String hookId = client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
        events.record(new EventInput(EventCode.REQUEST_DECLINED, "request", requestId, null,
                new EventInput.System(), "hook-manage-link-test", clock.instant(),
                json.readTree("{\"batchSize\":null}"), null));
        runJobs();
        String url = jdbc.queryForObject("SELECT payload->>'manageUrl' FROM outbox WHERE recipient=(SELECT recipient FROM hook_deliveries WHERE hook_id=?)",
                String.class, hookId);
        assertThat(url).startsWith("http://localhost").contains("/email-notifications/");
        assertThat(jdbc.queryForObject("SELECT payload->>'manageLabel' FROM outbox WHERE recipient=(SELECT recipient FROM hook_deliveries WHERE hook_id=?)",
                String.class, hookId)).isEqualTo("Manage notifications");
        assertThat(jdbc.queryForObject("SELECT manage_notifications_url FROM hook_deliveries WHERE hook_id=?",
                String.class, hookId)).isEqualTo(url);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE hook_id=?", Integer.class,
                hookId)).isEqualTo(1);
    }

    @Test
    void failedUserAddressedHookSendDoesNotStoreItsToken() throws Exception {
        JsonNode seed = seedReader.read("base");
        ObjectNode changed = (ObjectNode) seed.deepCopy();
        changed.withObject("faults").withObject("deliveryChannel").putArray("unavailableInstances")
                .add("00000010-0000-7000-8000-000000000017");
        fakeRecords.reset(changed);
        String requestId = jdbc.queryForObject("SELECT id FROM requests ORDER BY id LIMIT 1", String.class);
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("name", "Failed user-addressed hook");
        draft.put("events", List.of("request.declined"));
        draft.put("conditions", Map.of());
        draft.put("channelId", "00000010-0000-7000-8000-000000000017");
        draft.put("recipient", "ignored@example.test");
        draft.put("message", "");
        draft.put("batch", null);
        draft.put("retry", Map.of("attempts", 1, "backoff", "fixed"));
        draft.put("recipientPreference", Map.of("label", "Requests", "defaultEnabled", true));
        String hookId = client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
        events.record(new EventInput(EventCode.REQUEST_DECLINED, "request", requestId, null,
                new EventInput.System(), "hook-manage-link-failed-send", clock.instant(),
                json.readTree("{\"batchSize\":null}"), null));

        runJobs();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_tokens WHERE hook_id=?",
                Integer.class, hookId)).isZero();
    }

    private void runScenario(String name) throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-hooks.json").toFile());
        JsonNode scenario = scenario(recording, name);
        assertThat(scenario).as(name).isNotNull();
        Map<String, String> cookies = new HashMap<>();
        for (JsonNode call : scenario.path("calls")) {
            String method = call.path("method").asString();
            String path = call.path("path").asString();
            String user = call.path("as").asString();
            if (path.startsWith("/api/plugin-instances/")) {
                String instanceId = path.substring("/api/plugin-instances/".length(), path.lastIndexOf('/'));
                boolean enabled = path.endsWith("/enable");
                jdbc.update("UPDATE plugin_instances SET is_enabled=? WHERE id=?", enabled, instanceId);
                continue;
            }
            RestTestClient.RequestBodySpec request = client.method(HttpMethod.valueOf(method))
                    .uri(URI.create(path)).header("Cookie", cookies.computeIfAbsent(user, this::session));
            if (call.has("requestBody")) {
                request.contentType(MediaType.APPLICATION_JSON).body(call.path("requestBody").toString());
            }
            var response = request.exchange().expectBody(String.class).returnResult();
            assertThat(response.getStatus().value()).as(name + " " + path).isEqualTo(call.path("status").asInt());
            if (call.has("body")) {
                JsonNode actual = mapper.readTree(response.getResponseBody());
                if ("/api/hooks/test".equals(path)) {
                    assertThat(actual.path("durationMs").isNumber()).isTrue();
                    assertThat(actual.path("durationMs").asLong()).isGreaterThanOrEqualTo(0);
                    ((ObjectNode) actual).remove("durationMs");
                    ((ObjectNode) call.path("body")).remove("durationMs");
                }
                assertRecording(call.path("body"), actual, name + " " + path);
            }
            if (call.has("code")) {
                JsonNode actual = mapper.readTree(response.getResponseBody());
                assertThat(actual.path("code").asString()).as(name + " " + path)
                        .isEqualTo(call.path("code").asString());
            }
        }
    }

    private JsonNode scenario(JsonNode recording, String name) {
        for (JsonNode item : recording.path("scenarios")) {
            if (name.equals(item.path("name").asString())) {
                return item;
            }
        }
        return null;
    }

    private String session(String userId) {
        var response = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult();
        return response.getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    private void assertRecording(JsonNode expected, JsonNode actual, String pointer) {
        if (expected.isString() && expected.asString().startsWith("<") && expected.asString().endsWith(">")) {
            return;
        }
        if (expected.isObject()) {
            assertThat(actual.isObject()).as("object at %s", pointer).isTrue();
            assertThat(actual.size()).as("fields at %s", pointer).isEqualTo(expected.size());
            expected.properties().forEach(entry -> assertRecording(entry.getValue(), actual.path(entry.getKey()),
                    pointer + "." + entry.getKey()));
        } else if (expected.isArray()) {
            assertThat(actual.size()).as("array at %s", pointer).isEqualTo(expected.size());
            for (int index = 0; index < expected.size(); index++) {
                assertRecording(expected.get(index), actual.get(index), pointer + "[" + index + "]");
            }
        } else if (expected.isNumber() && actual.isNumber()) {
            assertThat(actual.decimalValue().compareTo(expected.decimalValue())).as("number at %s", pointer).isZero();
        } else {
            assertThat(actual).as("value at %s", pointer).isEqualTo(expected);
        }
    }

    private java.util.List<String> auditCodes() {
        return jdbc.query("SELECT record->>'code' FROM audit_outbox ORDER BY id",
                (row, index) -> row.getString(1));
    }

    private JsonNode testChannel(String recipient) {
        Map<String, Object> draft = draft(Map.of());
        draft.put("channelId", "00000010-0000-7000-8000-000000000016");
        draft.put("recipient", recipient);
        return client.post().uri("/api/hooks/test").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private void runJobs() {
        client.post().uri("/_engine/jobs/run").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of()).exchange().expectStatus().isOk();
    }

    private String createHook(String name, Map<String, Object> batch, Map<String, Object> conditions) {
        Map<String, Object> draft = draft(conditions);
        draft.put("name", name);
        String event = conditions.containsKey("documents") ? "iteration.published"
                : conditions.containsKey("requests") ? "request.declined" : "list.created";
        draft.put("events", List.of(event));
        draft.put("batch", batch);
        return client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
    }

    private String createExportHook(String profileId, String channelId) throws Exception {
        Map<String, Object> draft = draft(Map.of());
        draft.put("name", "Export list hook");
        draft.put("events", List.of("list.created"));
        draft.put("channelId", channelId);
        draft.put("recipient", "hooks@example.test");
        draft.put("exportProfileId", profileId);
        return client.post().uri("/api/hooks").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(draft).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody().path("id").asString();
    }

    private void configureTestExportProfile() {
        dsl.insertInto(PLUGIN_IMPLEMENTATIONS)
                .set(PLUGIN_IMPLEMENTATIONS.ID, "cz.mzk.vera.test-export-profile")
                .set(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID, "cz.mzk.vera.test-export-profile")
                .set(PLUGIN_IMPLEMENTATIONS.NAME, "TestExportProfile")
                .set(PLUGIN_IMPLEMENTATIONS.KIND, "ExportProfile")
                .set(PLUGIN_IMPLEMENTATIONS.POSITION, 99)
                .set(PLUGIN_IMPLEMENTATIONS.VERSIONS, JSONB.valueOf("""
                        [{"version":"1.0.0","contractVersion":"1.6","declares":{"exportRecords":["documents","listMembers"]}}]
                        """))
                .execute();
        dsl.insertInto(PLUGIN_INSTANCES)
                .set(PLUGIN_INSTANCES.ID, "00000010-0000-7000-8000-000000000099")
                .set(PLUGIN_INSTANCES.NAME, "Test hook export")
                .set(PLUGIN_INSTANCES.NAMES, JSONB.valueOf("{\"en\":\"Test hook export\",\"cs\":\"Testovací export\"}"))
                .set(PLUGIN_INSTANCES.IMPLEMENTATION_ID, "cz.mzk.vera.test-export-profile")
                .set(PLUGIN_INSTANCES.CONFIGURATION, JSONB.valueOf("{\"records\":\"documents,listMembers\",\"fields\":\"document.title\",\"headings\":\"Title\"}"))
                .set(PLUGIN_INSTANCES.SETTINGS, (JSONB) null)
                .set(PLUGIN_INSTANCES.TRIGGERS, JSONB.valueOf("[]"))
                .set(PLUGIN_INSTANCES.IS_ENABLED, true)
                .set(PLUGIN_INSTANCES.IS_DELETED, false)
                .set(PLUGIN_INSTANCES.CREATED_AT, java.time.OffsetDateTime.parse("2026-06-25T08:40:00Z"))
                .set(PLUGIN_INSTANCES.POSITION, 99)
                .execute();
    }

    private void createListWithMember(String name, String iterationId) {
        createList(name);
        String listId = jdbc.queryForObject("SELECT id FROM digitization_lists WHERE name=?", String.class, name);
        jdbc.update("UPDATE iterations SET list_id=?, former_list_name=NULL WHERE id=?", listId, iterationId);
    }

    private Map<String, Object> draft(Map<String, Object> conditions) {
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("name", "Test hook");
        draft.put("events", List.of("run.failed"));
        draft.put("conditions", conditions);
        draft.put("channelId", "00000010-0000-7000-8000-000000000018");
        draft.put("recipient", "#hook-tests");
        draft.put("message", "");
        draft.put("batch", null);
        draft.put("retry", Map.of("attempts", 1, "backoff", "fixed"));
        return draft;
    }

    private void createList(String name) {
        client.post().uri("/api/digitization-lists").header("Cookie", session("00000001-0000-7000-8000-000000000002"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of(
                        "name", name, "startsOn", "2026-06-29", "endsOn", "2026-06-30",
                        "targetPages", 1, "memberIds", List.of()))
                .exchange().expectStatus().isCreated();
    }

    private void advanceMinutes(int minutes) {
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("advance", Map.of("minutes", minutes))).exchange().expectStatus().isOk();
    }

    private void assertDelivery(String state, int attempts) {
        assertThat(jdbc.queryForObject("SELECT state FROM hook_deliveries WHERE id='00000023-0000-7000-8000-000000000014'", String.class))
                .isEqualTo(state);
        assertThat(jdbc.queryForObject("SELECT attempts FROM hook_deliveries WHERE id='00000023-0000-7000-8000-000000000014'", Integer.class))
                .isEqualTo(attempts);
    }
}

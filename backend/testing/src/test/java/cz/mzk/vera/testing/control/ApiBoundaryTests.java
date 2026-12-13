package cz.mzk.vera.testing.control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.session.SessionFilter;
import java.net.URI;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import cz.mzk.vera.web.ContractFilter;
import cz.mzk.vera.web.RouteCheck;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

// ACCESS-login-page; ACCESS-login-return; 00000019-0000-7000-8000-000000000014.
@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ApiBoundaryTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Autowired
    private ContractFilter contract;

    @Autowired
    private RouteCheck routes;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void resetBase() {
        client.post().uri("/_engine/reset").contentType(MediaType.APPLICATION_JSON)
                .body("{\"seed\":\"base\",\"frozen\":true}")
                .exchange().expectStatus().isOk();
    }

    @Test
    void checksUnknownWrongMethodMalformedAndInvalidRequests() {
        client.get().uri("/api/not-an-operation").exchange().expectStatus().isNotFound()
                .expectBody().jsonPath("$.detail").isEqualTo("No endpoint answers /not-an-operation.");
        client.post().uri("/api/login").exchange().expectStatus().isEqualTo(405)
                .expectBody().jsonPath("$.detail").isEqualTo("/login does not answer POST.");
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON).body("not json")
                .exchange().expectStatus().isBadRequest().expectBody()
                .jsonPath("$.detail").isEqualTo("The body is not JSON.");
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON).body("{}")
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.detail").exists().jsonPath("$.errors[0].pointer").isEqualTo("/username");
        client.get().uri("/api/login?unexpected=yes").exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.errors[0].pointer").isEqualTo("");
        client.get().uri("/api/plugins/inputs/custody").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/plugins/suggestions/documentType").exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/plugins/instances/try").contentType(MediaType.APPLICATION_JSON)
                .body("{\"implementationId\":\"cz.mzk.vera.jq-custody\",\"version\":\"1.0.0\","
                        + "\"configuration\":{\"expr\":\"true\"},\"documentId\":\"missing\"}")
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void aBodyTheContractAcceptsButJavaCannotReadIsRefusedWithAProblemType() {
        // Found by fuzzing: a text map keyed by a lone surrogate passed the request contract and then
        // failed to bind, and Spring's own problem had no type, so the answer check made it a 500.
        String admin = sessionCookie("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/access/roles").header("Cookie", admin).contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"\\uda26`\":[]},\"descriptions\":{},\"grants\":[]}")
                .exchange().expectStatus().isBadRequest().expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/bad_request")
                .jsonPath("$.code").isEqualTo("bad_request");
    }

    @Test
    void announcementIsPublicToReadAndRequiresSignInToChange() {
        client.get().uri("/api/announcement").exchange().expectStatus().isOk()
                .expectBody(String.class).isEqualTo("null");
        client.put().uri("/api/announcement").contentType(MediaType.APPLICATION_JSON)
                .body("{\"texts\":{\"en\":\"Notice\"},\"severity\":\"info\",\"showUntil\":null}")
                .exchange().expectStatus().isUnauthorized();
        client.delete().uri("/api/announcement").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void announcementCanBeReplacedExpiredRemovedAndIsAudited() {
        String admin = sessionCookie("00000001-0000-7000-8000-000000000003");
        String reader = sessionCookie("00000001-0000-7000-8000-000000000005");
        String first = "{\"texts\":{\"en\":\"Catalog copying\"},\"severity\":\"warning\","
                + "\"showUntil\":\"2030-12-12T17:00:00Z\"}";
        client.put().uri("/api/announcement").header("Cookie", reader).contentType(MediaType.APPLICATION_JSON)
                .body(first).exchange().expectStatus().isForbidden();
        client.put().uri("/api/announcement").header("Cookie", admin).contentType(MediaType.APPLICATION_JSON)
                .body(first).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.texts.en").isEqualTo("Catalog copying")
                .jsonPath("$.showUntil").isEqualTo("2030-12-12T17:00:00Z");
        client.get().uri("/api/announcement").exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.texts.en").isEqualTo("Catalog copying").jsonPath("$.setBy").doesNotExist();
        jdbc.update("UPDATE system_announcement SET show_until='2020-01-01T00:00:00Z'");
        client.get().uri("/api/announcement").exchange().expectStatus().isOk().expectBody(String.class).isEqualTo("null");
        client.put().uri("/api/announcement").header("Cookie", admin).contentType(MediaType.APPLICATION_JSON)
                .body("{\"texts\":{\"cs\":\"Katalog se kopíruje\"},\"severity\":\"info\",\"showUntil\":null}")
                .exchange().expectStatus().isOk();
        client.get().uri("/api/announcement").exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.texts.cs").isEqualTo("Katalog se kopíruje").jsonPath("$.showUntil").isEmpty();
        client.put().uri("/api/announcement").header("Cookie", admin).contentType(MediaType.APPLICATION_JSON)
                .body("{\"texts\":{\"en\":\"Past\"},\"severity\":\"info\","
                        + "\"showUntil\":\"2020-01-01T00:00:00Z\"}")
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code")
                .isEqualTo("announcement.show_until_past");
        client.delete().uri("/api/announcement").header("Cookie", reader).exchange().expectStatus().isForbidden();
        client.delete().uri("/api/announcement").header("Cookie", admin).exchange().expectStatus().isNoContent();
        client.get().uri("/api/announcement").exchange().expectStatus().isOk().expectBody(String.class).isEqualTo("null");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE code='announcement.set'", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM events WHERE code='announcement.removed'", Integer.class)).isEqualTo(1);
    }

    private String sessionCookie(String userId) {
        String setCookie = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body("{\"userId\":\"" + userId + "\"}").exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    @Test
    void rejectsNulCharactersInQueryBeforeController() {
        client.get().uri(URI.create("/api/login?x=%00"))
                .exchange().expectStatus().isEqualTo(422).expectHeader().contentType("application/problem+json")
                .expectBody().jsonPath("$.code").isEqualTo("invalid");
    }

    @Test
    void refusesUnrepresentableRetentionAndUnknownSettings() {
        String cookie = openU3Session();
        client.put().uri("/api/tasks/retention").header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body("{\"days\":2.8e14,\"failedDays\":7}").exchange().expectStatus().isEqualTo(422)
                .expectHeader().contentType("application/problem+json").expectBody()
                .jsonPath("$.errors[0].pointer").isEqualTo("/days");
        client.patch().uri("/api/session/settings").header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body("{\"unexpected\":true}").exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.errors[0].code").isEqualTo("unrecognized_keys");
    }

    @Test
    void refusesCustodyWithoutNameAndRoleWithoutGrants() {
        String cookie = openU3Session();
        client.post().uri("/api/access/custodies").header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body("{\"descriptions\":{}}").exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.errors[0].pointer").isEqualTo("/names");
        client.post().uri("/api/access/roles").header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON)
                .body("{\"names\":{\"en\":\"Empty\"},\"descriptions\":{},"
                        + "\"proposalBatchLimit\":null,\"proposalDailyLimit\":null}")
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.errors[0].pointer").isEqualTo("/grants");
    }

    @Test
    void refusesFuzzedBodiesAcrossReportedOperations() {
        String cookie = openU3Session();
        expectInvalidBody("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020",
                "POST", cookie, "{\"text\":{}}");
        expectInvalidBody("/api/proposals/lookup", "POST", cookie, "{\"items\":{}}");
        expectInvalidBody("/api/proposals/record-link", "POST", cookie,
                "{\"catalogInstanceId\":{},\"link\":\"x\"}");
        expectInvalidBody("/api/proposals/barcode", "POST", cookie, "{\"\":1}");
        expectInvalidBody("/api/iterations/00000018-0000-7000-8000-000000000011/page-count",
                "POST", cookie, "{\"pages\":1e308}");
        expectInvalidBody("/api/access/custodies/00000004-0000-7000-8000-000000000001", "PUT", cookie,
                "{\"names\":{\"en\":\"x\"},\"descriptions\":{},\"\":1}");
        expectInvalidBody("/api/access/roles/admin", "PUT", cookie,
                "{\"names\":{\"en\":\"x\"},\"descriptions\":{},\"grants\":[],"
                        + "\"proposalBatchLimit\":null,\"proposalDailyLimit\":null,\"\":1}");
    }

    private void expectInvalidBody(String path, String method, String cookie, String body) {
        var request = method.equals("PUT") ? client.put().uri(path) : client.post().uri(path);
        request.header("Cookie", cookie).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().expectStatus().isEqualTo(422).expectHeader()
                .contentType("application/problem+json").expectBody().jsonPath("$.code").isEqualTo("invalid");
    }

    @Test
    void mapsSchemaEnumAndExclusiveMinimumToRecordedZodMessages() {
        client.post().uri("/api/projects/00000006-0000-7000-8000-000000000008/approve").contentType(MediaType.APPLICATION_JSON)
                .body("{\"priority\":\"Immediate\"}").exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.errors[0].pointer").isEqualTo("/priority")
                .jsonPath("$.errors[0].code").isEqualTo("invalid_value")
                .jsonPath("$.errors[0].detail")
                .isEqualTo("Invalid option: expected one of \"Low\"|\"Normal\"|\"High\"|\"Urgent\"");
        client.post().uri("/api/projects/00000006-0000-7000-8000-000000000008/preview").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"x\",\"description\":\"\",\"startsOn\":\"2026-01-01\","
                        + "\"endsOn\":\"2026-01-02\",\"targetPages\":0}")
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.errors[0].pointer").isEqualTo("/targetPages")
                .jsonPath("$.errors[0].code").isEqualTo("too_small")
                .jsonPath("$.errors[0].detail").isEqualTo("Too small: expected number to be >0")
                .jsonPath("$.errors.length()").isEqualTo(1);
    }

    @Test
    void servesRecordedLoginSessionAndOperationNames() throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-sign-in.json").toFile());
        JsonNode expectedLogin = recording.path("scenarios").get(0).path("calls").get(0).path("body").deepCopy();
        expectedLogin.forEach(instance -> {
            String id = instance.path("instanceId").asString();
            if (id.startsWith("pi")) {
                ((ObjectNode) instance).put("instanceId", "00000010-0000-7000-8000-%012d".formatted(
                        Integer.parseInt(id.substring(2))));
            }
        });
        JsonNode login = mapper.readTree(client.get().uri("/api/login").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(login).isEqualTo(expectedLogin);
        jdbc.update("UPDATE plugin_instances SET is_enabled=false WHERE id='00000010-0000-7000-8000-000000000041'");
        assertThat(client.get().uri("/api/login").exchange().expectStatus().isOk().expectBody(String.class)
                .returnResult().getResponseBody()).doesNotContain("00000010-0000-7000-8000-000000000041");
        jdbc.update("UPDATE plugin_instances SET is_enabled=true WHERE id='00000010-0000-7000-8000-000000000041'");

        String cookie = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body("{\"userId\":\"00000001-0000-7000-8000-000000000003\"}").exchange().expectStatus().isOk()
                .expectHeader().value("Set-Cookie", value -> assertThat(value).contains("vera_session=")
                        .contains("HttpOnly").contains("SameSite=Lax").contains("Path=/"))
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        String sessionCookie = cookie.substring(0, cookie.indexOf(';'));
        ObjectNode expectedSession = (ObjectNode) recording.path("scenarios").get(0).path("calls").get(1)
                .path("body").deepCopy();
        ((ObjectNode) expectedSession.path("user")).put("id", "00000001-0000-7000-8000-000000000003");
        var sessionResult = client.get().uri("/api/session").header("Cookie", sessionCookie).exchange()
                .expectStatus().isOk().expectHeader().value("Set-Cookie", value -> {
                    assertThat(value).startsWith(sessionCookie).contains("Max-Age=1800").doesNotContain("Secure");
                }).expectBody(String.class).returnResult();
        JsonNode session = mapper.readTree(sessionResult.getResponseBody());
        assertThat(session).isEqualTo(expectedSession);
        JsonNode endpoints = mapper.readTree(client.get().uri("/_engine/endpoints").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        String expectedEndpoints = "[\"accessIndex\",\"account\",\"announcement\",\"announcementRemove\",\"announcementSet\",\"batchApprove\",\"batchRetry\",\"batches\","
                + "\"categories\",\"categoryCreate\",\"categoryCustody\",\"categoryDelete\","
                + "\"categoryImpact\",\"categoryIndex\",\"categoryRefine\",\"categorySave\",\"confirmEmail\","
                + "\"custodyCreate\",\"custodyDelete\",\"custodyImpact\",\"custodyMembers\",\"custodySave\","
                + "\"digitizationListCreate\",\"digitizationListIntake\",\"digitizationListPool\",\"digitizationLists\",\"documentDetail\","
                + "\"documentRecheckRun\",\"documentRelink\",\"documents\",\"exportFields\",\"exportStart\",\"groupCreate\",\"groupMembers\",\"groupSave\",\"groups\","
                + "\"hookCreate\",\"hookDelete\",\"hookDeliveryDiscard\","
                + "\"hookDeliveryRetry\",\"hookPause\",\"hookPreview\",\"hookResume\","
                + "\"hookRetry\",\"hookSave\",\"hookSendNow\",\"hookTest\",\"hooks\","
                + "\"identityDefaultRole\",\"identityLink\",\"identityUnlink\","
                + "\"intentionArchive\",\"intentionCorrection\",\"intentionDelete\",\"intentionDeletion\","
                + "\"intentionIndex\",\"intentionMix\",\"intentionPreview\",\"intentionSave\","
                + "\"intentionTemplateSave\",\"intentionTemplates\",\"intentionUnarchive\",\"intentions\","
                + "\"iterationCancel\",\"iterationOverrule\",\"iterationPageCount\","
                + "\"iterationPrimaryLink\",\"iterationPublish\",\"iterationRecheck\","
                + "\"iterationReclassify\",\"iterationRemoveLink\",\"iterationReplaceLink\","
                + "\"iterationResume\",\"listDelete\",\"listDeletion\",\"listDetail\","
                + "\"listDone\",\"listDonePreview\",\"listGeneration\",\"listGenerators\","
                + "\"listNotDigitizable\",\"listReading\",\"listSave\",\"listShapes\","
                + "\"listStart\",\"lists\","
                + "\"localAccount\","
                + "\"loginCallback\",\"loginEntries\",\"loginForm\",\"loginStart\",\"logout\","
                + "\"messageChannels\",\"messageHandOff\",\"messageSend\","
                + "\"mixArchive\",\"mixCreate\",\"mixDelete\",\"mixDetail\",\"mixPrimary\","
                + "\"mixSetSave\",\"mixSnapshot\",\"mixes\","
                + "\"notificationHooks\",\"notificationPreferenceGet\",\"notificationPreferencePatch\",\"notificationPreferenceStopWatchlist\","
                + "\"pluginCustodyInputs\",\"pluginDocumentTypeSuggestions\","
                + "\"pluginInstanceCreate\",\"pluginInstanceDelete\",\"pluginInstanceDisable\","
                + "\"pluginInstanceEnable\",\"pluginInstanceImpact\",\"pluginInstanceReparseMirror\",\"pluginInstanceReset\",\"pluginInstanceRun\","
                + "\"pluginInstanceSave\",\"pluginInstanceTry\",\"pluginInstanceUpgrade\",\"pluginInstanceUpgradeRead\","
                + "\"pluginInstances\",\"pluginUpload\",\"pluginUploadInstall\",\"plugins\","
                + "\"projectApprove\",\"projectCreate\",\"projectDecision\",\"projectDelete\","
                + "\"projectDetail\",\"projectIndex\",\"projectMembers\",\"projectPreview\","
                + "\"projectReject\",\"projectSave\",\"projects\","
                + "\"properties\",\"propertyCreate\",\"propertyDelete\",\"propertyEntries\","
                + "\"propertyEntry\",\"propertyImpact\",\"propertySave\",\"proposalBarcode\","
                + "\"proposalCatalogSearch\",\"proposalEntry\",\"proposalLookup\","
                + "\"proposalPhoto\",\"proposalRateLimit\",\"proposalRecordLink\",\"proposalSettings\","
                + "\"proposals\",\"pushDeviceRegister\",\"pushDeviceTest\",\"pushDevices\",\"requestApprove\",\"requestCustodies\","
                + "\"requestDecline\",\"requestDetail\",\"requestPasswordReset\","
                + "\"requestWithdraw\",\"requests\",\"resetPassword\",\"roleCreate\",\"roleDelete\","
                + "\"roleImpact\",\"roleSave\",\"roles\",\"runningTasks\",\"scheduleCreate\",\"scheduleDelete\",\"schedulePause\","
                + "\"scheduleResume\",\"scheduleRun\",\"scheduleSave\",\"schedules\","
                + "\"sendVerificationAgain\",\"session\",\"settingsGet\","
                + "\"settingsPatch\",\"signUp\",\"taskCancel\",\"taskDetail\",\"taskFile\",\"taskItemsCsv\",\"taskLog\",\"taskRerun\","
                + "\"taskRetention\",\"tasks\",\"userGroups\",\"userRestore\",\"userRoles\","
                + "\"userSuspend\",\"users\",\"validationAccept\",\"validationDeny\",\"validationDetail\","
                + "\"validationRevoke\",\"validations\",\"watchlistChanges\",\"watchlistChannels\",\"watchlistCreate\","
                + "\"watchlistDelete\",\"watchlistReach\",\"watchlistSave\",\"watchlistSeen\","
                + "\"watchlistViewer\",\"watchlists\"]";
        assertThat(endpoints.toString()).isEqualTo(expectedEndpoints);
    }

    @Test
    void logsInThroughLocalFormAndLogsOut() {
        var identity = jdbc.queryForMap("SELECT external_id,user_id FROM user_identities WHERE instance_id='00000010-0000-7000-8000-000000000024' ORDER BY position LIMIT 1");
        String username = (String) identity.get("external_id");
        String userId = identity.get("user_id").toString();
        var login = client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "seed-password"))
                .exchange().expectStatus().isNoContent().expectHeader().value("Set-Cookie", value ->
                        assertThat(value).contains("vera_session=").contains("HttpOnly").contains("SameSite=Lax"))
                .expectBody().returnResult();
        String cookie = login.getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.user.id").isEqualTo(userId);
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "wrong"))
                .exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "seed-password"))
                .exchange().expectStatus().isNoContent();
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", "missing", "password", "wrong"))
                .exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000022").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "pass"))
                .exchange().expectStatus().isNotFound();
        client.delete().uri("/api/session/logout").header("Cookie", cookie).exchange()
                .expectStatus().isNoContent().expectHeader().value("Set-Cookie", value ->
                        assertThat(value).contains("vera_session=").contains("Max-Age=0").contains("HttpOnly"));
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isUnauthorized();
        client.delete().uri("/api/session/logout").exchange().expectStatus().isNoContent();
        jdbc.update("UPDATE users SET suspended_at=now() WHERE id=?", userId);
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", username, "password", "seed-password"))
                .exchange().expectStatus().isForbidden().expectBody().jsonPath("$.code").isEqualTo("access.suspended");
    }

    @Test
    void completesRedirectLoginAndExpiresAConsumedFlow() {
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022?returnTo=/requests").exchange()
                .expectStatus().isFound().expectBody().returnResult();
        String providerPath = start.getResponseHeaders().getLocation().toString();
        assertThat(jdbc.queryForObject("SELECT return_to FROM login_flows", String.class)).isEqualTo("/requests");
        var provider = client.get().uri(java.net.URI.create(providerPath)).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        assertThat(provider).contains("Jana Nováková").contains("name=\"code\"");
        assertThat(provider.split("<li>").length - 1).isEqualTo(7);
        String expectedState = jdbc.queryForObject("SELECT id FROM login_flows", String.class);
        String redirectUri = java.net.URLDecoder.decode(providerPath.split("redirect_uri=", 2)[1].split("&", 2)[0],
                java.nio.charset.StandardCharsets.UTF_8);
        // The provider page's form, as the browser posts it for the account picked.
        String callbackPath = client.post().uri("/_engine/identity/00000010-0000-7000-8000-000000000022/auth")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body("redirect_uri=" + java.net.URLEncoder.encode(redirectUri, java.nio.charset.StandardCharsets.UTF_8)
                        + "&state=" + expectedState + "&code=jnovakova")
                .exchange().expectStatus().isFound().expectBody().returnResult()
                .getResponseHeaders().getLocation().toString();
        assertThat(callbackPath).contains("state=" + expectedState);
        var callback = client.get().uri(callbackPath).exchange().expectStatus().isFound()
                .expectHeader().value("Location", value -> assertThat(value).isEqualTo("/requests"))
                .expectHeader().value("Set-Cookie", value -> assertThat(value).contains("vera_session="))
                .expectBody().returnResult();
        String cookie = callback.getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.user.id").isEqualTo("00000001-0000-7000-8000-000000000001");
        String flow = expectedState;
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=jnovakova").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.expired"));
    }

    @Test
    void redirectsWhenTheIdentityProviderRefusesAnUnknownAccount() {
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound();
        String flow = jdbc.queryForObject("SELECT id FROM login_flows ORDER BY created_at DESC LIMIT 1", String.class);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=missing")
                .exchange().expectStatus().isFound()
                .expectHeader().value("Location", value -> assertThat(value).isEqualTo("/login?error=login.unknown"));
    }

    @Test
    void providerErrorRefusesLoginWithoutCompletingTheIdentity() {
        int usersBefore = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        int identitiesBefore = jdbc.queryForObject(
                "SELECT count(*) FROM user_identities WHERE instance_id='00000010-0000-7000-8000-000000000022'", Integer.class);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound();
        String state = jdbc.queryForObject("SELECT id FROM login_flows ORDER BY created_at DESC LIMIT 1", String.class);

        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + state
                + "&error=access_denied&code=jnovakova&iss=https%3A%2F%2Fissuer.example")
                .exchange().expectStatus().isFound()
                .expectHeader().value("Location", value -> assertThat(value)
                        .isEqualTo("/login?error=login.refused"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(usersBefore);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_identities WHERE instance_id='00000010-0000-7000-8000-000000000022'",
                Integer.class)).isEqualTo(identitiesBefore);
    }

    @Test
    void rejectsUnsafeAndExpiredRedirectFlowsAndUnknownProviderCodes() {
        for (String returnTo : new String[] {"//evil.example", "https://evil.example/path", "/login"}) {
            var started = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022?returnTo=" + returnTo)
                    .exchange().expectStatus().isFound().expectBody().returnResult();
            String provider = started.getResponseHeaders().getLocation().toString();
            String flow = java.net.URLDecoder.decode(provider.substring(provider.indexOf("redirect_uri=") + 13),
                    java.nio.charset.StandardCharsets.UTF_8);
            Matcher flowMatch = Pattern.compile("state=([^&]+)").matcher(flow);
            assertThat(flowMatch.find()).isTrue();
            assertThat(jdbc.queryForObject("SELECT return_to FROM login_flows WHERE id=?", String.class,
                    flowMatch.group(1))).isEqualTo("/");
        }
        var started = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String provider = started.getResponseHeaders().getLocation().toString();
        String callbackUrl = java.net.URLDecoder.decode(provider.substring(provider.indexOf("redirect_uri=") + 13),
                java.nio.charset.StandardCharsets.UTF_8);
        Matcher flowMatch = Pattern.compile("state=([^&]+)").matcher(callbackUrl);
        assertThat(flowMatch.find()).isTrue();
        String flow = flowMatch.group(1);
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON).body("{\"advance\":{\"minutes\":11}}")
                .exchange().expectStatus().isOk();
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=jnovakova").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.expired"));
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=missing&code=jnovakova").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.expired"));
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=unknown").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.expired"));
        var crossStart = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String crossCallback = java.net.URLDecoder.decode(crossStart.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String crossFlow = Pattern.compile("state=([^&]+)").matcher(crossCallback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000041/callback?state=" + crossFlow + "&code=google-u1").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.expired"));
        var unknownStart = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String unknownCallback = java.net.URLDecoder.decode(unknownStart.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String unknownFlow = Pattern.compile("state=([^&]+)").matcher(unknownCallback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + unknownFlow + "&code=unknown").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=login.unknown"));
    }

    @Test
    void createsFirstLoginWithDefaultRoleAndLinksMatchingVerifiedEmail() {
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000041").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String provider = start.getResponseHeaders().getLocation().toString();
        String callbackUrl = java.net.URLDecoder.decode(provider.substring(provider.indexOf("redirect_uri=") + 13),
                java.nio.charset.StandardCharsets.UTF_8);
        String flow = Pattern.compile("state=([^&]+)").matcher(callbackUrl).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000041/callback?state=" + flow + "&code=nova.ctenarka@muni.cz").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value -> assertThat(value).isEqualTo("/"));
        String newUser = jdbc.queryForObject("SELECT id FROM users WHERE email='nova.ctenarka@muni.cz'", String.class);
        assertThat(jdbc.queryForObject("SELECT role_id FROM user_mapped_roles WHERE user_id=? AND claim='default role'",
                String.class, newUser)).isEqualTo("reader");
        assertThat(client.get().uri("/_engine/audit").exchange().expectStatus().isOk().expectBody(String.class)
                .returnResult().getResponseBody()).contains("user.created").contains(newUser);

        int before = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        var emailStart = client.get().uri("/api/login/00000010-0000-7000-8000-000000000041").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String emailCallback = java.net.URLDecoder.decode(emailStart.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String emailFlow = Pattern.compile("state=([^&]+)").matcher(emailCallback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000041/callback?state=" + emailFlow + "&code=google-u1").exchange()
                .expectStatus().isFound();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(before);
    }

    @Test
    void replacesMappedRolesWhenTheIdentityMappingChanges() {
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String callback = java.net.URLDecoder.decode(start.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String flow = Pattern.compile("state=([^&]+)").matcher(callback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=jnovakova").exchange()
                .expectStatus().isFound();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000001' AND instance_id='00000010-0000-7000-8000-000000000022' AND role_id='curator'",
                Integer.class)).isEqualTo(1);
        jdbc.update("UPDATE plugin_instances SET settings=jsonb_set(settings,'{mappings}','[]'::jsonb) WHERE id='00000010-0000-7000-8000-000000000022'");
        var second = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String secondCallback = java.net.URLDecoder.decode(second.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String secondFlow = Pattern.compile("state=([^&]+)").matcher(secondCallback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + secondFlow + "&code=jnovakova").exchange()
                .expectStatus().isFound();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000001' AND instance_id='00000010-0000-7000-8000-000000000022' AND role_id='curator'",
                Integer.class)).isZero();
        assertThat(client.get().uri("/_engine/audit").exchange().expectStatus().isOk().expectBody(String.class)
                .returnResult().getResponseBody()).contains("user.roles_changed").contains("mappedRoleIds");
    }

    @Test
    void firstLoginWithoutADefaultRoleHasNoRolesInItsSession() {
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String callback = java.net.URLDecoder.decode(start.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String flow = Pattern.compile("state=([^&]+)").matcher(callback).results()
                .findFirst().orElseThrow().group(1);
        var login = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=bez.skupiny")
                .exchange().expectStatus().isFound().expectBody().returnResult();
        String cookie = login.getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.roleIds.length()").isEqualTo(0);
    }

    @Test
    void refusesSuspendedPeopleOnRedirectCallback() {
        jdbc.update("UPDATE users SET suspended_at=now() WHERE id='00000001-0000-7000-8000-000000000001'");
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022").exchange().expectStatus().isFound()
                .expectBody().returnResult();
        String callback = java.net.URLDecoder.decode(start.getResponseHeaders().getLocation().toString()
                .split("redirect_uri=", 2)[1], java.nio.charset.StandardCharsets.UTF_8);
        String flow = Pattern.compile("state=([^&]+)").matcher(callback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=jnovakova").exchange()
                .expectStatus().isFound().expectHeader().value("Location", value ->
                        assertThat(value).isEqualTo("/login?error=access.suspended"));
    }

    @Test
    void expiresIdleAndSuspendedSessions() {
        String cookie = openU3Session();
        client.post().uri("/_engine/clock").contentType(MediaType.APPLICATION_JSON)
                .body("{\"advance\":{\"minutes\":31}}")
                .exchange().expectStatus().isOk();
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isUnauthorized();

        String liveCookie = openU3Session();
        jdbc.update("UPDATE users SET suspended_at=?::timestamptz WHERE id='00000001-0000-7000-8000-000000000003'", "2026-06-25T08:40:00Z");
        client.get().uri("/api/session").header("Cookie", liveCookie).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void expiresSessionAtAbsoluteLimit() {
        String cookie = openU3Session();
        String token = cookie.substring((SessionFilter.COOKIE + "=").length());
        jdbc.update("UPDATE sessions SET started_at=? WHERE token_hash=?",
                OffsetDateTime.parse("2026-06-24T20:39:59Z"), SessionFilter.hashOf(token));
        client.get().uri("/api/session").header("Cookie", cookie).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void startupRouteCheckRejectsAMappingOutsideOpenApi() throws Exception {
        var mapping = RequestMappingInfo.paths("/api/unlisted-test-route")
                .methods(RequestMethod.GET).build();
        mappings.registerMapping(mapping, this, ApiBoundaryTests.class.getMethod("unlistedTestRoute"));
        assertThatThrownBy(() -> routes.verifyApiRoutes(mappings, contract).afterSingletonsInstantiated())
                .hasMessageContaining("Uncontracted route").hasMessageContaining("/api/unlisted-test-route");
    }

    public void unlistedTestRoute() { }

    private String openU3Session() {
        var response = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body("{\"userId\":\"00000001-0000-7000-8000-000000000003\"}")
                .exchange().expectStatus().isOk().expectBody().returnResult();
        String value = response.getResponseHeaders().getFirst("Set-Cookie");
        assertThat(value).contains("HttpOnly").contains("SameSite=Lax").contains("Path=/");
        return value.substring(0, value.indexOf(';'));
    }
}

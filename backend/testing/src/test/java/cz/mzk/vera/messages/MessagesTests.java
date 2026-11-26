package cz.mzk.vera.messages;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

// MSG-handoff; MSG-recipients; MSG-keeps-nothing; MSG-order.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class MessagesTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;

    @Autowired
    private TemplateResetService reset;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void listsEnabledMessageInstancesInConfiguredOrder() {
        client.get().uri("/api/message-channels").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].id").isEqualTo("00000010-0000-7000-8000-000000000026")
                .jsonPath("$[0].description").isEqualTo("opens your mail, pre-filled")
                .jsonPath("$[1].id").isEqualTo("00000010-0000-7000-8000-000000000027")
                .jsonPath("$[1].result").isEqualTo("redirect")
                .jsonPath("$[2].id").isEqualTo("00000010-0000-7000-8000-000000000044")
                .jsonPath("$[2].result").isEqualTo("sent");
    }

    @Test
    void proposalHandOffResolvesAskersAndInstanceReach() {
        client.get().uri("/api/messages/hand-off?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.recipients.length()").isEqualTo(4)
                .jsonPath("$.recipients[0].userId").isEqualTo("00000001-0000-7000-8000-000000000006")
                .jsonPath("$.handOffs[0].reachableIds").isEqualTo(List.of("00000001-0000-7000-8000-000000000006", "00000001-0000-7000-8000-000000000005", "00000001-0000-7000-8000-000000000007", "00000001-0000-7000-8000-000000000004"))
                .jsonPath("$.handOffs[1].reachableIds").isEqualTo(List.of("00000001-0000-7000-8000-000000000004"))
                .jsonPath("$.handOffs[2].href").isEmpty();
    }

    @Test
    void slackReachabilityUsesTheConfiguredIdentityClaimAndUpdatesAtLogin() {
        // The seed gives 00000001-0000-7000-8000-000000000003 a Slack handle; without its claims 00000001-0000-7000-8000-000000000003 cannot be reached on Slack.
        jdbc.update("UPDATE user_identities SET claims = '{}' WHERE user_id = '00000001-0000-7000-8000-000000000003'");
        String cookie = session("00000001-0000-7000-8000-000000000002");
        client.get().uri("/api/messages/hand-off?subject=project&id=00000006-0000-7000-8000-000000000007").header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.handOffs[1].reachableIds").isEmpty()
                .jsonPath("$.handOffs[2].reachableIds").isEmpty();

        String redirect = client.get().uri("/api/login/00000010-0000-7000-8000-000000000022?returnTo=/requests")
                .exchange().expectStatus().is3xxRedirection().expectBody(String.class).returnResult()
                .getResponseHeaders().getLocation().toString();
        String flow = UriComponentsBuilder.fromUriString(redirect).build()
                .getQueryParams().getFirst("state");
        assertThat(flow).isNotBlank();
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000022/callback?state=" + flow + "&code=pdvorak")
                .exchange().expectStatus().is3xxRedirection()
                .expectHeader().valueEquals(HttpHeaders.LOCATION, "/requests")
                .expectHeader().exists(HttpHeaders.SET_COOKIE);

        assertThat(jdbc.queryForObject("SELECT claims->'slack_id'->>0 FROM user_identities "
                + "WHERE user_id='00000001-0000-7000-8000-000000000003' AND instance_id='00000010-0000-7000-8000-000000000022'", String.class)).isEqualTo("pdvorak");
        client.get().uri("/api/messages/hand-off?subject=project&id=00000006-0000-7000-8000-000000000007").header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.handOffs[1].reachableIds").isEqualTo(List.of("00000001-0000-7000-8000-000000000003"))
                .jsonPath("$.handOffs[2].reachableIds").isEqualTo(List.of("00000001-0000-7000-8000-000000000003"));
    }

    @Test
    void forbiddenAskersProjectManagerAndListAuthorAreResolved() {
        client.get().uri("/api/messages/hand-off?subject=forbiddenAskers&id=00000018-0000-7000-8000-000000000006")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.recipients[0].userId").isEqualTo("00000001-0000-7000-8000-000000000001");
        client.get().uri("/api/messages/hand-off?subject=project&id=00000006-0000-7000-8000-000000000001")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.recipients[0].userId").isEqualTo("00000001-0000-7000-8000-000000000002");
        client.get().uri("/api/messages/hand-off?subject=listedItem&id=00000018-0000-7000-8000-000000000001")
                .header("Cookie", session("00000001-0000-7000-8000-000000000008")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.recipients[0].userId").isEqualTo("00000001-0000-7000-8000-000000000002");
    }

    @Test
    void sendingMessageCallsSlackBotAndWritesItsOutboxRow() {
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000044", "text", "Please help"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.reachedIds").isEqualTo(List.of("00000001-0000-7000-8000-000000000004"));
        client.get().uri("/_engine/outbox?channel=chat").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[0].recipient").isEqualTo("00000001-0000-7000-8000-000000000004")
                .jsonPath("$[0].payload.text").isEqualTo("Please help");
    }

    @Test
    void unavailableSendingPluginAnswersWithTheGenericServerProblem() {
        jdbc.update("UPDATE plugin_implementations SET versions=jsonb_set(versions, '{0,version}', '"
                + "\"99.0.0\"') WHERE descriptor_id='cz.mzk.vera.slack-bot-message'");
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000044", "text", "Please help"))
                .exchange().expectStatus().isEqualTo(503).expectBody()
                .jsonPath("$.detail").isEqualTo("Message plugin unavailable");
    }

    @Test
    void refusesRedirectsEmptyTextAndUnreachableRecipients() {
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000026", "text", "Please help"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("message.not_sending");
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000044", "text", ""))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("message.text_missing");
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000022")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000044", "text", "Please help"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("message.unreachable");
    }

    @Test
    void refusesMissingAndUnreachableSubjects() {
        client.get().uri("/api/messages/hand-off")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("message.subject_missing");
        client.get().uri("/api/messages/hand-off?subject=proposal&id=00000016-0000-7000-8000-000000000031")
                .header("Cookie", session("00000001-0000-7000-8000-000000000004")).exchange().expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("message.subject_not_found");
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000999")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "00000010-0000-7000-8000-000000000044", "text", "Please help"))
                .exchange().expectStatus().isNotFound().expectBody()
                .jsonPath("$.code").isEqualTo("message.subject_not_found");
        client.post().uri("/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("channelId", "01900000-0000-7000-8000-000000000404", "text", "Please help"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("message.not_sending");
        client.get().uri("/api/messages/hand-off?subject=overrule&id=00000018-0000-7000-8000-000000000014")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.recipients").isEmpty();
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

package cz.mzk.vera.account;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import cz.mzk.vera.session.SessionFilter;
import java.util.Map;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

// B9. Settings belong to the signed-in person and follow them between devices.
@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class AccountTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService resetService;
    @Autowired
    private AccountCommands commands;
    @Autowired
    private JsonMapper json;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        resetService.reset("base", true);
    }

    @Test
    void accountRequiresSignIn() {
        client.get().uri("/api/session/account").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void settingsGetRequiresSignIn() {
        client.get().uri("/api/session/settings").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void settingsPatchRequiresSignIn() {
        patch("", "{\"appearance\":\"dark\"}").expectStatus().isUnauthorized();
    }

    @Test
    void signedInPersonGetsTheirAccount() {
        client.get().uri("/api/session/account").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
            .exchange().expectStatus().isOk().expectBody().jsonPath("$.id").isEqualTo("00000001-0000-7000-8000-000000000003")
            .jsonPath("$.handRoleIds[0]").isEqualTo("admin");
    }

    @Test
    void settingsStartWithDefault() {
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
            .exchange().expectStatus().isOk().expectBody().json("{\"lastOpenedWatchlists\":{}}");
    }

    @Test
    void lastOpenedWatchlistsPatchKeepsOtherViews() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"lastOpenedWatchlists\":{\"documents\":\"w1\",\"requests\":\"w2\"}}")
            .expectStatus().isOk();
        patch(cookie, "{\"lastOpenedWatchlists\":{\"documents\":null}}")
            .expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, cookie).exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.lastOpenedWatchlists.documents").isEqualTo(null)
            .jsonPath("$.lastOpenedWatchlists.requests").isEqualTo("w2");
    }

    @Test
    void fixedOpeningWatchlistsPatchMergesNamedViews() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"fixedOpeningWatchlists\":{\"documents\":\"w1\",\"requests\":\"w2\"}}")
            .expectStatus().isOk();
        patch(cookie, "{\"fixedOpeningWatchlists\":{\"documents\":null}}")
            .expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, cookie).exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.fixedOpeningWatchlists.documents").isEqualTo(null)
            .jsonPath("$.fixedOpeningWatchlists.requests").isEqualTo("w2");
    }

    @Test
    void notificationDoNotSendDefaultsToFalseWhenNeverSent() {
        var current = json.createObjectNode();
        current.set("lastOpenedWatchlists", json.createObjectNode());
        var change = json.createObjectNode();
        var notificationChange = change.putObject("notifications");
        notificationChange.putObject("hooks");
        var updated = commands.settingsAfter(current, change);
        assertThat(updated.path("notifications").path("doNotSend").booleanValue()).isFalse();
    }

    @Test
    void notificationsHooksPatchKeepsDoNotSendAndOtherHooks() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"notifications\":{\"doNotSend\":true,\"hooks\":{\"h1\":true}}}")
            .expectStatus().isOk();
        patch(cookie, "{\"notifications\":{\"doNotSend\":true,\"hooks\":{\"h2\":false}}}")
            .expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, cookie).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.notifications.doNotSend").isEqualTo(true)
            .jsonPath("$.notifications.hooks.h1").isEqualTo(true)
            .jsonPath("$.notifications.hooks.h2").isEqualTo(false);
    }

    @Test
    void notificationChannelOptionsStayWhenLaterPatchOmitsThem() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"notifications\":{\"doNotSend\":false,\"hooks\":{},"
            + "\"channelsOff\":[\"00000010-0000-7000-8000-000000000022\",\"push\"],\"noHookEmail\":true}}")
            .expectStatus().isOk();
        patch(cookie, "{\"notifications\":{\"doNotSend\":false,"
            + "\"hooks\":{\"h1\":true}}}")
            .expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, cookie).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.notifications.channelsOff[0]")
            .isEqualTo("00000010-0000-7000-8000-000000000022").jsonPath("$.notifications.channelsOff[1]").isEqualTo("push")
            .jsonPath("$.notifications.noHookEmail").isEqualTo(true);
    }

    @Test
    void openSectionsMergeWithinEachBoard() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"openSections\":{\"projects\":{\"00000006-0000-7000-8000-000000000001\":true,\"00000006-0000-7000-8000-000000000002\":false}}}")
            .expectStatus().isOk();
        patch(cookie, "{\"openSections\":{\"projects\":{\"00000006-0000-7000-8000-000000000001\":false},"
            + "\"intentions\":{\"00000007-0000-7000-8000-000000000001\":true}}}")
            .expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, cookie).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.openSections.projects.00000006-0000-7000-8000-000000000001").isEqualTo(false)
            .jsonPath("$.openSections.projects.00000006-0000-7000-8000-000000000002").isEqualTo(false)
            .jsonPath("$.openSections.intentions.00000007-0000-7000-8000-000000000001").isEqualTo(true);
    }

    @Test
    void emptyMergedBoardIsDropped() {
        var current = json.createObjectNode();
        current.putObject("openSections").putObject("projects");
        var change = json.createObjectNode();
        change.putObject("openSections").putObject("unknown").put("x", true);
        var updated = commands.settingsAfter(current, change);
        assertThat(updated.path("openSections").has("projects")).isFalse();
        assertThat(updated.path("openSections").has("unknown")).isFalse();
    }

    @Test
    void settingsFollowPersonIntoNewSession() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        patch(cookie, "{\"appearance\":\"dark\"}").expectStatus().isOk();
        client.get().uri("/api/session/settings").header(HttpHeaders.COOKIE, session("00000001-0000-7000-8000-000000000003"))
            .exchange().expectStatus().isOk().expectBody().jsonPath("$.appearance").isEqualTo("dark");
    }

    @Test
    void publicNotificationTokenChangesPreference() {
        insertHook("00000020-0000-7000-8000-000000000001");
        String token = "valid-notification-token";
        jdbc.update("INSERT INTO notification_tokens(token_hash,user_id,hook_id,created_at,expires_at) VALUES (?,?,?,?,?)",
                SessionFilter.hashOf(token), "00000001-0000-7000-8000-000000000003", "00000020-0000-7000-8000-000000000001", OffsetDateTime.parse("2026-01-01T00:00:00Z"), OffsetDateTime.parse("2099-01-01T00:00:00Z"));
        client.patch().uri("/api/notification-preferences/{token}", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"notifications\":{\"doNotSend\":true,\"hooks\":{\"00000020-0000-7000-8000-000000000001\":false}}}")
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.notifications.doNotSend").isEqualTo(true)
                .jsonPath("$.notifications.hooks['00000020-0000-7000-8000-000000000001']").isEqualTo(false);
        client.get().uri("/api/notification-preferences/{token}", token).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.notifications.hooks['00000020-0000-7000-8000-000000000001']").isEqualTo(false)
                .jsonPath("$.focusedHookId").isEqualTo("00000020-0000-7000-8000-000000000001")
                .jsonPath("$.focusedWatchlistId").isEqualTo(null);
    }

    @Test
    void watchlistTokenChangesGlobalChoicesAndStopsItsWatchlist() {
        String watchlistId = "ff000026-0000-7000-8000-10322b9e2b33";
        String userId = "00000001-0000-7000-8000-000000000003";
        String token = "watchlist-notification-token";
        jdbc.update("INSERT INTO notification_tokens(token_hash,user_id,hook_id,watchlist_id,created_at,expires_at) "
                + "VALUES (?,?,NULL,?,?,?)", SessionFilter.hashOf(token), userId, watchlistId,
                OffsetDateTime.parse("2026-01-01T00:00:00Z"), OffsetDateTime.parse("2099-01-01T00:00:00Z"));
        client.get().uri("/api/notification-preferences/{token}", token).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.focusedHookId").isEqualTo(null)
                .jsonPath("$.focusedWatchlistId").isEqualTo(watchlistId)
                .jsonPath("$.focusedWatchlistName").exists()
                .jsonPath("$.channels[0].id").exists();
        client.patch().uri("/api/notification-preferences/{token}", token)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"notifications\":{\"doNotSend\":false,\"hooks\":{},"
                        + "\"channelsOff\":[\"00000010-0000-7000-8000-000000000016\",\"foreign\"],"
                        + "\"noHookEmail\":true}}")
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.notifications.channelsOff[0]").isEqualTo("00000010-0000-7000-8000-000000000016")
                .jsonPath("$.notifications.channelsOff.length()").isEqualTo(1)
                .jsonPath("$.notifications.noHookEmail").isEqualTo(true);
        client.post().uri("/api/notification-preferences/{token}/stop-watchlist", token).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.focusedWatchlistId").isEqualTo(watchlistId);
        assertThat(jdbc.queryForObject("SELECT push FROM watchlist_viewers WHERE user_id=? AND watchlist_id=?",
                Boolean.class, userId, watchlistId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT NOT EXISTS (SELECT 1 FROM watchlist_viewers v "
                + "CROSS JOIN LATERAL jsonb_each(v.channels) channel WHERE v.user_id=? AND v.watchlist_id=? "
                + "AND channel.value->>'isOn'='true')", Boolean.class, userId, watchlistId)).isTrue();
    }

    @Test
    void digestTokenHasNoFocusAndCannotStopWatchlist() {
        String token = "digest-notification-token";
        jdbc.update("INSERT INTO notification_tokens(token_hash,user_id,hook_id,created_at,expires_at) VALUES (?,?,NULL,?,?)",
                SessionFilter.hashOf(token), "00000001-0000-7000-8000-000000000003",
                OffsetDateTime.parse("2026-01-01T00:00:00Z"), OffsetDateTime.parse("2099-01-01T00:00:00Z"));
        client.get().uri("/api/notification-preferences/{token}", token).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.focusedHookId").isEqualTo(null)
                .jsonPath("$.focusedWatchlistId").isEqualTo(null);
        client.post().uri("/api/notification-preferences/{token}/stop-watchlist", token).exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void expiredNotificationTokenIsRefused() {
        insertHook("00000020-0000-7000-8000-000000000002");
        String token = "expired-notification-token";
        jdbc.update("INSERT INTO notification_tokens(token_hash,user_id,hook_id,created_at,expires_at) VALUES (?,?,?,?,?)",
                SessionFilter.hashOf(token), "00000001-0000-7000-8000-000000000003", "00000020-0000-7000-8000-000000000002", OffsetDateTime.parse("2020-01-01T00:00:00Z"), OffsetDateTime.parse("2020-01-02T00:00:00Z"));
        client.get().uri("/api/notification-preferences/{token}", token).exchange()
                .expectStatus().isNotFound().expectBody().jsonPath("$.code").isEqualTo("notification.link_expired");
    }

    private void insertHook(String id) {
        jdbc.update("INSERT INTO hooks(id,name,events,conditions,channel_id,recipient,message,retry,recipient_preference,state,created_by,created_at,position) "
                + "VALUES (?, ?, '[\"request.declined\"]'::jsonb, '{}'::jsonb, '00000010-0000-7000-8000-000000000022', '00000001-0000-7000-8000-000000000003', '', '{}'::jsonb, '{\"label\":\"Requests\",\"defaultEnabled\":true}'::jsonb, 'active', '00000001-0000-7000-8000-000000000003', now(), 0)", id, id);
    }

    @Test
    void contractRejectsInvalidSettingsBody() {
        patch(session("00000001-0000-7000-8000-000000000003"), "{\"appearance\":\"sepia\"}").expectStatus().isEqualTo(422);
    }

    private RestTestClient.ResponseSpec patch(String cookie, String body) {
        var request = client.patch().uri("/api/session/settings");
        if (!cookie.isEmpty()) {
            request.header(HttpHeaders.COOKIE, cookie);
        }
        return request.contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private String session(String userId) {
        String setCookie = client.post().uri("/_engine/sessions")
            .contentType(MediaType.APPLICATION_JSON).body(Map.of("userId", userId))
            .exchange().expectStatus().isOk().expectBody(String.class).returnResult()
            .getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        return setCookie.split(";", 2)[0];
    }
}

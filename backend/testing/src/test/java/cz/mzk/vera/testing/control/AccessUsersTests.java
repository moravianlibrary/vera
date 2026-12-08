package cz.mzk.vera.testing.control;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.login.IdentityInstances;
import cz.mzk.vera.login.LoginCommands;
import cz.mzk.vera.plugin.identity.CompleteAnswer;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// ACT-local-account; ACT-user-roles; ACT-user-groups; ACT-identity-link; ACT-identity-unlink;
// ACT-identity-default-role; ACT-user-suspend; ACT-user-restore.
@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class AccessUsersTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private LoginCommands logins;

    @Autowired
    private IdentityInstances identities;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void resetBase() {
        client.post().uri("/_engine/reset").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("seed", "base", "frozen", true)).exchange().expectStatus().isOk();
    }

    @Test
    void ACT_identity_default_role_sets_a_default_role_and_preserves_settings() throws Exception {
        String settings = jdbc.queryForObject("SELECT settings::text FROM plugin_instances WHERE id='00000010-0000-7000-8000-000000000022'", String.class);
        List<String> existingRoles = jdbc.queryForList("SELECT role_id FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000003' "
                + "ORDER BY position", String.class);
        var result = put("/api/access/identity-instances/00000010-0000-7000-8000-000000000022/default-role", session("00000001-0000-7000-8000-000000000003"), Map.of("roleId", "reader"));
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(body(result).path("defaultRoleId").asString()).isEqualTo("reader");
        assertThat(jdbc.queryForObject("SELECT settings::text FROM plugin_instances WHERE id='00000010-0000-7000-8000-000000000022'", String.class))
                .contains("defaultRoleId", "userIdClaim");
        assertThat(settings).contains("userIdClaim");
        assertThat(jdbc.queryForList("SELECT role_id FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000003' "
                + "ORDER BY position", String.class)).isEqualTo(existingRoles);
        assertAudit("plugin_instance.default_role_changed");
        int eventCount = jdbc.queryForObject("SELECT count(*) FROM audit_outbox "
                + "WHERE record->>'code'='plugin_instance.default_role_changed'", Integer.class);
        put("/api/access/identity-instances/00000010-0000-7000-8000-000000000022/default-role", session("00000001-0000-7000-8000-000000000003"), Map.of("roleId", "reader"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_outbox "
                + "WHERE record->>'code'='plugin_instance.default_role_changed'", Integer.class)).isEqualTo(eventCount);
    }

    @Test
    void ACT_identity_default_role_sets_no_default_role_and_leaves_existing_roles_unchanged() {
        List<String> before = jdbc.queryForList("SELECT role_id FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000005'", String.class);
        var result = put("/api/access/identity-instances/00000010-0000-7000-8000-000000000041/default-role", session("00000001-0000-7000-8000-000000000003"), nullBody("roleId"));
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(body(result).path("defaultRoleId").isNull()).isTrue();
        assertThat(jdbc.queryForList("SELECT role_id FROM user_mapped_roles WHERE user_id='00000001-0000-7000-8000-000000000005'", String.class))
                .isEqualTo(before);
        assertAudit("plugin_instance.default_role_changed");
    }

    @Test
    void ACT_identity_default_role_refuses_a_missing_instance() {
        assertProblem(put("/api/access/identity-instances/00000010-0000-7000-8000-000000000099/default-role", session("00000001-0000-7000-8000-000000000003"), Map.of("roleId", "reader")),
                404, "not_found");
    }

    @Test
    void ACT_identity_default_role_refuses_an_unknown_role_with_contract_code() {
        assertProblem(put("/api/access/identity-instances/00000010-0000-7000-8000-000000000022/default-role", session("00000001-0000-7000-8000-000000000003"), Map.of("roleId", "missing")),
                422, "role.not_found");
    }

    @Test
    void ACT_identity_default_role_gives_the_new_default_to_a_first_login() throws Exception {
        put("/api/access/identity-instances/00000010-0000-7000-8000-000000000041/default-role", session("00000001-0000-7000-8000-000000000003"), Map.of("roleId", "curator"));
        var start = client.get().uri("/api/login/00000010-0000-7000-8000-000000000041").exchange().expectStatus().is3xxRedirection()
                .expectBody().returnResult();
        String location = start.getResponseHeaders().getFirst("Location");
        String callback = java.net.URLDecoder.decode(location.substring(location.indexOf("callback=") + 7),
                java.nio.charset.StandardCharsets.UTF_8);
        String flow = java.util.regex.Pattern.compile("state=([^&]+)").matcher(callback).results()
                .findFirst().orElseThrow().group(1);
        client.get().uri("/api/login/00000010-0000-7000-8000-000000000041/callback?state=" + flow + "&code=nova.ctenarka@muni.cz")
                .exchange().expectStatus().is3xxRedirection();
        String userId = jdbc.queryForObject("SELECT user_id FROM user_identities WHERE instance_id='00000010-0000-7000-8000-000000000041' "
                + "AND external_id='nova.ctenarka@muni.cz'", String.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_mapped_roles WHERE user_id=? AND role_id='curator'",
                Integer.class, userId)).isEqualTo(1);
        JsonNode created = lastAudit();
        assertThat(created.path("code").asString()).isEqualTo("user.created");
        assertThat(created.path("changes").toString()).contains("first_login");
    }

    @Test
    void ACT_identity_login_updates_existing_person_and_records_only_real_changes() {
        String instanceId = "00000010-0000-7000-8000-000000000022";
        String userId = jdbc.queryForObject("SELECT user_id FROM user_identities WHERE instance_id=? AND external_id=?",
                String.class, instanceId, "jnovakova");
        jdbc.update("UPDATE users SET name=?, email=NULL WHERE id=?", "novak", userId);
        var instance = identities.find(instanceId);

        logins.logIn(instance, new CompleteAnswer("jnovakova", "jan.novak@mzk.cz", false,
                "Jan Novák", List.of()));
        assertThat(jdbc.queryForObject("SELECT name FROM users WHERE id=?", String.class, userId))
                .isEqualTo("Jan Novák");
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, userId))
                .isEqualTo("jan.novak@mzk.cz");
        assertThat(userUpdatedCount(userId)).isEqualTo(1);
        String firstChanges = latestUserUpdated(userId).path("changes").toString();
        assertThat(firstChanges).contains("name", "novak", "Jan Novák", "email", "jan.novak@mzk.cz");

        logins.logIn(instance, new CompleteAnswer("jnovakova", "jan.novak@mzk.cz", false,
                "Jan Novák", List.of()));
        assertThat(userUpdatedCount(userId)).isEqualTo(1);

        logins.logIn(instance, new CompleteAnswer("jnovakova", "jan.novakova@mzk.cz", true,
                "Jan Novák", List.of()));
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, userId))
                .isEqualTo("jan.novakova@mzk.cz");
        assertThat(userUpdatedCount(userId)).isEqualTo(2);

        logins.logIn(instance, new CompleteAnswer("jnovakova", "unverified@mzk.cz", false,
                "Jan Novák", List.of()));
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, userId))
                .isEqualTo("jan.novakova@mzk.cz");
        assertThat(userUpdatedCount(userId)).isEqualTo(2);
    }

    @Test
    void ACT_form_login_does_not_replace_an_administrators_name_or_email() {
        var instance = identities.all().stream().filter(item -> "form".equals(item.entry())).findFirst().orElseThrow();
        String userId = logins.createLinkedPerson(instance,
                new CompleteAnswer("admin-entered", "admin@example.org", false, "Administrator's name", List.of()),
                java.time.Instant.now(), false);

        logins.logIn(instance, new CompleteAnswer("admin-entered", null, false, "admin-entered", List.of()));

        assertThat(jdbc.queryForObject("SELECT name FROM users WHERE id=?", String.class, userId))
                .isEqualTo("Administrator's name");
        assertThat(jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, userId))
                .isEqualTo("admin@example.org");
        assertThat(userUpdatedCount(userId)).isZero();
    }

    private int userUpdatedCount(String userId) {
        return jdbc.queryForObject("SELECT count(*) FROM audit_outbox WHERE record->>'code'='user.updated' "
                + "AND record->'subject'->>'id'=?", Integer.class, userId);
    }

    private JsonNode latestUserUpdated(String userId) {
        return jdbc.queryForObject("SELECT record::text FROM audit_outbox WHERE record->>'code'='user.updated' "
                + "AND record->'subject'->>'id'=? ORDER BY at DESC LIMIT 1",
                (rs, row) -> json.readTree(rs.getString(1)), userId);
    }

    @Test
    void ACT_local_account_creates_a_local_account_with_deduplicated_roles() throws Exception {
        var result = post("/api/access/users", session("00000001-0000-7000-8000-000000000003"), Map.of("name", "Hana Malá", "username", "hmala",
                "email", "hana@example.org", "roleIds", List.of("reader", "reader")));
        assertThat(result.getStatus().value()).isEqualTo(200);
        JsonNode user = body(result);
        assertThat(user.path("identities").get(0).path("lastLoginAt").isNull()).isTrue();
        assertThat(user.path("handRoleIds").toString()).isEqualTo("[\"reader\"]");
        assertThat(user.path("passwordLink").asString()).isEqualTo("sent");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE channel='account'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT payload::text FROM outbox WHERE channel='account'", String.class))
                .contains("reset-password/");
        assertAudit("user.created");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM local_passwords WHERE username='hmala'", Integer.class))
                .isZero();
    }

    @Test
    void ACT_local_account_mailUsesTheCreatingRequestLanguage() throws Exception {
        for (String language : List.of("cs", "en")) {
            String username = "lang-" + language;
            var result = client.post().uri("/api/access/users")
                    .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                    .header("Accept-Language", language).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("name", "Hana", "username", username,
                            "email", username + "@example.org", "roleIds", List.of("reader")))
                    .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
            assertThat(result.path("passwordLink").asString()).isEqualTo("sent");
            JsonNode payload = json.readTree(jdbc.queryForObject("SELECT payload::text FROM outbox WHERE channel='account' "
                    + "ORDER BY id DESC LIMIT 1", String.class));
            assertThat(payload.path("subject").asString()).isEqualTo(language.equals("cs")
                    ? "Nastavte si heslo do VERA" : "Set your VERA password");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE channel='account'", Integer.class)).isEqualTo(2);
    }

    @Test
    void ACT_local_account_is_created_without_mail_channel() throws Exception {
        jdbc.update("UPDATE plugin_instances SET is_enabled=false WHERE id='00000010-0000-7000-8000-000000000016'");
        var result = post("/api/access/users", session("00000001-0000-7000-8000-000000000003"),
                Map.of("name", "Hana", "username", "no-mail", "email", "hana@example.org", "roleIds", List.of()));
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(body(result).path("passwordLink").asString()).isEqualTo("no_mail");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox WHERE channel='account'", Integer.class)).isZero();
    }

    @Test
    void ACT_local_account_requires_email() {
        assertProblem(post("/api/access/users", session("00000001-0000-7000-8000-000000000003"),
                Map.of("name", "Hana", "username", "no-email", "email", "", "roleIds", List.of())),
                422, "access.email_required");
    }

    @Test
    void ACT_local_account_refuses_when_local_accounts_are_switched_off() {
        jdbc.update("UPDATE plugin_instances SET is_enabled=false WHERE id='00000010-0000-7000-8000-000000000024'");
        assertProblem(post("/api/access/users", session("00000001-0000-7000-8000-000000000003"), localAccount("switch-off")), 422,
                "access.local_accounts_off");
    }

    @Test
    void ACT_local_account_refuses_a_taken_username() {
        post("/api/access/users", session("00000001-0000-7000-8000-000000000003"), localAccount("taken"));
        assertProblem(post("/api/access/users", session("00000001-0000-7000-8000-000000000003"), localAccount("taken")), 409,
                "access.identity_taken");
    }

    @Test
    void ACT_local_account_refuses_an_unknown_role() {
        assertProblem(post("/api/access/users", session("00000001-0000-7000-8000-000000000003"), Map.of("name", "Hana", "username", "unknown-role",
                "email", "hana@example.org", "roleIds", List.of("missing"))), 404, "not_found");
    }

    @Test
    void ACT_user_roles_replaces_hand_roles_without_changing_mapped_roles() throws Exception {
        var result = put("/api/access/users/00000001-0000-7000-8000-000000000004/roles", session("00000001-0000-7000-8000-000000000003"), Map.of("roleIds", List.of("reader")));
        assertThat(body(result).path("handRoleIds").toString()).isEqualTo("[\"reader\"]");
        assertThat(body(result).path("mappedRoles").get(0).path("roleId").asString()).isEqualTo("staff");
        assertAudit("user.roles_changed");
    }

    @Test
    void ACT_user_roles_refuses_to_remove_the_last_manager_and_unknown_roles() {
        assertProblem(put("/api/access/users/00000001-0000-7000-8000-000000000003/roles", session("00000001-0000-7000-8000-000000000003"), Map.of("roleIds", List.of())), 409,
                "access.last_manager");
        assertProblem(put("/api/access/users/00000001-0000-7000-8000-000000000004/roles", session("00000001-0000-7000-8000-000000000003"), Map.of("roleIds", List.of("missing"))),
                404, "not_found");
    }

    @Test
    void ACT_user_roles_records_nothing_when_the_set_is_unchanged() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        put("/api/access/users/00000001-0000-7000-8000-000000000004/roles", cookie, Map.of("roleIds", List.of("reader")));
        int count = jdbc.queryForObject("SELECT count(*) FROM audit_outbox", Integer.class);
        put("/api/access/users/00000001-0000-7000-8000-000000000004/roles", cookie, Map.of("roleIds", List.of("reader")));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_outbox", Integer.class)).isEqualTo(count);
    }

    @Test
    void ACT_user_groups_replaces_memberships_and_refuses_unknown_groups() throws Exception {
        var result = put("/api/access/users/00000001-0000-7000-8000-000000000009/groups", session("00000001-0000-7000-8000-000000000003"), Map.of("groupIds", List.of("00000003-0000-7000-8000-000000000003")));
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(body(result).path("groupIds").toString()).isEqualTo("[\"00000003-0000-7000-8000-000000000003\"]");
        assertAudit("user.groups_changed");
        assertProblem(put("/api/access/users/00000001-0000-7000-8000-000000000009/groups", session("00000001-0000-7000-8000-000000000003"), Map.of("groupIds", List.of("01900000-0000-7000-8000-000000000404"))),
                404, "not_found");
    }

    @Test
    void ACT_identity_link_links_an_identity_and_hides_its_external_id_from_audit() throws Exception {
        var result = post("/api/access/users/00000001-0000-7000-8000-000000000001/identities", session("00000001-0000-7000-8000-000000000003"),
                Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off"));
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(body(result).path("lastLoginAt").isNull()).isTrue();
        assertAudit("user.identity_linked");
        assertThat(lastAudit().toString()).doesNotContain("one-off");
    }

    @Test
    void ACT_identity_link_refuses_agents_missing_providers_and_taken_identities() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        assertProblem(post("/api/access/users/00000002-0000-7000-8000-000000000001/identities", cookie,
                Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off")), 422, "access.agent_no_login");
        assertProblem(post("/api/access/users/00000001-0000-7000-8000-000000000001/identities", cookie,
                Map.of("instanceId", "00000010-0000-7000-8000-000000000099", "externalId", "one-off")), 404, "not_found");
        post("/api/access/users/00000001-0000-7000-8000-000000000001/identities", cookie, Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off"));
        assertProblem(post("/api/access/users/00000001-0000-7000-8000-000000000002/identities", cookie,
                Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off")), 409, "access.identity_taken");
    }

    @Test
    void ACT_identity_unlink_removes_an_identity_and_refuses_the_last_one() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        post("/api/access/users/00000001-0000-7000-8000-000000000001/identities", cookie, Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off"));
        assertThat(delete("/api/access/users/00000001-0000-7000-8000-000000000001/identities/00000010-0000-7000-8000-000000000041/one-off", cookie).getStatus().value()).isEqualTo(204);
        assertAudit("user.identity_unlinked");
        assertProblem(delete("/api/access/users/00000001-0000-7000-8000-000000000001/identities/00000010-0000-7000-8000-000000000022/jnovakova", cookie), 409, "access.last_identity");
        assertProblem(delete("/api/access/users/00000001-0000-7000-8000-000000000001/identities/00000010-0000-7000-8000-000000000022/missing", cookie), 404, "not_found");
    }

    @Test
    void ACT_user_suspend_suspends_a_person_ends_sessions_and_refuses_second_suspend() {
        String oldCookie = session("00000001-0000-7000-8000-000000000004");
        var result = post("/api/access/users/00000001-0000-7000-8000-000000000004/suspend", session("00000001-0000-7000-8000-000000000003"), Map.of());
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertThat(lastAudit().path("actor").path("userId").asString()).isEqualTo("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/session").header("Cookie", oldCookie).exchange().expectStatus().isUnauthorized();
        assertProblem(post("/api/access/users/00000001-0000-7000-8000-000000000004/suspend", session("00000001-0000-7000-8000-000000000003"), Map.of()), 409, "access.suspended");
        assertProblem(post("/api/access/users/00000002-0000-7000-8000-000000000001/suspend", session("00000001-0000-7000-8000-000000000003"), Map.of()), 422, "access.agent_no_login");
    }

    @Test
    void ACT_user_suspend_refuses_to_suspend_the_last_access_manager() {
        assertProblem(post("/api/access/users/00000001-0000-7000-8000-000000000003/suspend", session("00000001-0000-7000-8000-000000000003"), Map.of()), 409, "access.last_manager");
    }

    @Test
    void ACT_user_restore_restores_a_suspended_person_and_refuses_an_active_person() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        post("/api/access/users/00000001-0000-7000-8000-000000000004/suspend", cookie, Map.of());
        var result = post("/api/access/users/00000001-0000-7000-8000-000000000004/restore", cookie, Map.of());
        assertThat(result.getStatus().value()).isEqualTo(200);
        assertAudit("user.restored");
        assertProblem(post("/api/access/users/00000001-0000-7000-8000-000000000004/restore", cookie, Map.of()), 409, "access.not_suspended");
    }

    @Test
    void access_user_acts_refuse_a_missing_user() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        assertProblem(put("/api/access/users/missing/roles", cookie, Map.of("roleIds", List.of())),
                404, "not_found");
        assertProblem(put("/api/access/users/missing/groups", cookie, Map.of("groupIds", List.of())),
                404, "not_found");
        assertProblem(post("/api/access/users/missing/identities", cookie,
                Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "one-off")), 404, "not_found");
        assertProblem(delete("/api/access/users/missing/identities/00000010-0000-7000-8000-000000000022/jnovakova", cookie), 404, "not_found");
        assertProblem(post("/api/access/users/missing/suspend", cookie, Map.of()), 404, "not_found");
        assertProblem(post("/api/access/users/missing/restore", cookie, Map.of()), 404, "not_found");
    }

    @Test
    void local_account_reset_request_sets_a_password_that_can_log_in() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        post("/api/access/users", cookie, Map.of("name", "Hana Malá", "username", "hmala",
                "email", "hana@example.cz", "roleIds", List.of("reader")));
        client.post().uri("/api/password-reset/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", "hana@example.cz")).exchange().expectStatus().isAccepted();
        client.post().uri("/_engine/jobs/run").exchange().expectStatus().isOk();
        JsonNode messages = json.readTree(client.get().uri("/_engine/outbox?channel=mail").exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        String link = messages.get(messages.size() - 1).path("payload").path("link").asString();
        String token = link.substring(link.lastIndexOf('/') + 1);
        client.post().uri("/api/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("token", token, "password", "new-password-123"))
                .exchange().expectStatus().isNoContent();
        client.post().uri("/api/login/00000010-0000-7000-8000-000000000024").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", "hmala", "password", "new-password-123"))
                .exchange().expectStatus().isNoContent();
    }

    @Test
    void local_account_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.POST, "/api/access/users", Map.of("name", "H", "username", "h", "email", "",
                "roleIds", List.of()));
    }

    @Test
    void user_roles_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.PUT, "/api/access/users/00000001-0000-7000-8000-000000000004/roles", Map.of("roleIds", List.of()));
    }

    @Test
    void user_groups_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.PUT, "/api/access/users/00000001-0000-7000-8000-000000000004/groups", Map.of("groupIds", List.of()));
    }

    @Test
    void identity_link_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.POST, "/api/access/users/00000001-0000-7000-8000-000000000001/identities", Map.of("instanceId", "00000010-0000-7000-8000-000000000041", "externalId", "x"));
    }

    @Test
    void identity_unlink_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.DELETE, "/api/access/users/00000001-0000-7000-8000-000000000001/identities/00000010-0000-7000-8000-000000000022/jnovakova", null);
    }

    @Test
    void identity_default_role_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.PUT, "/api/access/identity-instances/00000010-0000-7000-8000-000000000022/default-role", Map.of("roleId", "reader"));
    }

    @Test
    void user_suspend_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.POST, "/api/access/users/00000001-0000-7000-8000-000000000004/suspend", Map.of());
    }

    @Test
    void user_restore_requires_a_signed_in_manager() {
        assertDenied(HttpMethod.POST, "/api/access/users/00000001-0000-7000-8000-000000000004/restore", Map.of());
    }

    private Map<String, Object> localAccount(String username) {
        return Map.of("name", "Hana", "username", username, "email", "hana@example.org", "roleIds", List.of());
    }

    private Map<String, Object> nullBody(String key) {
        return java.util.Collections.singletonMap(key, null);
    }

    private String session(String userId) {
        String cookie = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        return cookie.substring(0, cookie.indexOf(';'));
    }

    private EntityExchangeResult<String> post(
            String uri, String cookie, Object body) {
        return request(HttpMethod.POST, uri, cookie, body);
    }

    private EntityExchangeResult<String> put(
            String uri, String cookie, Object body) {
        return request(HttpMethod.PUT, uri, cookie, body);
    }

    private EntityExchangeResult<String> delete(
            String uri, String cookie) {
        return request(HttpMethod.DELETE, uri, cookie, null);
    }

    private EntityExchangeResult<String> request(
            HttpMethod method, String uri, String cookie, Object body) {
        var request = client.method(method).uri(uri).header("Cookie", cookie);
        if (body == null) return request.exchange().expectBody(String.class).returnResult();
        return request.contentType(MediaType.APPLICATION_JSON).body(body).exchange()
                .expectBody(String.class).returnResult();
    }

    private JsonNode body(EntityExchangeResult<String> result) {
        try {
            return json.readTree(result.getResponseBody());
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void assertProblem(EntityExchangeResult<String> result,
            int status, String code) {
        assertThat(result.getStatus().value()).isEqualTo(status);
        assertThat(body(result).path("code").asString()).isEqualTo(code);
    }

    private JsonNode lastAudit() {
        try {
            JsonNode audit = json.readTree(client.get().uri("/_engine/audit").exchange().expectStatus().isOk()
                    .expectBody(String.class).returnResult().getResponseBody());
            return audit.get(audit.size() - 1).path("record");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void assertAudit(String code) {
        assertThat(lastAudit().path("code").asString()).isEqualTo(code);
    }

    private void assertDenied(HttpMethod method, String uri, Object body) {
        var signedOut = request(method, uri, "", body);
        assertThat(signedOut.getStatus().value()).isEqualTo(401);
        String reader = session("00000001-0000-7000-8000-000000000005");
        assertThat(request(method, uri, reader, body).getStatus().value()).isEqualTo(403);
    }

    @Test
    void suspended_admin_is_refused_by_an_access_act() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        jdbc.update("UPDATE users SET suspended_at='2026-06-25T08:40:00Z' WHERE id='00000001-0000-7000-8000-000000000003'");
        assertThat(put("/api/access/users/00000001-0000-7000-8000-000000000004/roles", cookie, Map.of("roleIds", List.of("reader")))
                .getStatus().value()).isEqualTo(401);
    }
}

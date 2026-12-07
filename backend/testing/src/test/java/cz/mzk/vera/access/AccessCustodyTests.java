package cz.mzk.vera.access;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import java.util.Map;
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

// ACCESS-custody-live; ACCESS-custody-delete; ACCESS-custody-by-plugins; L8.
@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class AccessCustodyTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void resetBase() {
        client.post().uri("/_engine/reset").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("seed", "base", "frozen", true)).exchange().expectStatus().isOk();
    }

    @Test
    void createsChangesAndAddsCustodyMembersWithAuditRows() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/access/custodies").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("names", Map.of("en", "New desk"), "descriptions", Map.of("en", "Review")))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.id").value(value -> assertThat(value.toString()).matches("[0-9a-f-]{36}"));
        String custodyId = jdbc.queryForObject("SELECT id::text FROM request_custodies WHERE name='New desk'", String.class);
        client.put().uri("/api/access/custodies/" + custodyId).header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("names", Map.of("en", "New desk"), "descriptions", Map.of("en", "Updated")))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.descriptions.en").isEqualTo("Updated");
        client.put().uri("/api/access/custodies/" + custodyId + "/members").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userIds", java.util.List.of("00000001-0000-7000-8000-000000000001"), "groupIds", java.util.List.of("00000003-0000-7000-8000-000000000001")))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.memberIds[0]").isEqualTo("00000001-0000-7000-8000-000000000001")
                .jsonPath("$.groupIds[0]").isEqualTo("00000003-0000-7000-8000-000000000001");
        assertThat(jdbc.queryForList("SELECT record->>'code' FROM audit_outbox ORDER BY at", String.class))
                .contains("custody.created", "custody.changed", "custody.members_changed");
    }

    @Test
    void refusesFallbackRenameAndDeleteAndReportsUnknownImpact() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.put().uri("/api/access/custodies/00000004-0000-7000-8000-000000000000").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("names", Map.of("en", "Changed"), "descriptions", Map.of()))
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("access.fallback");
        client.delete().uri("/api/access/custodies/00000004-0000-7000-8000-000000000000").header("Cookie", cookie)
                .exchange().expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("access.fallback");
        client.get().uri("/api/access/custodies/missing/impact").header("Cookie", cookie)
                .exchange().expectStatus().isNotFound();
    }

    @Test
    void fallbackImpactIncludesProposalsWithoutCustodyRules() {
        client.get().uri("/api/access/custodies/00000004-0000-7000-8000-000000000000/impact").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.openCount").isEqualTo(1)
                .jsonPath("$.toFallbackCount").isEqualTo(1);
    }

    @Test
    void deletingCustodyStartsPlacingRunWithoutPlacingImmediately() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.delete().uri("/api/access/custodies/00000004-0000-7000-8000-000000000002").header("Cookie", cookie)
                .exchange().expectStatus().isNoContent();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM runs WHERE what='Placing open proposals again'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM request_placements WHERE custody_id='00000004-0000-7000-8000-000000000002'",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_outbox WHERE record->>'code'='custody.deleted'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void deniesCustodyChangesToPersonWithoutAccessManage() {
        client.post().uri("/api/access/custodies").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("names", Map.of("en", "No"), "descriptions", Map.of()))
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void custodyNamesRoundTripAndConflictWithinOneLanguage() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/access/custodies").header("Cookie", cookie)
                .header("Accept-Language", "cs").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("names", Map.of("cs", "Nová kontrola", "en", "New review"), "descriptions", Map.of()))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.name").isEqualTo("Nová kontrola")
                .jsonPath("$.names.en").isEqualTo("New review");
        client.post().uri("/api/access/custodies").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("names", Map.of("cs", "Nová kontrola", "en", "Different"), "descriptions", Map.of()))
                .exchange().expectStatus().isEqualTo(409);
    }

    private String session(String userId) {
        String cookie = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        return cookie.substring(0, cookie.indexOf(';'));
    }
}

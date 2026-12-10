package cz.mzk.vera.proposals;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.util.List;
import java.util.Map;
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
import org.testcontainers.postgresql.PostgreSQLContainer;

// REG-copy-not-gate; ACT-propose.
@SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class RegistryProposalTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;

    @BeforeEach
    void loadRdcZRegistry() { reset.reset("l67-unchanged", true); }

    @Test
    void enabledRdczInstanceShowsItsExistingCopyInProposalPreview() {
        String answer = client.post().uri("/api/proposals/lookup")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("items", List.of(Map.of("type", "catalogId", "value", "MZK01-001284756",
                        "unit", "1918–1925"))))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(answer).contains("\"source\":\"RDCZ\"").contains("\"state\":\"Digitized\"")
                .contains("https://www.registrdigitalizace.cz/rdcz/detail/demo");
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

package cz.mzk.vera.testing.control;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "vera.test.error-route=true")
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ErrorProblemTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;

    @Test
    void containerAndUnhandledErrorsUseProblemShape() {
        var malformedResponse = client.get().uri(URI.create("/api/digitization-lists?=x")).exchange()
                .expectBody(String.class).returnResult();
        assertThat(malformedResponse.getStatus().value()).withFailMessage("Malformed query answer: %s",
                malformedResponse.getResponseBody()).isEqualTo(400);
        String malformed = malformedResponse.getResponseBody();
        assertThat(malformed).contains("\"type\"", "\"title\"", "\"status\":400", "\"detail\"", "\"code\"");
        String failed = client.get().uri("/api/tasks/00000013-0000-7000-8000-000000000001")
                .header("X-Test-Error", "yes").exchange().expectStatus().is5xxServerError()
                .expectHeader().contentType("application/problem+json").expectBody(String.class)
                .returnResult().getResponseBody();
        assertThat(failed).contains("\"type\"", "\"title\"", "\"status\":500", "\"code\"")
                .doesNotContain("private exception detail");
    }
}

package cz.mzk.vera.testing.control;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.sql.Connection;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import com.zaxxer.hikari.HikariDataSource;

@SpringBootTest(classes = VeraTestingApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Import(DatabaseUnavailableTests.FailureRoute.class)
@Testcontainers
class DatabaseUnavailableTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired private RestTestClient client;
    @Autowired private TemplateResetService reset;
    @Autowired private HikariDataSource dataSource;
    @Autowired private DSLContext dsl;

    @BeforeEach
    void resetDatabase() {
        reset.reset("base", true);
    }

    @Test
    void connectionFailureAnswersUnavailableProblemAndRetryAfter() {
        client.get().uri("/__test/database-failure").exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType("application/problem+json")
                .expectHeader().valueEquals("Retry-After", "5")
                .expectBody().jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.code").isEqualTo("unavailable");
    }

    @Test
    void aTableLockEndsTheRequestWithinTheConfiguredBound() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            connection.createStatement().execute("LOCK TABLE requests IN ACCESS EXCLUSIVE MODE");
            String cookie = session("00000001-0000-7000-8000-000000000003");
            long started = System.nanoTime();
            try {
                var response = CompletableFuture.supplyAsync(() -> client.get().uri(URI.create("/api/requests"))
                        .header("Cookie", cookie).exchange().expectBody(String.class).returnResult());
                var result = response.get(8, TimeUnit.SECONDS);
                assertThat(result.getStatus().value()).isEqualTo(503);
                assertThat(result.getResponseHeaders().getFirst("Retry-After")).isEqualTo("5");
                assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(8));
                assertThat(result.getResponseBody()).contains("\"code\":\"unavailable\"");
            } finally {
                connection.rollback();
            }
        }
        assertThat(dsl.fetchValue("select current_setting('lock_timeout')")).isEqualTo("3s");
        assertThat(dsl.fetchValue("select current_setting('statement_timeout')")).isEqualTo("30s");
    }

    @Test
    void theSessionLookupAnswersUnavailableToo() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            connection.createStatement().execute("LOCK TABLE sessions IN ACCESS EXCLUSIVE MODE");
            try {
                var result = CompletableFuture.supplyAsync(() -> client.get().uri(URI.create("/api/login"))
                        .header("Cookie", cookie).exchange().expectBody(String.class).returnResult())
                        .get(8, TimeUnit.SECONDS);
                assertThat(result.getStatus().value()).isEqualTo(503);
                assertThat(result.getResponseHeaders().getFirst("Retry-After")).isEqualTo("5");
                assertThat(result.getResponseBody()).contains("\"code\":\"unavailable\"");
            } finally {
                connection.rollback();
            }
        }
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    @RestController
    static class FailureRoute {
        @GetMapping("/__test/database-failure")
        void fail() {
            throw new org.springframework.dao.DataAccessResourceFailureException("database unavailable",
                    new SQLTransientConnectionException("connection unavailable", "08006"));
        }
    }
}

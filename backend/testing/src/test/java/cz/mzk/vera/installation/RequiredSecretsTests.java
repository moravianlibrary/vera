package cz.mzk.vera.installation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequiredSecretsTests {
    @Test
    void reportsMissingSecrets() {
        assertThat(RequiredSecrets.problems(null, null, true, null, null))
                .containsExactly(
                        "VERA_DB_PASSWORD must be present",
                        "VERA_WATCHLIST_LINK_KEY must be present and at least 32 characters",
                        "VERA_FIRST_ADMIN_PASSWORD must be present and at least 12 characters",
                        "VERA_PUBLIC_URL must start with https:// or http://localhost");
    }

    @Test
    void reportsWeakSecretsAndInvalidPublicUrl() {
        assertThat(RequiredSecrets.problems("", "short", true, "short", "http://vera.example"))
                .containsExactly(
                        "VERA_DB_PASSWORD must be present",
                        "VERA_WATCHLIST_LINK_KEY must be present and at least 32 characters",
                        "VERA_FIRST_ADMIN_PASSWORD must be present and at least 12 characters",
                        "VERA_PUBLIC_URL must start with https:// or http://localhost");
    }

    @Test
    void acceptsSecretsAtTheirMinimums() {
        assertThat(RequiredSecrets.problems("db", "w".repeat(32), true, "a".repeat(12), "https://vera.example"))
                .isEmpty();
        assertThat(RequiredSecrets.problems("db", "w".repeat(32), false, null, "http://localhost:8080"))
                .isEmpty();
    }
}

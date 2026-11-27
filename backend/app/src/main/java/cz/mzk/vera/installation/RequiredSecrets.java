package cz.mzk.vera.installation;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequiredSecrets implements ApplicationRunner {
    private final Environment environment;
    private final JdbcTemplate jdbc;
    private final boolean installationEnabled;
    private final String role;

    public RequiredSecrets(Environment environment, JdbcTemplate jdbc,
            @Value("${vera.installation.enabled:true}") boolean installationEnabled,
            @Value("${vera.role:${VERA_ROLE:all}}") String role) {
        this.environment = environment;
        this.jdbc = jdbc;
        this.installationEnabled = installationEnabled;
        this.role = role;
    }

    @Override
    public void run(ApplicationArguments args) {
        // VERA_ROLE=migrate only runs Liquibase and exits; only api and all apply the installation.
        if (!installationEnabled || "migrate".equals(role)) return;

        boolean firstStart = List.of("api", "all").contains(role)
                && !jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM roles)", Boolean.class);
        List<String> problems = problems(
                environment.getProperty("VERA_DB_PASSWORD"),
                environment.getProperty("VERA_WATCHLIST_LINK_KEY"),
                firstStart,
                environment.getProperty("VERA_FIRST_ADMIN_PASSWORD"),
                environment.getProperty("VERA_PUBLIC_URL"));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Required secrets are invalid:\n- " + String.join("\n- ", problems));
        }
    }

    static List<String> problems(String databasePassword, String watchlistKey, boolean firstStart,
            String firstAdminPassword, String publicUrl) {
        List<String> problems = new ArrayList<>();
        if (databasePassword == null || databasePassword.isEmpty()) problems.add("VERA_DB_PASSWORD must be present");
        if (watchlistKey == null || watchlistKey.length() < 32) {
            problems.add("VERA_WATCHLIST_LINK_KEY must be present and at least 32 characters");
        }
        if (firstStart && (firstAdminPassword == null || firstAdminPassword.length() < 12)) {
            problems.add("VERA_FIRST_ADMIN_PASSWORD must be present and at least 12 characters");
        }
        if (publicUrl == null || !(publicUrl.startsWith("https://") || publicUrl.startsWith("http://localhost"))) {
            problems.add("VERA_PUBLIC_URL must start with https:// or http://localhost");
        }
        return problems;
    }
}

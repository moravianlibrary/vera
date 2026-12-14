package cz.mzk.vera.testing.seeds;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.SCHEDULES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.access.AccessUserCommands;
import cz.mzk.vera.installation.InstallationCollectionsWriter;
import cz.mzk.vera.installation.InstallationSetup;
import cz.mzk.vera.login.LocalPasswordStore;
import cz.mzk.vera.login.Passwords;
import cz.mzk.vera.plugins.PluginPackageCommands;
import cz.mzk.vera.tasks.ScheduleQueue;
import cz.mzk.vera.testing.control.StoredClock;
import cz.mzk.vera.testing.VeraTestingApplication;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = VeraTestingApplication.class)
@ActiveProfiles("test")
@Testcontainers
class DeploymentWizardSeedTests {
    @TempDir
    Path directory;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired DSLContext dsl;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired JsonMapper json;
    @Autowired InstallationCollectionsWriter writer;
    @Autowired PluginPackageCommands packages;
    @Autowired AccessUserCommands users;
    @Autowired LocalPasswordStore localPasswords;
    @Autowired Passwords passwords;
    @Autowired ScheduleQueue queue;
    @Autowired StoredClock clock;

    @Test
    void installsWizardSeedWithSignupOidcLabelsAndPausedAlephSchedule() throws Exception {
        Path backend = Path.of("..").toAbsolutePath().normalize();
        Path generatedSeed = backend.resolve("testing/src/test/resources/seeds/wizard-generated.json");
        JsonNode generated = json.readTree(Files.readString(generatedSeed));
        Path seed = directory.resolve("wizard-generated.json");
        Files.copy(generatedSeed, seed);
        clock.reset(java.time.Instant.parse("2026-06-25T08:40:00Z"), true);
        JsonNode local = instance(generated, "local-accounts");
        JsonNode oidc = instance(generated, "oidc-identity");
        JsonNode aleph = instance(generated, "aleph-oai-catalog-adapter");

        var setup = new InstallationSetup(dsl, jdbc, transactions, json, writer, packages, users,
                localPasswords, passwords, queue, clock, true, "api", seed.toString(),
                backend.resolve("plugins/build/packages").toString(),
                // As the wizard's seed is mounted: away from the shipped one it extends.
                backend.resolve("../seeds").toString(),
                "admin@example.org", "long-installation-password");
        setup.run(null);

        JsonNode localConfiguration = json.readTree(dsl.select(PLUGIN_INSTANCES.CONFIGURATION).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq(local.path("id").asString()))
                .fetchOne(PLUGIN_INSTANCES.CONFIGURATION).data());
        JsonNode oidcSettings = json.readTree(dsl.select(PLUGIN_INSTANCES.SETTINGS).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq(oidc.path("id").asString()))
                .fetchOne(PLUGIN_INSTANCES.SETTINGS).data());
        assertThat(localConfiguration.path("signup").asString()).isEqualTo("true");
        assertThat(oidcSettings.path("labels").path("cs").asString()).isEqualTo("Přihlásit se knihovním účtem");
        assertThat(oidcSettings.path("labels").path("en").asString()).isEqualTo("Log in with your library account");
        assertThat(dsl.select(SCHEDULES.PAUSE_REASON).from(SCHEDULES)
                .where(SCHEDULES.INSTANCE_ID.eq(aleph.path("id").asString()))
                .fetchOne(SCHEDULES.PAUSE_REASON)).isNotBlank();
    }

    private JsonNode instance(JsonNode seed, String packageName) {
        for (JsonNode plugin : seed.path("shippedPlugins")) {
            if (packageName.equals(plugin.path("package").asString()) && !plugin.path("instances").isEmpty()) {
                return plugin.path("instances").get(plugin.path("instances").size() - 1);
            }
        }
        throw new AssertionError("Missing generated instance for " + packageName);
    }
}

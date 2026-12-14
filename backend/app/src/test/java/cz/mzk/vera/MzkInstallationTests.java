package cz.mzk.vera;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.PROPERTY_DEFINITIONS;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.SCHEDULES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.access.AccessUserCommands;
import cz.mzk.vera.installation.InstallationCollectionsWriter;
import cz.mzk.vera.installation.InstallationSetup;
import cz.mzk.vera.login.LocalPasswordStore;
import cz.mzk.vera.login.Passwords;
import cz.mzk.vera.plugins.PluginPackageCommands;
import cz.mzk.vera.tasks.ScheduleQueue;
import java.nio.file.Path;
import java.time.Clock;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
// PLG-api-record-change, PLG-api-mirror: MZK's installation seed extends the shipped one.
class MzkInstallationTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void trustedCertificate(DynamicPropertyRegistry properties) {
        properties.add("vera.plugins.trusted-certificates", () -> Path.of("../testing/src/main/resources/test-plugin-cert.pem")
                .toAbsolutePath().toString());
    }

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
    @Autowired Clock clock;

    @Test
    void installsMzksCatalogsAndKrameriusPluginsWithTheirSchedulesPaused() throws Exception {
        Path root = Path.of("..").toAbsolutePath().normalize();
        // Mounted away from the shipped seeds, as Helm's installationSeedFile is: its parent is found
        // among the shipped seeds.
        Path mounted = java.nio.file.Files.createTempDirectory("installation-seed").resolve("seed.json");
        java.nio.file.Files.copy(root.resolve("../seeds/installation-mzk.json"), mounted);
        var setup = new InstallationSetup(dsl, jdbc, transactions, json, writer, packages, users,
                localPasswords, passwords, queue, clock, true, "api",
                mounted.toString(),
                root.resolve("plugins/build/packages").toString(),
                root.resolve("../seeds").toString(),
                "admin@example.org", "long-installation-password");
        setup.run(null);

        assertThat(dsl.selectCount().from(ROLES).fetchOne(0, int.class)).isEqualTo(6);
        assertThat(dsl.select(PLUGIN_INSTANCES.ID).from(PLUGIN_INSTANCES).orderBy(PLUGIN_INSTANCES.POSITION)
                .fetch(PLUGIN_INSTANCES.ID)).containsExactly("ff000010-0000-7000-8000-95c374429e5c",
                        "ff000010-0000-7000-8000-216a9e80eb31", "ff000010-0000-7000-8000-de3bf745b4bf",
                        "ff000010-0000-7000-8000-b01a92d31ac7", "ff000010-0000-7000-8000-f47ae49c80f9",
                        "ff000010-0000-7000-8000-000000000048",
                        "ff000010-0000-7000-8000-000000000046", "ff000010-0000-7000-8000-000000000047",
                        "ff000010-0000-7000-8000-0a1650010001", "ff000010-0000-7000-8000-0a1650010002",
                        "ff000010-0000-7000-8000-000000000081");
        assertThat(dsl.select(PLUGIN_INSTANCES.IS_ENABLED).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq("ff000010-0000-7000-8000-000000000048"))
                .fetchOne(PLUGIN_INSTANCES.IS_ENABLED)).isTrue();
        assertThat(json.readTree(dsl.select(PLUGIN_INSTANCES.CONFIGURATION).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq("ff000010-0000-7000-8000-000000000048"))
                .fetchOne(PLUGIN_INSTANCES.CONFIGURATION).data()).path("api_url").asString())
                .isEqualTo("https://registrdigitalizace.cz/search/rdcz/");
        assertThat(json.readTree(dsl.select(PLUGIN_INSTANCES.CONFIGURATION).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq("ff000010-0000-7000-8000-f47ae49c80f9")).fetchOne(PLUGIN_INSTANCES.CONFIGURATION).data())
                .path("set").asString()).isEqualTo("MZK03-VDK");

        var restriction = dsl.selectFrom(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq("ff000010-0000-7000-8000-000000000081")).fetchOne();
        assertThat(restriction.get(PLUGIN_INSTANCES.IS_ENABLED)).isTrue();
        assertThat(json.readTree(restriction.get(PLUGIN_INSTANCES.SETTINGS).data()).path("catalogBases").toString())
                .isEqualTo("[\"MZK01\",\"MZK03\"]");

        String admin = jdbc.queryForObject("SELECT user_id FROM user_identities WHERE external_id = ?",
                String.class, "admin@example.org");
        var schedules = dsl.selectFrom(SCHEDULES).orderBy(SCHEDULES.POSITION).fetch();
        assertThat(schedules).extracting(row -> row.get(SCHEDULES.INSTANCE_ID))
                .containsExactly("ff000010-0000-7000-8000-b01a92d31ac7",
                        "ff000010-0000-7000-8000-f47ae49c80f9", "ff000010-0000-7000-8000-0a1650010002");
        assertThat(schedules).allSatisfy(row -> {
            assertThat(row.get(SCHEDULES.CREATED_BY)).isEqualTo(admin);
            assertThat(row.get(SCHEDULES.PAUSED_BY)).isEqualTo(admin);
            assertThat(row.get(SCHEDULES.PAUSE_REASON)).isNotBlank();
            assertThat(row.get(SCHEDULES.NEXT_AT)).isNull();
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jobs WHERE kind = 'schedule.fire'",
                Integer.class)).isZero();
        assertThat(dsl.select(PLUGIN_INSTANCES.CONFIGURATION).from(PLUGIN_INSTANCES)
                .where(PLUGIN_INSTANCES.ID.eq("ff000010-0000-7000-8000-0a1650010002"))
                .fetchOne(PLUGIN_INSTANCES.CONFIGURATION).data()).contains("api.kramerius.mzk.cz");
    }
}

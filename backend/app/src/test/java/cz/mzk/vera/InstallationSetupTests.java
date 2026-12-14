package cz.mzk.vera;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.WATCHLISTS;
import static cz.mzk.vera.db.tables.Tables.WATCHLIST_BASELINES;
import static cz.mzk.vera.db.tables.Tables.INTENTIONS;
import static cz.mzk.vera.db.tables.Tables.PROPERTY_DEFINITIONS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PAGE_SOURCES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_PROPERTY_VALUES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_STATES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import cz.mzk.vera.access.AccessUserCommands;
import cz.mzk.vera.installation.InstallationCollectionsWriter;
import cz.mzk.vera.installation.InstallationSetup;
import cz.mzk.vera.documents.DocumentStates;
import cz.mzk.vera.login.LocalPasswordStore;
import cz.mzk.vera.login.Passwords;
import cz.mzk.vera.plugins.PluginPackageCommands;
import cz.mzk.vera.tasks.ScheduleQueue;
import cz.mzk.vera.watchlists.WatchlistQueries;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class InstallationSetupTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void trustedCertificate(DynamicPropertyRegistry properties) {
        properties.add("vera.plugins.trusted-certificates", () -> Path.of("../testing/src/main/resources/test-plugin-cert.pem")
                .toAbsolutePath().toString());
    }

    @Autowired DSLContext dsl;
    @Autowired DocumentStates documentStates;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired JsonMapper json;
    @Autowired InstallationCollectionsWriter writer;
    @Autowired PluginPackageCommands packages;
    @Autowired AccessUserCommands users;
    @Autowired WatchlistQueries watchlists;
    @Autowired LocalPasswordStore localPasswords;
    @Autowired Passwords passwords;
    @Autowired ScheduleQueue queue;
    @Autowired Clock clock;
    @Autowired RestTestClient http;

    @Test
    void setsUpAnEmptyDatabaseOnceAndCreatesALogin() throws Exception {
        Path root = Path.of("..").toAbsolutePath().normalize();
        String seed = root.resolve("../seeds/installation.json").toString();
        String pluginPath = root.resolve("plugins/build/packages").toString();
        var missingAdmin = new InstallationSetup(dsl, jdbc, transactions, json, writer, packages, users,
                localPasswords, passwords, queue, clock, true, "api", seed, pluginPath, root.resolve("../seeds").toString(), "", "long-installation-password");
        assertThatThrownBy(() -> missingAdmin.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("VERA_FIRST_ADMIN_EMAIL");
        PluginPackageCommands untrustedPackages = mock(PluginPackageCommands.class);
        doThrow(new SecurityException("untrusted certificate"))
                .when(untrustedPackages).installTrustedPackage(org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.any());
        var rejected = new InstallationSetup(dsl, jdbc, transactions, json, writer, untrustedPackages, users,
                localPasswords, passwords, queue, clock, true, "api", seed, pluginPath, root.resolve("../seeds").toString(),
                "admin@example.org", "long-installation-password");
        assertThatThrownBy(() -> rejected.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("local-accounts");
        assertThat(dsl.selectCount().from(ROLES).fetchOne(0, int.class)).isZero();
        var setup = new InstallationSetup(dsl, jdbc, transactions, json, writer, packages, users,
                localPasswords, passwords, queue, clock, true, "api", seed, pluginPath, root.resolve("../seeds").toString(),
                "admin@example.org", "long-installation-password");
        setup.run(null);
        assertThat(dsl.selectCount().from(ROLES).fetchOne(0, int.class)).isEqualTo(6);
        assertThat(dsl.selectCount().from(WATCHLISTS).fetchOne(0, int.class)).isEqualTo(13);
        assertThat(dsl.selectCount().from(INTENTIONS).where(INTENTIONS.IS_OVERALL.isTrue()).fetchOne(0, int.class))
                .isEqualTo(1);
        assertThat(dsl.select(PROPERTY_DEFINITIONS.KEY).from(PROPERTY_DEFINITIONS)
                .where(PROPERTY_DEFINITIONS.IS_PREDEFINED.isTrue()).fetch(PROPERTY_DEFINITIONS.KEY))
                .contains("page_count", "material_type", "shelf_mark", "title");
        String cataloguedDocument = "5c40a4b8-8ba3-4f3e-9192-5cc8eb79c871";
        dsl.insertInto(DOCUMENTS).set(DOCUMENTS.ID, cataloguedDocument).set(DOCUMENTS.CATALOG_ID, "MZK01-TEST")
                .set(DOCUMENTS.TITLE, "A catalogued record").set(DOCUMENTS.TYPE, "Map")
                .set(DOCUMENTS.SHELF_MARK, "A 17").execute();
        dsl.insertInto(DOCUMENT_PAGE_SOURCES).set(DOCUMENT_PAGE_SOURCES.DOCUMENT_ID, cataloguedDocument)
                .set(DOCUMENT_PAGE_SOURCES.POSITION, 0).set(DOCUMENT_PAGE_SOURCES.SOURCE, "catalog")
                .set(DOCUMENT_PAGE_SOURCES.TIER, 100).set(DOCUMENT_PAGE_SOURCES.VALUE, 42)
                .set(DOCUMENT_PAGE_SOURCES.OBSERVED_AT, java.time.OffsetDateTime.now(clock)).execute();
        documentStates.recompute(dsl, cataloguedDocument);
        assertThat(dsl.select(DOCUMENT_PROPERTY_VALUES.KEY, DOCUMENT_PROPERTY_VALUES.TEXT_VALUE)
                .from(DOCUMENT_PROPERTY_VALUES).where(DOCUMENT_PROPERTY_VALUES.DOCUMENT_ID.eq(cataloguedDocument))
                .fetchMap(DOCUMENT_PROPERTY_VALUES.KEY, DOCUMENT_PROPERTY_VALUES.TEXT_VALUE))
                .containsEntry("material_type", "Map").containsEntry("shelf_mark", "A 17")
                .containsEntry("title", "A catalogued record");
        assertThat(dsl.select(DOCUMENT_STATES.PAGE_COUNT).from(DOCUMENT_STATES)
                .where(DOCUMENT_STATES.DOCUMENT_ID.eq(cataloguedDocument)).fetchOne(DOCUMENT_STATES.PAGE_COUNT))
                .isEqualTo(42);
        assertThat(dsl.selectCount().from(WATCHLIST_BASELINES).fetchOne(0, int.class)).isZero();
        String adminId = jdbc.queryForObject("SELECT user_id FROM user_identities WHERE external_id = ?",
                String.class, "admin@example.org");
        assertThat(dsl.select(WATCHLISTS.OWNER_ID).from(WATCHLISTS).fetch(WATCHLISTS.OWNER_ID)).containsOnly(adminId);
        assertThat(dsl.selectCount().from(PLUGIN_INSTANCES).fetchOne(0, int.class)).isEqualTo(5);
        assertThat(dsl.selectCount().from(PLUGIN_INSTANCES).where(PLUGIN_INSTANCES.CREATED_BY.isNull())
                .fetchOne(0, int.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_implementations "
                + "WHERE versions::text LIKE '%\"installedBy\": null%'", Integer.class)).isZero();
        int usersBefore = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        setup.run(null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(usersBefore);
        assertThat(dsl.selectCount().from(WATCHLISTS).fetchOne(0, int.class)).isEqualTo(13);
        assertThat(dsl.selectCount().from(WATCHLISTS).fetchOne(0, int.class)).isEqualTo(13);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM plugin_packages", Integer.class)).isEqualTo(15);
        var login = http.post().uri("/api/login/ff000010-0000-7000-8000-95c374429e5c")
                .body(java.util.Map.of("username", "admin@example.org", "password", "long-installation-password"))
                .exchange().expectStatus().isNoContent().returnResult();
        String cookie = login.getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        for (String key : List.of("page_count", "material_type", "shelf_mark", "title")) {
            http.delete().uri("/api/properties/" + key).header(HttpHeaders.COOKIE, cookie)
                    .exchange().expectStatus().isEqualTo(409);
        }
        for (String path : List.of("/api/documents", "/api/requests", "/api/lists", "/api/tasks", "/api/projects")) {
            http.get().uri(path).header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk();
        }
        http.get().uri("/api/categories/overview").header(HttpHeaders.COOKIE, cookie)
                .exchange().expectStatus().isOk();
        var planning = new java.util.LinkedHashMap<String, Object>();
        planning.put("listId", null);
        planning.put("startsOn", "2026-06-25");
        planning.put("memberIds", List.of());
        planning.put("intentionId", null);
        planning.put("targetPages", null);
        planning.put("allocation", null);
        http.post().uri("/api/digitization-lists/reading").header(HttpHeaders.COOKIE, cookie)
                .body(planning).exchange().expectStatus().isOk();
        JsonNode createdList = http.post().uri("/api/digitization-lists").header(HttpHeaders.COOKIE, cookie)
                .body(Map.of("name", "Installation check", "startsOn", "2026-06-25", "endsOn", "2026-06-26", "targetPages", 100,
                        "memberIds", List.of()))
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        http.get().uri("/api/digitization-lists/" + createdList.path("row").path("list").path("id").asString())
                .header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk();
        JsonNode seededWatchlists = json.readTree(Path.of(seed).toFile()).path("installationWatchlists");
        Map<String, String> pagePaths = Map.of(
                "my-documents", "/api/documents?perspective=my",
                "requests", "/api/requests",
                "validations", "/api/validations",
                "documents", "/api/documents",
                "lists", "/api/digitization-lists",
                "projects", "/api/projects/overview",
                "tasks", "/api/tasks",
                "categories", "/api/categories/overview");
        Map<String, List<String>> pageFields = Map.of(
                "my-documents", List.of("status"),
                "requests", List.of("decision", "askers"),
                "validations", List.of("review"),
                "documents", List.of("priority", "copy", "progress"),
                "lists", List.of("state"),
                "projects", List.of("state", "period"),
                "tasks", List.of("state", "started", "by", "trigger"),
                "categories", List.of("custody"));
        List<String> seededRoleIds = dsl.select(ROLES.ID).from(ROLES).fetch(ROLES.ID);
        for (JsonNode watchlist : seededWatchlists) {
            String view = watchlist.path("view").asString();
            assertThat(pagePaths).containsKey(view);
            for (var field : watchlist.path("filter").properties()) {
                assertThat(pageFields.get(view)).contains(field.getKey());
            }
            JsonNode audience = watchlist.path("audience");
            if ("some".equals(audience.path("kind").asString())) {
                for (JsonNode role : audience.path("roleIds")) {
                    assertThat(seededRoleIds).contains(role.asString());
                }
            }
            StringBuilder path = new StringBuilder(pagePaths.get(view));
            if (!"categories".equals(view)) {
                watchlist.path("filter").properties().forEach(field -> path.append(path.indexOf("?") >= 0 ? "&" : "?")
                        .append(field.getKey()).append("=").append(field.getValue().asString()));
            }
            http.get().uri(path.toString()).header(HttpHeaders.COOKIE, cookie).exchange().expectStatus().isOk();
        }

        assertThat(watchlists.list(adminId, null, false, false)).hasSize(13);
        var reader = users.localAccount(null,
                new AccessUserCommands.LocalAccount("Reader", "reader-test", "reader-test@example.org", List.of("reader")));
        assertThat(reader.status()).isEqualTo(200);
        String readerId = (String) ((java.util.Map<?, ?>) reader.body()).get("id");
        var readerWatchlists = watchlists.list(readerId, null, false, false);
        assertThat(readerWatchlists).extracting(row -> row.get("names"))
                .anySatisfy(names -> assertThat(names.toString()).contains("Dostupné ke čtení"));
        assertThat(readerWatchlists).noneMatch(row -> List.of("Čeká na rozhodnutí", "Více žadatelů", "Vyžaduje kontrolu")
                .stream().anyMatch(name -> row.get("names").toString().contains(name)));

        var curator = users.localAccount(null,
                new AccessUserCommands.LocalAccount("Curator", "curator-test", "curator-test@example.org", List.of("curator")));
        assertThat(curator.status()).isEqualTo(200);
        String curatorId = (String) ((java.util.Map<?, ?>) curator.body()).get("id");
        assertThat(watchlists.list(curatorId, null, false, false)).extracting(row -> row.get("names"))
                .anySatisfy(names -> assertThat(names.toString()).contains("Čeká na rozhodnutí"));
    }
}

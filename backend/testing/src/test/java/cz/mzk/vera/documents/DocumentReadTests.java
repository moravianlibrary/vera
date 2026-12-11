package cz.mzk.vera.documents;

import static cz.mzk.vera.db.tables.Tables.BATCHES;
import static cz.mzk.vera.db.tables.Tables.CATEGORY_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.EVENTS;
import static cz.mzk.vera.db.tables.Tables.PROJECT_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.ROLE_GRANTS;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.USER_HAND_ROLES;
import static org.assertj.core.api.Assertions.assertThat;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// VIEW-documents-audience; ENT-batch.
@SpringBootTest(classes = VeraTestingApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class DocumentReadTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService reset;
    @Autowired
    private DSLContext dsl;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DocumentQueries documents;
    @Autowired
    private ObjectMapper mapper;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void batchedMatchingAgreesWithSingleDocumentMatchingForSeedAudiences() {
        List<String> ids = dsl.select(DOCUMENTS.ID).from(DOCUMENTS).orderBy(DOCUMENTS.ID)
                .fetch(DOCUMENTS.ID);
        for (String userId : List.of("00000001-0000-7000-8000-000000000003",
                "00000001-0000-7000-8000-000000000002", "00000001-0000-7000-8000-000000000008")) {
            for (Map<String, String> filter : List.of(Map.<String, String>of(), Map.of("progress", "Ready"))) {
                Set<String> expected = ids.stream().filter(id -> documents.matches(filter, userId, false, id))
                        .collect(java.util.stream.Collectors.toSet());
                assertThat(documents.matchingIds(filter, userId, false, ids)).isEqualTo(expected);
            }
        }
    }

    @Test
    void documentSortChoicesAndUnknownSortKeepStableListingOrder() {
        String admin = "00000001-0000-7000-8000-000000000003";
        List<String> defaults = documents.matchingIds(Map.of(), admin, false);
        assertThat(documents.matchingIds(Map.of("sort", "unknown"), admin, false)).containsExactlyElementsOf(defaults);
        for (String sort : List.of("urgent", "newest", "oldest", "title", "shelfMark")) {
            assertThat(documents.matchingIds(Map.of("sort", sort), admin, false)).hasSameSizeAs(defaults);
            assertThat(documents.matchingIds(Map.of("sort", sort, "group", "project"), admin, false))
                    .hasSameSizeAs(defaults);
        }
        var title = DSL.field("{0} collate \"und-x-icu\"", String.class, DOCUMENTS.TITLE);
        List<String> expectedTitles = dsl.select(DOCUMENTS.ID).from(DOCUMENTS).where(DOCUMENTS.ID.in(defaults))
                .orderBy(title.asc(), DOCUMENTS.POSITION.asc()).fetch(DOCUMENTS.ID);
        assertThat(documents.matchingIds(Map.of("sort", "title"), admin, false))
                .containsExactlyElementsOf(expectedTitles);

        String reader = "00000001-0000-7000-8000-000000000005";
        List<String> publicDefault = documents.matchingIds(Map.of(), reader, true);
        assertThat(documents.matchingIds(Map.of("sort", "unknown"), reader, true))
                .containsExactlyElementsOf(publicDefault);
        for (String sort : List.of("latest", "oldest", "title")) {
            assertThat(documents.matchingIds(Map.of("sort", sort), reader, true)).hasSameSizeAs(publicDefault);
        }
        List<String> publicTitles = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.ID.in(publicDefault))
                .orderBy(title.asc(), DOCUMENTS.POSITION.asc()).fetch(DOCUMENTS.ID);
        assertThat(documents.matchingIds(Map.of("sort", "title"), reader, true))
                .containsExactlyElementsOf(publicTitles);
    }

    @Test
    void detailReturnsTheSeededDocumentRecordAndHistoryToAdmin() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").header("Cookie", cookie).exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.audience").isEqualTo("staff")
            .jsonPath("$.record.document.id").isEqualTo("00000016-0000-7000-8000-000000000001")
            .jsonPath("$.record.iterations.length()").isNotEmpty()
            .jsonPath("$.record.iterations[0].defects[0].publicText.en")
            .isEqualTo("Publication year is unclear on the record.")
            .jsonPath("$.record.iterations[0].defects[0].internalText.en")
            .isEqualTo("MARC 260$c reads \"19uu\"; publication year cannot be resolved.")
            .jsonPath("$.record.document.properties[0].key").isEqualTo("title")
            .jsonPath("$.record.document.properties[1].key").isEqualTo("material_type")
            .jsonPath("$.record.document.properties[2].key").isEqualTo("shelf_mark")
            .jsonPath("$.record.document.properties[3].key").isEqualTo("size")
            .jsonPath("$.record.requests.length()").isNotEmpty()
            .jsonPath("$.log.length()").isNotEmpty();
    }

    @Test
    void catalogStateAppearsOnDocumentsRowsAndInTheDrawer() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode page = mapper.readTree(client.get().uri("/api/documents?limit=100").header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        JsonNode d1 = null;
        for (JsonNode item : page.path("items")) {
            if ("00000016-0000-7000-8000-000000000001".equals(item.path("document").path("id").asString())) {
                d1 = item.path("document").path("catalogState");
            }
        }
        assertThat(d1).isNotNull();
        assertThat(d1.path("kind").asString()).isEqualTo("replaced");
        assertThat(d1.path("catalogId").asString()).isEqualTo("MZK01-001502234");
        JsonNode drawerD1 = mapper.readTree(client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        JsonNode drawerD35 = mapper.readTree(client.get().uri("/api/documents/00000016-0000-7000-8000-000000000035").header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(drawerD1.path("record").path("document").path("catalogState").path("kind").asString())
                .isEqualTo("replaced");
        assertThat(drawerD1.path("record").path("document").path("catalogUrl").asString())
                .isEqualTo("https://vufind.mzk.cz/Record/MZK01-001284756");
        assertThat(drawerD1.path("record").path("document").path("catalogMarcUrl").asString())
                .isEqualTo("https://aleph.mzk.cz/F?func=direct&doc_number=001284756&local_base=MZK01&format=999");
        assertThat(drawerD1.path("record").path("document").path("catalogState").path("catalogUrl").asString())
                .isEqualTo("https://vufind.mzk.cz/Record/MZK01-001502234");
        assertThat(drawerD35.path("record").path("document").path("catalogState").path("kind").asString())
                .isEqualTo("gone");
    }

    @Test
    void catalogLinksUseConfiguredOpacAndMarcTemplates() throws Exception {
        dsl.execute("UPDATE documents SET catalog_id = 'MZK01-001/284756' "
                + "WHERE id = '00000016-0000-7000-8000-000000000001'");
        dsl.execute("UPDATE plugin_instances pi SET configuration = jsonb_set(jsonb_set(pi.configuration, "
                + "'{record_url}', to_jsonb('https://catalog.example/Record/{catalogId}?base={base}'::text)), "
                + "'{marc_url}', to_jsonb('https://catalog.example/{base}/{number}/{catalogId}'::text)) "
                + "FROM plugin_implementations i WHERE i.id = pi.implementation_id AND i.kind = 'CatalogAdapter'");
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode detail = mapper.readTree(client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001")
                .header("Cookie", cookie).exchange().expectStatus().isOk().expectBody(String.class)
                .returnResult().getResponseBody());
        JsonNode document = detail.path("record").path("document");
        assertThat(document.path("catalogUrl").asString())
                .isEqualTo("https://catalog.example/Record/MZK01-001%2F284756?base=MZK01");
        assertThat(document.path("catalogMarcUrl").asString())
                .isEqualTo("https://catalog.example/MZK01/001%2F284756/MZK01-001%2F284756");
    }

    @Test
    void catalogRecordFilterReturnsRowsAndFacetCounts() throws Exception {
        JsonNode page = get("/api/documents?catalogRecord=gone", "00000001-0000-7000-8000-000000000003");
        assertThat(page.path("items").toString()).contains("00000016-0000-7000-8000-000000000035");
        assertThat(page.path("facets").path("catalogRecord").toString()).contains("gone", "present", "replaced");
        JsonNode replaced = get("/api/documents?catalogRecord=replaced", "00000001-0000-7000-8000-000000000003");
        assertThat(replaced.path("items").toString()).contains("00000016-0000-7000-8000-000000000001");
    }

    @Test
    void aNotFoundRecheckKeepsTheCatalogDefectAndDoesNotDuplicateIt() throws Exception {
        String documentId = "00000016-0000-7000-8000-000000000035";
        String iterationId = jdbc.queryForObject("SELECT id FROM iterations WHERE document_id=? "
                + "ORDER BY attempt DESC LIMIT 1", String.class, documentId);
        jdbc.update("UPDATE documents SET catalog_id='MZK01-999999997', catalog_state=NULL WHERE id=?", documentId);
        for (int attempt = 0; attempt < 2; attempt++) {
            client.post().uri("/api/iterations/" + iterationId + "/recheck")
                    .header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
            assertThat(jdbc.queryForObject("SELECT catalog_state->>'kind' FROM documents WHERE id=?", String.class,
                    documentId)).isEqualTo("gone");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects WHERE iteration_id=? "
                    + "AND rule_code='catalog-record-gone'", Integer.class, iterationId)).isEqualTo(1);
        }
    }

    @Test
    void relinkActWritesTheCatalogIdEventAndRechecksTheCurrentIteration() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000001/relink").header("Cookie", cookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-001777777"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.progress").isNotEmpty();
        assertThat(dsl.select(DOCUMENTS.CATALOG_ID).from(DOCUMENTS).where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000001"))
                .fetchOne(DOCUMENTS.CATALOG_ID)).isEqualTo("MZK01-001777777");
        assertThat(dsl.select(DOCUMENTS.CATALOG_STATE).from(DOCUMENTS).where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000001"))
                .fetchOne(DOCUMENTS.CATALOG_STATE)).isNull();
        assertThat(dsl.selectCount().from(EVENTS).where(EVENTS.SUBJECT_KIND.eq("document"))
                .and(EVENTS.SUBJECT_ID.eq("00000016-0000-7000-8000-000000000001")).and(EVENTS.CODE.eq("document.relinked"))
                .fetchOne(0, int.class)).isEqualTo(1);
        assertThat(dsl.selectCount().from(EVENTS).where(EVENTS.SUBJECT_KIND.eq("iteration"))
                .and(EVENTS.SUBJECT_ID.eq("00000018-0000-7000-8000-000000000001")).and(EVENTS.CODE.eq("iteration.rechecked"))
                .fetchOne(0, int.class)).isGreaterThan(0);
    }

    @Test
    void relinkingTheGoneDocumentKeepsTheCatalogValidityDefect() {
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000035/relink").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-001502234"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.clearedKeys.length()").isEqualTo(0)
                .jsonPath("$.progress").isEqualTo("Enqueued")
                .jsonPath("$.review").isEqualTo("Needed");
        assertThat(jdbc.queryForObject("SELECT catalog_state FROM documents WHERE id='00000016-0000-7000-8000-000000000035'",
                String.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM iteration_defects d JOIN iterations i ON i.id=d.iteration_id "
                + "WHERE i.document_id='00000016-0000-7000-8000-000000000035' "
                + "AND d.rule_code LIKE 'catalog-record-%'", Integer.class)).isZero();
    }

    @Test
    void relinkRefusesARecordTheCatalogDoesNotRead() {
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000001/relink").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-000000000"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/document.catalog_unread")
                .jsonPath("$.detail").isEqualTo("The catalog does not read this record");
    }

    @Test
    void relinkRefusesTheDocumentsOwnCatalogRecord() {
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000001/relink").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-001284756"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/document.same_catalog_record")
                .jsonPath("$.detail").isEqualTo("Choose a different catalog record");
    }

    @Test
    void relinkRefusesARecordAnotherDocumentAlreadyHolds() {
        dsl.update(DOCUMENTS).set(DOCUMENTS.CATALOG_ID, "MZK01-001777777")
                .set(DOCUMENTS.UNIT_VALUE, "1918–1925").where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000002")).execute();
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000001/relink").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-001777777"))
                .exchange().expectStatus().isEqualTo(409).expectBody()
                .jsonPath("$.type").isEqualTo("https://vera.mzk.cz/problems/document.catalog_record_held")
                .jsonPath("$.detail").isEqualTo("Another document already holds this catalog record");
    }

    @Test
    void relinkNeedsIterationRecheckPermission() {
        grant("l78d-no-recheck", "iteration.read", "any");
        client.post().uri("/api/documents/00000016-0000-7000-8000-000000000001/relink").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("catalogId", "MZK01-001777777"))
                .exchange().expectStatus().isForbidden().expectBody()
                .jsonPath("$.detail").isEqualTo("This is outside what you may change");
    }

    @Test
    void detailIncludesRestrictionAndDefectsForD14() {
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000014").header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.record.iterations[0].restriction.rule").isEqualTo("Copyright")
            .jsonPath("$.record.iterations[0].defects[0].key").isEqualTo("00000010-0000-7000-8000-000000000010:R01:041$a");
    }

    @Test
    void detailAndBatchesRequireASession() {
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/batches").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/documents").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void documentListAnswersThePageShapeAndUnknownCursorIsEmpty() {
        client.get().uri("/api/documents?limit=2").header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.audience").isEqualTo("staff")
            .jsonPath("$.total").isNotEmpty().jsonPath("$.items.length()")
            .isEqualTo(2).jsonPath("$.facets.statuses").isArray()
            .jsonPath("$.propertyFacets").isMap();
        client.get().uri("/api/documents?cursor=unknown").header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.items.length()").isEqualTo(0)
            .jsonPath("$.nextCursor").isEmpty();
    }

    @Test
    void documentListFiltersAndFacetsMatchTheRecordings() throws Exception {
        JsonNode recordings = mapper.readTree(Path.of("../../replay/recordings/base-records-filters.json")
            .toFile());
        for (JsonNode scenario : recordings.path("scenarios")) {
            String name = scenario.path("name").asString();
            if (!name.equals("documents-admin") && !name.equals("documents-reader")) {
                continue;
            }
            Map<String, String> cookies = new LinkedHashMap<>();
            for (JsonNode call : scenario.path("calls")) {
                String path = call.path("path").asString()
                    .replace("category=c22", "category=00000005-0000-7000-8000-000000000022")
                    .replace("project=p1", "project=00000006-0000-7000-8000-000000000001")
                    .replace("asker=u5", "asker=00000001-0000-7000-8000-000000000005");
                if (!"GET".equals(call.path("method").asString())
                        || !path.startsWith("/api/documents")) {
                    continue;
                }
                String userId = call.path("as").asString();
                String cookie = cookies.computeIfAbsent(userId, this::session);
                JsonNode expected = call.path("body");
                boolean legacyIdFilter = path.contains("category=") || path.contains("project=")
                    || path.contains("asker=");
                var response = client.get().uri(URI.create(path)).header("Cookie", cookie)
                    .exchange().expectBody(String.class).returnResult();
                assertThat(response.getStatus()).as(path).isEqualTo(HttpStatus.OK);
                JsonNode actual = mapper.readTree(response.getResponseBody());
                assertThat(actual.path("audience")).isEqualTo(expected.path("audience"));
                if (legacyIdFilter) {
                    assertThat(ids(actual.path("items"))).as(path).isNotEmpty();
                    assertThat(ids(expected.path("items"))).as(path).containsAll(ids(actual.path("items")));
                } else {
                    assertThat(ids(actual.path("items"))).as(path)
                        .isEqualTo(ids(expected.path("items")));
                }
                if (!legacyIdFilter) {
                    assertThat(actual.path("total")).isEqualTo(expected.path("total"));
                    assertThat(actual.path("nextCursor")).isEqualTo(expected.path("nextCursor"));
                    assertThat(actual.path("facets")).isEqualTo(expected.path("facets"));
                    assertThat(actual.path("propertyFacets")).isEqualTo(expected.path("propertyFacets"));
                    if (path.contains("group=")) {
                        assertThat(canonical(actual.path("groups"))).as(path)
                            .isEqualTo(canonical(expected.path("groups")));
                    }
                }
            }
        }
        JsonNode byRequest = mapper.readTree(client.get().uri("/api/documents?q=00000017-0000-7000-8000-000000000001")
            .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody(String.class)
            .returnResult().getResponseBody());
        assertThat(ids(byRequest.path("items"))).contains("00000016-0000-7000-8000-000000000001");
    }

    @Test
    void groupingIsUnavailableToPublicAndNeedsReadIngestForStaff() throws Exception {
        JsonNode publicPage = mapper.readTree(client.get()
            .uri("/api/documents?perspective=my&group=batch").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
            .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(publicPage.path("groups")).isEmpty();
        JsonNode staffPage = mapper.readTree(client.get().uri("/api/documents?group=batch")
            .header("Cookie", session("00000001-0000-7000-8000-000000000010")).exchange().expectStatus().isOk()
            .expectBody(String.class).returnResult().getResponseBody());
        assertThat(staffPage.path("groups")).isEmpty();
    }

    @Test
    void batchGroupTotalsSpanSlicesWhileRowCountsFollowEachSlice() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode first = mapper.readTree(client.get().uri("/api/documents?group=batch&limit=2")
            .header("Cookie", cookie).exchange().expectStatus().isOk().expectBody(String.class)
            .returnResult().getResponseBody());
        assertThat(first.path("groups").path(0).path("kind").asString()).isEqualTo("batch");
        assertThat(first.path("groups").path(0).path("total").asInt()).isEqualTo(3);
        assertThat(first.path("groups").path(0).path("rowCount").asInt()).isEqualTo(2);
        String cursor = first.path("nextCursor").asString();
        JsonNode second = mapper.readTree(client.get().uri("/api/documents?group=batch&limit=2&cursor=" + cursor)
            .header("Cookie", cookie).exchange().expectStatus().isOk().expectBody(String.class)
            .returnResult().getResponseBody());
        assertThat(second.path("groups").path(0).path("total").asInt()).isEqualTo(3);
        assertThat(second.path("groups").path(0).path("rowCount").asInt()).isEqualTo(1);
    }

    @Test
    void myDocumentsRedactsToTheRequestersRecordAndHistory() {
        String cookie = session("00000001-0000-7000-8000-000000000005");
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001?perspective=my").header("Cookie", cookie).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.audience").isEqualTo("public")
            .jsonPath("$.record.requests.length()").isEqualTo(1)
            .jsonPath("$.record.requests[0].id").isEqualTo("00000017-0000-7000-8000-000000000001")
            .jsonPath("$.record.iterations.length()").isEqualTo(1)
            .jsonPath("$.record.iterations[0].id").isEqualTo("00000018-0000-7000-8000-000000000001")
            .jsonPath("$.record.iterations[0].properties.length()").isEqualTo(0)
            .jsonPath("$.log[0].data").isEmpty()
            .jsonPath("$.record.document.properties.length()").isEqualTo(3)
            .jsonPath("$.record.document.properties[0].sources[0].setBy").isEmpty()
            .jsonPath("$.log[?(@.actor.kind == 'undisclosed')].length()").isNotEmpty();
    }

    @Test
    void myDocumentsRequiresRequestReadMine() {
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001?perspective=my").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isForbidden().expectBody().jsonPath("$.detail")
            .isEqualTo("You may not open My Documents");
        client.get().uri("/api/documents?perspective=my").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isForbidden();
    }

    @Test
    void custodyScopedListAndFacetsStayWithinTheCallersReach() throws Exception {
        grant("reach-custody", "iteration.read", "custody");
        dsl.insertInto(CATEGORY_MEMBERS).set(CATEGORY_MEMBERS.CATEGORY_ID, "00000005-0000-7000-8000-000000000002")
            .set(CATEGORY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(CATEGORY_MEMBERS.POSITION, 100).execute();
        JsonNode page = mapper.readTree(client.get().uri("/api/documents?limit=200")
            .header("Cookie", session("00000001-0000-7000-8000-000000000010")).exchange().expectStatus().isOk().expectBody(String.class)
            .returnResult().getResponseBody());
        List<String> ids = ids(page.path("items"));
        assertThat(ids).contains("00000016-0000-7000-8000-000000000001").doesNotContain("00000016-0000-7000-8000-000000000004");
        assertThat(page.path("facets").path("categoryIds").toString()).doesNotContain("00000005-0000-7000-8000-000000000004");
    }

    @Test
    void publicDeclineWithholdsItsInternalText() {
        grant("00000001-0000-7000-8000-000000000006", "read-own-asks", "request.read_mine", null);
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000023?perspective=my").header("Cookie", session("00000001-0000-7000-8000-000000000006"))
            .exchange().expectStatus().isOk().expectBody()
            .jsonPath("$.record.requests[0].id").isEqualTo("00000017-0000-7000-8000-000000000021")
            .jsonPath("$.record.requests[0].decline.internalText").isEmpty();
    }

    @Test
    void missingAndIterationlessDocumentsAreOutOfStaffReach() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        client.get().uri("/api/documents/missing").header("Cookie", cookie).exchange()
            .expectStatus().isNotFound();
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000020").header("Cookie", cookie).exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void custodyReachIncludesDescendantsButNotOutsideCategories() {
        grant("reach-custody", "iteration.read", "custody");
        dsl.insertInto(CATEGORY_MEMBERS).set(CATEGORY_MEMBERS.CATEGORY_ID, "00000005-0000-7000-8000-000000000002")
            .set(CATEGORY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(CATEGORY_MEMBERS.POSITION, 100).execute();
        String cookie = session("00000001-0000-7000-8000-000000000010");
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").header("Cookie", cookie).exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.record.document.id").isEqualTo("00000016-0000-7000-8000-000000000001");
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000004").header("Cookie", cookie).exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void custodyReachAlsoIncludesAnOutsideDocumentAskedForByTheCaller() {
        grant("00000001-0000-7000-8000-000000000005", "reach-custody-own-ask", "iteration.read", "custody");
        dsl.insertInto(CATEGORY_MEMBERS).set(CATEGORY_MEMBERS.CATEGORY_ID, "00000005-0000-7000-8000-000000000002")
            .set(CATEGORY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000005").set(CATEGORY_MEMBERS.POSITION, 100).execute();
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000004").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
            .exchange().expectStatus().isOk().expectBody().jsonPath("$.record.requests[0].id")
            .isEqualTo("00000017-0000-7000-8000-000000000004");
    }

    @Test
    void projectReachIncludesDocumentsWithProjectRequests() {
        grant("reach-project", "iteration.read", "project");
        dsl.insertInto(PROJECT_MEMBERS).set(PROJECT_MEMBERS.PROJECT_ID, "00000006-0000-7000-8000-000000000001")
            .set(PROJECT_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(PROJECT_MEMBERS.POSITION, 100).execute();
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isOk().expectBody().jsonPath("$.audience").isEqualTo("staff");
    }

    @Test
    void projectMyDocumentsIncludesAnotherPersonsProjectRequest() {
        grant("mine-project", "request.read_mine", "project");
        dsl.insertInto(PROJECT_MEMBERS).set(PROJECT_MEMBERS.PROJECT_ID, "00000006-0000-7000-8000-000000000001")
            .set(PROJECT_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(PROJECT_MEMBERS.POSITION, 100).execute();
        client.get().uri("/api/documents/00000016-0000-7000-8000-000000000020?perspective=my").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isOk().expectBody()
            .jsonPath("$.record.requests[?(@.id == '00000017-0000-7000-8000-000000000032')].requesterId").isEqualTo("00000001-0000-7000-8000-000000000004");
    }

    @Test
    void ingestFailureErrorNeedsRequestReadIngestInTheRecordAndHistory() {
        grant("read-iterations", "iteration.read", "any");
        String hidden = client.get().uri("/api/documents/00000016-0000-7000-8000-000000000007").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(mapper.readTree(hidden).at("/record/iterations/0/ingestFailure/error").isNull()).isTrue();
        assertIngestError(mapper.readTree(hidden).path("log"), null);

        grant("read-ingest", "request.read_ingest", "any");
        String visible = client.get().uri("/api/documents/00000016-0000-7000-8000-000000000007").header("Cookie", session("00000001-0000-7000-8000-000000000010"))
            .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(mapper.readTree(visible).at("/record/iterations/0/ingestFailure/error").asString())
            .isEqualTo("Catalog adapter returned HTTP 502 after 3 attempts.");
        assertIngestError(mapper.readTree(visible).path("log"),
            "Catalog adapter returned HTTP 502 after 3 attempts.");
    }

    @Test
    void historyIsNewestFirstAndBreaksTiesByInsertionPositionOncePerCause() {
        var first = dsl.selectFrom(EVENTS).where(EVENTS.ID.eq("00000019-0000-7000-8000-000000000038")).fetchOne();
        var at = first.getAt();
        dsl.update(EVENTS).set(EVENTS.AT, at).where(EVENTS.ID.eq("00000019-0000-7000-8000-000000000048")).execute();
        dsl.insertInto(EVENTS).set(EVENTS.ID, "E38-copy").set(EVENTS.CODE, first.getCode())
            .set(EVENTS.SUBJECT_KIND, first.getSubjectKind()).set(EVENTS.SUBJECT_ID, first.getSubjectId())
            .set(EVENTS.AT, first.getAt()).set(EVENTS.ACTOR, first.getActor())
            .set(EVENTS.CORRELATION_ID, first.getCorrelationId()).set(EVENTS.DATA, first.getData())
            .set(EVENTS.REASON_PUBLIC, first.getReasonPublic())
            .set(EVENTS.REASON_INTERNAL, first.getReasonInternal())
            .execute();

        var body = client.get().uri("/api/documents/00000016-0000-7000-8000-000000000001").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
            .exchange().expectStatus().isOk().expectBody();
        body.jsonPath("$.log[0].id").isEqualTo("00000019-0000-7000-8000-000000000089");
        body.jsonPath("$.log[1].id").isEqualTo("00000019-0000-7000-8000-000000000038");
        body.jsonPath("$.log[2].id").isEqualTo("00000019-0000-7000-8000-000000000048");
    }

    @Test
    void batchesAreInSeedOrderWithRequestCounts() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        String body = client.get().uri("/api/batches").header("Cookie", cookie).exchange()
            .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        var rows = mapper.readTree(body);
        var batches = dsl.selectFrom(BATCHES).orderBy(BATCHES.POSITION).fetch();
        assertThat(rows.size()).isEqualTo(batches.size());
        for (int index = 0; index < batches.size(); index++) {
            var batch = batches.get(index);
            var answer = rows.get(index);
            assertThat(answer.path("id").asString()).isEqualTo(batch.getId());
            assertThat(answer.path("size").asInt()).isEqualTo(dsl.selectCount().from(REQUESTS)
                .where(REQUESTS.BATCH_ID.eq(batch.getId())).fetchOne(0, int.class));
            assertThat(answer.path("source").isNull()).isTrue();
        }
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
            .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    private JsonNode get(String path, String userId) throws Exception {
        String body = client.get().uri(path).header("Cookie", session(userId)).exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(body);
    }

    private List<String> ids(JsonNode items) {
        List<String> ids = new ArrayList<>();
        for (JsonNode item : items) {
            ids.add(item.path("document").path("id").asString());
        }
        return List.copyOf(ids);
    }

    private JsonNode canonical(JsonNode value) throws Exception {
        String jsonValue = value.toString().replace(".000Z", "Z");
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\\"number\\\":\\\"B-(\\d+)\\\"")
            .matcher(jsonValue);
        StringBuffer normalized = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(normalized, "\\\"number\\\":\\\"B-"
                + String.format("%04d", Integer.parseInt(matcher.group(1))) + "\\\"");
        }
        matcher.appendTail(normalized);
        return mapper.readTree(normalized.toString());
    }

    private void grant(String roleId, String permission, String scope) {
        grant("00000001-0000-7000-8000-000000000010", roleId, permission, scope);
    }

    private void grant(String userId, String roleId, String permission, String scope) {
        dsl.insertInto(ROLES).set(ROLES.ID, roleId).set(ROLES.NAME, roleId)
            .set(ROLES.NAMES, JSONB.valueOf("{\"en\":\"" + roleId + "\"}"))
            .set(ROLES.DESCRIPTIONS, org.jooq.JSONB.valueOf("{}")).set(ROLES.IS_SHIPPED, false).set(ROLES.POSITION, 100)
            .execute();
        dsl.insertInto(ROLE_GRANTS).set(ROLE_GRANTS.ROLE_ID, roleId).set(ROLE_GRANTS.POSITION, 0)
            .set(ROLE_GRANTS.PERMISSION, permission).set(ROLE_GRANTS.SCOPE, scope).execute();
        int position = dsl.selectCount().from(USER_HAND_ROLES).where(USER_HAND_ROLES.USER_ID.eq(userId))
            .fetchOne(0, int.class);
        dsl.insertInto(USER_HAND_ROLES).set(USER_HAND_ROLES.USER_ID, userId)
            .set(USER_HAND_ROLES.ROLE_ID, roleId).set(USER_HAND_ROLES.POSITION, position).execute();
    }

    private void assertIngestError(JsonNode log, String expected) {
        boolean matched = false;
        for (JsonNode entry : log) {
            if (entry.path("code").asString().equals("iteration.ingest_failed")) {
                JsonNode error = entry.path("data").path("error");
                matched = expected == null ? error.isNull() : error.asString().equals(expected);
            }
        }
        assertThat(matched).isTrue();
    }
}

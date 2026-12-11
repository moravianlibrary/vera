package cz.mzk.vera.proposals;

import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;
import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR_KEYS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.DOCUMENT_REGISTRY_RECORDS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.ROLE_GRANTS;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.USER_HAND_ROLES;
import static cz.mzk.vera.db.tables.Tables.USER_MAPPED_ROLES;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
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

// ACT-propose; ACT-ways-in; ROLE-library-day.
@SpringBootTest(classes = VeraTestingApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ProposalReadTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;
    @Autowired
    private TemplateResetService reset;
    @Autowired
    private DSLContext dsl;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @Test
    void settingsDescribeCatalogsInputsAndIdentifierTypesForU3() {
        client.get().uri("/api/proposals/settings").header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.maxAtOnce").isEmpty()
                .jsonPath("$.searchCatalogs.length()").isEqualTo(2)
                .jsonPath("$.linkCatalogs.length()").isEqualTo(3)
                .jsonPath("$.canScanWithCamera").isEqualTo(true)
                .jsonPath("$.photoReaders.length()").isEqualTo(1)
                .jsonPath("$.photoReaders[0].id").isEqualTo("00000010-0000-7000-8000-000000000013")
                .jsonPath("$.identifierTypes.length()").isEqualTo(6);
    }

    @Test
    void recordLinkCatalogPointsAtTheCatalogHome() {
        dsl.update(PLUGIN_INSTANCES).set(PLUGIN_INSTANCES.CONFIGURATION,
                        JSONB.valueOf("{\"opac_url\":\"https://vufind.mzk.cz/Record/\"}"))
                .where(PLUGIN_INSTANCES.ID.eq("00000010-0000-7000-8000-000000000001")).execute();
        client.get().uri("/api/proposals/settings").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.linkCatalogs[0].opacUrl").isEqualTo("https://vufind.mzk.cz");
    }

    @Test
    void rateLimitIsUnlimitedForU3() {
        client.get().uri("/api/proposals/rate-limit").header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
                .expectStatus().isOk().expectBody().json("{\"perDay\":null}");
    }

    @Test
    void effectiveBatchLimitUsesTheLargestHeldRequestRole() {
        clearRoles("00000001-0000-7000-8000-000000000005");
        createProposalRole("limit-small", 2, 2, 50);
        createProposalRole("limit-large", 7, 7, 51);
        assignRole("00000001-0000-7000-8000-000000000005", "limit-small", 0);
        assignRole("00000001-0000-7000-8000-000000000005", "limit-large", 1);
        client.get().uri("/api/proposals/settings").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.maxAtOnce").isEqualTo(7);
    }

    @Test
    void anyUnlimitedRequestRoleMakesTheBatchLimitUnlimited() {
        clearRoles("00000001-0000-7000-8000-000000000005");
        createProposalRole("limit-small", 2, 2, 50);
        createProposalRole("limit-unlimited", null, null, 51);
        assignRole("00000001-0000-7000-8000-000000000005", "limit-small", 0);
        assignRole("00000001-0000-7000-8000-000000000005", "limit-unlimited", 1);
        client.get().uri("/api/proposals/settings").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.maxAtOnce").isEmpty();
    }

    @Test
    void rateLimitCountsThePreviousUtcEveningWithinPragueToday() {
        clearRoles("00000001-0000-7000-8000-000000000005");
        createProposalRole("limit-daily", null, 3, 50);
        assignRole("00000001-0000-7000-8000-000000000005", "limit-daily", 0);
        dsl.update(REQUESTS).set(REQUESTS.AT, OffsetDateTime.parse("2026-06-23T23:30:00Z"))
                .where(REQUESTS.REQUESTER_ID.eq("00000001-0000-7000-8000-000000000005")).execute();
        String requestId = dsl.select(REQUESTS.ID).from(REQUESTS)
                .where(REQUESTS.REQUESTER_ID.eq("00000001-0000-7000-8000-000000000005")).limit(1).fetchOne(REQUESTS.ID);
        dsl.update(REQUESTS).set(REQUESTS.AT, OffsetDateTime.parse("2026-06-24T23:30:00Z"))
                .where(REQUESTS.ID.eq(requestId)).execute();
        client.get().uri("/api/proposals/rate-limit").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.perDay").isEqualTo(2);
    }

    @Test
    void catalogSearchUsesMirrorOrderAndHonorsMinimumLength() {
        assertThat(dsl.fetchCount(CATALOG_MIRROR)).isGreaterThan(0);
        assertThat(dsl.select(CATALOG_MIRROR.TITLE).from(CATALOG_MIRROR)
                .fetch(CATALOG_MIRROR.TITLE)).contains("Moravské kostely");
        assertThat(dsl.fetchCount(CATALOG_MIRROR,
                CATALOG_MIRROR.INSTANCE_ID.eq("00000010-0000-7000-8000-000000000001").and(CATALOG_MIRROR.TITLE.containsIgnoreCase("Moravské"))))
                .isGreaterThan(0);
        client.get().uri(URI.create("/api/proposals/catalog-search?q=Moravsk%C3%A9"))
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.hits[0].catalogId").isEqualTo("MZK03-000778120")
                .jsonPath("$.hits[0].catalog.id").isEqualTo("00000010-0000-7000-8000-000000000001")
                .jsonPath("$.more").isEqualTo(false);
        client.get().uri(URI.create("/api/proposals/catalog-search?q=MZK03-000778120"))
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.hits[0].catalogId").isEqualTo("MZK03-000778120");
        client.get().uri("/api/proposals/catalog-search").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isEqualTo(422);
        client.get().uri("/api/proposals/catalog-search?q=Mo").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isEqualTo(422);
        client.get().uri(URI.create("/api/proposals/catalog-search?q=Brn%C4%9Bnsk%C3%BD&catalog=00000010-0000-7000-8000-000000000001"))
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.hits[0].catalog.id").isEqualTo("00000010-0000-7000-8000-000000000001");
    }

    @Test
    void catalogSearchCapsResultsAndReportsMore() {
        insertSearchRows(60);
        client.get().uri("/api/proposals/catalog-search?q=needle")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.hits.length()").isEqualTo(50).jsonPath("$.more").isEqualTo(true);
    }

    @Test
    void catalogSearchKeepsExactMatchFromLaterCatalogAheadOfEarlierTitleMatches() {
        String exactCatalogId = "NEEDLE-EXACT-001";
        String firstCatalog = "00000010-0000-7000-8000-000000000001";
        String secondCatalog = "00000010-0000-7000-8000-000000000003";
        insertSearchRows(60, firstCatalog, exactCatalogId);
        insertSearchRow(secondCatalog, exactCatalogId, "Exact record", 2_000_000);

        client.get().uri("/api/proposals/catalog-search?q=" + exactCatalogId)
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.hits[0].catalogId").isEqualTo(exactCatalogId)
                .jsonPath("$.hits[0].catalog.id").isEqualTo(secondCatalog)
                .jsonPath("$.hits.length()").isEqualTo(50)
                .jsonPath("$.more").isEqualTo(true);
    }

    @Test
    void catalogSearchReportsNoMoreAtExactlyFifty() {
        insertSearchRows(50);
        client.get().uri("/api/proposals/catalog-search?q=needle")
                .header("Cookie", session("00000001-0000-7000-8000-000000000003")).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.hits.length()").isEqualTo(50).jsonPath("$.more").isEqualTo(false);
    }

    private void insertSearchRows(int count) {
        String instanceId = "00000010-0000-7000-8000-000000000001";
        insertSearchRows(count, instanceId, "needle");
    }

    private void insertSearchRows(int count, String instanceId, String titleTerm) {
        for (int i = 0; i < count; i++) {
            insertSearchRow(instanceId, "TEST-NEEDLE-%03d".formatted(i),
                    "%s match %03d".formatted(titleTerm, i), 2_000_000 + i);
        }
    }

    private void insertSearchRow(String instanceId, String catalogId, String title, int position) {
        var row = dsl.newRecord(CATALOG_MIRROR);
        row.setInstanceId(instanceId);
        row.setCatalogId(catalogId);
        row.setTitle(title);
        row.setType("book");
        row.setUnits(JSONB.valueOf("[]"));
        row.setRecord(JSONB.valueOf("{}"));
        row.setFetchedAt(OffsetDateTime.now());
        row.setPosition(position);
        row.store();
    }

    @Test
    void lookupReportsAPendingCurrentAskAsMineForU6() {
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000006"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("items", List.of(item("catalogId", "MZK01-001622010", "1889"))))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].kind").isEqualTo("mine")
                .jsonPath("$[0].documentId").isEqualTo("00000016-0000-7000-8000-000000000020");
    }

    @Test
    void lookupResolvesSeededCatalogItemsAndUnitsForU3() {
        assertThat(dsl.fetchCount(CATALOG_MIRROR_KEYS,
                CATALOG_MIRROR_KEYS.KIND.eq("identifier")
                        .and(CATALOG_MIRROR_KEYS.NORMALIZED.eq("9788073254568")))).isEqualTo(1);
        Map<String, Object> body = Map.of("items", List.of(
                item("catalogId", "MZK01-001277001", "1939"),
                item("catalogId", "MZK01-001277001", "1936–1938"),
                item("catalogId", "MZK03-000556300", "1902"),
                item("catalogId", "MZK01-001277001", null),
                item("shelfMark", "ST3-0880", null),
                item("catalogId", "not-in-catalog", null),
                item("isbn", "978-80-7325-456-8", null),
                item("barcode", "MZK-2801-000341", null),
                item("shelfMark", "ST2-0950", null)));
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[0].kind").isEqualTo("new")
                .jsonPath("$[0].isAskedBefore").isEqualTo(true)
                .jsonPath("$[1].kind").isEqualTo("inVera")
                .jsonPath("$[1].documentId").isEqualTo("00000016-0000-7000-8000-000000000008")
                .jsonPath("$[1].status").isEqualTo("Ready")
                .jsonPath("$[3].kind").isEqualTo("whichUnit")
                .jsonPath("$[4].kind").isEqualTo("whichRecord")
                .jsonPath("$[5].kind").isEqualTo("notInCatalog")
                .jsonPath("$[6].kind").isEqualTo("new")
                .jsonPath("$[6].catalogId").isEqualTo("MZK03-000778120")
                .jsonPath("$[7].unit").isEqualTo("MZK-2801-000341")
                .jsonPath("$[8].unit").isEqualTo("roč. 1");
    }

    @Test
    void lookupPreviewShowsLiveCopiesToReadersAndRestrictionsOnlyToStaff() {
        useInstanceNameForStoredKrameriusCopy();
        Map<String, Object> body = Map.of("items", List.of(item("catalogId", "MZK01-001277001", "1939")));
        String readerAnswer = client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        assertThat(readerAnswer).contains("demo-new-volume");
        assertThat(readerAnswer).doesNotContain("restrictions");
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[0].preview.copies[0].source").isEqualTo("MZK Kramerius")
                .jsonPath("$[0].preview.restrictions").isArray();
    }

    @Test
    void lookupPreviewKeepsStoredRegistryAndVeraCopiesInOrder() {
        useInstanceNameForStoredKrameriusCopy();
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("items", List.of(item("catalogId", "MZK01-001277001", "1936–1938"))))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].preview.copies.length()").isEqualTo(2)
                .jsonPath("$[0].preview.copies[0].source").isEqualTo("MZK Kramerius")
                .jsonPath("$[0].preview.copies[0].state").isEqualTo("Published")
                .jsonPath("$[0].preview.copies[0].link")
                .isEqualTo("https://kramerius.mzk.cz/view/uuid:demo8")
                .jsonPath("$[0].preview.copies[1].source").isEqualTo("VERA")
                .jsonPath("$[0].preview.copies[1].state").isEqualTo("Published")
                .jsonPath("$[0].preview.copies[1].link")
                .isEqualTo("https://kramerius.mzk.cz/view/uuid:demo8");
    }

    private void useInstanceNameForStoredKrameriusCopy() {
        List<String> documentIds = dsl.select(DOCUMENTS.ID).from(DOCUMENTS)
                .where(DOCUMENTS.CATALOG_ID.eq("MZK01-001277001")).fetch(DOCUMENTS.ID);
        dsl.update(DOCUMENT_REGISTRY_RECORDS).set(DOCUMENT_REGISTRY_RECORDS.REGISTRY, "MZK Kramerius")
                .where(DOCUMENT_REGISTRY_RECORDS.DOCUMENT_ID.in(documentIds))
                .and(DOCUMENT_REGISTRY_RECORDS.REGISTRY.eq("Kramerius")).execute();
    }

    @Test
    void lookupPreviewUsesNullCopiesWhenRegistryTimesOut() {
        reset.reset("l78b-registry-timeout", true);
        Map<String, Object> body = Map.of("items", List.of(item("catalogId", "MZK01-001277001", "1939")));
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$[0].preview.copies").isEqualTo(null);
    }

    @Test
    void lookupPreviewBatchSharesOneDeadlineAcrossItems() {
        reset.reset("l78b-registry-timeout", true);
        List<Map<String, Object>> items = List.of(
                item("catalogId", "MZK01-001277001", "1936–1938"),
                item("catalogId", "MZK01-001277001", "1939"),
                item("catalogId", "MZK01-001277001", "1940"),
                item("catalogId", "MZK01-001277001", "1936–1938"),
                item("catalogId", "MZK01-001277001", "1939"),
                item("catalogId", "MZK01-001277001", "1940"));
        long started = System.nanoTime();
        String answer = client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("items", items)).exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        long elapsedMillis = java.time.Duration.ofNanos(System.nanoTime() - started).toMillis();
        assertThat(answer.split("\"copies\":null", -1)).hasSize(items.size() + 1);
        assertThat(elapsedMillis).isLessThan(700);
    }

    @Test
    void publicLookupUsesTheCurrentIterationStatusForU4() {
        client.post().uri("/api/proposals/lookup").header("Cookie", session("00000001-0000-7000-8000-000000000004"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("items", List.of(item("catalogId", "MZK01-001277001", "1936–1938"))))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$[0].kind").isEqualTo("inVera")
                .jsonPath("$[0].status").isEqualTo("WaitingToBeScheduled");
    }

    @Test
    void disabledCameraInputUpdatesProposalSettings() {
        dsl.update(PLUGIN_INSTANCES)
                .set(PLUGIN_INSTANCES.IS_ENABLED, false)
                .where(PLUGIN_INSTANCES.ID.eq("00000010-0000-7000-8000-000000000012")).execute();
        client.get().uri("/api/proposals/settings").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.canScanWithCamera").isEqualTo(false);
    }

    @Test
    void recordLinkCallsTheEnabledCatalogPlugin() {
        client.post().uri("/api/proposals/record-link").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("catalogInstanceId", "00000010-0000-7000-8000-000000000001", "link",
                        "https://vufind.mzk.cz/Record/MZK01-001277001"))
                .exchange().expectStatus().isOk().expectBody()
                .json("{\"catalogId\":\"MZK01-001277001\"}");
    }

    @Test
    void unreadableRecordLinkUsesTheCatalogNameInItsMessage() {
        client.post().uri("/api/proposals/record-link").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("catalogInstanceId", "00000010-0000-7000-8000-000000000001", "link", "unreadable"))
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.detail").isEqualTo("MZK Aleph reads no record in that")
                .jsonPath("$.code").isEqualTo("proposal.link_unread");
    }

    @Test
    void recordLinkWithoutAnEnabledCatalogRefuses() {
        dsl.update(PLUGIN_INSTANCES).set(PLUGIN_INSTANCES.IS_ENABLED, false)
                .where(PLUGIN_INSTANCES.ID.eq("00000010-0000-7000-8000-000000000001")).execute();
        client.post().uri("/api/proposals/record-link").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("catalogInstanceId", "00000010-0000-7000-8000-000000000001", "link", "https://example.test/record"))
                .exchange().expectStatus().isNotFound().expectBody()
                .jsonPath("$.detail").isEqualTo("No such catalog to read a link in");
    }

    @Test
    void photoReadWithoutAReaderRefuses() {
        dsl.update(PLUGIN_INSTANCES).set(PLUGIN_INSTANCES.IS_ENABLED, false)
                .where(PLUGIN_INSTANCES.ID.eq("00000010-0000-7000-8000-000000000013")).execute();
        String multipart = "--proposal-boundary\r\n"
                + "Content-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\nimage\r\n--proposal-boundary--\r\n";
        client.post().uri("/api/proposals/photo").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Content-Type", "multipart/form-data; boundary=proposal-boundary")
                .body(multipart).exchange()
                .expectStatus().isNotFound().expectBody()
                .jsonPath("$.code").isEqualTo("proposal.no_photo_reader");
    }

    // ACT-ways-in: the reader picked reads the photo, while it is an enabled one that reads photos.
    @Test
    void photoReadByTheReaderPicked() {
        String multipart = "--proposal-boundary\r\n"
                + "Content-Disposition: form-data; name=\"reader\"\r\n\r\n%s\r\n"
                + "--proposal-boundary\r\n"
                + "Content-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\nimage\r\n--proposal-boundary--\r\n";
        client.post().uri("/api/proposals/photo").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Content-Type", "multipart/form-data; boundary=proposal-boundary")
                .body(multipart.formatted("00000010-0000-7000-8000-000000000013")).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.seen").exists();
        client.post().uri("/api/proposals/photo").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Content-Type", "multipart/form-data; boundary=proposal-boundary")
                .body(multipart.formatted("00000010-0000-7000-8000-000000000012")).exchange()
                .expectStatus().isNotFound().expectBody()
                .jsonPath("$.code").isEqualTo("proposal.no_photo_reader");
    }

    @Test
    void photoReadWithoutAFileRefuses() {
        String multipart = "--proposal-boundary--\r\n";
        client.post().uri("/api/proposals/photo").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Content-Type", "multipart/form-data; boundary=proposal-boundary")
                .body(multipart).exchange()
                .expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.detail").isEqualTo("Take a photo to read")
                .jsonPath("$.code").isEqualTo("proposal.photo_missing");
    }

    @Test
    void barcodeReadWithoutAFileRefuses() {
        String multipart = "--proposal-boundary--\r\n";
        client.post().uri("/api/proposals/barcode").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .header("Content-Type", "multipart/form-data; boundary=proposal-boundary")
                .body(multipart).exchange()
                .expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.detail").isEqualTo("Photograph a barcode to read")
                .jsonPath("$.code").isEqualTo("proposal.photo_missing");
    }

    @Test
    void entryLinkFakeReadsSysnoAndAllowsItsConfiguredOrigin() {
        Map<String, Object> parameters = Map.of("source", "00000010-0000-7000-8000-000000000043", "sysno", "MZK01-001622010");
        client.post().uri("/api/proposals/entry").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-000000000043", "parameters", parameters, "page", "https://www.mzk.cz/portal"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.ask.record").isEqualTo("MZK01-001622010")
                .jsonPath("$.returnTo").isEqualTo("https://www.mzk.cz");
    }

    @Test
    void entryLinkDropsForeignReturnOrigin() {
        client.post().uri("/api/proposals/entry").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-000000000043", "parameters", Map.of("source", "00000010-0000-7000-8000-000000000043", "sysno", "MZK01-1"),
                        "page", "https://elsewhere.example/path"))
                .exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.ask.record").isEqualTo("MZK01-1").jsonPath("$.returnTo").isEmpty();
    }

    @Test
    void unknownOrDisabledEntryLinkFallsBackToVeraParameters() {
        client.post().uri("/api/proposals/entry").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-ffffffffffff", "parameters", Map.of("record", "MZK01-1"), "page", "https://www.mzk.cz"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.ask.record").isEqualTo("MZK01-1")
                .jsonPath("$.returnTo").isEmpty();
        dsl.update(PLUGIN_INSTANCES).set(PLUGIN_INSTANCES.IS_ENABLED, false)
                .where(PLUGIN_INSTANCES.ID.eq("00000010-0000-7000-8000-000000000043")).execute();
        client.post().uri("/api/proposals/entry").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-000000000043", "parameters", Map.of("record", "MZK01-2"), "page", "https://www.mzk.cz"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.ask.record").isEqualTo("MZK01-2")
                .jsonPath("$.returnTo").isEmpty();
    }

    @Test
    void entryRequiresRequestCreate() {
        clearRoles("00000001-0000-7000-8000-000000000003");
        client.post().uri("/api/proposals/entry").header("Cookie", session("00000001-0000-7000-8000-000000000003"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-000000000043", "parameters", Map.of(), "page", "https://www.mzk.cz"))
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void allSevenProposalReadAndWayInRoutesRequireASession() {
        client.get().uri("/api/proposals/settings").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/proposals/rate-limit").exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/proposals/lookup").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("items", List.of(item("catalogId", "MZK01-001277001", null))))
                .exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/proposals/entry").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sourceId", "00000010-0000-7000-8000-000000000043", "parameters", Map.of(), "page", "https://www.mzk.cz"))
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/proposals/catalog-search?q=test").exchange()
                .expectStatus().isUnauthorized();
        client.post().uri("/api/proposals/record-link").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("catalogInstanceId", "00000010-0000-7000-8000-000000000001", "link", "x"))
                .exchange().expectStatus().isUnauthorized();
        String multipart = "--proposal-boundary\r\n"
                + "Content-Disposition: form-data; name=\"photo\"; filename=\"photo.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n\r\n--proposal-boundary--\r\n";
        client.post().uri("/api/proposals/photo").header("Content-Type",
                "multipart/form-data; boundary=proposal-boundary").body(multipart)
                .exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/proposals/barcode").header("Content-Type",
                "multipart/form-data; boundary=proposal-boundary").body(multipart)
                .exchange().expectStatus().isUnauthorized();
    }

    private Map<String, Object> item(String type, String value, String unit) {
        Map<String, Object> item = new java.util.LinkedHashMap<>();
        item.put("type", type);
        item.put("value", value);
        item.put("unit", unit);
        return item;
    }

    private void createProposalRole(String id, Integer batchLimit, Integer dailyLimit, int position) {
        dsl.insertInto(ROLES)
                .set(ROLES.ID, id)
                .set(ROLES.NAME, id)
                .set(ROLES.NAMES, JSONB.valueOf("{\"en\":\"" + id + "\"}"))
                .set(ROLES.DESCRIPTIONS, org.jooq.JSONB.valueOf("{}"))
                .set(ROLES.IS_SHIPPED, false)
                .set(ROLES.PROPOSAL_BATCH_LIMIT, batchLimit)
                .set(ROLES.PROPOSAL_DAILY_LIMIT, dailyLimit)
                .set(ROLES.POSITION, position)
                .execute();
        dsl.insertInto(ROLE_GRANTS)
                .set(ROLE_GRANTS.ROLE_ID, id)
                .set(ROLE_GRANTS.POSITION, 0)
                .set(ROLE_GRANTS.PERMISSION, ProposalCodes.REQUEST_CREATE)
                .set(ROLE_GRANTS.SCOPE, (String) null)
                .execute();
    }

    private void assignRole(String userId, String roleId, int position) {
        dsl.insertInto(USER_HAND_ROLES)
                .set(USER_HAND_ROLES.USER_ID, userId)
                .set(USER_HAND_ROLES.ROLE_ID, roleId)
                .set(USER_HAND_ROLES.POSITION, position)
                .execute();
    }

    private void clearRoles(String userId) {
        dsl.deleteFrom(USER_HAND_ROLES).where(USER_HAND_ROLES.USER_ID.eq(userId)).execute();
        dsl.deleteFrom(USER_MAPPED_ROLES).where(USER_MAPPED_ROLES.USER_ID.eq(userId)).execute();
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }
}

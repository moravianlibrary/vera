package cz.mzk.vera.requests;

import static cz.mzk.vera.db.tables.Tables.CATEGORIES;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.GROUP_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.PROJECT_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.REQUEST_CUSTODY_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.REQUEST_SUGGESTIONS;
import static cz.mzk.vera.db.tables.Tables.REQUESTS;
import static cz.mzk.vera.db.tables.Tables.ROLE_GRANTS;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.USER_HAND_ROLES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.Recorded;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;
import java.util.stream.Stream;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// VIEW-requests; ACCESS-membership-not-capability; DOC-property-visibility; LOG-where-read.
@SpringBootTest(classes = VeraTestingApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class RequestReadTests {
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
    private ObjectMapper mapper;
    @Autowired
    private RequestSuggestions suggestions;

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @ParameterizedTest(name = "recorded request list {0} {1}")
    @MethodSource("recordedRequestPages")
    void everyRecordedRequestListCallMatches(String userId, String path, String expectedBody)
            throws Exception {
        JsonNode actual = get(path, session(userId));
        if (path.contains("?custody=") || path.contains("?project=") || path.contains("?asker=")
                || path.contains("?batch=") || path.contains("?source=")) {
            assertRecordedIdFilter(path, mapper.readTree(expectedBody), actual);
        } else {
            assertThat(canonical(actual)).isEqualTo(canonical(Recorded.resolve(mapper.readTree(expectedBody), actual)));
        }
    }

    private void assertRecordedIdFilter(String path, JsonNode recorded, JsonNode actual) {
        String query = path.substring(path.indexOf('?') + 1);
        String[] parts = query.split("=", 2);
        String field = parts[0];
        String value = parts[1];
        List<String> expectedIds = new ArrayList<>();
        for (JsonNode item : recorded.path("items")) {
            JsonNode record = item.path("record");
            boolean matches = switch (field) {
                case "custody" -> contains(item.path("custodyIds"), value);
                case "project" -> containsRequestValue(record.path("requests"), "projectId", value);
                case "asker" -> containsRequestValue(record.path("requests"), "requesterId", value);
                case "batch" -> containsRequestValue(record.path("requests"), "batchId", value)
                        && dsl.fetchCount(REQUESTS, REQUESTS.BATCH_ID.eq(value)) >= 2;
                case "source" -> dsl.fetchExists(dsl.selectOne().from(REQUESTS)
                        .join(cz.mzk.vera.db.tables.Tables.BATCHES)
                        .on(cz.mzk.vera.db.tables.Tables.BATCHES.ID.eq(REQUESTS.BATCH_ID))
                        .where(REQUESTS.DOCUMENT_ID.eq(record.path("document").path("id").asString())
                                .and(cz.mzk.vera.db.tables.Tables.BATCHES.SOURCE_INSTANCE_ID.eq(value))));
                default -> false;
            };
            if (matches) expectedIds.add(record.path("document").path("id").asString());
        }
        List<String> actualIds = new ArrayList<>();
        actual.path("items").forEach(item -> actualIds.add(item.path("record").path("document").path("id").asString()));
        assertThat(actualIds).containsExactlyElementsOf(expectedIds);
        assertThat(actual.path("total").asInt()).isEqualTo(expectedIds.size());
        assertThat(actual.path("askTotal").asInt()).isGreaterThanOrEqualTo(expectedIds.size());
    }

    private boolean contains(JsonNode values, String expected) {
        for (JsonNode value : values) if (expected.equals(value.asString())) return true;
        return false;
    }

    private boolean containsRequestValue(JsonNode requests, String key, String expected) {
        for (JsonNode request : requests) {
            if (expected.equals(request.path(key).asString())) return true;
        }
        return false;
    }

    static Stream<Arguments> recordedRequestPages() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-records-filters.json")
                .toFile());
        List<Arguments> pages = new ArrayList<>();
        for (JsonNode scenario : recording.path("scenarios")) {
            String name = scenario.path("name").asString();
            if (!"requests-admin".equals(name) && !"requests-curator".equals(name)) {
                continue;
            }
            for (JsonNode call : scenario.path("calls")) {
                if ("GET".equals(call.path("method").asString())
                        && call.path("path").asString().startsWith("/api/requests")) {
                    pages.add(Arguments.of(call.path("as").asString(), convertedLegacyFilters(call.path("path").asString()),
                            call.path("body").toString()));
                }
            }
        }
        return pages.stream();
    }

    @Test
    void detailMatchesTheRecordedAdminRowAndIncludesOnlyAskAndIterationHistory() throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-records.json").toFile());
        JsonNode expected = null;
        for (JsonNode scenario : recording.path("scenarios")) {
            if (!"00000001-0000-7000-8000-000000000003".equals(scenario.path("name").asString())) {
                continue;
            }
            for (JsonNode call : scenario.path("calls")) {
                if ("/api/requests".equals(call.path("path").asString())) {
                    for (JsonNode item : call.path("body").path("items")) {
                        if ("00000016-0000-7000-8000-000000000020".equals(item.path("record").path("document").path("id").asString())) {
                            expected = item;
                        }
                    }
                }
            }
        }
        assertThat(expected).isNotNull();
        JsonNode detail = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000003"));
        assertThat(canonical(detail.path("row"))).isEqualTo(canonical(Recorded.resolve(expected, detail.path("row"))));
        assertThat(detail.path("canDecide").asBoolean()).isTrue();
        assertThat(detail.path("row").path("record").path("requests").size()).isEqualTo(4);
        Set<String> causes = new HashSet<>();
        String previousAt = null;
        for (JsonNode event : detail.path("log")) {
            assertThat(event.path("subjectId").asString()).isNotEqualTo("00000016-0000-7000-8000-000000000020");
            String at = event.path("at").asString();
            if (previousAt != null) {
                assertThat(at.compareTo(previousAt)).isLessThanOrEqualTo(0);
            }
            previousAt = at;
            assertThat(causes.add(event.path("correlationId").asString() + "|"
                    + event.path("code").asString())).isTrue();
        }
    }

    @Test
    void malformedUuidFilterMatchesNothing() throws Exception {
        for (String filter : List.of("asker", "custody", "project", "batch", "source")) {
            JsonNode result = get("/api/requests?" + filter + "=not-a-uuid",
                    session("00000001-0000-7000-8000-000000000003"));
            assertThat(result.path("total").asInt()).as(filter).isZero();
            assertThat(result.path("items")).as(filter).isEmpty();
        }
    }

    @Test
    void choosesPendingThenDeniedThenWithdrawnAndOnlyOpenAsks() throws Exception {
        JsonNode denied = get("/api/requests/00000016-0000-7000-8000-000000000023", session("00000001-0000-7000-8000-000000000003"));
        assertThat(denied.path("row").path("decision").asString()).isEqualTo("Denied");
        assertThat(denied.path("canDecide").asBoolean()).isFalse();
        JsonNode withdrawn = get("/api/requests/00000016-0000-7000-8000-000000000024", session("00000001-0000-7000-8000-000000000003"));
        assertThat(withdrawn.path("row").path("decision").asString()).isEqualTo("Withdrawn");
        dsl.update(REQUESTS).set(REQUESTS.DOCUMENT_ID, "00000016-0000-7000-8000-000000000023")
                .where(REQUESTS.ID.eq("00000017-0000-7000-8000-000000000022")).execute();
        JsonNode closed = get("/api/requests/00000016-0000-7000-8000-000000000023", session("00000001-0000-7000-8000-000000000003"));
        assertThat(closed.path("row").path("decision").asString()).isEqualTo("Denied");
        assertThat(closed.path("row").path("record").path("requests").size()).isEqualTo(1);
        assertThat(closed.path("row").path("record").path("requests").get(0).path("id").asString())
                .isEqualTo("00000017-0000-7000-8000-000000000021");
        getStatus("/api/requests/00000016-0000-7000-8000-000000000024", session("00000001-0000-7000-8000-000000000003"), 404);
        dsl.update(REQUESTS).set(REQUESTS.DOCUMENT_ID, "00000016-0000-7000-8000-000000000030")
                .where(REQUESTS.ID.eq("00000017-0000-7000-8000-000000000033")).execute();
        JsonNode open = get("/api/requests/00000016-0000-7000-8000-000000000030", session("00000001-0000-7000-8000-000000000003"));
        assertThat(open.path("row").path("decision").asString()).isEqualTo("Pending");
        assertThat(open.path("row").path("record").path("requests").size()).isEqualTo(1);
        assertThat(open.path("row").path("record").path("requests").get(0).path("id").asString())
                .isEqualTo("00000017-0000-7000-8000-000000000034");
        getStatus("/api/requests/00000016-0000-7000-8000-000000000001", session("00000001-0000-7000-8000-000000000003"), 404);
        getStatus("/api/requests/no-such-document", session("00000001-0000-7000-8000-000000000003"), 404);
    }

    @Test
    void returnsPlacedCustodiesOrTheFallbackAndListsFallbackFirst() throws Exception {
        JsonNode placed = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000003"));
        assertThat(placed.path("row").path("custodyIds").toString()).isEqualTo("[\"00000004-0000-7000-8000-000000000001\",\"00000004-0000-7000-8000-000000000002\"]");
        JsonNode fallback = get("/api/requests/00000016-0000-7000-8000-000000000023", session("00000001-0000-7000-8000-000000000003"));
        assertThat(fallback.path("row").path("custodyIds").toString()).isEqualTo("[\"00000004-0000-7000-8000-000000000000\"]");
        JsonNode custodies = get("/api/request-custodies", session("00000001-0000-7000-8000-000000000003"));
        assertThat(custodies.get(0).path("isFallback").asBoolean()).isTrue();
        assertThat(custodies.get(0).path("id").asString()).isEqualTo("00000004-0000-7000-8000-000000000000");
        assertThat(custodies.size()).isEqualTo(4);
        assertThat(List.of(custodies.get(0).path("id").asString(), custodies.get(1).path("id").asString(),
                custodies.get(2).path("id").asString(), custodies.get(3).path("id").asString()))
                .containsExactly("00000004-0000-7000-8000-000000000000", "00000004-0000-7000-8000-000000000001", "00000004-0000-7000-8000-000000000002", "00000004-0000-7000-8000-000000000003");
    }

    @Test
    void custodyReachUsesDirectAndGroupMembershipAndHidesRowsOutsideReach() {
        grant("request-custody-reader", "request.read", "custody");
        dsl.insertInto(REQUEST_CUSTODY_MEMBERS).set(REQUEST_CUSTODY_MEMBERS.CUSTODY_ID, "00000004-0000-7000-8000-000000000001")
                .set(REQUEST_CUSTODY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(REQUEST_CUSTODY_MEMBERS.POSITION, 30).execute();
        get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010"));
        getStatus("/api/requests/00000016-0000-7000-8000-000000000023", session("00000001-0000-7000-8000-000000000010"), 404);

        reset.reset("base", true);
        grant("request-group-reader", "request.read", "custody");
        int groupPosition = dsl.selectCount().from(GROUP_MEMBERS)
                .where(GROUP_MEMBERS.GROUP_ID.eq("00000003-0000-7000-8000-000000000001")).fetchOne(0, int.class);
        dsl.insertInto(GROUP_MEMBERS).set(GROUP_MEMBERS.GROUP_ID, "00000003-0000-7000-8000-000000000001")
                .set(GROUP_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(GROUP_MEMBERS.POSITION, groupPosition).execute();
        get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010"));
    }

    @Test
    void projectReachAndIndependentDecisionReach() {
        grant("request-project-reader", "request.read", "project");
        int projectPosition = dsl.selectCount().from(PROJECT_MEMBERS)
                .where(PROJECT_MEMBERS.PROJECT_ID.eq("00000006-0000-7000-8000-000000000001")).fetchOne(0, int.class);
        dsl.insertInto(PROJECT_MEMBERS).set(PROJECT_MEMBERS.PROJECT_ID, "00000006-0000-7000-8000-000000000001")
                .set(PROJECT_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(PROJECT_MEMBERS.POSITION, projectPosition).execute();
        JsonNode detail = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010"));
        assertThat(detail.path("canDecide").asBoolean()).isFalse();
        dsl.update(ROLE_GRANTS).set(ROLE_GRANTS.SCOPE, "any")
                .where(ROLE_GRANTS.ROLE_ID.eq("request-project-reader")).execute();
        grant("request-decider", "request.decide", "custody");
        assertThat(get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010")).path("canDecide").asBoolean()).isFalse();
    }

    @Test
    void staffPropertiesRequireIterationReadAndPublicProjectionClearsSetBy() {
        grant("request-property-reader", "request.read", "any");
        JsonNode publicProjection = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010")).path("row").path("record");
        assertThat(hasProperty(publicProjection.path("document").path("properties"), "shelf_mark")).isFalse();
        assertSetByNull(publicProjection.path("document").path("properties"));
        addGrant("request-property-reader", "iteration.read", "any");
        JsonNode staffProjection = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010")).path("row").path("record");
        assertThat(hasProperty(staffProjection.path("document").path("properties"), "shelf_mark")).isTrue();
        assertSetByPresent(staffProjection.path("document").path("properties"));
    }

    @Test
    void storesSecondClassifierSuggestionWhenTheFirstHasNoAnswer() {
        dsl.update(DOCUMENTS).set(DOCUMENTS.TYPE, "Map").where(DOCUMENTS.ID.eq("00000016-0000-7000-8000-000000000020")).execute();
        suggestions.suggest(dsl, "00000017-0000-7000-8000-000000000016");
        JsonNode checked = get("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000003"));
        assertThat(checked.path("row").path("suggestion").path("categoryId").asString())
                .isEqualTo("00000005-0000-7000-8000-000000000004");
        assertThat(checked.path("row").path("suggestion").path("classifier").path("id").asString())
                .isEqualTo("00000010-0000-7000-8000-000000000031");
        assertThat(checked.path("row").path("suggestion").path("classifier").path("name").asString())
                .isEqualTo("Material type");
    }

    @Test
    void leavesUncheckedRequestsWithoutSuggestions() {
        JsonNode unchecked = get("/api/requests/00000016-0000-7000-8000-000000000021", session("00000001-0000-7000-8000-000000000003"));
        assertThat(unchecked.path("row").path("suggestion").isNull()).isTrue();
    }

    @Test
    void doesNotStoreANonLeafClassifierAnswer() {
        dsl.insertInto(CATEGORIES).set(CATEGORIES.ID, "test-child-c21").set(CATEGORIES.NAME, "test child")
                .set(CATEGORIES.NAMES, JSONB.valueOf("{\"en\":\"test child\"}"))
                .set(CATEGORIES.PARENT_ID, "00000005-0000-7000-8000-000000000021").set(CATEGORIES.POSITION, 1000).execute();
        dsl.insertInto(CATEGORIES).set(CATEGORIES.ID, "test-child-c22").set(CATEGORIES.NAME, "test child")
                .set(CATEGORIES.NAMES, JSONB.valueOf("{\"en\":\"test child\"}"))
                .set(CATEGORIES.PARENT_ID, "00000005-0000-7000-8000-000000000022").set(CATEGORIES.POSITION, 1001).execute();
        suggestions.suggest(dsl, "00000017-0000-7000-8000-000000000016");
        assertThat(dsl.selectCount().from(REQUEST_SUGGESTIONS)
                .where(REQUEST_SUGGESTIONS.REQUEST_ID.eq("00000017-0000-7000-8000-000000000016")).fetchOne(0, int.class)).isZero();
    }

    @Test
    void bothEndpointsEnforceSessionAndReadPermission() {
        getStatus("/api/requests/00000016-0000-7000-8000-000000000020", null, 401);
        getStatus("/api/request-custodies", null, 401);
        getStatus("/api/requests/00000016-0000-7000-8000-000000000020", session("00000001-0000-7000-8000-000000000010"), 403);
        getStatus("/api/request-custodies", session("00000001-0000-7000-8000-000000000010"), 403);
    }

    @Test
    void requestsListReturnsTheMatchingSliceAndTotals() throws Exception {
        JsonNode page = get("/api/requests?limit=2", session("00000001-0000-7000-8000-000000000003"));
        assertThat(page.path("items").size()).isEqualTo(2);
        assertThat(page.path("total").asInt()).isGreaterThan(2);
        assertThat(page.path("askTotal").asInt()).isGreaterThanOrEqualTo(page.path("total").asInt());
        assertThat(page.path("nextCursor").asString()).isNotEmpty();
        assertThat(page.path("facets").isObject()).isTrue();
    }

    @Test
    void custodyScopedListAndFacetsStayWithinReach() throws Exception {
        grant("request-custody-reader", "request.read", "custody");
        dsl.insertInto(REQUEST_CUSTODY_MEMBERS).set(REQUEST_CUSTODY_MEMBERS.CUSTODY_ID, "00000004-0000-7000-8000-000000000001")
                .set(REQUEST_CUSTODY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(REQUEST_CUSTODY_MEMBERS.POSITION, 30)
                .execute();
        JsonNode page = get("/api/requests?limit=200", session("00000001-0000-7000-8000-000000000010"));
        assertThat(page.path("total").asInt()).isEqualTo(11);
        assertThat(page.path("facets").path("custodyIds").toString())
                .isEqualTo("[{\"value\":\"00000004-0000-7000-8000-000000000001\",\"count\":11},{\"value\":\"00000004-0000-7000-8000-000000000002\",\"count\":5}]");
        int reachableDecisionRows = 0;
        for (JsonNode decision : page.path("facets").path("decisions")) {
            reachableDecisionRows += decision.path("count").asInt();
        }
        assertThat(reachableDecisionRows).isEqualTo(page.path("total").asInt());
    }

    @Test
    void decisionFacetCountsAcrossTheTypeAndDecisionFilters() throws Exception {
        JsonNode page = get("/api/requests?decision=Pending&type=Periodical", session("00000001-0000-7000-8000-000000000003"));
        Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        for (JsonNode value : page.path("facets").path("decisions")) {
            counts.put(value.path("value").asString(), value.path("count").asInt());
        }
        assertThat(counts.get("Denied")).isPositive();
        assertThat(counts.get("Withdrawn")).isPositive();
    }

    @Test
    void batchBulkMetricsDoNotUseTheActiveFilter() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode unfiltered = get("/api/requests?group=batch", cookie);
        JsonNode filtered = get("/api/requests?group=batch&decision=Pending", cookie);
        JsonNode allBatch = batchHeader(unfiltered, "00000014-0000-7000-8000-000000000143");
        JsonNode pendingBatch = batchHeader(filtered, "00000014-0000-7000-8000-000000000143");
        assertThat(pendingBatch.path("approvableCount").asInt())
                .isEqualTo(allBatch.path("approvableCount").asInt());
        assertThat(pendingBatch.path("rescanCount").asInt()).isEqualTo(allBatch.path("rescanCount").asInt());
        assertThat(pendingBatch.path("checkingCount").asInt())
                .isEqualTo(allBatch.path("checkingCount").asInt());
    }

    @Test
    void cursorSlicesContinueInOrderAndGroupCountsFollowEachSlice() throws Exception {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode first = get("/api/requests?limit=2&group=batch", cookie);
        String cursor = first.path("nextCursor").asString();
        JsonNode second = get("/api/requests?limit=2&group=batch&cursor=" + cursor, cookie);
        assertThat(first.path("items").size()).isEqualTo(2);
        assertThat(second.path("items").size()).isEqualTo(2);
        assertThat(first.path("items").get(1).path("record").path("document").path("id").asString())
                .isEqualTo(cursor);
        assertThat(second.path("items").get(0).path("record").path("document").path("id").asString())
                .isNotEqualTo(cursor);
        assertThat(first.path("groups").get(0).path("rowCount").asInt()).isLessThanOrEqualTo(2);
        int groupedRows = 0;
        for (JsonNode group : second.path("groups")) {
            groupedRows += group.path("rowCount").asInt();
        }
        assertThat(groupedRows).isEqualTo(2);
    }

    @Test
    void batchGroupingMatchesTheRecordedAdminPage() throws Exception {
        assertRecordedPage("/api/requests?group=batch");
    }

    @Test
    void requesterGroupingMatchesTheRecordedAdminPage() throws Exception {
        assertRecordedPage("/api/requests?group=requester");
    }

    private void assertRecordedPage(String path) throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-records-filters.json").toFile());
        JsonNode expected = null;
        for (JsonNode scenario : recording.path("scenarios")) {
            if (!"requests-admin".equals(scenario.path("name").asString())) {
                continue;
            }
            for (JsonNode call : scenario.path("calls")) {
                if (path.equals(call.path("path").asString())) {
                    expected = call.path("body");
                }
            }
        }
        assertThat(expected).isNotNull();
        assertThat(canonical(get(path, session("00000001-0000-7000-8000-000000000003")))).isEqualTo(canonical(expected));
    }

    private JsonNode get(String path, String cookie) {
        return mapper.readTree(client.get().uri(URI.create(path)).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
    }

    @Test
    void requestSortDefaultsAndBothChoicesApplyWithGrouping() {
        String cookie = session("00000001-0000-7000-8000-000000000003");
        JsonNode oldest = get("/api/requests?limit=200", cookie);
        JsonNode unknown = get("/api/requests?limit=200&sort=unknown", cookie);
        assertThat(ids(unknown)).containsExactlyElementsOf(ids(oldest));
        for (String sort : List.of("oldest", "newest")) {
            JsonNode grouped = get("/api/requests?limit=200&group=batch&sort=" + sort, cookie);
            assertThat(grouped.path("items").size()).isEqualTo(oldest.path("items").size());
        }
        JsonNode newest = get("/api/requests?limit=200&sort=newest", cookie);
        assertThat(ids(newest)).isNotEqualTo(ids(oldest));
    }

    private List<String> ids(JsonNode page) {
        List<String> ids = new ArrayList<>();
        page.path("items").forEach(row -> ids.add(row.path("record").path("document").path("id").asString()));
        return ids;
    }

    private JsonNode batchHeader(JsonNode page, String batchId) {
        for (JsonNode group : page.path("groups")) {
            if (batchId.equals(group.path("batch").path("id").asString())) {
                return group;
            }
        }
        throw new AssertionError("Missing batch group " + batchId);
    }

    private void getStatus(String path, String cookie, int status) {
        var request = client.get().uri(URI.create(path));
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        request.exchange().expectStatus().isEqualTo(status);
    }

    private String session(String userId) {
        return client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk().expectBody()
                .returnResult().getResponseHeaders().getFirst("Set-Cookie").split(";", 2)[0];
    }

    private void grant(String roleId, String permission, String scope) {
        dsl.insertInto(ROLES).set(ROLES.ID, roleId).set(ROLES.NAME, roleId)
                .set(ROLES.NAMES, JSONB.valueOf("{\"en\":\"" + roleId + "\"}"))
                .set(ROLES.DESCRIPTIONS, org.jooq.JSONB.valueOf("{}")).set(ROLES.IS_SHIPPED, false)
                .set(ROLES.POSITION, 100).execute();
        dsl.insertInto(ROLE_GRANTS).set(ROLE_GRANTS.ROLE_ID, roleId).set(ROLE_GRANTS.POSITION, 0)
                .set(ROLE_GRANTS.PERMISSION, permission).set(ROLE_GRANTS.SCOPE, scope).execute();
        int position = dsl.selectCount().from(USER_HAND_ROLES).where(USER_HAND_ROLES.USER_ID.eq("00000001-0000-7000-8000-000000000010"))
                .fetchOne(0, int.class);
        dsl.insertInto(USER_HAND_ROLES).set(USER_HAND_ROLES.USER_ID, "00000001-0000-7000-8000-000000000010")
                .set(USER_HAND_ROLES.ROLE_ID, roleId).set(USER_HAND_ROLES.POSITION, position).execute();
    }

    private void addGrant(String roleId, String permission, String scope) {
        int position = dsl.selectCount().from(ROLE_GRANTS).where(ROLE_GRANTS.ROLE_ID.eq(roleId))
                .fetchOne(0, int.class);
        dsl.insertInto(ROLE_GRANTS).set(ROLE_GRANTS.ROLE_ID, roleId).set(ROLE_GRANTS.POSITION, position)
                .set(ROLE_GRANTS.PERMISSION, permission).set(ROLE_GRANTS.SCOPE, scope).execute();
    }

    private boolean hasProperty(JsonNode properties, String key) {
        for (JsonNode property : properties) {
            if (key.equals(property.path("key").asString())) {
                return true;
            }
        }
        return false;
    }

    private void assertSetByNull(JsonNode properties) {
        for (JsonNode property : properties) {
            for (JsonNode source : property.path("sources")) {
                assertThat(source.path("setBy").isNull()).isTrue();
            }
        }
    }

    private void assertSetByPresent(JsonNode properties) {
        for (JsonNode property : properties) {
            for (JsonNode source : property.path("sources")) {
                assertThat(source.has("setBy")).isTrue();
            }
        }
    }

    private JsonNode canonical(JsonNode value) {
        return mapper.readTree(value.toString().replace(".000Z", "Z")
                .replace("\"B-143\"", "\"B-0143\"")
                .replace("\"B-144\"", "\"B-0144\"")
                .replace("\"B-145\"", "\"B-0145\""));
    }

    private static String convertedLegacyFilters(String path) {
        return path.replace("custody=pc1", "custody=00000004-0000-7000-8000-000000000001")
                .replace("project=p1", "project=00000006-0000-7000-8000-000000000001")
                .replace("asker=u5", "asker=00000001-0000-7000-8000-000000000005")
                .replace("batch=B-0143", "batch=00000014-0000-7000-8000-000000000143")
                .replace("source=pi1", "source=00000010-0000-7000-8000-000000000001");
    }
}

package cz.mzk.vera.validations;

import static cz.mzk.vera.db.tables.Tables.CATEGORY_MEMBERS;
import static cz.mzk.vera.db.tables.Tables.ITERATION_DEFECTS;
import static cz.mzk.vera.db.tables.Tables.ROLE_GRANTS;
import static cz.mzk.vera.db.tables.Tables.ROLES;
import static cz.mzk.vera.db.tables.Tables.USER_HAND_ROLES;
import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.testing.Recorded;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// VIEW-validations; STAT-validation; SCOPE-custody-category.
@SpringBootTest(classes = VeraTestingApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class ValidationReadTests {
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

    @BeforeEach
    void loadBase() {
        reset.reset("base", true);
    }

    @ParameterizedTest(name = "recorded validation reads {0}")
    @MethodSource("recordedReads")
    void recordedValidationReadsMatch(String callsJson) throws Exception {
        JsonNode calls = mapper.readTree(callsJson);
        Map<String, String> cookies = new HashMap<>();
        for (JsonNode call : calls) {
            String path = call.path("path").asString();
            String userId = call.path("as").asString();
            String cookie = cookies.computeIfAbsent(userId, this::session);
            // The reads scenario also holds refused acts (a bulk recheck without the permission).
            var request = client.method(HttpMethod.valueOf(call.path("method").asString("GET")))
                    .uri(URI.create(path)).header("Cookie", cookie);
            if (call.has("requestBody")) {
                request.contentType(MediaType.APPLICATION_JSON).body(call.path("requestBody").toString());
            }
            var response = request.exchange();
            var result = response.returnResult(String.class);
            assertThat(result.getStatus().value()).isEqualTo(call.path("status").asInt());
            String body = result.getResponseBody();
            if (body == null || body.isBlank()) {
                continue;
            }
            JsonNode actual = mapper.readTree(body);
            JsonNode masked = mapper.valueToTree(maskValue(actual, new LinkedHashMap<>()));
            if (path.startsWith("/api/validations")) {
                if (call.has("body")) {
                    JsonNode recorded = Recorded.resolve(call.path("body"), actual);
                    assertThat(canonical(masked)).isEqualTo(canonical(mapper.valueToTree(
                            maskValue(recorded, new LinkedHashMap<>()))));
                } else if (call.has("code")) {
                    assertThat(actual.path("code").asString()).isEqualTo(call.path("code").asString());
                }
            }
        }
    }

    static Stream<Arguments> recordedReads() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-records-acts.json")
                .toFile());
        List<Arguments> reads = new ArrayList<>();
        for (JsonNode scenario : recording.path("scenarios")) {
            String name = scenario.path("name").asString();
            if (!"reads".equals(name)) {
                continue;
            }
            reads.add(Arguments.of(scenario.path("calls").toString()));
        }
        return reads.stream();
    }

    @Test
    void listFiltersFacetsGroupingAndCursorAreServed() throws Exception {
        JsonNode page = get("/api/validations?review=Needed&limit=2", session("00000001-0000-7000-8000-000000000003"));
        assertThat(page.path("items").size()).isEqualTo(2);
        assertThat(page.path("facets").path("reviews").isArray()).isTrue();
        assertThat(page.path("outstandingTotal").asInt()).isPositive();
        String cursor = page.path("nextCursor").asString();
        JsonNode next = get("/api/validations?review=Needed&limit=2&cursor=" + cursor, session("00000001-0000-7000-8000-000000000003"));
        assertThat(next.path("items").get(0).path("iteration").path("id").asString())
                .isNotEqualTo(page.path("items").get(0).path("iteration").path("id").asString());
        JsonNode grouped = get("/api/validations?group=category&limit=50", session("00000001-0000-7000-8000-000000000003"));
        assertThat(grouped.path("groups").isArray()).isTrue();
        assertThat(get("/api/validations?forbidden=Yes", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?category=00000005-0000-7000-8000-000000000002", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?defect=00000010-0000-7000-8000-000000000010", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?priority=Urgent", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?project=00000006-0000-7000-8000-000000000001", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?since=2026-06-01", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations?q=00000018-0000-7000-8000-000000000011", session("00000001-0000-7000-8000-000000000003")).path("items").size()).isEqualTo(1);
        JsonNode withOtherFilters = get("/api/validations?review=Needed&category=00000005-0000-7000-8000-000000000002", session("00000001-0000-7000-8000-000000000003"));
        assertThat(hasFacetValue(withOtherFilters.path("facets").path("reviews"), "Denied")).isTrue();
        assertThat(get("/api/validations?p.size=folio", session("00000001-0000-7000-8000-000000000003")).path("items").isArray()).isTrue();
        assertThat(get("/api/validations", session("00000001-0000-7000-8000-000000000003")).path("propertyFacets").has("material_type")).isTrue();
        assertThat(get("/api/validations?group=defect", session("00000001-0000-7000-8000-000000000003")).path("groups").isArray()).isTrue();
    }

    @Test
    void validationSearchFindsAPluginByItsCzechName() throws Exception {
        dsl.execute("UPDATE plugin_instances SET names=?::jsonb WHERE id='00000010-0000-7000-8000-000000000010'",
                "{\"cs\":\"Kontrola jazyka\",\"en\":\"Language check\"}");
        assertThat(get("/api/validations?q=Kontrola%20jazyka", session("00000001-0000-7000-8000-000000000003")).path("items").size())
                .isPositive();
    }

    @Test
    void detailRequiresReachAndAnswersTheMockNotWaitingRefusal() throws Exception {
        String path = "/api/validations/00000018-0000-7000-8000-000000000011";
        String cookie = session("00000001-0000-7000-8000-000000000008");
        JsonNode detail = get(path, cookie);
        assertThat(detail.path("row").path("iteration").path("id").asString()).isEqualTo("00000018-0000-7000-8000-000000000011");
        String catalogId = detail.path("row").path("document").path("catalogId").asString();
        assertThat(detail.path("catalogLink").asString())
                .isEqualTo("https://aleph.mzk.cz/F?func=direct&doc_number="
                        + catalogId.substring(catalogId.lastIndexOf('-') + 1)
                        + "&local_base=" + catalogId.substring(0, catalogId.lastIndexOf('-'))
                        + "&format=999");
        dsl.execute("UPDATE plugin_instances pi SET configuration = jsonb_set(pi.configuration, '{marc_url}', "
                + "to_jsonb('https://aleph.example/F?doc={number}&base={base}'::text)) "
                + "FROM plugin_implementations i WHERE i.id = pi.implementation_id AND i.kind = 'CatalogAdapter'");
        assertThat(get(path, cookie).path("catalogLink").asString())
                .isEqualTo("https://aleph.example/F?doc=" + catalogId.substring(catalogId.lastIndexOf('-') + 1)
                        + "&base=" + catalogId.substring(0, catalogId.lastIndexOf('-')));
        dsl.execute("UPDATE plugin_instances pi SET configuration = pi.configuration - 'opac_url' "
                + "- 'record_url' - 'marc_url' "
                + "FROM plugin_implementations i WHERE i.id = pi.implementation_id AND i.kind = 'CatalogAdapter'");
        assertThat(get(path, cookie).path("catalogLink").isNull()).isTrue();
        assertStatus("/api/validations/00000018-0000-7000-8000-000000000010", session("00000001-0000-7000-8000-000000000008"), 404);
    }

    @Test
    void detailReturnsTheStoredPluginDefectLink() throws Exception {
        String iterationId = "00000018-0000-7000-8000-000000000011";
        dsl.update(ITERATION_DEFECTS).set(ITERATION_DEFECTS.LINK, "https://compare.example/?recordId=R-1")
                .where(ITERATION_DEFECTS.ITERATION_ID.eq(iterationId)).execute();

        JsonNode detail = get("/api/validations/" + iterationId,
                session("00000001-0000-7000-8000-000000000008"));
        assertThat(detail.path("row").path("iteration").path("defects").get(0).path("link").asString())
                .isEqualTo("https://compare.example/?recordId=R-1");
    }

    @Test
    void requiresSessionAndReviewPermission() {
        assertStatus("/api/validations", null, 401);
        assertStatus("/api/validations/00000018-0000-7000-8000-000000000011", null, 401);
        assertStatus("/api/validations", session("00000001-0000-7000-8000-000000000010"), 403);
        assertStatus("/api/validations/00000018-0000-7000-8000-000000000011", session("00000001-0000-7000-8000-000000000010"), 403);
    }

    @Test
    void curatorOutsideCategoryCustodySeesNoRowsAndNoDetail() throws Exception {
        grant("validation-limited", "validation.approve", "custody");
        dsl.insertInto(CATEGORY_MEMBERS).set(CATEGORY_MEMBERS.CATEGORY_ID, "00000005-0000-7000-8000-000000000004")
                .set(CATEGORY_MEMBERS.USER_ID, "00000001-0000-7000-8000-000000000010").set(CATEGORY_MEMBERS.POSITION, 100).execute();
        JsonNode page = get("/api/validations", session("00000001-0000-7000-8000-000000000010"));
        assertThat(page.path("items").size()).isZero();
        assertStatus("/api/validations/00000018-0000-7000-8000-000000000011", session("00000001-0000-7000-8000-000000000010"), 404);
    }

    private JsonNode get(String path, String cookie) throws Exception {
        return mapper.readTree(client.get().uri(URI.create(path)).header("Cookie", cookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
    }

    private void assertStatus(String path, String cookie, int status) {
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

    private Object maskValue(JsonNode value, Map<String, String> ids) {
        if (value.isArray()) {
            List<Object> array = new ArrayList<>();
            value.forEach(item -> array.add(maskValue(item, ids)));
            return array;
        }
        if (value.isObject()) {
            Map<String, Object> object = new LinkedHashMap<>();
            value.properties().forEach(entry -> object.put(entry.getKey(),
                    ("ruleCode".equals(entry.getKey()) || "rule".equals(entry.getKey()))
                    ? "<rule>" : maskValue(entry.getValue(), ids)));
            return object;
        }
        if (!value.isString()) {
            return value;
        }
        String text = value.asString()
                .replace("pi9:", "00000010-0000-7000-8000-000000000009:")
                .replace("pi10:", "00000010-0000-7000-8000-000000000010:");
        if (text.matches("\\d{4}-\\d\\d-\\d\\dT.*")) {
            return "<time>";
        }
        String prefix = null;
        if (text.matches("B-[\\w-]+")) {
            prefix = "B";
        } else if (text.matches("IT-[\\da-f-]+")) {
            prefix = "IT";
        } else if (text.matches("E(?:\\d+|-[\\da-f-]+)")) {
            prefix = "E";
        } else if (text.matches("C-[\\da-f-]{36}")) {
            prefix = "C";
        } else if (text.matches("HX-[\\da-f-]{36}")) {
            prefix = "HX";
        } else if (text.matches("H-[\\da-f-]{36}")) {
            prefix = "H";
        } else if (text.matches("D\\d+")) {
            prefix = "D";
        } else if (text.matches("R\\d+")) {
            prefix = "R";
        } else if (text.matches("[\\da-f]{8}-(?:[\\da-f]{4}-){3}[\\da-f]{12}")) {
            prefix = "U";
        }
        if (prefix == null) {
            return text;
        }
        String kind = prefix;
        return ids.computeIfAbsent(text, ignored -> "<" + kind
                + ((int) ids.values().stream().filter(token -> token.startsWith("<" + kind)).count() + 1) + ">");
    }

    private JsonNode canonical(JsonNode value) throws Exception {
        return canonicalize(mapper.readTree(value.toString().replace(".000Z", "Z")));
    }

    private JsonNode canonicalize(JsonNode value) {
        if (value.isArray()) {
            var array = mapper.createArrayNode();
            value.forEach(item -> array.add(canonicalize(item)));
            return array;
        }
        if (value.isObject()) {
            var object = mapper.createObjectNode();
            value.properties().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> object.set(entry.getKey(), canonicalize(entry.getValue())));
            return object;
        }
        return value;
    }

    private boolean hasFacetValue(JsonNode facets, String value) {
        for (JsonNode facet : facets) {
            if (value.equals(facet.path("value").asString())) {
                return true;
            }
        }
        return false;
    }
}

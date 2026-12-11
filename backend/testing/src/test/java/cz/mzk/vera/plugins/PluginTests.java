package cz.mzk.vera.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static cz.mzk.vera.db.tables.Tables.AUDIT_OUTBOX;
import static cz.mzk.vera.db.tables.Tables.DOCUMENTS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.RUNS;
import static cz.mzk.vera.db.tables.Tables.SCHEDULES;

import cz.mzk.vera.testing.Recorded;
import cz.mzk.vera.testing.VeraTestingApplication;
import cz.mzk.vera.testing.seeds.SeedReader;
import cz.mzk.vera.testing.seeds.TemplateResetService;
import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.pluginhost.InstalledPlugins;
import cz.mzk.vera.pluginhost.PluginLoader;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

// PLG-model; PLG-secrets; PLG-triggers; PLG-run-items; PLG-disable; PLG-delete; ACCESS-last-identity; L8.
@org.springframework.boot.test.context.SpringBootTest(classes = VeraTestingApplication.class,
        webEnvironment = org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class PluginTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Autowired
    private RestTestClient client;

    @Autowired
    private DSLContext dsl;
    @Autowired
    private SeedReader seedReader;

    @Autowired
    private TemplateResetService reset;

    @Autowired
    private InstalledPlugins installed;

    @Autowired
    private PluginCommands commands;

    @Value("${VERA_SEEDS_DIR}")
    private String seedsDirectory;

    private final ObjectMapper mapper = new ObjectMapper();
    private String adminCookie;
    private String readerCookie;

    @BeforeEach
    void resetBase() {
        client.post().uri("/_engine/reset").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("seed", "base", "frozen", true)).exchange().expectStatus().isOk();
        adminCookie = session("00000001-0000-7000-8000-000000000003");
        readerCookie = session("00000001-0000-7000-8000-000000000008");
    }

    @Test
    void shippedConfigurationHelpIsSpecificAndBooleanHelpIsNotGeneric() throws Exception {
        JsonNode index = mapper.readTree(client.get().uri("/api/plugins").header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        List<String> helpTexts = new ArrayList<>();
        for (JsonNode implementation : index.path("implementations")) {
            if (!Files.exists(Path.of("../plugins", implementation.path("id").asString().replace("cz.mzk.vera.", ""),
                    "src/main/resources/META-INF/vera-plugin.json"))) continue;
            for (JsonNode version : implementation.path("versions")) {
                for (JsonNode field : version.path("configFields")) {
                    String help = field.path("help").path("en").asString();
                    assertThat(help).isNotBlank();
                    if ("boolean".equals(field.path("type").asString())) {
                        assertThat(help.toLowerCase()).doesNotContain("set true or false");
                    }
                    helpTexts.add(implementation.path("id").asString() + ":" + field.path("key").asString() + ":" + help);
                }
            }
        }
        assertThat(helpTexts).hasSizeGreaterThan(0);
        List<String> distinct = helpTexts.stream().map(value -> value.substring(value.lastIndexOf(':') + 1)).toList();
        assertThat(distinct).doesNotHaveDuplicates();
    }

    @Test
    void saveRefusesAChoiceOutsideItsOptions() {
        refusesConfiguration("00000010-0000-7000-8000-000000000016",
                Map.of("host", "smtp.mzk.cz", "port", "587", "from", "vera@mzk.cz", "tls", "invalid"), null);
    }

    @Test
    void saveRefusesAnUnknownExportField() {
        refusesConfiguration("00000010-0000-7000-8000-000000000046",
                Map.of("columns", "not.a.field->Heading", "sortBy", ""),
                Map.of("kind", "ExportProfile", "records", List.of("listMembers")));
    }

    @Test
    void saveRefusesAnInvalidTableReferenceCell() {
        refusesConfiguration("00000010-0000-7000-8000-000000000031",
                Map.of("table", "BK->missing-category"), Map.of("kind", "Classifier", "order", 2));
    }

    @Test
    void saveRefusesJqThatDoesNotCompile() {
        refusesConfiguration("00000010-0000-7000-8000-000000000025",
                Map.of("expr", "{not a jq expression"),
                Map.of("kind", "Custody", "custodyId", "00000004-0000-7000-8000-000000000001"));
    }

    @Test
    void triesCustodyDraftsAgainstTheDocumentWithoutPlacing() throws Exception {
        JsonNode match = tryCustody(".document.type == \"Periodical\"", "00000016-0000-7000-8000-000000000001");
        assertThat(match.path("result").asString()).isEqualTo("match");
        JsonNode noMatch = tryCustody("false", "00000016-0000-7000-8000-000000000001");
        assertThat(noMatch.path("result").asString()).isEqualTo("no_match");
        JsonNode error = tryCustody("{not a jq expression", "00000016-0000-7000-8000-000000000001");
        assertThat(error.path("result").asString()).isEqualTo("error");
        JsonNode missing = tryCustody("true", "missing-document");
        assertThat(missing.path("result").asString()).isEqualTo("error");
        assertThat(missing.path("detail").asString()).contains("No such document");
        String withoutRequest = "00000016-0000-7000-8000-000000000099";
        dsl.execute("INSERT INTO documents(id,catalog_id,title,type) VALUES (?::uuid,?,?,?)",
                withoutRequest, "try-no-request", "No request", "Monograph");
        assertThat(tryCustody(".request.id == null", withoutRequest).path("result").asString())
                .isEqualTo("match");
        assertThat(placementRunCount()).isZero();
    }

    @Test
    void triesRestrictionDraftAgainstDocumentAndReturnsBothTexts() throws Exception {
        addRestrictionImplementationFixture();
        JsonNode match = tryRestriction(".document.type == \"Periodical\"", "00000016-0000-7000-8000-000000000001");
        assertThat(match.path("result").asString()).as(match.path("detail").asString()).isEqualTo("match");
        assertThat(match.path("publicText").path("en").asString()).isEqualTo("Ask the library");
        assertThat(match.path("internalText").path("en").asString()).isEqualTo("Rights review required");
        JsonNode noMatch = tryRestriction("false", "00000016-0000-7000-8000-000000000001");
        assertThat(noMatch.path("result").asString()).isEqualTo("no_match");
    }

    @Test
    void everyPublishedCustodyPathExistsInTheBuiltPluginInput() throws Exception {
        JsonNode catalog = body(client.get().uri("/api/plugins/inputs/custody").header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        List<String> paths = new ArrayList<>();
        catalog.path("fields").forEach(field -> paths.add(field.path("path").asString()));
        assertThat(paths).isNotEmpty();
        String expression = paths.stream().map(this::jqHasPath).reduce((left, right) -> left + " and " + right).orElse("false");
        JsonNode result = tryCustody(expression, "00000016-0000-7000-8000-000000000001");
        assertThat(result.path("result").asString()).isEqualTo("match");
    }

    @Test
    void documentTypeSuggestionsAreDistinctAndMostFrequentFirst() throws Exception {
        List<String> expected = dsl.select(DOCUMENTS.TYPE).from(DOCUMENTS)
                .where(DOCUMENTS.TYPE.isNotNull().and(DOCUMENTS.TYPE.ne("")))
                .groupBy(DOCUMENTS.TYPE).orderBy(org.jooq.impl.DSL.count().desc(), DOCUMENTS.TYPE.asc())
                .limit(200).fetch(DOCUMENTS.TYPE);
        String response = client.get().uri("/api/plugins/suggestions/documentType").header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        assertThat(body(response).toString()).isEqualTo(mapper.valueToTree(expected).toString());
    }

    private String jqHasPath(String path) {
        String[] parts = path.substring(1).replace("[]", "").split("\\.");
        String expression = "has(\"" + parts[0] + "\")";
        for (int index = 1; index < parts.length; index++) {
            String parent = String.join(".", java.util.Arrays.copyOfRange(parts, 0, index));
            expression += " and ((." + parent + ") != null) and ((." + parent + " | has(\"" + parts[index] + "\")))";
        }
        return expression;
    }

    private JsonNode tryCustody(String expression, String documentId) throws Exception {
        String response = client.post().uri("/api/plugins/instances/try").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of(
                        "implementationId", "cz.mzk.vera.jq-custody", "version", "1.0.0",
                        "configuration", Map.of("expr", expression), "documentId", documentId))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(response);
    }

    private JsonNode tryRestriction(String expression, String documentId) throws Exception {
        String response = client.post().uri("/api/plugins/instances/try").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of(
                        "implementationId", "cz.mzk.vera.jq-restriction", "version", "1.0.0",
                        "configuration", Map.of("condition", expression,
                                "public_text_en", "Ask the library", "internal_text_en", "Rights review required"),
                        "documentId", documentId))
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        return mapper.readTree(response);
    }

    private void addRestrictionImplementationFixture() {
        dsl.insertInto(PLUGIN_IMPLEMENTATIONS)
                .set(PLUGIN_IMPLEMENTATIONS.ID, "cz.mzk.vera.jq-restriction")
                .set(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID, "cz.mzk.vera.jq-restriction")
                .set(PLUGIN_IMPLEMENTATIONS.NAME, "JqRestriction")
                .set(PLUGIN_IMPLEMENTATIONS.KIND, "Restriction")
                .set(PLUGIN_IMPLEMENTATIONS.DESCRIPTION, "Evaluates a jq restriction condition.")
                .set(PLUGIN_IMPLEMENTATIONS.VERSIONS, JSONB.valueOf("[]"))
                .set(PLUGIN_IMPLEMENTATIONS.POSITION, 999)
                .execute();
    }

    private void refusesConfiguration(String id, Map<String, String> configuration, Object settings) {
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("names", Map.of("cs", "Test", "en", "Test"));
        draft.put("configuration", configuration);
        draft.put("settings", settings);
        client.put().uri("/api/plugin-instances/" + id).header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(draft)
                .exchange().expectStatus().isEqualTo(422).expectBody()
                .jsonPath("$.code").isEqualTo("plugin.config_invalid");
    }

    @Test
    void everySeedPluginConfigurationPassesEditorValidation() throws Exception {
        List<String> seeds;
        try (var files = Files.list(Path.of(seedsDirectory))) {
            // The generated volume seeds (make seed-volume, gitignored) carry no plugin instances and
            // are tens of megabytes: reading them would only fill the heap.
            seeds = files.filter(path -> path.toString().endsWith(".json"))
                    .filter(path -> !path.getFileName().toString().startsWith("volume"))
                    .map(path -> path.getFileName().toString().replaceFirst("\\.json$", ""))
                    .sorted().toList();
        }
        for (String seedName : seeds) {
            JsonNode seed = seedReader.read(seedName);
            if (seed.path("collections").path("pluginInstances").isEmpty()) continue;
            reset.reset(seedName, true);
            for (JsonNode instance : seed.path("collections").path("pluginInstances")) {
                String implementationId = instance.path("implementationId").asString();
                String version = instance.path("version").asString();
                PluginLoader.LoadedPlugin plugin = installed.find(implementationId, version);
                JsonNode declaration = null;
                for (JsonNode candidate : seed.path("collections").path("pluginImplementations")) {
                    if (!candidate.path("id").asString().equals(implementationId)) continue;
                    for (JsonNode candidateVersion : candidate.path("versions")) {
                        if (candidateVersion.path("version").asString().equals(version)) {
                            declaration = candidateVersion;
                            break;
                        }
                    }
                }
                assertThat(declaration).as("descriptor for %s %s in %s", implementationId, version, seedName)
                        .isNotNull();
                JsonNode fields = declaration.path("configFields");
                Map<String, String> values = new LinkedHashMap<>();
                for (JsonNode field : fields) {
                    String key = field.path("key").asString();
                    JsonNode value = instance.path("configuration").path(key);
                    if (!value.isMissingNode() && !value.isNull() && !value.asString().isBlank()) {
                        String configurationValue = value.asString().trim();
                        assertThat(commands.configurationError(field, configurationValue))
                                .as("%s %s.%s in %s", implementationId, instance.path("id").asString(), key, seedName)
                                .isNull();
                        if (!field.path("isSecret").asBoolean()) values.put(key, configurationValue);
                    }
                }
                if (plugin != null && plugin.implementation() instanceof ConfigurationCheck check) {
                    Thread thread = Thread.currentThread();
                    ClassLoader previous = thread.getContextClassLoader();
                    List<ConfigurationError> errors;
                    try {
                        thread.setContextClassLoader(plugin.classLoader());
                        errors = check.check(Map.copyOf(values));
                    } finally {
                        thread.setContextClassLoader(previous);
                    }
                    assertThat(errors).as("%s in %s", implementationId, seedName).isEmpty();
                }
            }
        }
    }

    @Test
    void readsPluginIndexAndInstanceSummariesForAdministratorAndReader() throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-plugins.json").toFile());
        JsonNode reads = null;
        for (JsonNode scenario : recording.path("scenarios")) {
            if ("reads".equals(scenario.path("name").asString())) reads = scenario.path("calls");
        }
        assertThat(reads).isNotNull();
        JsonNode pluginIndex = body(client.get().uri("/api/plugins").header("Cookie", adminCookie)
                .header("Accept-Language", "en")
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertRecordedPluginRead(pluginIndex, reads.get(0).path("body"));
        JsonNode instances = body(client.get().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .header("Accept-Language", "en")
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertRecordedPluginRead(instances, reads.get(1).path("body"));
        JsonNode czech = body(client.get().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .header("Accept-Language", "cs").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(czech.get(0).path("name").asString()).isEqualTo("MZK Aleph");
        assertThat(czech.get(0).path("names").path("en").asString()).isEqualTo("MZK Aleph");
        client.get().uri("/api/plugins").header("Cookie", readerCookie).exchange().expectStatus().isForbidden();
        client.get().uri("/api/plugin-instances").header("Cookie", readerCookie).exchange()
                .expectStatus().isOk();
    }

    @Test
    void resetMatchesItsRecordingAndRecordsOnlyTheSuccessfulAct() throws Exception {
        for (int index = 0; index < 4; index++) {
            JsonNode call = call("plugin-reset", index);
            String userId = call.path("as").asString();
            JsonNode actual = send(call, session(userId));
            if (call.has("code")) {
                assertThat(actual.path("code").asString()).isEqualTo(call.path("code").asString());
            } else {
                assertRecordedPluginRead(actual, call.path("body"));
            }
        }
        assertAuditCodes(List.of("plugin_instance.reset"));
    }

    @Test
    void resetRefusesAReaderOnlyPerson() throws Exception {
        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000008/reset").header("Cookie", session("00000001-0000-7000-8000-000000000005"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isForbidden();
        assertAuditCodes(List.of());
    }

    @Test
    void resetRefusesAnInstanceWithNoCursorOperation() throws Exception {
        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000012/reset").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("plugin.no_cursor");
        assertAuditCodes(List.of());
    }

    @Test
    void runsAnEnabledSchedulableInstanceNow() {
        JsonNode run = body(client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000005/run").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(run.path("state").asString()).isEqualTo("Running");
        assertThat(run.path("doneCount").asInt()).isZero();
        assertThat(run.path("trigger").path("kind").asString()).isEqualTo("manual");
        assertThat(run.path("trigger").path("from").path("path").asString()).isEqualTo("/plugins?i=00000010-0000-7000-8000-000000000005");
        assertThat(run.path("trigger").path("from").path("entry").asString()).isEqualTo("plugins");
        assertThat(run.path("what").path("kind").asString()).isEqualTo("manual");
        assertThat(run.path("what").path("names").path("en").asString()).isNotBlank();
        assertThat(run.path("what").path("names").path("cs").asString()).isNotBlank();
        assertThat(run.path("itemCount").asInt()).isPositive();
        assertThat(client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000012/run").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isEqualTo(422)
                .expectBody(String.class).returnResult().getResponseBody()).contains("plugin.not_runnable");
    }

    @Test
    void createsAnInstanceAndRefusesAnUnauthorizedOrInvalidCreate() throws Exception {
        JsonNode create = call("create-plugin-instance", 0);
        assertRecordedPluginRead(send(create, adminCookie), create.path("body"));
        assertThat(send(call("create-plugin-instance", 2), readerCookie).path("code").asString())
                .isEqualTo("forbidden");
        assertThat(send(call("create-plugin-instance", 3), adminCookie).path("code").asString())
                .isEqualTo("invalid");
        assertAuditCodes(List.of("plugin_instance.created"));
    }

    @Test
    void enforcesDescriptorInstanceMaximumAndAllowsSeveralWithoutOne() throws Exception {
        JsonNode index = body(client.get().uri("/api/plugins").header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        JsonNode localImplementation = null;
        for (JsonNode implementation : index.path("implementations")) {
            if (implementation.path("descriptorId").asString().equals("cz.mzk.vera.local-accounts")) {
                localImplementation = implementation;
                break;
            }
        }
        assertThat(localImplementation).isNotNull();
        JsonNode localInstance = null;
        for (JsonNode instance : index.path("instances")) {
            if (instance.path("implementationId").asString().equals(localImplementation.path("id").asString())) {
                localInstance = instance;
                break;
            }
        }
        assertThat(localInstance).isNotNull();
        Map<String, Object> capped = new LinkedHashMap<>();
        capped.put("implementationId", localImplementation.path("id").asString());
        capped.put("names", Map.of("en", "Second local accounts", "cs", "Druhé místní účty"));
        capped.put("configuration", mapper.convertValue(localInstance.path("configuration"), Map.class));
        capped.put("settings", mapper.convertValue(localInstance.path("settings"), Map.class));
        capped.put("catalogBases", List.of());
        capped.put("requestLimit", null);
        client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(capped).exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.code").isEqualTo("plugin.instance_limit");

        ObjectNode unlimited = (ObjectNode) call("create-plugin-instance", 0).path("requestBody").deepCopy();
        for (int number = 1; number <= 2; number++) {
            unlimited.set("names", mapper.valueToTree(Map.of("en", "Extra Aleph " + number)));
            ((ObjectNode) unlimited.path("configuration")).put("base_url", "extra-" + number + ".example");
            client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                    .contentType(MediaType.APPLICATION_JSON).body(unlimited).exchange().expectStatus().isOk();
        }
    }

    @Test
    void pluginNamesRoundTripInCzechAndAreUniquePerLanguage() throws Exception {
        ObjectNode request = (ObjectNode) call("create-plugin-instance", 0).path("requestBody").deepCopy();
        request.set("names", mapper.readTree("{\"cs\":\"Zkušební Aleph\",\"en\":\"Test Aleph\"}"));
        ((ObjectNode) request.path("configuration")).put("base_url", "round-trip.example");
        JsonNode created = body(client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .header("Accept-Language", "cs").contentType(MediaType.APPLICATION_JSON).body(request)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(created.path("name").asString()).isEqualTo("Zkušební Aleph");
        assertThat(created.path("names").path("en").asString()).isEqualTo("Test Aleph");

        request.set("names", mapper.readTree("{\"cs\":\"Zkušební Aleph\",\"en\":\"Another English\"}"));
        ((ObjectNode) request.path("configuration")).put("base_url", "same-czech.example");
        client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(request).exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("plugin.name_taken");

        request.set("names", mapper.readTree("{\"cs\":\"Other Czech\",\"en\":\"Test Aleph\"}"));
        ((ObjectNode) request.path("configuration")).put("base_url", "same-english.example");
        client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(request).exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("plugin.name_taken");

        request.set("names", mapper.readTree("{\"cs\":\"Other Czech\",\"en\":\"Another English\"}"));
        ((ObjectNode) request.path("configuration")).put("base_url", "different-names.example");
        client.post().uri("/api/plugin-instances").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(request).exchange().expectStatus().isOk();
    }

    @Test
    void savesKeepingBlankSecretsAndDeletesWithoutDeletingRuns() throws Exception {
        assertRecordedPluginRead(send(call("save-and-delete-plugin-instance", 0), adminCookie),
                call("save-and-delete-plugin-instance", 0).path("body"));
        assertThat(send(call("save-and-delete-plugin-instance", 2), adminCookie).path("code").asString())
                .isEqualTo("invalid");
        send(call("save-and-delete-plugin-instance", 3), adminCookie);
        String deleted = client.delete().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035").header("Cookie", adminCookie)
                .exchange().expectStatus().isNoContent().expectBody(String.class)
                .returnResult().getResponseBody();
        assertThat(deleted).isNullOrEmpty();
        assertRecordedPluginRead(send(call("save-and-delete-plugin-instance", 5), adminCookie),
                call("save-and-delete-plugin-instance", 5).path("body"));
        assertThat(send(call("save-and-delete-plugin-instance", 6), adminCookie).path("code").asString())
                .isEqualTo("plugin.predefined");
        assertAuditCodes(List.of("plugin_instance.configured", "plugin_instance.configured",
                "plugin_instance.deleted"));
    }

    @Test
    void refusesInvalidConfigurationAndRemovingTheLastIdentity() throws Exception {
        for (int index = 0; index <= 9; index++) {
            JsonNode call = call("plugin-configuration-refusals", index);
            JsonNode actual = send(call, adminCookie);
            if (call.has("code")) {
                assertThat(actual.path("code").asString()).isEqualTo(call.path("code").asString());
            } else if (call.has("body")) {
                assertRecordedPluginRead(actual, call.path("body"));
            } else {
                assertThat(actual.path("names")).isEqualTo(call.path("requestBody").path("names"));
            }
        }
        for (int index = 0; index <= 3; index++) {
            JsonNode call = call("refuse-removing-the-last-identity-plugin", index);
            JsonNode actual = send(call, adminCookie);
            if (call.has("code")) {
                assertThat(actual.path("code").asString()).isEqualTo(call.path("code").asString());
            } else {
                assertRecordedPluginRead(actual, call.path("body"));
            }
        }
        assertAuditCodes(List.of("plugin_instance.created", "plugin_instance.created", "plugin_instance.disabled",
                "plugin_instance.disabled", "plugin_instance.disabled"));
    }

    @Test
    void refusesInvalidTypedConfigurationValues() throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.set("names", mapper.readTree("{\"cs\":\"Místní účty\",\"en\":\"Local accounts\"}"));
        body.set("configuration", mapper.readTree("{\"signup\":\"true\",\"password_min\":\"many\",\"mail_channel\":\"00000010-0000-7000-8000-000000000016\"}"));
        body.set("settings", mapper.readTree("{\"kind\":\"Identity\",\"labels\":{\"cs\":\"Přihlásit se účtem VERA\",\"en\":\"Log in with a VERA account\"},\"order\":3,\"userIdClaim\":\"username\",\"defaultRoleId\":\"reader\",\"matchByEmail\":false,\"mappings\":[]}"));
        body.set("policy", mapper.readTree("{\"tiers\":[],\"copyStates\":[],\"agent\":null}"));
        body.set("catalogBases", mapper.createArrayNode());
        body.putNull("requestLimit");
        client.put().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000024")
                .header("Cookie", adminCookie).contentType(MediaType.APPLICATION_JSON).body(body).exchange()
                .expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("plugin.config_invalid");

        ((ObjectNode) body.path("configuration")).put("password_min", "12");
        ((ObjectNode) body.path("configuration")).put("mail_channel", "00000010-0000-7000-8000-000000000001");
        client.put().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000024")
                .header("Cookie", adminCookie).contentType(MediaType.APPLICATION_JSON).body(body).exchange()
                .expectStatus().isEqualTo(422).expectBody().jsonPath("$.code").isEqualTo("plugin.config_invalid");
    }

    @Test
    void matchesImpactEnableDisableAndRunRecording() throws Exception {
        for (int index : List.of(0, 1, 2, 3, 4, 6, 8, 12, 13)) {
            JsonNode call = call("instance-enable-disable-impact-and-run", index);
            String userId = call.path("as").asString();
            String cookie = "00000001-0000-7000-8000-000000000003".equals(userId) ? adminCookie
                    : "00000001-0000-7000-8000-000000000008".equals(userId) ? readerCookie : session(userId);
            JsonNode actual = send(call, cookie);
            if (call.has("code")) {
                assertThat(actual.path("code").asString()).isEqualTo(call.path("code").asString());
            } else {
                assertRecordedPluginRead(actual, call.path("body"));
            }
        }
        JsonNode impact = body(client.get().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000020/impact").header("Cookie", adminCookie)
                .exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
        assertThat(impact.path("hookCount").asInt()).isEqualTo(2);
        assertThat(impact.path("hooks").size()).isEqualTo(2);
        assertAuditCodes(List.of("plugin_instance.disabled", "plugin_instance.enabled"));
    }

    @Test
    void savesCustodyAndStartsAPlacingRun() {
        int before = placementRunCount();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("names", Map.of("cs", "Projekt Moravica", "en", "Moravica project"));
        body.put("configuration", Map.of("expr", ".request.project == \"Moravica\""));
        body.put("settings", Map.of("kind", "Custody", "custodyId", "00000004-0000-7000-8000-000000000003"));
        client.put().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isOk();
        assertThat(placementRunCount()).isEqualTo(before + 1);
    }

    @Test
    void disablingCustodyStartsAPlacingRun() {
        int before = placementRunCount();
        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035/disable").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        assertThat(placementRunCount()).isEqualTo(before + 1);
    }

    @Test
    void enablingCustodyStartsAPlacingRun() {
        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035/disable").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        int before = placementRunCount();
        client.post().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035/enable").header("Cookie", adminCookie)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).exchange().expectStatus().isOk();
        assertThat(placementRunCount()).isEqualTo(before + 1);
    }

    @Test
    void deletingCustodyStartsAPlacingRun() {
        int before = placementRunCount();
        client.delete().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000035").header("Cookie", adminCookie)
                .exchange().expectStatus().isNoContent();
        assertThat(placementRunCount()).isEqualTo(before + 1);
    }

    @Test
    void deletingKeepsRunsAndRemovesSchedules() {
        int runCount = dsl.fetchCount(RUNS, RUNS.INSTANCE_ID.eq("00000010-0000-7000-8000-000000000004"));
        int scheduleCount = dsl.fetchCount(SCHEDULES, SCHEDULES.INSTANCE_ID.eq("00000010-0000-7000-8000-000000000004"));
        assertThat(runCount).isPositive();
        assertThat(scheduleCount).isPositive();
        client.delete().uri("/api/plugin-instances/00000010-0000-7000-8000-000000000004").header("Cookie", adminCookie)
                .exchange().expectStatus().isNoContent();
        assertThat(dsl.fetchCount(RUNS, RUNS.INSTANCE_ID.eq("00000010-0000-7000-8000-000000000004"))).isEqualTo(runCount);
        assertThat(dsl.fetchCount(SCHEDULES, SCHEDULES.INSTANCE_ID.eq("00000010-0000-7000-8000-000000000004"))).isZero();
    }

    private JsonNode call(String scenarioName, int index) throws Exception {
        JsonNode recording = mapper.readTree(Path.of("../../replay/recordings/base-plugins.json").toFile());
        for (JsonNode scenario : recording.path("scenarios")) {
            if (scenario.path("name").asString().equals(scenarioName)) {
                return scenario.path("calls").get(index);
            }
        }
        throw new IllegalStateException("No plugin recording scenario " + scenarioName);
    }

    private JsonNode send(JsonNode recorded, String cookie) throws Exception {
        String method = recorded.path("method").asString();
        String path = recorded.path("path").asString();
        int status = recorded.path("status").asInt();
        String response;
        if ("GET".equals(method)) {
            response = client.get().uri(path).header("Cookie", cookie)
                    .header("Accept-Language", recorded.path("acceptLanguage").asString("en")).exchange().expectStatus()
                    .isEqualTo(status).expectBody(String.class).returnResult().getResponseBody();
        } else if ("DELETE".equals(method)) {
            response = client.delete().uri(path).header("Cookie", cookie)
                    .header("Accept-Language", recorded.path("acceptLanguage").asString("en")).exchange().expectStatus()
                    .isEqualTo(status).expectBody(String.class).returnResult().getResponseBody();
        } else if ("POST".equals(method)) {
            response = client.post().uri(path).header("Cookie", cookie)
                    .header("Accept-Language", recorded.path("acceptLanguage").asString("en")).contentType(MediaType.APPLICATION_JSON)
                    .body(recorded.has("requestBody") ? recorded.path("requestBody") : Map.of())
                    .exchange().expectStatus().isEqualTo(status).expectBody(String.class)
                    .returnResult().getResponseBody();
        } else {
            response = client.put().uri(path).header("Cookie", cookie)
                    .header("Accept-Language", recorded.path("acceptLanguage").asString("en")).contentType(MediaType.APPLICATION_JSON)
                    .body(recorded.path("requestBody")).exchange().expectStatus().isEqualTo(status)
                    .expectBody(String.class).returnResult().getResponseBody();
        }
        return response == null || response.isBlank() ? mapper.createObjectNode() : body(response);
    }

    private void assertAuditCodes(List<String> expected) throws Exception {
        List<String> codes = new ArrayList<>();
        for (JSONB record : dsl.select(AUDIT_OUTBOX.RECORD).from(AUDIT_OUTBOX)
                .orderBy(AUDIT_OUTBOX.ID).fetch(AUDIT_OUTBOX.RECORD)) {
            assertThat(record.data()).doesNotContain("xoxb-5521-vera", "whsec-a90c", "key-8c2e41b0");
            codes.add(mapper.readTree(record.data()).path("code").asString());
        }
        assertThat(codes).containsExactlyElementsOf(expected);
    }

    private int placementRunCount() {
        return dsl.fetchCount(RUNS, RUNS.WHAT.like("%\"kind\":\"placing\"%")
                .and(RUNS.CORE_NAME.eq("VERA")));
    }

    private String session(String userId) {
        String cookie = client.post().uri("/_engine/sessions").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId)).exchange().expectStatus().isOk()
                .expectHeader().value("Set-Cookie", value -> assertThat(value).contains("vera_session="))
                .expectBody().returnResult().getResponseHeaders().getFirst("Set-Cookie");
        return cookie.substring(0, cookie.indexOf(';'));
    }

    private JsonNode body(String value) {
        return mapper.readTree(value);
    }

    private void assertRecordedPluginRead(JsonNode actual, JsonNode expected) {
        JsonNode normalized = Recorded.resolve(expected, actual);
        normalizeLegacyStrings(normalized);
        normalizeGeneratedIds(actual, normalized);
        assertThat(actual).isEqualTo(normalized);
    }

    private void normalizeLegacyStrings(JsonNode node) {
        if (node.isObject()) {
            ObjectNode object = (ObjectNode) node;
            node.properties().forEach(entry -> {
                JsonNode value = entry.getValue();
                if (value.isString()) object.put(entry.getKey(), normalizeLegacyText(value.asString()));
                else normalizeLegacyStrings(value);
            });
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                JsonNode value = node.get(i);
                if (value.isString()) ((tools.jackson.databind.node.ArrayNode) node).set(i,
                        mapper.valueToTree(normalizeLegacyText(value.asString())));
                else normalizeLegacyStrings(value);
            }
        }
    }

    private String normalizeLegacyText(String value) {
        return value.replace("pi9", "00000010-0000-7000-8000-000000000009")
                .replace("c22", "00000005-0000-7000-8000-000000000022")
                .replace("c4", "00000005-0000-7000-8000-000000000004");
    }

    private void normalizeGeneratedIds(JsonNode actual, JsonNode expected) {
        if (actual.isObject() && expected.isObject()) {
            ObjectNode object = (ObjectNode) expected;
            actual.properties().forEach(entry -> {
                JsonNode expectedValue = expected.path(entry.getKey());
                if ("id".equals(entry.getKey()) && entry.getValue().isString() && expectedValue.isString()
                        && isGeneratedId(entry.getValue().asString())) {
                    object.put("id", entry.getValue().asString());
                } else {
                    normalizeGeneratedIds(entry.getValue(), expectedValue);
                }
            });
        } else if (actual.isArray() && expected.isArray()) {
            for (int index = 0; index < Math.min(actual.size(), expected.size()); index++) {
                normalizeGeneratedIds(actual.get(index), expected.get(index));
            }
        }
    }

    private boolean isGeneratedId(String value) {
        return value.length() == 36 && value.startsWith("01")
                && java.util.UUID.fromString(value).version() == 7;
    }
}

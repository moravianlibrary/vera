package cz.mzk.vera.plugins.marc_comparator;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.validation.ValidationCheckAnswer;
import cz.mzk.vera.plugin.validation.ValidationCheckInput;
import cz.mzk.vera.plugin.validation.BatchPreparation;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class MarcComparatorTests {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Property(tries = 100)
    void mutatedRecordedAnswersBecomeUnavailableOrValidationResults(@ForAll("mutationOffsets") int offset,
            @ForAll("mutationKinds") int kind) throws IOException {
        byte[] original = java.nio.file.Files.readAllBytes(java.nio.file.Path.of(
                "../recorded/kramerius/MZK01-000001790.sysno.json"));
        byte[] malformed = mutate(original, offset, kind);
        try {
            check(new FakeHttp("good.json", "validations-valid.json", malformed), "1m");
        } catch (PluginUnavailable expected) {
            // Malformed service data is exposed through the plugin's unavailable outcome.
        }
    }

    @Provide net.jqwik.api.Arbitrary<Integer> mutationOffsets() {
        return Arbitraries.integers().between(0, 20_000);
    }

    @Provide net.jqwik.api.Arbitrary<Integer> mutationKinds() {
        return Arbitraries.integers().between(0, 6);
    }

    private byte[] mutate(byte[] source, int offset, int kind) {
        int at = Math.min(offset, source.length);
        return switch (kind) {
            case 0 -> java.util.Arrays.copyOf(source, at);
            case 1 -> { byte[] changed = source.clone(); if (changed.length > 0) changed[Math.min(at, changed.length - 1)] ^= (byte) 0xff; yield changed; }
            case 2 -> new byte[0];
            case 3 -> "not JSON".getBytes(StandardCharsets.UTF_8);
            case 4 -> (" ".repeat(30_000) + new String(source, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            case 5 -> "{}".getBytes(StandardCharsets.UTF_8);
            default -> "[]".getBytes(StandardCharsets.UTF_8);
        };
    }

    @Test void goodComparisonAndValidationsReturnNoDefects() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json");
        assertTrue(check(http, "1m").defects().isEmpty());
        assertEquals(3, http.fetchPolls);
    }

    @Test void poorComparisonReportsLowestScoringFields() {
        var defects = check(new FakeHttp("poor.json", "empty.json"), "1m").defects();
        assertEquals(1, defects.size());
        assertEquals("match-poor", defects.getFirst().rule());
        assertEquals("SKC", defects.getFirst().field());
        assertTrue(defects.getFirst().internalText().get("en").contains("245"));
        assertTrue(defects.getFirst().internalText().get("en").contains("100"));
        assertTrue(defects.getFirst().internalText().get("en").contains("260"));
    }

    @Test void poorMatchDefectUsesTheConfiguredComparatorRecordLink() {
        var defects = check(new FakeHttp("poor.json", "empty.json"), "1m",
                Map.of("client_url", "https://compare.example")).defects();
        assertEquals("https://compare.example/?recordId=MZK01-000067431", defects.getFirst().link());
    }

    @Test void poorThresholdFlagsOnlyPoorAndLegacyNumberUsesPoorDefault() {
        assertEquals(1, check(new FakeHttp("poor.json", "empty.json"), "1m", "Poor").defects().size());
        assertEquals(1, check(new FakeHttp("poor.json", "empty.json"), "1m", "0.7").defects().size());
        assertTrue(check(new FakeHttp("moderate.json", "empty.json"), "1m", "Poor").defects().isEmpty());
    }

    @Test void moderateThresholdFlagsPoorAndModerate() {
        assertEquals(1, check(new FakeHttp("poor.json", "empty.json"), "1m", "Moderate").defects().size());
        assertEquals(1, check(new FakeHttp("moderate.json", "empty.json"), "1m", "Moderate").defects().size());
    }

    @Test void invalidValidatorResultUsesServiceRuleCodeAndValidOneDoesNot() {
        var invalid = check(new FakeHttp("empty.json", "validations-failed.json"), "1m").defects();
        assertEquals("validator:kramerius-links", invalid.getFirst().rule());
        assertEquals("856$u", invalid.getFirst().field());
        assertTrue(invalid.getFirst().internalText().get("en").contains("link_missing"));
        assertNull(invalid.getFirst().link());
        assertTrue(check(new FakeHttp("empty.json", "validations-valid.json"), "1m").defects().isEmpty());
    }

    @Test void validationDefectLinksToComparatorRecordWhenConfigured() {
        var defects = check(new FakeHttp("empty.json", "validations-failed.json"), "1m",
                Map.of("client_url", "https://compare.example/" )).defects();
        assertEquals("https://compare.example/?recordId=MZK01-000067431", defects.getFirst().link());
    }

    @Test void informationalStatusesAreOmittedAndUnknownValidatorAndStatusRemainDefects() {
        var defects = check(new FakeHttp("empty.json", "validations-mixed.json"), "1m").defects();
        assertEquals(4, defects.size());
        assertEquals(List.of("validator:kramerius-links", "validator:kramerius-links",
                        "validator:new-check", "validator:future-check"),
                defects.stream().map(ValidationCheckAnswer.Defect::rule).toList());
        assertTrue(defects.get(2).publicText().get("en").contains("new-check"));
    }

    @Test void configuredValidatorsFilterOnlyValidationResultsAndAcceptUnknownNames() {
        var defects = check(new FakeHttp("poor.json", "validations-mixed.json"), "1m",
                Map.of("validators", "new-check\nfuture-check")).defects();
        assertEquals(List.of("match-poor", "validator:new-check", "validator:future-check"),
                defects.stream().map(ValidationCheckAnswer.Defect::rule).toList());
    }

    @Test void failedFetchTaskIsUnavailable() {
        assertThrows(PluginUnavailable.class, () -> check(new FakeHttp("empty.json", "empty.json", true), "1m"));
    }

    @Test void taskStillRunningWhenWaitPassesIsUnavailable() {
        assertThrows(PluginUnavailable.class,
                () -> check(new FakeHttp("empty.json", "empty.json", false, false, true), "2s"));
    }

    @Test void refusedLoginIsUnavailable() {
        assertThrows(PluginUnavailable.class, () -> check(new FakeHttp("empty.json", "empty.json", false, true), "1m"));
    }

    @Test void noComparisonIsNotADefect() {
        assertTrue(check(new FakeHttp("empty.json", "empty.json"), "1m").defects().isEmpty());
    }

    @Test void processedRecordIsOnlyReadAfterSearch() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json", "processed");
        check(http, "1m");
        assertEquals(1, http.count("/auth/login"));
        assertEquals(1, http.count("/catalog-records/search"));
        assertEquals(0, http.count("/catalog-records/fetch"));
        assertEquals(0, http.count("/catalog-records/process"));
    }

    @Test void fetchedRecordIsProcessedAfterItsFetchCompletes() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json", "unknown>unprocessed");
        check(http, "1m");
        assertEquals(1, http.count("/catalog-records/fetch"));
        assertEquals(1, http.count("/catalog-records/process"));
    }

    @Test void aRecordTheFetchCouldNotStoreIsUnavailableAndNotProcessed() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json", "unknown");
        assertThrows(PluginUnavailable.class, () -> check(http, "1m"));
        assertEquals(1, http.count("/catalog-records/fetch"));
        assertEquals(0, http.count("/catalog-records/process"));
    }

    @Test void aFetchThatAlsoProcessedNeedsNoProcessing() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json", "unknown>processed");
        check(http, "1m");
        assertEquals(1, http.count("/catalog-records/fetch"));
        assertEquals(0, http.count("/catalog-records/process"));
    }

    @Test void batchPreparationProcessesNothingWhenTheFetchStoredNothing() {
        FakeHttp http = new FakeHttp("empty.json", "empty.json", "unknown");
        new MarcComparator().prepare(context(http, Map.of("api_url", "https://comparator.example",
                "email", "service@example.org", "wait", "1m", "poll", "1ms")),
                new BatchPreparation.PrepareInput(List.of(new Document("one", "MZK01-000000001", null, "one", null, null))));
        assertEquals(1, http.count("/catalog-records/fetch-batch"));
        assertEquals(0, http.count("/catalog-records/process"));
    }

    @Test void knownUnprocessedRecordOnlyNeedsProcessing() {
        FakeHttp http = new FakeHttp("good.json", "validations-valid.json", "unprocessed");
        check(http, "1m");
        assertEquals(0, http.count("/catalog-records/fetch"));
        assertEquals(1, http.count("/catalog-records/process"));
    }

    @Test void batchPreparationFetchesUnknownAndProcessesUnprocessedTogether() {
        FakeHttp http = new FakeHttp("empty.json", "empty.json", "batch>batch-fetched");
        MarcComparator plugin = new MarcComparator();
        plugin.prepare(context(http, Map.of("api_url", "https://comparator.example", "email", "service@example.org",
                "wait", "1m", "poll", "1ms")), new BatchPreparation.PrepareInput(List.of(
                new Document("one", "MZK01-000000001", null, "one", null, null),
                new Document("two", "MZK01-000000002", null, "two", null, null),
                new Document("three", "MZK01-000000003", null, "three", null, null))));
        assertEquals(2, http.count("/catalog-records/search"));
        assertEquals(1, http.count("/catalog-records/fetch-batch"));
        assertEquals(1, http.count("/catalog-records/process"));
        String processBody = new String(http.bodies.get("/catalog-records/process"), StandardCharsets.UTF_8);
        assertTrue(processBody.contains("MZK01-000000002"));
        assertTrue(processBody.contains("MZK01-000000003"));
    }

    @Test void batchSearchPagesRecordIdsAtTheApiLimit() throws IOException {
        FakeHttp http = new FakeHttp("empty.json", "empty.json", "unknown");
        List<Document> records = java.util.stream.IntStream.range(0, 101)
                .mapToObj(index -> new Document("doc-" + index, "MZK01-" + String.format("%09d", index),
                        null, "title", null, null)).toList();
        new MarcComparator().prepare(context(http, Map.of("api_url", "https://comparator.example",
                "email", "service@example.org", "wait", "1m", "poll", "1ms")),
                new BatchPreparation.PrepareInput(records));
        // Two pages before the fetch, and the same two again for what it stored.
        assertEquals(4, http.count("/catalog-records/search"));
        assertEquals(100, JSON.readTree(http.searchBodies.get(0)).path("page_size").asInt());
        assertEquals(100, JSON.readTree(http.searchBodies.get(0)).path("filters").path("record_ids").size());
        assertEquals(1, JSON.readTree(http.searchBodies.get(1)).path("filters").path("record_ids").size());
    }

    @Test void separatePluginCallsLogInWithTheirOwnConfigurations() {
        FakeHttp http = new FakeHttp("empty.json", "empty.json", "processed");
        MarcComparator plugin = new MarcComparator();
        Document record = new Document("record", "MZK01-000067431", null, "title", null, null);
        plugin.check(context(http, Map.of("api_url", "https://one.example", "email", "one@example.org")),
                new ValidationCheckInput(record, List.of()));
        plugin.check(context(http, Map.of("api_url", "https://two.example", "email", "two@example.org")),
                new ValidationCheckInput(record, List.of()));
        assertEquals(2, http.count("/auth/login"));
    }

    private ValidationCheckAnswer check(FakeHttp http, String wait) {
        return check(http, wait, Map.of());
    }

    private ValidationCheckAnswer check(FakeHttp http, String wait, String poorBelow) {
        return check(http, wait, poorBelow == null ? Map.of() : Map.of("poor_below", poorBelow));
    }

    private ValidationCheckAnswer check(FakeHttp http, String wait, Map<String, String> overrides) {
        Map<String, String> config = Map.of("api_url", "https://comparator.example", "email", "service@example.org",
                "wait", wait, "poll", "1ms");
        Map<String, String> configured = new HashMap<>(config);
        configured.putAll(overrides);
        PluginContext context = context(http, configured);
        Document record = new Document("record", "MZK01-000067431", null, "title", null, null);
        return new MarcComparator().check(context, new ValidationCheckInput(record, List.of()));
    }

    private PluginContext context(FakeHttp http, Map<String, String> configured) {
        Clock clock = new AdvancingClock();
        return new PluginContext() {
            public String instanceId() { return "marc-check"; }
            public Map<String, String> configuration() { return Map.copyOf(configured); }
            public Map<String, String> secrets() { return Map.of("password", "secret"); }
            public PluginHttp http() { return http; }
            public System.Logger logger() { return System.getLogger("test"); }
            public Clock clock() { return clock; }
            public LocalPasswords localPasswords() { return null; }
        };
    }

    private static final class FakeHttp implements PluginHttp {
        private final String comparisonFixture;
        private final String validationFixture;
        private final boolean failFetch;
        private final boolean refuseLogin;
        private final boolean stayRunning;
        private final byte[] responseOverride;
        private final String searchState;
        private final List<String> paths = new ArrayList<>();
        private final Map<String, byte[]> bodies = new HashMap<>();
        private final List<byte[]> searchBodies = new ArrayList<>();
        private int searchPolls;
        private int fetchPolls;
        private int taskCount;
        private boolean processing;
        private boolean fetched;

        FakeHttp(String comparison, String validation) { this(comparison, validation, false, false, false, null, "unknown>unprocessed"); }
        FakeHttp(String comparison, String validation, String searchState) { this(comparison, validation, false, false, false, null, searchState); }
        FakeHttp(String comparison, String validation, byte[] responseOverride) { this(comparison, validation, false, false, false, responseOverride); }
        FakeHttp(String comparison, String validation, boolean failFetch) { this(comparison, validation, failFetch, false, false, null); }
        FakeHttp(String comparison, String validation, boolean failFetch, boolean refuseLogin) {
            this(comparison, validation, failFetch, refuseLogin, false, null);
        }
        FakeHttp(String comparison, String validation, boolean failFetch, boolean refuseLogin, boolean stayRunning) {
            this(comparison, validation, failFetch, refuseLogin, stayRunning, null);
        }
        FakeHttp(String comparison, String validation, boolean failFetch, boolean refuseLogin, boolean stayRunning,
                byte[] responseOverride) {
            this(comparison, validation, failFetch, refuseLogin, stayRunning, responseOverride, "unknown>unprocessed");
        }
        FakeHttp(String comparison, String validation, boolean failFetch, boolean refuseLogin, boolean stayRunning,
                byte[] responseOverride, String searchState) {
            comparisonFixture = comparison; validationFixture = validation; this.failFetch = failFetch;
            this.refuseLogin = refuseLogin; this.stayRunning = stayRunning; this.responseOverride = responseOverride;
            this.searchState = searchState;
        }

        public Response send(Request request) {
            String path = request.uri().getPath();
            paths.add(path);
            if (responseOverride != null) {
                return new Response(200, path.equals("/auth/login")
                        ? Map.of("set-cookie", List.of("access_token=test-token; HttpOnly")) : Map.of(), responseOverride);
            }
            if (path.equals("/auth/login")) return new Response(refuseLogin ? 401 : 200,
                    refuseLogin ? Map.of() : Map.of("set-cookie", List.of("access_token=test-token; HttpOnly")), fixture("login.json"));
            if (path.equals("/catalog-records/search")) {
                searchBodies.add(request.body());
                // "before>after": what a search answers before and after a fetch.
                String state = searchState.contains(">")
                        ? searchState.split(">", 2)[fetched ? 1 : 0] : searchState;
                String fixture = switch (state) {
                    case "processed" -> "search-processed.json";
                    case "unprocessed" -> "search-unprocessed.json";
                    case "batch" -> "search-batch.json";
                    case "batch-fetched" -> "search-batch-fetched.json";
                    default -> "search-unknown.json";
                };
                return new Response(200, Map.of(), fixture(fixture));
            }
            if (path.equals("/catalog-records/fetch") || path.equals("/catalog-records/fetch-batch")) {
                bodies.put(path, request.body());
                fetched = true;
                return new Response(200, Map.of(), fixture("task.json"));
            }
            if (path.equals("/catalog-records/process")) { bodies.put(path, request.body()); processing = true; return new Response(200, Map.of(), fixture("task.json")); }
            if (path.equals("/tasks/search-own")) {
                searchPolls++;
                if (!processing) fetchPolls++;
                String status = failFetch && !processing ? "failed.json"
                        : stayRunning && !processing ? "running.json"
                        : (!processing && fetchPolls <= 2) ? (fetchPolls == 1 ? "queued.json" : "running.json") : "finished.json";
                assertEquals("test-token", request.headers().get("Cookie").getFirst().split("=", 2)[1]);
                return new Response(200, Map.of(), fixture(status));
            }
            if (path.endsWith("/comparisons")) return new Response(200, Map.of(), fixture(comparisonFixture));
            if (path.endsWith("/validations")) return new Response(200, Map.of(), fixture(validationFixture));
            return new Response(404, Map.of(), new byte[0]);
        }

        int count(String path) { return (int) paths.stream().filter(path::equals).count(); }

        private byte[] fixture(String name) {
            try (var stream = getClass().getResourceAsStream("/marc-comparator/" + name)) {
                if (stream == null) throw new IllegalStateException("Missing fixture " + name);
                return stream.readAllBytes();
            } catch (IOException error) { throw new IllegalStateException(error); }
        }
    }
    private static final class AdvancingClock extends Clock {
        private long tick;
        public ZoneId getZone() { return ZoneId.of("UTC"); }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return Instant.parse("2026-01-01T00:00:00Z").plusSeconds(tick++); }
    }
}

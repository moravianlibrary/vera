package cz.mzk.vera.plugins.rdcz_registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.registry.LookupAnswer;
import cz.mzk.vera.plugin.registry.LookupInput;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RdczRegistryTests {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path RECORDED = Path.of("src/test/resources/rdcz");
    private static final String CLIENT_URL = "https://registrdigitalizace.cz/results;q=id:";

    @Test
    void recordedMonographMatchesCnbAndPreservesStateAndLink() throws IOException {
        FixtureHttp http = new FixtureHttp();
        LookupAnswer answer = new RdczRegistry().lookup(context(http), new LookupInput(
                new Document("doc", null, null, null, null, null), List.of("cnb000341581")));
        assertEquals(List.of("ccnb:\"cnb000341581\""), http.queries);
        assertEquals(List.of(new LookupAnswer.RegistryRecord("dokončeno",
                CLIENT_URL + "473427#matched-by=%C4%8CNB")), answer.records());
    }

    @Test
    void periodicalPagesSelectBarcodeAndYearOrVolume() throws IOException {
        RdczRegistry registry = new RdczRegistry();
        FixtureHttp barcodeHttp = new FixtureHttp();
        LookupAnswer barcode = registry.lookup(context(barcodeHttp), new LookupInput(
                new Document("doc", null, new Document.Unit("barcode", "2619855674"), null, null, null),
                List.of("issn 0009-0549")));
        assertEquals(3, barcodeHttp.starts.size());
        assertEquals(List.of(new LookupAnswer.RegistryRecord("dokončeno",
                CLIENT_URL + "520302#matched-by=barcode")), barcode.records());

        FixtureHttp volumeHttp = new FixtureHttp();
        LookupAnswer volume = registry.lookup(context(volumeHttp), new LookupInput(
                new Document("doc", null, new Document.Unit("volume-number", "34"), null, null, null),
                List.of("issn 0009-0549")));
        assertEquals(List.of(new LookupAnswer.RegistryRecord("dokončeno",
                CLIENT_URL + "520302#matched-by=ISBN%2FISSN")), volume.records());

        FixtureHttp yearHttp = new FixtureHttp();
        LookupAnswer year = registry.lookup(context(yearHttp), new LookupInput(
                new Document("doc", null, new Document.Unit("year", "1983"), null, null, null),
                List.of("issn 0009-0549")));
        assertEquals(volume.records(), year.records());
    }

    @Test
    void barcodeSelectsExactCopyThenBestAvailableMonographCopy() throws IOException {
        RdczRegistry registry = new RdczRegistry();
        FixtureHttp exactHttp = new FixtureHttp();
        LookupAnswer exact = registry.lookup(context(exactHttp), new LookupInput(
                new Document("doc", null, new Document.Unit("barcode", "2619450994"), null, null, null),
                List.of("cnb000519428")));
        assertEquals("plánováno", exact.records().getFirst().rawState());
        assertTrue(exact.records().getFirst().link().contains("473428"));

        FixtureHttp otherCopyHttp = new FixtureHttp();
        LookupAnswer otherCopy = registry.lookup(context(otherCopyHttp), new LookupInput(
                new Document("doc", null, new Document.Unit("barcode", "2619450995"), null, null, null),
                List.of("cnb000519428")));
        assertEquals("dokončeno", otherCopy.records().getFirst().rawState());
        assertTrue(otherCopy.records().getFirst().link().contains("473427"));
    }

    @Test
    void barcodeDoesNotFallBackAcrossMonographVolumes() throws IOException {
        LookupAnswer answer = new RdczRegistry().lookup(context(new FixtureHttp()), new LookupInput(
                new Document("doc", null, new Document.Unit("barcode", "not-among-the-volumes"), null,
                        "Monograph", null), List.of("cnb000765432")));
        assertEquals("(absent)", answer.records().getFirst().rawState());
    }

    @Test
    void periodicalBarcodeMustMatchAndVolumeUnitsStayStrict() throws IOException {
        LookupAnswer answer = new RdczRegistry().lookup(context(new FixtureHttp()), new LookupInput(
                new Document("doc", null, new Document.Unit("barcode", "unmatched"), null, "Periodical", null),
                List.of("issn 0009-0549")));
        assertEquals("(absent)", answer.records().getFirst().rawState());
    }

    @Test
    void notFoundAndTimeoutRemainDistinct() throws IOException {
        FixtureHttp notFound = new FixtureHttp();
        LookupAnswer answer = new RdczRegistry().lookup(context(notFound), new LookupInput(
                new Document("doc", null, null, null, null, null), List.of("cnb000000017")));
        assertEquals(List.of(new LookupAnswer.RegistryRecord("(absent)", null)), answer.records());
        PluginHttp timeout = request -> { throw new PluginUnavailable("RDCZ request timed out"); };
        assertThrows(PluginUnavailable.class, () -> new RdczRegistry().lookup(context(timeout), new LookupInput(
                new Document("doc", null, null, null, null, null), List.of("cnb000341581"))));
    }

    @Test
    void descriptorMapsExistingCopyStates() throws IOException {
        JsonNode descriptor = JSON.readTree(Files.readString(Path.of("src/main/resources/META-INF/vera-plugin.json")));
        JsonNode states = descriptor.path("declares").path("rawStates");
        assertEquals("Planned", mappedState(states, "plánováno"));
        assertEquals("InProgress", mappedState(states, "zpracování"));
        assertEquals("Digitized", mappedState(states, "dokončeno"));
        assertEquals("NotFound", mappedState(states, "(absent)"));
        for (JsonNode state : states) {
            assertEquals(!"(absent)".equals(state.path("raw").asText()), state.path("isExistingCopy").asBoolean());
        }
    }

    @Test
    void checkRejectsMalformedAddresses() {
        assertTrue(new RdczRegistry().check(Map.of("api_url", "https://registrdigitalizace.cz/search/rdcz/",
                "client_url", CLIENT_URL)).isEmpty());
        assertEquals(List.of("api_url", "client_url"), new RdczRegistry().check(Map.of(
                "api_url", "rdcz.invalid", "client_url", "ftp://example.test")).stream()
                .map(error -> error.key()).toList());
    }

    private String mappedState(JsonNode states, String raw) {
        for (JsonNode state : states) if (raw.equals(state.path("raw").asText())) return state.path("state").asText();
        return null;
    }

    private PluginContext context(PluginHttp http) {
        return new PluginContext() {
            @Override public String instanceId() { return "test"; }
            @Override public Map<String, String> configuration() {
                return Map.of("api_url", "https://registrdigitalizace.cz/search/rdcz/", "client_url", CLIENT_URL);
            }
            @Override public Map<String, String> secrets() { return Map.of(); }
            @Override public PluginHttp http() { return http; }
            @Override public System.Logger logger() { return System.getLogger("test"); }
            @Override public Clock clock() { return Clock.systemUTC(); }
            @Override public LocalPasswords localPasswords() { return null; }
        };
    }

    private final class FixtureHttp implements PluginHttp {
        private final List<String> queries = new ArrayList<>();
        private final List<Integer> starts = new ArrayList<>();

        @Override public Response send(Request request) {
            String query = parameter(request.uri(), "q");
            int start = Integer.parseInt(parameter(request.uri(), "start"));
            queries.add(query);
            starts.add(start);
            try {
                if (query.contains("000341581")) {
                    return new Response(200, Map.of(), Files.readAllBytes(RECORDED.resolve("monograph-cnb.json")));
                }
                if (query.contains("000519428")) {
                    return new Response(200, Map.of(), Files.readAllBytes(RECORDED.resolve("monograph-other-copies.json")));
                }
                if (query.contains("000765432")) {
                    return new Response(200, Map.of(), Files.readAllBytes(RECORDED.resolve("monograph-volumes.json")));
                }
                if (query.contains("000000017")) {
                    return new Response(200, Map.of(), Files.readAllBytes(RECORDED.resolve("nothing-found.json")));
                }
                JsonNode body = JSON.readTree(Files.readString(RECORDED.resolve("periodical-records.json")));
                JsonNode response = body.path("response");
                List<JsonNode> docs = new ArrayList<>();
                response.path("docs").forEach(docs::add);
                int end = Math.min(start + 10, docs.size());
                ((com.fasterxml.jackson.databind.node.ObjectNode) response).set("docs",
                        JSON.valueToTree(docs.subList(Math.min(start, docs.size()), end)));
                ((com.fasterxml.jackson.databind.node.ObjectNode) response).put("start", start);
                return new Response(200, Map.of(), JSON.writeValueAsBytes(body));
            } catch (IOException exception) {
                throw new IllegalStateException(exception);
            }
        }

        private String parameter(URI uri, String name) {
            for (String part : uri.getRawQuery().split("&")) {
                String[] pair = part.split("=", 2);
                if (URLDecoder.decode(pair[0], StandardCharsets.UTF_8).equals(name)) {
                    return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
                }
            }
            return "";
        }
    }
}

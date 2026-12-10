package cz.mzk.vera.plugins.kramerius_publication_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.publicationdetector.DetectAnswer;
import cz.mzk.vera.plugin.publicationdetector.DetectInput;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Iteration;
import cz.mzk.vera.plugin.registry.LookupInput;
import cz.mzk.vera.kramerius_publication_detector.KrameriusPublicationDetector;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KrameriusPublicationDetectorTests {
    private static final String CLIENT = "https://digitalniknihovna.cz/mzk";
    private static final Path RECORDED = Path.of(System.getProperty("vera.kramerius.recorded"), "kramerius");

    @Test
    void recordedCnbAnswerFindsTheTopLevelDocument() throws IOException {
        FixtureHttp http = fixture("MZK01-000148004.ccnb.json");
        DetectAnswer answer = detect(http, iteration("iteration-cnb", "Digitized", lookup(null, List.of("cnb002183059"))));
        assertEquals(List.of(new DetectAnswer.FoundLink("iteration-cnb",
                CLIENT + "/view/uuid:090df7f9-7e4c-11e1-a68c-0050569d679d")), answer.links());
        assertEquals("id_ccnb:cnb002183059", http.query);
    }

    @Test
    void recordedBarcodeAnswerFindsTheTopLevelDocument() throws IOException {
        FixtureHttp http = fixture("MZK01-001649576.barcode.json");
        DetectAnswer answer = detect(http, iteration("iteration-barcode", "Digitized", lookup(null, List.of("2610759553"))));
        assertEquals(List.of(new DetectAnswer.FoundLink("iteration-barcode",
                CLIENT + "/view/uuid:1f700ea0-d960-11ef-aa1b-5ef3fc9bb22f")), answer.links());
        assertEquals("id_barcode:(2610759553)", http.query);
    }

    @Test
    void recordedEmptyAnswerAddsNoLink() throws IOException {
        DetectAnswer answer = detect(fixture("MZK01-000595869.sysno.json"),
                iteration("iteration-missing", "Digitized", lookup(null, List.of("cnb001111749"))));
        assertEquals(List.of(), answer.links());
    }

    @Test
    void ignoresPageOnlyHitsAndAlreadyPublishedIterations() throws IOException {
        byte[] pageHit = Files.readAllBytes(Path.of("src/test/resources/page-only.json"));
        FixtureHttp http = new FixtureHttp(pageHit);
        DetectAnswer answer = detect(http, iteration("iteration-page", "Digitized", lookup(null, List.of("cnb002183059"))),
                iteration("iteration-published", "Published", lookup(null, List.of("cnb002183059"))));
        assertEquals(List.of(), answer.links());
        assertEquals(1, http.calls);
    }

    @Test
    void periodicalUnitSelectsTheMatchingVolume() throws IOException {
        FixtureHttp http = fixture("MZK01-000067431.ccnb.json");
        DetectAnswer answer = detect(http, iteration("iteration-volume", "Digitized",
                lookup(new Document.Unit("volume", "3"), List.of("cnb001583908"))));
        assertEquals(List.of(new DetectAnswer.FoundLink("iteration-volume",
                CLIENT + "/view/uuid:8d684180-5459-11e4-8b11-005056827e51")), answer.links());
    }

    private DetectAnswer detect(PluginHttp http, Iteration... iterations) {
        return new KrameriusPublicationDetector().detect(context(http), new DetectInput(List.of(iterations)));
    }

    private Iteration iteration(String id, String progress, LookupInput registryInput) {
        return new Iteration(id, "document", 1, null, null, null, null, progress, null, null, registryInput);
    }

    private LookupInput lookup(Document.Unit unit, List<String> identifiers) {
        return new LookupInput(new Document("document", "MZK01-test", unit, null, null, null), identifiers);
    }

    private FixtureHttp fixture(String filename) throws IOException {
        return new FixtureHttp(Files.readAllBytes(RECORDED.resolve(filename)));
    }

    private PluginContext context(PluginHttp http) {
        return new PluginContext() {
            @Override public String instanceId() { return "test"; }
            @Override public Map<String, String> configuration() {
                return Map.of("api_url", "https://api.kramerius.mzk.cz", "client_url", CLIENT);
            }
            @Override public Map<String, String> secrets() { return Map.of(); }
            @Override public PluginHttp http() { return http; }
            @Override public System.Logger logger() { return System.getLogger("test"); }
            @Override public Clock clock() { return Clock.systemUTC(); }
            @Override public LocalPasswords localPasswords() { return null; }
        };
    }

    private static final class FixtureHttp implements PluginHttp {
        private final byte[] body;
        private String query;
        private int calls;

        FixtureHttp(byte[] body) { this.body = body; }

        @Override public Response send(Request request) {
            calls++;
            query = query(request.uri());
            return new Response(200, Map.of(), body);
        }

        private String query(URI uri) {
            for (String part : uri.getRawQuery().split("&")) {
                String[] pair = part.split("=", 2);
                if ("q".equals(URLDecoder.decode(pair[0], StandardCharsets.UTF_8))) {
                    return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
                }
            }
            return "";
        }
    }
}

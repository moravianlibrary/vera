package cz.mzk.vera.kramerius_publication_detector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.publicationdetector.DetectAnswer;
import cz.mzk.vera.plugin.publicationdetector.DetectInput;
import cz.mzk.vera.plugin.publicationdetector.PublicationDetector;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.records.Iteration;
import cz.mzk.vera.plugin.registry.LookupInput;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// PLG-api-kinds: Publication detector; PLG-config-check.
public final class KrameriusPublicationDetector implements PublicationDetector, ConfigurationCheck {
    private static final ObjectMapper JSON = new ObjectMapper();
    // Keep the search fields and query forms aligned with KrameriusRegistry.
    private static final String FIELDS = "pid,model,title.search,id_ccnb,id_barcode,id_urnnbn,root.pid,date.str,"
            + "part.number.str,accessibility,id_sysno";
    private static final Pattern BARCODE = Pattern.compile("\\d+");

    @Override
    public DetectAnswer detect(PluginContext context, DetectInput input) {
        List<DetectAnswer.FoundLink> links = new ArrayList<>();
        for (Iteration iteration : input.iterations()) {
            if (!"Digitized".equals(iteration.progress()) || iteration.registryInput() == null) {
                continue;
            }
            String url = find(context, iteration.registryInput());
            if (url != null && iteration.links().stream().noneMatch(link -> url.equals(link.url()))) {
                links.add(new DetectAnswer.FoundLink(iteration.id(), url));
            }
        }
        return new DetectAnswer(List.copyOf(links));
    }

    private String find(PluginContext context, LookupInput input) {
        List<String> queries = new ArrayList<>();
        String cnb = input.identifiers().stream().map(String::trim)
                .filter(value -> value.toLowerCase().startsWith("cnb") && !value.isBlank())
                .findFirst().orElse(null);
        if (cnb != null) queries.add("id_ccnb:" + cnb);
        List<String> barcodes = input.identifiers().stream().map(String::trim)
                .filter(value -> BARCODE.matcher(value).matches()).distinct().toList();
        if (!barcodes.isEmpty()) queries.add("id_barcode:(" + String.join(" OR ", barcodes) + ")");

        for (String query : queries) {
            JsonNode docs = search(context, query).path("response").path("docs");
            if (!docs.isArray() || docs.isEmpty()) continue;
            JsonNode match = matchingDocument(docs, input.record().unit());
            if (match == null) return null;
            String pid = text(match, "pid");
            if (pid == null) return null;
            String clientUrl = required(context, "client_url").replaceAll("/+$", "");
            return clientUrl + "/view/" + pid;
        }
        return null;
    }

    private JsonNode search(PluginContext context, String query) {
        String apiUrl = required(context, "api_url");
        String url = apiUrl.replaceAll("/+$", "") + "/search/api/client/v7.0/search?q="
                + encode(query) + "&fl=" + encode(FIELDS) + "&rows=50&wt=json";
        PluginHttp.Response response = context.http().send(new PluginHttp.Request("GET", URI.create(url),
                Map.of("Accept", List.of("application/json")), new byte[0]));
        if (response.status() < 200 || response.status() >= 300) {
            throw new PluginUnavailable("Kramerius search returned HTTP " + response.status());
        }
        try {
            return JSON.readTree(response.body());
        } catch (IOException | RuntimeException exception) {
            throw new PluginUnavailable("Kramerius returned malformed JSON.", exception);
        }
    }

    private JsonNode matchingDocument(JsonNode docs, Document.Unit unit) {
        if (unit != null) {
            for (JsonNode doc : docs) {
                String model = text(doc, "model");
                if (!"periodicalitem".equals(model)) continue;
                String value = "year".equalsIgnoreCase(unit.type())
                        ? text(doc, "date.str") : text(doc, "part.number.str");
                if (unit.value().equals(value)) return doc;
            }
            return null;
        }
        for (JsonNode doc : docs) {
            String pid = text(doc, "pid");
            if (pid != null && pid.equals(text(doc, "root.pid"))
                    && !"page".equalsIgnoreCase(text(doc, "model"))) return doc;
        }
        return null;
    }

    private String required(PluginContext context, String key) {
        String value = context.configuration().get(key);
        if (value == null || value.isBlank()) {
            throw new PluginUnavailable("Missing Kramerius configuration: " + key);
        }
        return value.trim();
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }

    @Override
    public List<ConfigurationError> check(Map<String, String> configuration) {
        List<ConfigurationError> errors = new ArrayList<>();
        for (String key : List.of("api_url", "client_url")) {
            String value = configuration.get(key);
            if (value != null && !value.isBlank() && !isWebAddress(value)) {
                errors.add(new ConfigurationError(key, Map.of(
                        "en", "Enter a full address starting with https:// or http://",
                        "cs", "Zadejte celou adresu začínající https:// nebo http://")));
            }
        }
        return errors;
    }

    private static boolean isWebAddress(String value) {
        try {
            URI uri = new URI(value.trim());
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}

package cz.mzk.vera.plugins.rdcz_registry;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.registry.LookupAnswer;
import cz.mzk.vera.plugin.registry.LookupInput;
import cz.mzk.vera.plugin.registry.Registry;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// PLG-api-kinds: Registry; PLG-config-check; REG-evidence.
public final class RdczRegistry implements Registry, ConfigurationCheck {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int PAGE_SIZE = 10;

    @Override
    public LookupAnswer lookup(PluginContext context, LookupInput input) {
        List<Query> queries = queries(input);
        for (Query query : queries) {
            List<JsonNode> docs = searchAll(context, query.value());
            if (!docs.isEmpty()) {
                JsonNode matched = select(input.record(), docs);
                String matchedBy = input.record().unit() != null
                        && input.record().unit().type().equalsIgnoreCase("barcode") ? "barcode" : query.matchedBy();
                return matched == null ? absent() : answer(context, matched, matchedBy);
            }
        }
        return absent();
    }

    private List<Query> queries(LookupInput input) {
        List<Query> queries = new ArrayList<>();
        for (String identifier : input.identifiers()) {
            String value = identifier.trim();
            if (value.toLowerCase().startsWith("cnb") && !value.isBlank()) {
                queries.add(new Query("ccnb:\"" + value + "\"", "ČNB"));
                break;
            }
        }
        for (String identifier : input.identifiers()) {
            String value = identifier.trim();
            if (value.toLowerCase().startsWith("isbn") || value.toLowerCase().startsWith("issn")
                    || value.matches("[0-9Xx-]{8,17}")) {
                queries.add(new Query("isxn:\"" + value.replaceFirst("(?i)^(isbn|issn)\\s*", "") + "\"", "ISBN/ISSN"));
                break;
            }
        }
        for (String identifier : input.identifiers()) {
            String value = identifier.trim();
            if (value.matches("\\d{8,}")) {
                queries.add(new Query("carkod:\"" + value + "\"", "barcode"));
                break;
            }
        }
        Document.Unit unit = input.record().unit();
        if (unit != null && !unit.value().isBlank() && unit.type().equalsIgnoreCase("barcode")) {
            queries.add(new Query("carkod:\"" + unit.value() + "\"", "barcode"));
        }
        if (input.record().catalogId() != null && !input.record().catalogId().isBlank()) {
            queries.add(new Query("id:\"" + input.record().catalogId() + "\"", "id"));
        }
        return queries;
    }

    private List<JsonNode> searchAll(PluginContext context, String query) {
        List<JsonNode> docs = new ArrayList<>();
        int start = 0;
        int total;
        do {
            String url = required(context, "api_url").replaceAll("/$", "") + "/select?q="
                    + encode(query) + "&start=" + start + "&rows=" + PAGE_SIZE;
            PluginHttp.Response response = context.http().send(new PluginHttp.Request("GET", URI.create(url),
                    Map.of("Accept", List.of("application/json")), new byte[0]));
            if (response.status() < 200 || response.status() >= 300) {
                throw new PluginUnavailable("RDCZ search returned HTTP " + response.status());
            }
            try {
                JsonNode body = JSON.readTree(response.body());
                JsonNode responseData = body.path("response");
                JsonNode page = responseData.path("docs");
                if (!page.isArray() || !responseData.path("numFound").canConvertToInt()) {
                    throw new PluginUnavailable("RDCZ returned an incomplete search response.");
                }
                total = responseData.path("numFound").asInt();
                page.forEach(docs::add);
            } catch (IOException | RuntimeException exception) {
                if (exception instanceof PluginUnavailable unavailable) throw unavailable;
                throw new PluginUnavailable("RDCZ returned malformed JSON.", exception);
            }
            start += PAGE_SIZE;
        } while (start < total);
        return List.copyOf(docs);
    }

    private JsonNode select(Document record, List<JsonNode> docs) {
        Document.Unit unit = record.unit();
        if (unit == null) return periodicalOrMultiVolume(record) || docs.size() != 1
                ? null : docs.getFirst();
        if (unit.type().equalsIgnoreCase("barcode")) {
            for (JsonNode doc : docs) {
                if (unit.value().equals(text(doc, "carkod"))) return doc;
            }
            if (periodicalOrMultiVolume(record) || describesVolumes(docs)) return null;
            return docs.stream().min(java.util.Comparator.comparingInt(this::statePreference)).orElse(null);
        }
        for (JsonNode doc : docs) {
            // A unit is a barcode, or a volume's name or number (volume-name, volume-number), which
            // RDCZ keeps as the year (rozsah), the part (cast) or the issue (cisloper).
            if (unit.value().equals(text(doc, "rozsah")) || unit.value().equals(text(doc, "cast"))
                    || unit.value().equals(text(doc, "cisloper"))) {
                return doc;
            }
        }
        return null;
    }

    private boolean periodicalOrMultiVolume(Document record) {
        String type = record.type();
        if (type == null) return false;
        String normalized = type.toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("periodical") || normalized.contains("multi-volume")
                || normalized.contains("multivolume");
    }

    private boolean describesVolumes(List<JsonNode> docs) {
        List<String> ranges = new ArrayList<>();
        for (JsonNode doc : docs) {
            if (nonEmpty(text(doc, "cast")) || nonEmpty(text(doc, "cisloper"))) return true;
            String range = text(doc, "rozsah");
            if (nonEmpty(range) && !ranges.contains(range)) ranges.add(range);
        }
        return ranges.size() > 1;
    }

    private boolean nonEmpty(String value) {
        return value != null && !value.isBlank();
    }

    private int statePreference(JsonNode doc) {
        String state = text(doc, "stav");
        if (state == null) return 3;
        return switch (state) {
            case "dokončeno" -> 0;
            case "zpracování" -> 1;
            case "plánováno" -> 2;
            default -> 3;
        };
    }

    private LookupAnswer answer(PluginContext context, JsonNode doc, String matchedBy) {
        String id = text(doc, "id");
        String state = text(doc, "stav");
        if (id == null || state == null) return absent();
        String base = required(context, "client_url");
        String url = (base.endsWith(":") ? base + id : base.replaceAll("/$", "") + id)
                + "#matched-by=" + encode(matchedBy);
        return new LookupAnswer(List.of(new LookupAnswer.RegistryRecord(state, url)));
    }

    private LookupAnswer absent() {
        return new LookupAnswer(List.of(new LookupAnswer.RegistryRecord("(absent)", null)));
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null
                : value.isArray() ? value.isEmpty() ? null : value.get(0).asText() : value.asText();
    }

    private String required(PluginContext context, String key) {
        String value = context.configuration().get(key);
        if (value == null || value.isBlank()) throw new PluginUnavailable("Missing RDCZ configuration: " + key);
        return value.trim();
    }

    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private record Query(String value, String matchedBy) {}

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

    private boolean isWebAddress(String value) {
        try {
            URI uri = new URI(value.trim());
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException exception) { return false; }
    }
}

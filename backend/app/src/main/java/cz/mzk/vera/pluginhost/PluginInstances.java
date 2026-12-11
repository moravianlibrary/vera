package cz.mzk.vera.pluginhost;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// PLG-api-capabilities. Lists enabled, undeleted plugin instances in their configured order.
@Repository
public class PluginInstances {
    private final JsonMapper json;

    public PluginInstances(JsonMapper json) {
        this.json = json;
    }

    public List<Instance> enabled(DSLContext dsl, String kind, String trigger) {
        List<String> matching = dsl.select(PLUGIN_INSTANCES.ID, PLUGIN_INSTANCES.TRIGGERS)
                .from(PLUGIN_INSTANCES).fetch().stream()
                .filter(row -> {
                    for (JsonNode value : json.readTree(row.get(PLUGIN_INSTANCES.TRIGGERS).data())) {
                        if (trigger.equals(value.asString())) {
                            return true;
                        }
                    }
                    return false;
                }).map(row -> row.get(PLUGIN_INSTANCES.ID)).toList();
        return enabled(dsl, kind).stream().filter(instance -> matching.contains(instance.id())).toList();
    }

    public List<Instance> enabled(DSLContext dsl, String kind) {
        return dsl.select(PLUGIN_INSTANCES.ID, PLUGIN_INSTANCES.NAME, PLUGIN_INSTANCES.CATALOG_BASES)
                .from(PLUGIN_INSTANCES)
                .join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_INSTANCES.IMPLEMENTATION_ID.eq(PLUGIN_IMPLEMENTATIONS.ID))
                .where(PLUGIN_IMPLEMENTATIONS.KIND.eq(kind))
                .and(PLUGIN_INSTANCES.IS_ENABLED.isTrue())
                .and(PLUGIN_INSTANCES.IS_DELETED.isFalse())
                .orderBy(PLUGIN_INSTANCES.POSITION)
                .fetch(row -> new Instance(row.get(PLUGIN_INSTANCES.ID), row.get(PLUGIN_INSTANCES.NAME),
                        bases(row.get(PLUGIN_INSTANCES.CATALOG_BASES).data())));
    }

    public Map<String, String> rawStates(DSLContext dsl, String instanceId) {
        var installed = dsl.select(PLUGIN_INSTANCES.VERSION, PLUGIN_IMPLEMENTATIONS.VERSIONS)
                .from(PLUGIN_INSTANCES).join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                .where(PLUGIN_INSTANCES.ID.eq(instanceId)).fetchOne();
        if (installed == null) return Map.of();
        JsonNode versions = json.readTree(installed.get(PLUGIN_IMPLEMENTATIONS.VERSIONS).data());
        String instanceVersion = installed.get(PLUGIN_INSTANCES.VERSION);
        JsonNode version = versions.isArray() && !versions.isEmpty() ? versions.get(0) : null;
        if (versions.isArray()) {
            for (JsonNode candidate : versions) {
                if (instanceVersion != null && instanceVersion.equals(candidate.path("version").asString())) {
                    version = candidate;
                    break;
                }
            }
        }
        Map<String, String> states = new LinkedHashMap<>();
        if (version != null) {
            for (JsonNode state : version.path("declares").path("rawStates")) {
                states.put(state.path("raw").asString(), state.path("state").asString());
            }
        }
        return Map.copyOf(states);
    }

    public List<CatalogLinks> catalogLinks(DSLContext dsl) {
        return dsl.select(PLUGIN_INSTANCES.CATALOG_BASES, PLUGIN_INSTANCES.CONFIGURATION)
                .from(PLUGIN_INSTANCES)
                .join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_INSTANCES.IMPLEMENTATION_ID.eq(PLUGIN_IMPLEMENTATIONS.ID))
                .where(PLUGIN_IMPLEMENTATIONS.KIND.eq("CatalogAdapter"))
                .and(PLUGIN_INSTANCES.IS_ENABLED.isTrue())
                .and(PLUGIN_INSTANCES.IS_DELETED.isFalse())
                .orderBy(PLUGIN_INSTANCES.POSITION)
                .fetch(row -> {
                    JsonNode configuration = json.readTree(row.get(PLUGIN_INSTANCES.CONFIGURATION).data());
                    return new CatalogLinks(bases(row.get(PLUGIN_INSTANCES.CATALOG_BASES).data()),
                            setting(configuration, "opac_url"), setting(configuration, "record_url"),
                            setting(configuration, "marc_url"));
                });
    }

    public String catalogUrl(List<CatalogLinks> adapters, String catalogId) {
        return catalogLink(adapters, catalogId, false);
    }

    public String catalogMarcUrl(List<CatalogLinks> adapters, String catalogId) {
        return catalogLink(adapters, catalogId, true);
    }

    private String catalogLink(List<CatalogLinks> adapters, String catalogId, boolean marc) {
        if (catalogId == null) return null;
        return adapters.stream().filter(adapter -> adapter.reads(catalogId))
                .map(adapter -> buildLink(marc ? adapter.marcUrl() : adapter.recordUrl(), catalogId))
                .filter(url -> url != null).findFirst().orElse(null);
    }

    private String buildLink(String configured, String catalogId) {
        if (configured == null || configured.isBlank()) return null;
        if (!configured.contains("{catalogId}") && !configured.contains("{base}")
                && !configured.contains("{number}")) return null;
        String encodedId = encode(catalogId);
        int separator = catalogId.lastIndexOf('-');
        String base = separator < 0 ? catalogId : catalogId.substring(0, separator);
        String number = separator < 0 ? "" : catalogId.substring(separator + 1);
        return configured.replace("{catalogId}", encodedId)
                .replace("{base}", encode(base)).replace("{number}", encode(number));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String setting(JsonNode configuration, String key) {
        JsonNode value = configuration.path(key);
        return value.isMissingNode() || value.isNull() || value.asString().isBlank() ? null : value.asString();
    }

    private List<String> bases(String stored) {
        return json.readTree(stored).valueStream().map(JsonNode::asString).toList();
    }

    // PLG-bases: an instance with no bases reads every record; one with some reads only records
    // whose catalog ID begins with one of them, and no document without a catalog record.
    public record Instance(String id, String name, List<String> catalogBases) {
        public Instance(String id, String name) {
            this(id, name, List.of());
        }

        public boolean reads(String catalogId) {
            return catalogBases.isEmpty() || catalogId != null
                    && catalogBases.contains(catalogId.split("-", 2)[0]);
        }
    }

    public record CatalogLinks(List<String> catalogBases, String opacUrl, String recordUrl, String marcUrl) {
        public boolean reads(String catalogId) {
            return catalogBases.isEmpty() || catalogId != null
                    && catalogBases.contains(catalogId.split("-", 2)[0]);
        }
    }
}

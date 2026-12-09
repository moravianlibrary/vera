package cz.mzk.vera.proposals;

import static cz.mzk.vera.db.tables.Tables.CATALOG_MIRROR;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

// ACT-ways-in; PLG-api-capabilities: search the mirror and select declared plugin operations.
@Repository
public class ProposalWaysIn {
    public static final int MIN_SEARCH_LENGTH = 3;
    public static final int MAX_SEARCH_RESULTS = 50;
    private final DSLContext dsl;
    private final JsonMapper mapper;
    private final ProposalPluginQueries plugins;
    public ProposalWaysIn(DSLContext dsl, JsonMapper mapper, ProposalPluginQueries plugins) {
        this.dsl = dsl;
        this.mapper = mapper;
        this.plugins = plugins;
    }

    public Map<String, Object> search(String query, String selectedCatalog) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.length() < MIN_SEARCH_LENGTH) return Map.of("hits", List.of(), "more", false);
        List<Map<String, Object>> instances = plugins.instances();
        List<Map<String, Object>> implementations = plugins.implementations();
        Map<String, Map<String, Object>> implementationById = new LinkedHashMap<>();
        implementations.forEach(row -> implementationById.put((String) row.get("id"), row));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> instance : instances) {
            if (!plugins.enabled(instance)
                    || !plugins.kindOf(instance, implementationById).equals(ProposalCodes.CATALOG_ADAPTER)
                    || !plugins.searchable(instance, implementationById)
                    || "off".equals(plugins.configuration(instance).get("search"))
                    || (selectedCatalog != null && !selectedCatalog.equals(instance.get("id")))) {
                continue;
            }
            var rows = dsl.select(CATALOG_MIRROR.CATALOG_ID, CATALOG_MIRROR.TITLE,
                            CATALOG_MIRROR.UNITS)
                    .from(CATALOG_MIRROR)
                    .where(CATALOG_MIRROR.INSTANCE_ID.eq((String) instance.get("id")))
                    .and(CATALOG_MIRROR.DROPPED_AT.isNull())
                    // PLG-api-mirror: ILIKE, which the trigram indexes serve over a whole catalog.
                    .and(CATALOG_MIRROR.TITLE.containsIgnoreCase(needle)
                            .or(CATALOG_MIRROR.CATALOG_ID.containsIgnoreCase(needle)))
                    .orderBy(CATALOG_MIRROR.CATALOG_ID.equalIgnoreCase(needle).desc(), CATALOG_MIRROR.POSITION)
                    .limit(MAX_SEARCH_RESULTS + 1)
                    .fetch();
            Set<String> seen = new LinkedHashSet<>();
            for (var row : rows) {
                if (!seen.add(row.get(CATALOG_MIRROR.CATALOG_ID))) {
                    continue;
                }
                Map<String, Object> hit = new LinkedHashMap<>();
                hit.put("catalogId", row.get(CATALOG_MIRROR.CATALOG_ID));
                hit.put("title", row.get(CATALOG_MIRROR.TITLE));
                hit.put("units", row.get(CATALOG_MIRROR.UNITS) == null ? List.of()
                        : mapper.readTree(row.get(CATALOG_MIRROR.UNITS).data()));
                hit.put("catalog", Map.of("id", instance.get("id"), "name", instance.get("name")));
                result.add(hit);
            }
        }
        result.sort((left, right) -> Boolean.compare(
                needle.equalsIgnoreCase((String) right.get("catalogId")),
                needle.equalsIgnoreCase((String) left.get("catalogId"))));
        boolean more = result.size() > MAX_SEARCH_RESULTS;
        return Map.of("hits", result.subList(0, Math.min(result.size(), MAX_SEARCH_RESULTS)), "more", more);
    }

    public boolean hasEnabledInput(String operation) {
        return plugins.hasEnabledInput(operation);
    }

    public boolean isEnabledCatalog(String instanceId) {
        return plugins.isEnabledCatalog(instanceId);
    }

    public String catalogName(String instanceId) {
        return plugins.catalogName(instanceId);
    }

    public String firstInput(String operation) {
        return plugins.firstInput(operation);
    }

    public boolean isEnabledInput(String instanceId, String operation) {
        return plugins.isEnabledInput(instanceId, operation);
    }

    public boolean isEnabledEntryLink(String instanceId) { return plugins.isEnabledEntryLink(instanceId); }

    public String allowedReturn(String instanceId, String origin) { return plugins.allowedReturn(instanceId, origin); }
}

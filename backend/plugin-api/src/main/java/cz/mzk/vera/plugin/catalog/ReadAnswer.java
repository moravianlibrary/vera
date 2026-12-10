package cz.mzk.vera.plugin.catalog;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// PLG-api-kinds: Catalog adapter.
public record ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
        String issuanceType, Instant readAt, Map<String, Object> properties,
        Map<String, Map<String, Object>> propertiesByUnit) {
    public ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
            String issuanceType, Instant readAt) {
        this(catalogId, fields, units, issuanceType, readAt, Map.of(), Map.of());
    }
}

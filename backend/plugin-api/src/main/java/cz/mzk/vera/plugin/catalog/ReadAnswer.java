package cz.mzk.vera.plugin.catalog;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// PLG-api-kinds: Catalog adapter.
public record ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
        String issuanceType, Instant readAt, Map<String, Object> properties,
        Map<String, Map<String, Object>> propertiesByUnit, String source, String sourceFormat,
        SyncAnswer.Keep mirror) {
    public ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
            String issuanceType, Instant readAt) {
        this(catalogId, fields, units, issuanceType, readAt, Map.of(), Map.of(), null, null, null);
    }

    public ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
            String issuanceType, Instant readAt, Map<String, Object> properties,
            Map<String, Map<String, Object>> propertiesByUnit) {
        this(catalogId, fields, units, issuanceType, readAt, properties, propertiesByUnit, null, null, null);
    }

    public ReadAnswer(String catalogId, Map<String, Object> fields, List<String> units,
            String issuanceType, Instant readAt, String source, String sourceFormat) {
        this(catalogId, fields, units, issuanceType, readAt, Map.of(), Map.of(), source, sourceFormat, null);
    }
}

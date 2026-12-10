package cz.mzk.vera.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import cz.mzk.vera.plugin.catalog.ReadAnswer;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CatalogPropertiesTests {
    @Test
    void usesGenericCatalogPropertyMapsForTheDocumentUnitOrWholeRecord() {
        ReadAnswer fakeCatalog = new ReadAnswer("record", Map.of(), List.of("2", "3"), null,
                Instant.EPOCH, Map.of("example_property", List.of("overall")),
                Map.of("2", Map.of("example_property", List.of("unit two")),
                        "3", Map.of("example_property", List.of("unit three"))));

        assertThat(IngestJob.catalogProperties(fakeCatalog, "2"))
                .containsEntry("example_property", List.of("unit two"));
        assertThat(IngestJob.catalogProperties(fakeCatalog, null))
                .containsEntry("example_property", List.of("overall"));
    }
}

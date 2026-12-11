package cz.mzk.vera.plugin.validation;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.records.Document;
import java.util.List;

// PLG-api-capabilities: prepare a validation batch before checking its records.
public interface BatchPreparation {
    void prepare(PluginContext context, PrepareInput input);

    record PrepareInput(List<Document> records) {
        public PrepareInput {
            records = List.copyOf(records);
        }
    }
}

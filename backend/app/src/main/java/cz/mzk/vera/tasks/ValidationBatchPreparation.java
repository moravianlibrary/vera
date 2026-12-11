package cz.mzk.vera.tasks;

import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.validation.BatchPreparation;
import cz.mzk.vera.plugin.validation.Validation;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginInstances;
import cz.mzk.vera.pluginhost.PluginOutcome;
import java.util.function.BooleanSupplier;
import static cz.mzk.vera.db.tables.Tables.RUN_LOG;
import static cz.mzk.vera.db.tables.Tables.RUNS;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

// PLG-api-capabilities: prepare declared validators once before a document run starts.
@Component
public class ValidationBatchPreparation {
    private final PluginCalls calls;
    private final PluginInstances instances;
    private final org.jooq.DSLContext dsl;
    private final Clock clock;

    public ValidationBatchPreparation(org.jooq.DSLContext dsl, PluginCalls calls, PluginInstances instances,
            Clock clock) {
        this.dsl = dsl;
        this.calls = calls;
        this.instances = instances;
        this.clock = clock;
    }

    public List<String> prepare(List<Document> documents) {
        return prepare(documents, null);
    }

    public List<String> prepare(List<Document> documents, String onlyInstanceId) {
        return prepare(null, documents, onlyInstanceId);
    }

    public List<String> prepare(String runId, List<Document> documents, String onlyInstanceId) {
        return prepare(runId, documents, onlyInstanceId, () -> false);
    }

    public List<String> prepare(String runId, List<Document> documents, String onlyInstanceId,
            BooleanSupplier cancelled) {
        List<String> failures = new ArrayList<>();
        for (PluginInstances.Instance instance : instances.enabled(dsl, "Validation")) {
            if (onlyInstanceId != null && !onlyInstanceId.equals(instance.id())) continue;
            if (!calls.declaresOperation(instance.id(), Validation.class, "prepare")) continue;
            List<Document> matching = documents.stream().filter(record -> instance.reads(record.catalogId())).toList();
            if (matching.isEmpty()) continue;
            if (runId != null) log(runId, "Preparing " + instance.name() + "…", false);
            var body = (java.util.function.BiFunction<Validation, cz.mzk.vera.plugin.PluginContext, Boolean>)
                    (plugin, context) -> {
                if (plugin instanceof BatchPreparation preparation) {
                    preparation.prepare(context, new BatchPreparation.PrepareInput(matching));
                }
                return Boolean.TRUE;
            };
            PluginOutcome<Boolean> outcome = runId == null
                    ? calls.call(instance.id(), Validation.class, "prepare", body)
                    : calls.callCancellable(instance.id(), Validation.class, "prepare", () -> cancelled.getAsBoolean()
                            || dsl.fetchExists(dsl.selectFrom(RUNS)
                                    .where(RUNS.ID.eq(runId)).and(RUNS.STATE.eq("Cancelled"))), body);
            if (!(outcome instanceof PluginOutcome.Answered<Boolean>)) {
                String failure = "Validation " + instance.name() + " batch preparation failed.";
                failures.add(failure);
                if (runId != null) log(runId, failure, true);
            }
        }
        return List.copyOf(failures);
    }

    private void log(String runId, String text, boolean error) {
        int position = dsl.selectCount().from(RUN_LOG).where(RUN_LOG.RUN_ID.eq(runId)).fetchOne(0, int.class);
        dsl.insertInto(RUN_LOG).set(RUN_LOG.RUN_ID, runId)
                .set(RUN_LOG.AT, clock.instant().atOffset(ZoneOffset.UTC)).set(RUN_LOG.TEXT, text)
                .set(RUN_LOG.IS_ERROR, error).set(RUN_LOG.POSITION, position).execute();
    }
}

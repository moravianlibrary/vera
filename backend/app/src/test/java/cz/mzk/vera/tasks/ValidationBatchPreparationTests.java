package cz.mzk.vera.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.records.Document;
import cz.mzk.vera.plugin.validation.BatchPreparation;
import cz.mzk.vera.plugin.validation.Validation;
import cz.mzk.vera.plugin.validation.ValidationCheckAnswer;
import cz.mzk.vera.pluginhost.PluginCalls;
import cz.mzk.vera.pluginhost.PluginInstances;
import cz.mzk.vera.pluginhost.PluginOutcome;
import cz.mzk.vera.documents.PluginAnswerWrites;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.time.Clock;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;

class ValidationBatchPreparationTests {
    @Test
    void runLogErrorLabelUsesTheCatalogIdAndUnit() {
        assertThat(PluginRunJob.errorLabel("MZK01-000836623", "2610297640"))
                .isEqualTo("MZK01-000836623 · 2610297640");
        assertThat(PluginRunJob.errorLabel("MZK01-000836623", null)).isEqualTo("MZK01-000836623");
    }

    @Test
    void aThreeChunkValidationRunStartsPreparationOnlyBeforeItsFirstChunk() {
        long prepareCalls = List.of(0, 25, 50).stream()
                .filter(offset -> PluginRunJob.startsPreparation("Validation", null, offset)).count();
        assertThat(prepareCalls).isEqualTo(1);
        assertThat(PluginRunJob.startsPreparation("Registry", null, 0)).isFalse();
        assertThat(PluginRunJob.startsPreparation("recheck", "recheck", 25)).isFalse();
    }

    @Test
    void declaredValidatorReceivesOneBatchAndFailuresAreReturnedForTheRunLog() {
        DSLContext dsl = mock(DSLContext.class);
        PluginCalls calls = mock(PluginCalls.class);
        PluginInstances instances = mock(PluginInstances.class);
        PluginInstances.Instance validator = new PluginInstances.Instance("validator", "Catalog checks", List.of());
        when(instances.enabled(dsl, "Validation")).thenReturn(List.of(validator));
        when(calls.declaresOperation("validator", Validation.class, "prepare")).thenReturn(true);
        AtomicInteger prepared = new AtomicInteger();
        FakeValidation plugin = new FakeValidation(prepared);
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            BiFunction<Validation, PluginContext, Boolean> body = invocation.getArgument(3);
            body.apply(plugin, mock(PluginContext.class));
            return new PluginOutcome.Answered<>(true);
        }).when(calls).call(anyString(), eq(Validation.class), eq("prepare"), any());

        ValidationBatchPreparation preparation = new ValidationBatchPreparation(dsl, calls, instances, Clock.systemUTC());
        List<Document> records = List.of(
                new Document("one", "MZK01-1", null, "One", null, null),
                new Document("two", "MZK01-2", null, "Two", null, null));
        assertThat(preparation.prepare(records)).isEmpty();
        assertThat(prepared).hasValue(1);
        assertThat(plugin.records).containsExactlyElementsOf(records);

        when(calls.call(anyString(), eq(Validation.class), eq("prepare"), any()))
                .thenReturn(new PluginOutcome.Unavailable<>("temporarily unavailable"));
        assertThat(preparation.prepare(records)).containsExactly("Validation Catalog checks batch preparation failed.");
    }

    @Test
    void validationChecksDoNotPreparePerChunk() {
        DSLContext dsl = mock(DSLContext.class, RETURNS_DEEP_STUBS);
        PluginCalls calls = mock(PluginCalls.class);
        PluginAnswerWrites writes = mock(PluginAnswerWrites.class);
        when(calls.call(anyString(), eq(Validation.class), eq("check"), any()))
                .thenReturn(new PluginOutcome.Answered<>(new ValidationCheckAnswer(List.of())));
        CheckRunKind kind = new CheckRunKind(dsl, calls, writes, mock(tools.jackson.databind.json.JsonMapper.class),
                mock(cz.mzk.vera.documents.DocumentStates.class));
        List<RunKind.Target> targets = List.of(
                new RunKind.Target(0, "one", null, null, "MZK01-1", "One", null, null),
                new RunKind.Target(1, "two", null, null, "MZK01-2", "Two", null, null));
        RunKind.Context context = new RunKind.Context("run", 0, "validator", "Catalog checks", "Validation",
                null, null, targets, List.of());

        RunKind.Call result = kind.call(context);

        assertThat(result.notes()).isEmpty();
        assertThat(result.answers()).hasSize(2);
        verify(calls, times(2)).call(anyString(), eq(Validation.class), eq("check"), any());
    }

    private static final class FakeValidation implements Validation, BatchPreparation {
        private final AtomicInteger prepared;
        private List<Document> records = List.of();

        private FakeValidation(AtomicInteger prepared) {
            this.prepared = prepared;
        }

        @Override
        public void prepare(PluginContext context, PrepareInput input) {
            prepared.incrementAndGet();
            records = input.records();
        }

        @Override
        public cz.mzk.vera.plugin.validation.ValidationCheckAnswer check(PluginContext context,
                cz.mzk.vera.plugin.validation.ValidationCheckInput input) {
            return new cz.mzk.vera.plugin.validation.ValidationCheckAnswer(List.of());
        }
    }
}

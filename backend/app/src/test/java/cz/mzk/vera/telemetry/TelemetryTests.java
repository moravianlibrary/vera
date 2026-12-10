package cz.mzk.vera.telemetry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import org.junit.jupiter.api.Test;

class TelemetryTests {
    @Test
    void jobRunKeepsTheTraceIdOfTheQueueingAct() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        Tracer tracer = provider.get("test");
        var act = tracer.spanBuilder("act").startSpan();
        String traceId = act.getSpanContext().getTraceId();
        String traceParent = "00-" + traceId + "-" + act.getSpanContext().getSpanId() + "-01";
        act.end();

        var job = Telemetry.startJob(tracer, W3CTraceContextPropagator.getInstance(), "ingest", traceParent);
        Telemetry.finish(job, null);

        assertEquals("done", exporter.getFinishedSpanItems().get(1).getAttributes()
                .get(AttributeKey.stringKey("vera.job.outcome")));
        assertEquals(traceId, exporter.getFinishedSpanItems().get(1).getTraceId());
        provider.close();
    }

    @Test
    void recordsPluginInstanceAndOutcome() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        Tracer tracer = provider.get("test");
        var span = Telemetry.startPlugin(tracer, "PI-catalog", "CatalogAdapter");
        Telemetry.finishPlugin(span, "answered");

        var attributes = exporter.getFinishedSpanItems().getFirst().getAttributes();
        assertEquals("PI-catalog", attributes.get(AttributeKey.stringKey("vera.plugin.instance")));
        assertEquals("answered", attributes.get(AttributeKey.stringKey("vera.plugin.outcome")));
        provider.close();
    }

    @Test
    void addsUserIdForAnAdministratorsAct() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        var span = provider.get("test").spanBuilder("act").startSpan();
        Telemetry.setAct(span, "access.user_changed", "U-admin", false);
        span.end();

        var attributes = exporter.getFinishedSpanItems().getFirst().getAttributes();
        assertEquals("access.user_changed", attributes.get(AttributeKey.stringKey("vera.act")));
        assertEquals("U-admin", attributes.get(AttributeKey.stringKey("vera.user.id")));
        provider.close();
    }

    @Test
    void omitsUserIdForAReadersAct() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        var span = provider.get("test").spanBuilder("act").startSpan();
        Telemetry.setAct(span, "request.created", "U-reader", true);
        span.end();

        var attributes = exporter.getFinishedSpanItems().getFirst().getAttributes();
        assertEquals("request.created", attributes.get(AttributeKey.stringKey("vera.act")));
        assertNull(attributes.get(AttributeKey.stringKey("vera.user.id")));
        provider.close();
    }

    @Test
    void runBatchesAreIndependentRootsLinkedToOneRunSpan() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        Tracer tracer = provider.get("test");
        var run = Telemetry.startRun(tracer, "R-17", "Registry");
        String runTraceParent = Telemetry.traceParent(run);
        var runContext = W3CTraceContextPropagator.getInstance().extract(
                io.opentelemetry.context.Context.root(), java.util.Map.of("traceparent", runTraceParent),
                new io.opentelemetry.context.propagation.TextMapGetter<java.util.Map<String, String>>() {
                    @SuppressWarnings("deprecation")
                    public Iterable<String> keys(java.util.Map<String, String> carrier) { return carrier.keySet(); }
                    public String get(java.util.Map<String, String> carrier, String key) { return carrier.get(key); }
                });
        var runSpanContext = io.opentelemetry.api.trace.Span.fromContext(runContext).getSpanContext();
        run.end();

        int[] batchSizes = {25, 7};
        for (int size : batchSizes) {
            Telemetry.startRunBatch(tracer, "R-17", "Registry", size,
                    W3CTraceContextPropagator.getInstance(), runTraceParent).end();
        }

        var spans = exporter.getFinishedSpanItems();
        assertEquals(3, spans.size());
        assertEquals(2, spans.stream().filter(span -> span.getName().equals("plugin run batch")).count());
        var batches = spans.stream().filter(span -> span.getName().equals("plugin run batch")).toList();
        assertNotEquals(batches.get(0).getTraceId(), batches.get(1).getTraceId());
        for (int index = 0; index < batches.size(); index++) {
            var batch = batches.get(index);
            assertEquals("0000000000000000", batch.getParentSpanId());
            assertNotEquals(runSpanContext.getTraceId(), batch.getTraceId());
            assertEquals(1, batch.getLinks().size());
            assertEquals(runSpanContext, batch.getLinks().getFirst().getSpanContext());
            assertEquals("R-17", batch.getAttributes().get(AttributeKey.stringKey("vera.run.id")));
            assertEquals("Registry", batch.getAttributes().get(AttributeKey.stringKey("vera.run.kind")));
            assertEquals(batchSizes[index], batch.getAttributes().get(AttributeKey.longKey("vera.run.batch.size")));
        }
        provider.close();
    }
}

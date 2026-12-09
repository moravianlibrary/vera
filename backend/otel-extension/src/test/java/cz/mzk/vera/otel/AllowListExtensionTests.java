package cz.mzk.vera.otel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.junit.jupiter.api.Test;

class AllowListExtensionTests {
    @Test
    void dropsActuatorServerSpansButKeepsOtherSpans() {
        var sampler = NoiseSampler.wrap(io.opentelemetry.sdk.trace.samplers.Sampler.alwaysOn());
        var health = sampler.shouldSample(io.opentelemetry.context.Context.root(), "11111111111111111111111111111111",
                "GET /actuator/health", SpanKind.SERVER,
                Attributes.of(io.opentelemetry.api.common.AttributeKey.stringKey("url.path"), "/actuator/health"), java.util.List.of());
        var api = sampler.shouldSample(io.opentelemetry.context.Context.root(), "22222222222222222222222222222222",
                "GET /api/items", SpanKind.SERVER,
                Attributes.of(io.opentelemetry.api.common.AttributeKey.stringKey("http.route"), "/api/items"), java.util.List.of());
        assertEquals(io.opentelemetry.sdk.trace.samplers.SamplingDecision.DROP, health.getDecision());
        assertEquals(io.opentelemetry.sdk.trace.samplers.SamplingDecision.RECORD_AND_SAMPLE, api.getDecision());
    }

    @Test
    void dropsParentlessDatabaseSpans() {
        var sampler = NoiseSampler.wrap(io.opentelemetry.sdk.trace.samplers.Sampler.alwaysOn());
        var result = sampler.shouldSample(io.opentelemetry.context.Context.root(),
                "33333333333333333333333333333333", "SELECT vera", SpanKind.CLIENT,
                Attributes.of(io.opentelemetry.api.common.AttributeKey.stringKey("db.system"), "postgresql"),
                java.util.List.of());

        assertEquals(io.opentelemetry.sdk.trace.samplers.SamplingDecision.DROP, result.getDecision());
    }

    @Test
    void keepsDatabaseSpansWithValidSampledParent() {
        var sampler = NoiseSampler.wrap(io.opentelemetry.sdk.trace.samplers.Sampler.alwaysOn());
        var parent = Span.wrap(SpanContext.create("44444444444444444444444444444444",
                "5555555555555555", TraceFlags.getSampled(), TraceState.getDefault()));
        var result = sampler.shouldSample(io.opentelemetry.context.Context.root().with(parent),
                "44444444444444444444444444444444", "SELECT vera", SpanKind.CLIENT,
                Attributes.of(io.opentelemetry.api.common.AttributeKey.stringKey("db.system.name"), "postgresql"),
                java.util.List.of());

        assertEquals(io.opentelemetry.sdk.trace.samplers.SamplingDecision.RECORD_AND_SAMPLE, result.getDecision());
    }

    @Test
    void keepsRootApiServerSpans() {
        var sampler = NoiseSampler.wrap(io.opentelemetry.sdk.trace.samplers.Sampler.alwaysOn());
        var result = sampler.shouldSample(io.opentelemetry.context.Context.root(),
                "66666666666666666666666666666666", "GET /api/items", SpanKind.SERVER,
                Attributes.of(io.opentelemetry.api.common.AttributeKey.stringKey("http.route"), "/api/items"),
                java.util.List.of());

        assertEquals(io.opentelemetry.sdk.trace.samplers.SamplingDecision.RECORD_AND_SAMPLE, result.getDecision());
    }

    @Test
    void removesUnlistedSpanAttributesAndKeepsAllowedAttributes() {
        InMemorySpanExporter exporter = InMemorySpanExporter.create();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter))
                .build();
        Span span = provider.get("test").spanBuilder("request").startSpan();
        span.setAttribute("http.route", "/api/items/{id}");
        span.setAttribute("email", "person@example.org");
        span.end();

        var filtered = AllowListExtension.filterSpanData(exporter.getFinishedSpanItems().getFirst());

        assertEquals("/api/items/{id}", filtered.getAttributes().get(
                io.opentelemetry.api.common.AttributeKey.stringKey("http.route")));
        assertNull(filtered.getAttributes().get(io.opentelemetry.api.common.AttributeKey.stringKey("email")));
        provider.close();
    }
}

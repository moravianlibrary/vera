package cz.mzk.vera.otel;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.autoconfigure.spi.AutoConfigurationCustomizer;
import io.opentelemetry.sdk.autoconfigure.spi.AutoConfigurationCustomizerProvider;
import io.opentelemetry.sdk.trace.data.LinkData;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.sdk.trace.samplers.SamplingResult;
import java.util.List;

// Health probes and parentless database polling queries add no useful trace work.
public final class NoiseSampler implements AutoConfigurationCustomizerProvider {
    private static final AttributeKey<String> HTTP_ROUTE = AttributeKey.stringKey("http.route");
    private static final AttributeKey<String> URL_PATH = AttributeKey.stringKey("url.path");

    @Override
    public void customize(AutoConfigurationCustomizer customizer) {
        customizer.addSamplerCustomizer((sampler, config) -> new FilteringSampler(sampler));
    }

    static boolean isActuatorServerSpan(SpanKind kind, Attributes attributes) {
        if (kind != SpanKind.SERVER) return false;
        String route = attributes.get(HTTP_ROUTE);
        String path = attributes.get(URL_PATH);
        return isActuatorPath(route) || isActuatorPath(path);
    }

    private static boolean isActuatorPath(String path) {
        return path != null && (path.equals("/actuator") || path.startsWith("/actuator/"));
    }

    static Sampler wrap(Sampler delegate) {
        return new FilteringSampler(delegate);
    }

    private static boolean isParentlessDatabaseSpan(Context parentContext, Attributes attributes) {
        return !Span.fromContext(parentContext).getSpanContext().isValid()
                && (attributes.get(AttributeKey.stringKey("db.system")) != null
                || attributes.get(AttributeKey.stringKey("db.system.name")) != null);
    }

    private record FilteringSampler(Sampler delegate) implements Sampler {
        @Override
        public SamplingResult shouldSample(Context parentContext, String traceId, String name,
                SpanKind spanKind, Attributes attributes, List<LinkData> parentLinks) {
            return isActuatorServerSpan(spanKind, attributes)
                    || isParentlessDatabaseSpan(parentContext, attributes) ? SamplingResult.drop()
                    : delegate.shouldSample(parentContext, traceId, name, spanKind, attributes, parentLinks);
        }

        @Override public String getDescription() { return "drop-noise/" + delegate.getDescription(); }
    }
}

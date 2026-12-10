package cz.mzk.vera.telemetry;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapSetter;
import io.opentelemetry.context.propagation.TextMapPropagator;
import java.util.Map;

// OBS-who; OBS-trace-through. Provides no-op spans when the agent is absent.
public final class Telemetry {
    private static final TextMapSetter<Map<String, String>> SETTER = Map::put;
    private static final TextMapGetter<Map<String, String>> GETTER = new TextMapGetter<>() {
        @Override
        @SuppressWarnings("deprecation")
        public Iterable<String> keys(Map<String, String> carrier) {
            return carrier.keySet();
        }

        @Override
        public String get(Map<String, String> carrier, String key) {
            return carrier.get(key);
        }
    };

    private Telemetry() { }

    public static String traceParent() {
        return traceParent(Context.current());
    }

    public static String traceParent(Span span) {
        SpanContext context = span.getSpanContext();
        if (!context.isValid()) return null;
        return "00-" + context.getTraceId() + "-" + context.getSpanId() + "-"
                + (context.getTraceFlags().isSampled() ? "01" : "00");
    }

    private static String traceParent(Context context) {
        Map<String, String> carrier = new java.util.HashMap<>();
        GlobalOpenTelemetry.getPropagators().getTextMapPropagator()
                .inject(context, carrier, SETTER);
        return carrier.get("traceparent");
    }

    public static Span startRun(Tracer tracer, String runId, String kind) {
        return tracer.spanBuilder("plugin run")
                .setNoParent()
                .startSpan()
                .setAttribute("vera.run.id", runId)
                .setAttribute("vera.run.kind", kind);
    }

    public static Span startRunBatch(Tracer tracer, String runId, String kind, int size,
            TextMapPropagator propagator, String runTraceParent) {
        var builder = tracer.spanBuilder("plugin run batch").setNoParent();
        if (runTraceParent != null) {
            Context runContext = propagator.extract(Context.root(), Map.of("traceparent", runTraceParent), GETTER);
            SpanContext runSpan = Span.fromContext(runContext).getSpanContext();
            if (runSpan.isValid()) builder.addLink(runSpan);
        }
        return builder.startSpan()
                .setAttribute("vera.run.id", runId)
                .setAttribute("vera.run.kind", kind)
                .setAttribute("vera.run.batch.size", size);
    }

    public static void setAct(Span span, String act, String userId, boolean reader) {
        span.setAttribute("vera.act", act);
        if (!reader) {
            span.setAttribute("vera.user.id", userId);
        }
    }

    public static Span startPlugin(Tracer tracer, String instanceId, String pluginKind) {
        Span span = tracer.spanBuilder("plugin " + pluginKind).startSpan();
        span.setAttribute("vera.plugin.instance", instanceId);
        return span;
    }

    public static void finishPlugin(Span span, String outcome) {
        span.setAttribute("vera.plugin.outcome", outcome);
        span.end();
    }

    public static Span startJob(String kind, String traceParent) {
        return startJob(GlobalOpenTelemetry.getTracer("vera-backend"),
                GlobalOpenTelemetry.getPropagators().getTextMapPropagator(), kind, traceParent);
    }

    public static Span startJob(Tracer tracer, TextMapPropagator propagator, String kind, String traceParent) {
        Context parent = traceParent == null ? Context.current()
                : propagator.extract(Context.root(), Map.of("traceparent", traceParent), GETTER);
        return tracer
                .spanBuilder("job " + kind)
                .setParent(parent)
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan()
                .setAttribute("vera.job.kind", kind);
    }

    public static Span startAuditBatch() {
        return GlobalOpenTelemetry.getTracer("vera-backend").spanBuilder("audit batch").startSpan();
    }

    public static void finish(Span span, Throwable failure) {
        span.setAttribute("vera.job.outcome", failure == null ? "done" : "failed");
        if (failure != null) {
            span.setStatus(StatusCode.ERROR);
        }
        span.end();
    }

    public static void finishAuditBatch(Span span, Throwable failure) {
        if (failure != null) span.setStatus(StatusCode.ERROR);
        span.end();
    }
}

import { context, propagation, SpanKind, trace } from "@opentelemetry/api";
import { SamplingDecision } from "@opentelemetry/sdk-trace";
import { afterEach, describe, expect, it, vi } from "vitest";
import { registerTraceContextPropagation } from "./otel";
import { telemetrySampler } from "./sampler";
import {
  recordAct,
  recordError,
  recordPageView,
  runtimeEndpoint,
  setTelemetryUser,
  startTelemetry,
} from "./telemetry";

describe("runtime telemetry endpoint", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  function serve(response: Response | Error) {
    vi.stubGlobal(
      "fetch",
      vi.fn(() =>
        response instanceof Error ? Promise.reject(response) : Promise.resolve(response),
      ),
    );
  }

  it("resolves the served endpoint against the page's origin", async () => {
    serve(Response.json({ endpoint: "/otel", sampleRatio: 0.25 }));
    expect(await runtimeEndpoint("/telemetry.json")).toBe(`${window.location.origin}/otel`);
  });

  it("is none when the server names none", async () => {
    serve(Response.json({ endpoint: null }));
    expect(await runtimeEndpoint("/telemetry.json")).toBeUndefined();
  });

  it("is none when the config is missing, malformed or unreachable", async () => {
    serve(new Response("not found", { status: 404 }));
    expect(await runtimeEndpoint("/telemetry.json")).toBeUndefined();
    serve(new Response("<html>", { status: 200 }));
    expect(await runtimeEndpoint("/telemetry.json")).toBeUndefined();
    serve(new Error("offline"));
    expect(await runtimeEndpoint("/telemetry.json")).toBeUndefined();
  });

  it("asks nothing without a config address", async () => {
    const fetch = vi.fn();
    vi.stubGlobal("fetch", fetch);
    expect(await runtimeEndpoint(undefined)).toBeUndefined();
    expect(fetch).not.toHaveBeenCalled();
  });
});

describe("telemetry facade", () => {
  it("is safe without a configured endpoint", async () => {
    await startTelemetry();
    setTelemetryUser("user");
    expect(() => {
      recordPageView("/documents");
      recordAct("ACT-approve", "done");
      recordError(null, new Error("failure"));
    }).not.toThrow();
  });

  it("does nothing for an act before start", () => {
    expect(() => recordAct("ACT-approve", "refused", 409)).not.toThrow();
  });
});

describe("telemetry sampler", () => {
  it.each(["page view", "act", "error", "web vital"])("always samples %s", (name) => {
    const result = telemetrySampler(0).shouldSample(
      context.active(),
      "11111111111111111111111111111111",
      name,
      SpanKind.INTERNAL,
      {},
      [],
    );
    expect(result.decision).toBe(SamplingDecision.RECORD_AND_SAMPLED);
  });

  it("samples fetch spans by the configured trace ratio", () => {
    const sampler = telemetrySampler(1);
    expect(
      sampler.shouldSample(
        context.active(),
        "11111111111111111111111111111111",
        "HTTP GET",
        SpanKind.CLIENT,
        {},
        [],
      ).decision,
    ).toBe(SamplingDecision.RECORD_AND_SAMPLED);
    const never = telemetrySampler(0);
    expect(
      never.shouldSample(
        context.active(),
        "11111111111111111111111111111111",
        "HTTP GET",
        SpanKind.CLIENT,
        {},
        [],
      ).decision,
    ).toBe(SamplingDecision.NOT_RECORD);
  });
});

describe("trace propagation", () => {
  it("injects a sampled W3C traceparent", () => {
    registerTraceContextPropagation();
    const carrier: Record<string, string> = {};
    const spanContext = {
      traceId: "11111111111111111111111111111111",
      spanId: "2222222222222222",
      traceFlags: 1,
      isRemote: false,
    };
    propagation.inject(trace.setSpanContext(context.active(), spanContext), carrier);
    expect(carrier.traceparent).toBe("00-11111111111111111111111111111111-2222222222222222-01");
  });
});

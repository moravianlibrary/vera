import { afterEach, describe, expect, it, vi } from "vitest";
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
    serve(Response.json({ endpoint: "/otel" }));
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

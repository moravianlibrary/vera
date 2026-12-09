// A safe facade for client telemetry; callers can use it before the optional SDK loads.

import type { Tracer } from "@opentelemetry/api";
import { z } from "zod";
import { env } from "@/config/env";

let tracer: Tracer | null = null;
let userId: string | null = null;

const runtimeConfigSchema = z.object({
  endpoint: z.string().nullable(),
  sampleRatio: z.number().min(0).max(1).default(0.1),
});
let sampleRatio = 0.1;

export async function startTelemetry(): Promise<void> {
  if (tracer !== null) return;
  const endpoint = env.VITE_OTEL_ENDPOINT ?? (await runtimeEndpoint(env.VITE_OTEL_CONFIG));
  if (endpoint === undefined) return;
  const otel = await import("./otel");
  tracer = otel.setUp(endpoint, env.VITE_OTEL_KEY, sampleRatio);
}

// The served config names the endpoint, or null; a missing or unreadable config means none.
export async function runtimeEndpoint(configUrl: string | undefined): Promise<string | undefined> {
  if (configUrl === undefined) return undefined;
  try {
    const response = await fetch(configUrl, { headers: { accept: "application/json" } });
    if (!response.ok) return undefined;
    const { endpoint, sampleRatio: ratio } = runtimeConfigSchema.parse(await response.json());
    sampleRatio = ratio;
    return endpoint === null ? undefined : new URL(endpoint, window.location.origin).href;
  } catch {
    return undefined;
  }
}

export function setTelemetryUser(id: string | null): void {
  userId = id;
}

function record(
  name: string,
  attributes: Record<string, string | number | boolean | undefined>,
): void {
  if (tracer === null) return;
  const span = tracer.startSpan(name);
  for (const [key, value] of Object.entries(attributes)) {
    if (value !== undefined) span.setAttribute(key, value);
  }
  if (userId !== null) span.setAttribute("enduser.id", userId);
  span.end();
}

export function recordPageView(routeTemplate: string): void {
  record("page view", {
    "vera.route": routeTemplate,
    "vera.tier": document.documentElement.dataset.tier,
  });
}

export function recordAct(act: string, outcome: "done" | "refused", status?: number): void {
  record("act", {
    "vera.act": act,
    "vera.outcome": outcome,
    "http.response.status_code": status,
  });
}

export function recordError(reference: string | null, error: unknown): void {
  const exceptionType = error instanceof Error ? error.name : typeof error;
  const exceptionMessage = error instanceof Error ? error.message : String(error);
  record("error", {
    ...(reference === null ? {} : { "vera.crash.reference": reference }),
    "exception.type": exceptionType,
    "exception.message": exceptionMessage.slice(0, 300),
  });
}

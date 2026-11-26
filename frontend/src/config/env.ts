// Browser configuration, parsed once from Vite's public environment. Never holds secrets.

import { z } from "zod";

// Emulated identities for the mock API; `make frontend-user` switches between them.
export const mockUserProfiles = [
  "admin",
  "curator",
  "digitization",
  "staff",
  "reader",
  "no-access",
  "project-user",
] as const;
export type MockUserProfile = (typeof mockUserProfiles)[number];

// What the mock does wrong on purpose, to see the error pages and states.
export const mockFaults = ["none", "unavailable", "data", "slow"] as const;
export type MockFault = (typeof mockFaults)[number];

const envSchema = z.object({
  VITE_API_BASE_URL: z.string().default("/api"),
  VITE_API_MODE: z.enum(["mock", "live"]).default("mock"),
  VITE_DEFAULT_LOCALE: z.string().default("cs"),
  VITE_MOCK_USER: z.enum(mockUserProfiles).default("curator"),
  VITE_MOCK_FAULT: z.enum(mockFaults).default("none"),
  VITE_MOCK_SEED: z.enum(["fixtures", "volume"]).default("fixtures"),
  // OBS-pipeline: where the client sends its telemetry (an OTLP/HTTP base URL, such as
  // http://localhost:4318), and the collector's ingestion key. Without an endpoint, nothing loads.
  VITE_OTEL_ENDPOINT: z.preprocess(
    (value) => (value === "" ? undefined : value),
    z.string().url().optional(),
  ),
  VITE_OTEL_KEY: z.preprocess((value) => (value === "" ? undefined : value), z.string().optional()),
  // Where the endpoint is read when the page loads instead (the image's /telemetry.json), so one
  // build serves every installation. VITE_OTEL_ENDPOINT wins when both are set.
  VITE_OTEL_CONFIG: z.preprocess(
    (value) => (value === "" ? undefined : value),
    z.string().optional(),
  ),
  // How many times the mock repeats its fixture documents, to try lists at volume.
  VITE_MOCK_DOCUMENT_COPIES: z.coerce.number().int().min(1).max(500).default(1),
});

export const env = envSchema.parse(import.meta.env);

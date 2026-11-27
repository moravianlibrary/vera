// PLG-api-kinds and PLG-api-outcome: every operation has a parseable example and a closed refusal list.
import { describe, expect, it } from "bun:test";
import * as api from "./plugin-api";
import { pluginRefusalSchemas, pluginRefusedSchemas } from "./plugin-api/outcome";

const record = {
  id: "00000009-0000-7000-8000-000000000001",
  catalogId: "c1",
  unit: null,
  title: "Title",
  type: "Monograph",
  shelfMark: null,
  pageSources: [],
  registryRecords: [],
  properties: [],
};
const iteration = {
  id: "00000007-0000-7000-8000-000000000001",
  documentId: "00000009-0000-7000-8000-000000000001",
  attempt: 1,
  requestId: "00000006-0000-7000-8000-000000000001",
  categoryId: "00000005-0000-7000-8000-000000000001",
  priority: "Normal",
  projectId: null,
  progress: "Enqueued",
  listId: null,
  formerListName: null,
  restriction: null,
  restrictionOverride: null,
  cancellation: null,
  defects: [],
  verdicts: [],
  ingestFailure: null,
  digitizedAt: null,
  links: [],
  scanDpi: null,
  properties: [],
};
const request = {
  id: "00000008-0000-7000-8000-000000000001",
  number: "R-1",
  documentId: "00000009-0000-7000-8000-000000000001",
  requesterId: "00000001-0000-7000-8000-000000000001",
  at: "2026-01-01T00:00:00Z",
  reason: null,
  batchId: "00000010-0000-7000-8000-000000000001",
  projectId: null,
  projectName: null,
  existingCopies: [],
  checkedAt: null,
  decision: "Pending",
  isAfterProjectApproval: false,
};
const intention = {
  id: "00000011-0000-7000-8000-000000000001",
  name: "All",
  description: "",
  funding: { kind: "any" },
  projectId: null,
  scopeCategoryId: null,
  distributionId: null,
  targetPages: null,
  countsFrom: "2026-01-01",
  endsOn: null,
  isOverall: true,
  templateId: null,
  archived: null,
};
const examples: [string, unknown, unknown][] = [
  ["begin", { returnTo: "/" }, { redirect: null }],
  [
    "complete",
    { username: "reader", password: "secret" },
    { externalId: "r1", email: null, emailVerified: false, name: "Reader", claims: [] },
  ],
  ["readBarcode", { photo: "base64" }, { value: null }],
  ["readPhoto", { photo: "base64" }, { seen: { en: "cover" }, values: [], candidates: [] }],
  [
    "entry",
    { parameters: {}, page: "https://portal.example/" },
    { item: null, unit: null, reason: null, origin: "https://portal.example/" },
  ],
  ["recognise", { value: "123" }, { recognised: true, normalForm: "123" }],
  ["harvest", { cursor: null }, { items: [], nextCursor: null }],
  [
    "read",
    { catalogId: "c1" },
    {
      catalogId: "c1",
      fields: {},
      units: null,
      issuanceType: "Monograph",
      readAt: "2026-01-01T00:00:00Z",
    },
  ],
  ["readLink", { pasted: "c1" }, { catalogId: "c1" }],
  ["search", { query: "title" }, { hits: [] }],
  ["changes", { cursor: null }, { catalogIds: [], nextCursor: null }],
  ["sync", { cursor: null }, { keep: [], drop: [], nextCursor: null, hasMore: false }],
  ["values", { record, iteration }, { values: [] }],
  ["lookup", { record, identifiers: [] }, { records: [] }],
  ["validationCheck", { record, properties: [] }, { defects: [] }],
  ["restrictionCheck", { record, properties: [] }, { findings: [] }],
  ["place", { request, document: record, custodyId: null }, { custodies: [] }],
  ["suggest", { request, document: record }, null],
  [
    "generate",
    {
      intention,
      hasMix: true,
      leaves: [
        {
          id: "00000005-0000-7000-8000-000000000001",
          name: "Category",
          parentId: null,
          topCategoryId: "00000005-0000-7000-8000-000000000001",
          share: 100,
          nodeId: null,
        },
      ],
      nodes: [{ id: "00000005-0000-7000-8000-000000000001", share: 100 }],
      pool: [{ iteration, pages: 1, askedAt: "2026-01-01T00:00:00Z" }],
      members: [],
      pages: 1,
      topCategoryIds: [],
      allocation: null,
    },
    {
      picks: [{ iterationId: "00000007-0000-7000-8000-000000000001", why: { en: "Fits." } }],
      spreadCount: 0,
      shortfalls: [],
    },
  ],
  ["canonical", { pasted: "pid" }, { url: "https://example.org/item", location: "record" }],
  ["detect", { iterations: [] }, { links: [] }],
  [
    "handOff",
    { recipients: ["a@example.org"], subject: "s", text: "t" },
    { address: null, sent: false },
  ],
  ["send", { recipient: "a@example.org", payload: {} }, { sent: true }],
  ["test", { recipient: "a@example.org" }, { sent: true, elapsedMs: 1 }],
];

describe("plugin API types", () => {
  it("parses example inputs and answers for every operation", () => {
    for (const [operation, input, answer] of examples) {
      const inputSchema = (
        api as unknown as Record<string, { safeParse(value: unknown): unknown }>
      )[
        `${operation === "validationCheck" ? "validationCheck" : operation === "restrictionCheck" ? "restrictionCheck" : operation}InputSchema`
      ];
      const answerSchema = (
        api as unknown as Record<string, { safeParse(value: unknown): unknown }>
      )[
        `${operation === "validationCheck" ? "validationCheck" : operation === "restrictionCheck" ? "restrictionCheck" : operation}AnswerSchema`
      ];
      expect(inputSchema?.safeParse(input), operation).toHaveProperty("success", true);
      expect(answerSchema?.safeParse(answer), operation).toHaveProperty("success", true);
    }
  });

  it("rejects refusal codes outside each kind's closed list", () => {
    for (const [kind, schema] of Object.entries(pluginRefusalSchemas)) {
      expect(schema.safeParse("not_a_refusal"), kind).toHaveProperty("success", false);
      expect(
        (pluginRefusedSchemas as Record<string, { safeParse(value: unknown): unknown }>)[
          kind
        ]?.safeParse({
          kind: "refused",
          pluginKind: kind,
          code: "not_a_refusal",
          message: "No",
        }),
        kind,
      ).toHaveProperty("success", false);
    }
  });
});

import { describe, expect, test } from "bun:test";
import type { Document, Request } from "@vera/domain/entities";
import type { RecordStore } from "@vera/domain/store";
import { custodyImpactOf, custodyRecordOf, openProposalCountsByCustody } from "./custodies";
import type { RequestPlugins } from "./requests";

const document = (id: string): Document => ({
  id,
  catalogId: id,
  unit: null,
  title: id,
  type: "Monograph",
  shelfMark: null,
  pageSources: [],
  registryRecords: [],
  properties: [],
});
const request = (id: string, documentId: string): Request => ({
  id,
  number: "1",
  documentId,
  requesterId: "00000001-0000-7000-8000-000000000001",
  at: "2026-01-01T00:00:00Z",
  reason: null,
  batchId: "b1",
  projectId: null,
  existingCopies: [],
  checkedAt: "2026-01-01T00:00:00Z",
  decision: "Pending",
  isAfterProjectApproval: false,
});
const store: RecordStore = {
  today: new Date("2026-01-01"),
  catalogPropertyKeys: new Set(),
  users: [],
  roles: [],
  groups: [],
  categories: [],
  projects: [],
  batches: [],
  requestCustodies: [
    {
      id: "00000005-0000-7000-8000-000000000001",
      name: "One",
      names: { en: "One" },
      descriptions: {},
      isFallback: false,
      memberIds: [],
      groupIds: [],
    },
    {
      id: "00000005-0000-7000-8000-000000000002",
      name: "Two",
      names: { en: "Two" },
      descriptions: {},
      isFallback: false,
      memberIds: [],
      groupIds: [],
    },
    {
      id: "fallback",
      name: "Fallback",
      names: { en: "Fallback" },
      descriptions: {},
      isFallback: true,
      memberIds: [],
      groupIds: [],
    },
  ],
  documents: [
    document("00000009-0000-7000-8000-000000000001"),
    document("00000009-0000-7000-8000-000000000002"),
    document("00000009-0000-7000-8000-000000000003"),
  ],
  iterations: [],
  requests: [
    request("r1", "00000009-0000-7000-8000-000000000001"),
    request("r2", "00000009-0000-7000-8000-000000000002"),
    request("r3", "00000009-0000-7000-8000-000000000003"),
  ],
  statusLog: [],
  propertyDefinitions: [],
};
const plugins: RequestPlugins = {
  placementsOf: (ask) =>
    ask.id === "r1"
      ? ["00000005-0000-7000-8000-000000000001", "00000005-0000-7000-8000-000000000002"]
      : ask.id === "r2"
        ? ["00000005-0000-7000-8000-000000000001"]
        : [],
  suggestionFor: () => null,
};

describe("custody queries", () => {
  test("counts open proposals, reports placement rules and counts only exclusive fallback moves", () => {
    const counts = openProposalCountsByCustody(store, plugins);
    expect(counts).toEqual(
      new Map([
        ["00000005-0000-7000-8000-000000000001", 2],
        ["00000005-0000-7000-8000-000000000002", 1],
        ["fallback", 1],
      ]),
    );
    const fallback = store.requestCustodies.find((custody) => custody.isFallback);
    expect(
      fallback &&
        custodyRecordOf(fallback, counts, [{ instanceId: "plugin-3", custodyId: "fallback" }])
          .placedByIds,
    ).toEqual([]);
    expect(
      custodyImpactOf(store, plugins, "00000005-0000-7000-8000-000000000001", [
        { instanceId: "plugin-1", custodyId: "00000005-0000-7000-8000-000000000001" },
        { instanceId: "plugin-2", custodyId: "00000005-0000-7000-8000-000000000002" },
      ]),
    ).toEqual({ openCount: 2, toFallbackCount: 1, ruleIds: ["plugin-1"] });
    expect(custodyImpactOf(store, plugins, "fallback", [])).toEqual({
      openCount: 1,
      toFallbackCount: 1,
      ruleIds: [],
    });
  });
});

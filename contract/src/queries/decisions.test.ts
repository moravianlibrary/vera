import { describe, expect, test } from "bun:test";
import type { Document, Request, Session } from "@vera/domain/entities";
import type { RecordStore } from "@vera/domain/store";
import { planApproval, planBulkApproval, planDecline, planWithdrawal } from "./decisions";
import type { RequestPlugins } from "./requests";

const time = "2026-01-01T00:00:00.000Z";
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
const ask = (id: string, documentId: string, requesterId = "reader"): Request => ({
  id,
  number: "1",
  documentId,
  requesterId,
  at: time,
  reason: null,
  batchId: "b1",
  projectId: null,
  existingCopies: [],
  checkedAt: time,
  decision: "Pending",
  isAfterProjectApproval: false,
});
const session: Session = {
  user: { id: "reader", name: "Reader", kind: "person", email: null },
  roleIds: [],
  grants: [
    { permission: "request.read", scope: "any" },
    { permission: "request.decide", scope: "any" },
    { permission: "request.withdraw_own", scope: "any" },
  ],
  custodyCategoryIds: [],
  groupIds: [],
};
const plugins: RequestPlugins = {
  placementsOf: () => ["00000005-0000-7000-8000-000000000001"],
  suggestionFor: () => null,
};
const approval = { categoryId: "leaf", priority: "Normal", rescanNote: null } as const;
const bulk = { ...approval, excludedIds: ["00000009-0000-7000-8000-000000000002"] };
let sequence = 0;
const newId = () => {
  sequence += 1;
  return `00000000-0000-7000-8000-${String(sequence).padStart(12, "0")}`;
};

function store(
  requests: Request[] = [
    ask("r1", "00000009-0000-7000-8000-000000000001"),
    ask("r2", "00000009-0000-7000-8000-000000000001"),
  ],
  documentIds = ["00000009-0000-7000-8000-000000000001"],
): RecordStore {
  return {
    today: new Date(time),
    catalogPropertyKeys: new Set(),
    users: [],
    roles: [],
    groups: [],
    categories: [{ id: "leaf", name: "Leaf", parentId: null }],
    projects: [],
    batches: [{ id: "b1" }],
    requestCustodies: [
      {
        id: "00000005-0000-7000-8000-000000000001",
        name: "Custody",
        description: "",
        isFallback: false,
        memberIds: [],
        groupIds: [],
      },
    ],
    documents: documentIds.map(document),
    iterations: [],
    requests,
    statusLog: [],
    propertyDefinitions: [],
  } as unknown as RecordStore;
}

describe("decision plans", () => {
  test("approval plans one originating iteration and shared events for both asks", () => {
    const planned = planApproval(
      store(),
      plugins,
      session,
      "00000009-0000-7000-8000-000000000001",
      approval,
      new Date(time),
      newId,
    );
    expect("value" in planned).toBe(true);
    if (!("value" in planned)) return;
    const { writes } = planned.value;
    expect(writes.iterations).toHaveLength(1);
    expect(writes.iterations[0]?.requestId).toBe("r1");
    expect(
      writes.requests.map(
        (request) => request.decision === "Approved" && request.iteration?.relation,
      ),
    ).toEqual(["Originates", "Tracks"]);
    expect(writes.events.map((event) => event.code)).toEqual([
      "request.approved",
      "request.approved",
    ]);
    expect(new Set(writes.events.map((event) => event.correlationId)).size).toBe(1);
    expect(writes.events[0]?.data).toMatchObject({ batchSize: 2 });
    expect(writes.events[0]?.reason.internal).toBeNull();
  });

  test("approval records whether it kept the classifier suggestion, or none", () => {
    const suggestedPlugins: RequestPlugins = {
      ...plugins,
      suggestionFor: () => ({
        categoryId: "leaf",
        reason: { en: "Suggested", cs: "Navrženo" },
        classifier: { id: "cl1", name: "Classifier" },
      }),
    };
    const kept = planApproval(
      store([ask("r1", "00000009-0000-7000-8000-000000000001")]),
      suggestedPlugins,
      session,
      "00000009-0000-7000-8000-000000000001",
      approval,
      new Date(time),
      newId,
    );
    expect("value" in kept && kept.value.writes.events[0]?.data).toMatchObject({
      suggestion: {
        category: { id: "leaf", name: "Leaf" },
        classifier: { id: "cl1", name: "Classifier" },
        kept: true,
      },
    });
    const initial = store([ask("r1", "00000009-0000-7000-8000-000000000001")]);
    const other = {
      ...initial,
      categories: [...initial.categories, { id: "other", name: "Other", parentId: null }],
    } as RecordStore;
    const overruled = planApproval(
      other,
      suggestedPlugins,
      session,
      "00000009-0000-7000-8000-000000000001",
      { ...approval, categoryId: "other" },
      new Date(time),
      newId,
    );
    expect("value" in overruled && overruled.value.writes.events[0]?.data).toMatchObject({
      suggestion: { kept: false },
    });
    const absent = planApproval(
      store([ask("r1", "00000009-0000-7000-8000-000000000001")]),
      plugins,
      session,
      "00000009-0000-7000-8000-000000000001",
      approval,
      new Date(time),
      newId,
    );
    expect("value" in absent && absent.value.writes.events[0]?.data).toMatchObject({
      suggestion: null,
    });
  });

  test("approval refuses outside custody, decided rows, pending checks and missing rescan notes", () => {
    const outside: Session = {
      ...session,
      grants: [
        { permission: "request.read", scope: "any" },
        { permission: "request.decide", scope: "custody" },
      ],
    };
    const outsidePlugins: RequestPlugins = {
      ...plugins,
      placementsOf: () => ["00000005-0000-7000-8000-000000000002"],
    };
    expect(
      planApproval(
        store(),
        outsidePlugins,
        outside,
        "00000009-0000-7000-8000-000000000001",
        approval,
        new Date(time),
        newId,
      ),
    ).toMatchObject({ refusal: { status: 403, code: "proposal.outside_request_custody" } });
    const decided = store([
      {
        ...ask("r1", "00000009-0000-7000-8000-000000000001"),
        decision: "Denied",
        decline: { actorId: "reader", at: time, publicText: "No", internalText: null },
      } as Request,
    ]);
    expect(
      planApproval(
        decided,
        plugins,
        session,
        "00000009-0000-7000-8000-000000000001",
        approval,
        new Date(time),
        newId,
      ),
    ).toMatchObject({ refusal: { status: 409, code: "proposal.decided" } });
    const checking = store([
      { ...ask("r1", "00000009-0000-7000-8000-000000000001"), checkedAt: null },
    ]);
    expect(
      planApproval(
        checking,
        plugins,
        session,
        "00000009-0000-7000-8000-000000000001",
        approval,
        new Date(time),
        newId,
      ),
    ).toMatchObject({ refusal: { status: 409, code: "proposal.checks_pending" } });
    const rescan = store([
      {
        ...ask("r1", "00000009-0000-7000-8000-000000000001"),
        existingCopies: [
          {
            source: "A",
            state: "Digitized",
            link: null,
            iterationId: null,
            seenAt: time,
            foundAfterApproval: false,
          },
        ],
      },
    ]);
    expect(
      planApproval(
        rescan,
        plugins,
        session,
        "00000009-0000-7000-8000-000000000001",
        approval,
        new Date(time),
        newId,
      ),
    ).toMatchObject({ refusal: { status: 422, code: "proposal.rescan_reason_missing" } });
  });

  test("decline records exactly the two texts supplied by the decider", () => {
    const planned = planDecline(
      store(),
      plugins,
      session,
      "00000009-0000-7000-8000-000000000001",
      { publicText: "Public", internalText: "Internal" },
      new Date(time),
    );
    expect("value" in planned && planned.value.writes.events[0]?.reason).toEqual({
      public: "Public",
      internal: "Internal",
    });
  });

  test("withdrawal distinguishes another person's ask from the caller's pending ask", () => {
    expect(
      planWithdrawal(
        store([ask("r1", "00000009-0000-7000-8000-000000000001", "someone")]),
        session,
        "00000009-0000-7000-8000-000000000001",
        new Date(time),
      ),
    ).toMatchObject({ refusal: { status: 404, code: "request.not_asked" } });
    const planned = planWithdrawal(
      store([ask("r1", "00000009-0000-7000-8000-000000000001")]),
      session,
      "00000009-0000-7000-8000-000000000001",
      new Date(time),
    );
    expect("value" in planned && planned.value.writes.requests[0]?.decision).toBe("Withdrawn");
  });

  test("bulk approval plans eligible rows, skips an excluded row, and leaves the store unchanged", () => {
    const records = store(
      [
        ask("r1", "00000009-0000-7000-8000-000000000001"),
        ask("r2", "00000009-0000-7000-8000-000000000002"),
      ],
      ["00000009-0000-7000-8000-000000000001", "00000009-0000-7000-8000-000000000002"],
    );
    const before = structuredClone(records);
    const planned = planBulkApproval(records, plugins, session, "b1", bulk, new Date(time), newId);
    expect("value" in planned && planned.value.result.approvedCount).toBe(1);
    expect("value" in planned && planned.value.writes.iterations).toHaveLength(1);
    expect(records).toEqual(before);
  });
});

// Requests end to end against the mock server over HTTP: whose proposals each decider
// sees, one row and one decision per document, what a rescan, a decline and a bulk approve
// need, and what is refused. Decisions change the mock's state, so each test decides its own
// documents.

import type { RequestQuery } from "@vera/contract/requests";
import {
  isSameRequestQuery,
  maximumRequestSliceSize,
  parseRequestSearchParams,
  parseRequestSort,
  toRequestSearchParams,
  writeRequestSort,
} from "@vera/contract/requests";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { findDocument } from "@/api/documents";
import { ApiError } from "@/api/http";
import {
  approveProposal,
  bulkApproveProposals,
  declineProposal,
  findRequest,
  listRequests,
  withdrawAsk,
} from "@/api/requests";
import type { MockUserProfile } from "@/config/env";
import { database } from "@/mocks/database";
import { documents } from "@/mocks/fixtures/documents";
import { requests } from "@/mocks/fixtures/requests";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function signInAs(profile: MockUserProfile): void {
  server.use(...createHandlers(profile));
}

async function statusOf(call: Promise<unknown>): Promise<number | null> {
  try {
    await call;
    return null;
  } catch (error) {
    return error instanceof ApiError ? error.status : null;
  }
}

// A harvest of `size` open proposals in a batch of its own, each a copy of D25's ask, which its
// custody placement follows.
function harvest(batchId: string, size: number): void {
  // The fixtures as they were, before any test decided them.
  const document = documents.find(({ id }) => id === "00000016-0000-7000-8000-000000000025");
  const ask = requests.find(({ id }) => id === "00000017-0000-7000-8000-000000000028");
  if (document === undefined || ask === undefined) {
    throw new Error("D25 and its ask R28 are fixtures");
  }

  database.batches.push({
    id: batchId,
    number: "B-1",
    name: "ISSN harvest",
    submittedBy: "00000002-0000-7000-8000-000000000002",
    submittedAt: "2026-06-25T06:00:00Z",
  });
  for (let index = 1; index <= size; index += 1) {
    const suffix = String(9000 + index).padStart(12, "0");
    const documentId = `00000016-0000-7000-8000-${suffix}`;
    database.documents.push({ ...document, id: documentId });
    database.requests.push({
      ...ask,
      id: `00000017-0000-7000-8000-${suffix}`,
      documentId,
      batchId,
    });
  }
}

async function documentIdsOf(query: RequestQuery = {}): Promise<string[]> {
  const page = await listRequests(query, { limit: 200 });
  return page.items.map((row) => row.record.document.id);
}

describe("the query", () => {
  it("writes every decision it names, and none for any", () => {
    expect(toRequestSearchParams({ decisions: ["Pending"] }).toString()).toBe("decision=Pending");
    expect(parseRequestSearchParams(new URLSearchParams("")).decisions).toBeUndefined();
    expect(
      isSameRequestQuery(
        { decisions: ["Withdrawn", "Denied"] },
        { decisions: ["Denied", "Withdrawn"] },
      ),
    ).toBe(true);
    expect(isSameRequestQuery({}, { decisions: ["Pending"] })).toBe(false);
  });

  it("writes the days asked as a range with either end open, and drops a malformed one", () => {
    expect(toRequestSearchParams({ asked: { from: "2026-06-01" } }).toString()).toBe(
      "asked=2026-06-01..",
    );
    expect(parseRequestSearchParams(new URLSearchParams("asked=..2026-06-21")).asked).toEqual({
      to: "2026-06-21",
    });
    expect(parseRequestSearchParams(new URLSearchParams("asked=2026-13-01..")).asked).toBe(
      undefined,
    );
  });
});

describe("listRequests", () => {
  it("filters requests by their batch source", async () => {
    signInAs("admin");
    const batchesBefore = [...database.batches];
    const documentsBefore = [...database.documents];
    const requestsBefore = [...database.requests];
    const sourceBatchId = "00000014-0000-7000-8000-000000000998";
    harvest(sourceBatchId, 1);
    database.batches = database.batches.map((batch) =>
      batch.id === sourceBatchId
        ? {
            ...batch,
            source: {
              instanceId: "00000010-0000-7000-8000-000000000043",
              name: "Tlačítko digitalizovat",
            },
          }
        : batch,
    );
    try {
      const all = await listRequests({}, { limit: 200 });
      const filtered = await listRequests(
        { sources: ["00000010-0000-7000-8000-000000000043"] },
        { limit: 200 },
      );
      expect(filtered.items.length).toBeGreaterThan(0);
      expect(filtered.items.length).toBeLessThan(all.items.length);
      expect(
        filtered.items.some(
          ({ record }) => record.document.id === "00000016-0000-7000-8000-000000009001",
        ),
      ).toBe(true);
      expect(
        toRequestSearchParams({ sources: ["00000010-0000-7000-8000-000000000043"] }).get("source"),
      ).toBe("00000010-0000-7000-8000-000000000043");
    } finally {
      database.batches = batchesBefore;
      database.documents = documentsBefore;
      database.requests = requestsBefore;
    }
  });

  it("shows an admin every open proposal, the fallback's included, one row per document", async () => {
    signInAs("admin");

    const page = await listRequests({ decisions: ["Pending"] }, { limit: 200 });
    const ids = page.items.map((row) => row.record.document.id);

    expect(ids).toContain("00000016-0000-7000-8000-000000000031");
    expect(ids.filter((id) => id === "00000016-0000-7000-8000-000000000020")).toHaveLength(1);
    expect(
      page.items.find((row) => row.record.document.id === "00000016-0000-7000-8000-000000000020")
        ?.record.requests,
    ).toHaveLength(4);
    expect(page.items.every((row) => row.decision === "Pending")).toBe(true);
  });

  it("shows a curator the requests in their request custody, and lets them decide those (VIEW-requests)", async () => {
    signInAs("curator");

    const page = await listRequests({}, { limit: 200 });
    const open = page.items.find((row) => row.decision === "Pending");

    expect(page.items.length).toBeGreaterThan(0);
    expect(
      page.items.every((row) => row.custodyIds.includes("00000004-0000-7000-8000-000000000001")),
    ).toBe(true);
    expect(page.items.map((row) => row.record.document.id)).not.toContain(
      "00000016-0000-7000-8000-000000000031",
    );
    expect(page.facets.custodyIds.map((facet) => facet.value)).not.toContain(
      "00000004-0000-7000-8000-000000000000",
    );
    expect(open && (await findRequest(open.record.document.id))?.canDecide).toBe(true);
  });

  it("shows every decision unfiltered, and only the open ones awaiting a decision", async () => {
    signInAs("admin");

    expect(await documentIdsOf()).toEqual(
      expect.arrayContaining([
        "00000016-0000-7000-8000-000000000020",
        "00000016-0000-7000-8000-000000000023",
        "00000016-0000-7000-8000-000000000024",
      ]),
    );
    expect(await documentIdsOf({ decisions: ["Pending"] })).not.toContain(
      "00000016-0000-7000-8000-000000000023",
    );
    expect(await documentIdsOf({ decisions: ["Denied"] })).toEqual([
      "00000016-0000-7000-8000-000000000023",
      "00000016-0000-7000-8000-000000000029",
    ]);
    expect(await documentIdsOf({ decisions: ["Withdrawn"] })).toEqual([
      "00000016-0000-7000-8000-000000000024",
    ]);
  });

  it("lists a row in the batch of its earliest ask, and says what a bulk approve would take", async () => {
    signInAs("admin");

    const page = await listRequests({}, { grouping: "batch", limit: 200 });
    const shelf = page.groups.find(
      (group) =>
        group.kind === "batch" && group.batch?.id === "00000014-0000-7000-8000-000000000143",
    );

    expect(shelf).toMatchObject({ elsewhereCount: 1, rescanCount: 1 });
    expect(shelf?.kind === "batch" && shelf.approvableCount).toBe(4);
  });

  it("opens each row on the first classifier's leaf, once the checks have answered", async () => {
    signInAs("admin");

    const regional = await findRequest("00000016-0000-7000-8000-000000000025");
    const national = await findRequest("00000016-0000-7000-8000-000000000020");

    expect(regional?.row.suggestion).toEqual({
      categoryId: "00000005-0000-7000-8000-000000000021",
      reason: { en: "Periodical, Moravian place of publication" },
      classifier: { id: "00000010-0000-7000-8000-000000000030", name: "Regional press" },
    });
    expect(national?.row.suggestion).toMatchObject({
      categoryId: "00000005-0000-7000-8000-000000000022",
      classifier: { name: "Material type" },
    });
    expect((await findRequest("00000016-0000-7000-8000-000000000022"))?.row.suggestion).toBeNull(); // a monograph: no rule
    expect((await findRequest("00000016-0000-7000-8000-000000000021"))?.row.suggestion).toBeNull(); // still being checked
  });

  it("counts what a batch's classifiers suggested over what a bulk approve takes", async () => {
    signInAs("admin");

    const page = await listRequests({}, { grouping: "batch", limit: 200 });
    const shelf = page.groups.find(
      (group) =>
        group.kind === "batch" && group.batch?.id === "00000014-0000-7000-8000-000000000143",
    );

    expect(shelf?.kind === "batch" && shelf.suggestedCounts.toSorted(byValue)).toEqual([
      { value: "00000005-0000-7000-8000-000000000021", count: 3 },
      { value: "00000005-0000-7000-8000-000000000022", count: 1 },
    ]);
  });

  it("keeps the documents any of whose asks was made within the days", async () => {
    signInAs("admin");

    const onTheDay = await documentIdsOf({ asked: { from: "2026-06-24", to: "2026-06-24" } });
    const before = await documentIdsOf({ asked: { to: "2026-06-21" } });

    expect(onTheDay).toEqual(
      expect.arrayContaining([
        "00000016-0000-7000-8000-000000000020",
        "00000016-0000-7000-8000-000000000025",
        "00000016-0000-7000-8000-000000000031",
      ]),
    ); // D20 also on 22 Jun
    expect(onTheDay).not.toContain("00000016-0000-7000-8000-000000000021");
    expect(before.toSorted()).toEqual([
      "00000016-0000-7000-8000-000000000021",
      "00000016-0000-7000-8000-000000000023",
      "00000016-0000-7000-8000-000000000024",
    ]);
  });

  it("refuses those without request.read (VIEW-requests)", async () => {
    signInAs("staff");

    expect(await statusOf(listRequests({}))).toBe(403);
  });
});

const byValue = (first: { value: string }, second: { value: string }) =>
  first.value.localeCompare(second.value);

// The approval entry belongs to each request.
function approvalEntryOf(documentId: string) {
  const request = database.requests.find((candidate) => candidate.documentId === documentId);
  const entry = database.statusLog.find(
    (entry) =>
      entry.subjectKind === "request" &&
      entry.subjectId === request?.id &&
      entry.code === "request.approved",
  );
  return entry;
}

describe("deciding", () => {
  it("approves every asker of a document at once, the oldest ask originating", async () => {
    signInAs("admin");

    const result = await approveProposal("00000016-0000-7000-8000-000000000020", {
      categoryId: "00000005-0000-7000-8000-000000000022",
      priority: "High",
      rescanNote: null,
    });
    const detail = await findDocument("00000016-0000-7000-8000-000000000020");
    const relations = detail?.record.requests.map(
      (request) => request.decision === "Approved" && request.iteration?.relation,
    );

    expect(result).toEqual({
      documentId: "00000016-0000-7000-8000-000000000020",
      decision: "Approved",
      askCount: 4,
    });
    expect(detail?.record.iterations).toHaveLength(1);
    expect(relations).toEqual(["Originates", "Tracks", "Tracks", "Tracks"]);
    expect(await findRequest("00000016-0000-7000-8000-000000000020")).toBeNull();
    expect(approvalEntryOf("00000016-0000-7000-8000-000000000020")?.reason.internal).toBeNull();
  });

  it("asks why a document with a copy is scanned again", async () => {
    signInAs("admin");
    const approval = {
      categoryId: "00000005-0000-7000-8000-000000000021",
      priority: "Normal",
      rescanNote: null,
    } as const;

    expect(await statusOf(approveProposal("00000016-0000-7000-8000-000000000030", approval))).toBe(
      422,
    );
    expect(
      await approveProposal("00000016-0000-7000-8000-000000000030", {
        ...approval,
        rescanNote: "The existing scan is 150 dpi.",
      }),
    ).toMatchObject({ decision: "Approved" });
    expect(approvalEntryOf("00000016-0000-7000-8000-000000000030")?.reason.internal).toBe(
      "The existing scan is 150 dpi.",
    );
  });

  it("waits for the checks, and approves only into a category with no subcategories", async () => {
    signInAs("admin");

    expect(
      await statusOf(
        approveProposal("00000016-0000-7000-8000-000000000021", {
          categoryId: "00000005-0000-7000-8000-000000000021",
          priority: "Normal",
          rescanNote: null,
        }),
      ),
    ).toBe(409);
    expect(
      await statusOf(
        approveProposal("00000016-0000-7000-8000-000000000032", {
          categoryId: "00000005-0000-7000-8000-000000000002",
          priority: "Normal",
          rescanNote: null,
        }),
      ),
    ).toBe(422);
  });

  it("declines with what every asker is told, never without it", async () => {
    signInAs("admin");

    expect(
      await statusOf(
        declineProposal("00000016-0000-7000-8000-000000000033", {
          publicText: " ",
          internalText: null,
        }),
      ),
    ).toBe(422);
    expect(
      await declineProposal("00000016-0000-7000-8000-000000000033", {
        publicText: "Already published by the publisher.",
        internalText: null,
      }),
    ).toMatchObject({ decision: "Denied", askCount: 1 });
    expect(await documentIdsOf({ decisions: ["Denied"] })).toContain(
      "00000016-0000-7000-8000-000000000033",
    );
  });

  it("bulk approves the batch but what was unticked, and leaves a rescan on its own", async () => {
    signInAs("admin");
    const classification = {
      categoryId: "00000005-0000-7000-8000-000000000022",
      priority: "Normal",
    } as const;

    const result = await bulkApproveProposals("00000014-0000-7000-8000-000000000143", {
      ...classification,
      excludedIds: ["00000016-0000-7000-8000-000000000026"],
    });
    const open = await documentIdsOf({
      batchIds: ["00000014-0000-7000-8000-000000000143"],
      decisions: ["Pending"],
    });

    expect(result).toEqual({ approvedCount: 2, rescanCount: 1, checkingCount: 0 });
    expect(open.toSorted()).toEqual([
      "00000016-0000-7000-8000-000000000026",
      "00000016-0000-7000-8000-000000000027",
    ]); // unticked, and the rescan
    expect(
      await bulkApproveProposals("00000014-0000-7000-8000-000000000143", {
        ...classification,
        excludedIds: [],
      }),
    ).toMatchObject({ approvedCount: 1 });
    expect(
      await statusOf(
        bulkApproveProposals("00000014-0000-7000-8000-000000000143", {
          ...classification,
          excludedIds: [],
        }),
      ),
    ).toBe(409);
  });

  it("approves a batch of any size, beyond what one slice lists", async () => {
    signInAs("admin");
    const harvestSize = maximumRequestSliceSize + 50;
    const harvestBatchId = "00000014-0000-7000-8000-000000000999";
    harvest(harvestBatchId, harvestSize);

    const result = await bulkApproveProposals(harvestBatchId, {
      categoryId: "00000005-0000-7000-8000-000000000022",
      priority: "Low",
      excludedIds: [],
    });

    expect(result.approvedCount).toBe(harvestSize);
    expect(await documentIdsOf({ batchIds: [harvestBatchId], decisions: ["Pending"] })).toEqual([]);
  });

  it("refuses an unknown batch", async () => {
    signInAs("admin");

    expect(
      await statusOf(
        bulkApproveProposals("00000014-0000-7000-8000-000000009999", {
          categoryId: "00000005-0000-7000-8000-000000000022",
          priority: "Low",
          excludedIds: [],
        }),
      ),
    ).toBe(404);
  });

  it("refuses a curator a proposal outside their request custody", async () => {
    signInAs("curator");

    expect(
      await statusOf(
        approveProposal("00000016-0000-7000-8000-000000000031", {
          categoryId: "00000005-0000-7000-8000-000000000004",
          priority: "Normal",
          rescanNote: null,
        }),
      ),
    ).toBe(403);
    expect(await findRequest("00000016-0000-7000-8000-000000000031")).toBeNull();
  });

  it("keeps classifier suggestions out of the approval reason", async () => {
    signInAs("admin");

    await approveProposal("00000016-0000-7000-8000-000000000032", {
      categoryId: "00000005-0000-7000-8000-000000000021",
      priority: "Normal",
      rescanNote: null,
    });

    expect(approvalEntryOf("00000016-0000-7000-8000-000000000032")?.reason.internal).toBeNull();
    expect(approvalEntryOf("00000016-0000-7000-8000-000000000028")?.reason.internal).toBeNull();
  });
});

describe("ACT-withdraw", () => {
  it("takes back the caller's own ask while it waits, once", async () => {
    signInAs("reader");

    const result = await withdrawAsk("00000016-0000-7000-8000-000000000021");
    const ask = database.requests.find(
      (request) => request.id === "00000017-0000-7000-8000-000000000019",
    );

    expect(result.requestId).toBe("00000017-0000-7000-8000-000000000019");
    expect(ask?.decision).toBe("Withdrawn");
    expect(await statusOf(withdrawAsk("00000016-0000-7000-8000-000000000021"))).toBe(409); // LC-REQ-final
  });

  it("leaves other people's asks alone", async () => {
    signInAs("reader");

    expect(await statusOf(withdrawAsk("00000016-0000-7000-8000-000000000022"))).toBe(404); // a1's
    expect(
      database.requests.find((request) => request.id === "00000017-0000-7000-8000-000000000020")
        ?.decision,
    ).toBe("Pending");
  });

  it("needs request.withdraw_own", async () => {
    signInAs("no-access");

    expect(await statusOf(withdrawAsk("00000016-0000-7000-8000-000000000030"))).toBe(403);
  });
});

describe("request sort choices", () => {
  it("round-trips a choice, drops unknown values and omits the default", () => {
    const params = new URLSearchParams();
    writeRequestSort(params, "oldest");
    expect(params.has("sort")).toBe(false);
    writeRequestSort(params, "newest");
    expect(parseRequestSort(params)).toBe("newest");
    expect(parseRequestSort(new URLSearchParams("sort=unknown"))).toBe("oldest");
  });

  it("orders the newest ask first and keeps pending rows first", async () => {
    signInAs("admin");
    const page = await listRequests({}, { sort: "newest" });
    const latestAt = (row: (typeof page.items)[number]) =>
      row.record.requests
        .map(({ at }) => at)
        .toSorted()
        .at(-1) ?? "";
    const pending = page.items.filter((row) => row.decision === "Pending");
    const decided = page.items.filter((row) => row.decision !== "Pending");
    const isNewestFirst = (rows: typeof page.items) => {
      const timestamps = rows.map(latestAt);
      return timestamps.every((timestamp, index) => {
        const previous = timestamps[index - 1];
        return index === 0 || (previous !== undefined && previous >= timestamp);
      });
    };
    expect(page.items.slice(0, pending.length)).toEqual(pending);
    expect(isNewestFirst(pending)).toBe(true);
    expect(isNewestFirst(decided)).toBe(true);
  });
});

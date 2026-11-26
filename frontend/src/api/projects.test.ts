// Projects end to end against the mock server over HTTP: who sees which project, the period from
// the dates, the target, planned, delivered and pace of its own intention, one project's
// proposals, lists and history, and its acts, which its intention follows. The acts change the
// mock's state, so each test takes its own project.

import type { IntentionIndex } from "@vera/contract/intentions";
import {
  isSameProjectQuery,
  parseProjectSearchParams,
  toProjectSearchParams,
} from "@vera/contract/projects";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { ApiError } from "@/api/http";
import { listIntentionIndex } from "@/api/intentions";
import {
  approveProject,
  createProject,
  deleteProject,
  findProject,
  listProjectIndex,
  previewDecision,
  previewProjectChange,
  rejectProject,
  saveProject,
  saveProjectMembers,
} from "@/api/projects";
import { listGroups } from "@/api/reference";
import { listRequests } from "@/api/requests";
import type { MockUserProfile } from "@/config/env";
import { createHandlers } from "@/mocks/handlers";
import { eventEntries } from "./event-entries-test";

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

function intentionRowOf(index: IntentionIndex, intentionId: string) {
  return index.rows.find((row) => row.intention.id === intentionId);
}

const draft = {
  name: "Kartografické sbírky",
  description: "Maps from the Brno collections.",
  startsOn: "2026-09-01",
  endsOn: "2027-08-31",
  targetPages: 1000,
};

describe("listProjectIndex", () => {
  it("round-trips its URL filters and treats reordered selections as one lens", () => {
    const query = {
      search: " Brno ",
      states: ["Proposed" as const, "Approved" as const],
      periods: ["Active" as const],
      paces: ["BehindPace" as const],
      dates: { from: "2026-01-01", to: "2026-12-31" },
      timeElapsed: { from: 25, to: 75 },
      delivered: { from: 1000 },
    };
    expect(parseProjectSearchParams(toProjectSearchParams(query))).toEqual({
      ...query,
      search: "Brno",
    });
    expect(
      isSameProjectQuery(
        { states: ["Proposed", "Approved"] },
        { states: ["Approved", "Proposed"] },
      ),
    ).toBe(true);
    expect(
      parseProjectSearchParams(new URLSearchParams("state=Unknown,Rejected&dates=bad&elapsed=abc")),
    ).toMatchObject({
      states: ["Rejected"],
      dates: undefined,
      timeElapsed: undefined,
    });
  });

  it("searches name and description and filters by both enums", async () => {
    signInAs("curator");
    expect(
      (await listProjectIndex({ search: "ministry" })).rows.map((row) => row.project.id),
    ).toEqual(["00000006-0000-7000-8000-000000000002"]);
    expect((await listProjectIndex({ search: "VISK" })).rows.length).toBeGreaterThan(1);
    const active = await listProjectIndex({ states: ["Approved"], periods: ["Active"] });
    expect(active.rows.length).toBeGreaterThan(0);
    expect(
      active.rows.every((row) => row.project.state === "Approved" && row.period === "Active"),
    ).toBe(true);
    expect(active.facets.states).toEqual(
      (await listProjectIndex({ periods: ["Active"] })).facets.states,
    );
    expect(active.facets.periods).toEqual(
      (await listProjectIndex({ states: ["Approved"] })).facets.periods,
    );
  });

  it("matches overlapping project dates, whole elapsed percentages, delivered pages and behind pace", async () => {
    signInAs("curator");
    const dates = await listProjectIndex({ dates: { from: "2027-07-01", to: "2027-07-31" } });
    expect(
      dates.rows.every(
        (row) => row.project.startsOn <= "2027-07-31" && row.project.endsOn >= "2027-07-01",
      ),
    ).toBe(true);
    expect((await listProjectIndex({ dates: { from: "2035-01-01" } })).total).toBe(0);
    const elapsed = await listProjectIndex({ timeElapsed: { to: 49 } });
    expect(elapsed.rows.every((row) => Math.round(row.timeElapsed * 100) <= 49)).toBe(true);
    const delivered = await listProjectIndex({ delivered: { from: 1 } });
    expect(delivered.rows.every((row) => row.deliveredPages > 0)).toBe(true);
    const behind = await listProjectIndex({ paces: ["BehindPace"] });
    expect(behind.rows.every((row) => row.verdict === "behindPace")).toBe(true);
    const onTrack = await listProjectIndex({ paces: ["OnTrack"] });
    expect(onTrack.rows.every((row) => row.verdict === "onPace")).toBe(true);
    const either = await listProjectIndex({ paces: ["BehindPace", "OnTrack"] });
    expect(either.total).toBe(behind.total + onTrack.total);
    expect(behind.facets.paces).toEqual((await listProjectIndex()).facets.paces);
  });
  it("is refused to a reader, who holds no project grant", async () => {
    signInAs("reader");

    expect(await statusOf(listProjectIndex())).toBe(403);
  });

  it("refuses staff and gives a decider every project", async () => {
    signInAs("staff");
    expect(await statusOf(listProjectIndex())).toBe(403);
    signInAs("curator");
    const curator = await listProjectIndex();

    expect(curator.rows).toHaveLength(9);
  });

  it("works out the period from the dates, and pace only for an approved, started one", async () => {
    signInAs("digitization");
    const { rows } = await listProjectIndex();
    const rowOf = (projectId: string) => rows.find((row) => row.project.id === projectId);

    expect(rowOf("00000006-0000-7000-8000-000000000001")).toMatchObject({
      period: "Active",
      verdict: expect.any(String),
    });
    expect(rowOf("00000006-0000-7000-8000-000000000001")?.evenPace).toBeCloseTo(
      rowOf("00000006-0000-7000-8000-000000000001")?.timeElapsed ?? -1,
    );
    expect(rowOf("00000006-0000-7000-8000-000000000004")).toMatchObject({
      period: "Upcoming",
      verdict: null,
      evenPace: null,
    });
    expect(rowOf("00000006-0000-7000-8000-000000000005")).toMatchObject({
      period: "Ended",
      timeElapsed: 1,
      evenPace: null,
    });
    expect(rowOf("00000006-0000-7000-8000-000000000005")?.verdict).toMatch(/targetMet|short/);
  });

  it("counts delivered as a part of planned, and the pending documents a decision acts on", async () => {
    signInAs("digitization");
    const { rows } = await listProjectIndex();

    for (const row of rows) {
      expect(row.deliveredPages).toBeLessThanOrEqual(row.plannedPages);
    }

    expect(
      rows.find((row) => row.project.id === "00000006-0000-7000-8000-000000000008"),
    ).toMatchObject({
      pending: { documentCount: 2, withCopyCount: 1 },
      proposalCount: 3,
    });
    expect(
      rows.find((row) => row.project.id === "00000006-0000-7000-8000-000000000001")?.memberGroups,
    ).toEqual([
      { id: "00000003-0000-7000-8000-000000000002", name: "Digitization Office", peopleCount: 2 },
    ]);
  });
});

describe("findProject", () => {
  it("reads its target, planned, delivered and pace from its own intention", async () => {
    signInAs("digitization");
    const { rows } = await listProjectIndex();
    const intentions = await listIntentionIndex();
    const visk = rows.find((row) => row.project.id === "00000006-0000-7000-8000-000000000002");
    const viskIntention = intentionRowOf(intentions, "00000007-0000-7000-8000-000000000002");

    expect(visk?.intention).toEqual({
      id: "00000007-0000-7000-8000-000000000002",
      targetPages: 3000,
    });
    expect(viskIntention?.intention).toMatchObject({
      name: "VISK 7 / 2026",
      projectId: "00000006-0000-7000-8000-000000000002",
      countsFrom: "2026-01-01",
      endsOn: "2026-12-31",
    });
    expect(visk).toMatchObject({
      plannedPages: viskIntention?.plannedPages,
      deliveredPages: viskIntention?.deliveredPages,
      verdict: viskIntention?.verdict,
    });
    // Another intention counting the same funding is a measure beside it, not its own.
    expect(
      rows.find((row) => row.project.id === "00000006-0000-7000-8000-000000000003")?.intention.id,
    ).toBe("00000007-0000-7000-8000-000000000013");
  });

  it("gives one row per proposed document, the lists carrying its items and its history", async () => {
    signInAs("digitization");
    const detail = await findProject("00000006-0000-7000-8000-000000000008");
    const p1 = await findProject("00000006-0000-7000-8000-000000000001");

    expect(detail?.proposals.map((proposal) => proposal.documentId).toSorted()).toEqual([
      "00000016-0000-7000-8000-000000000029",
      "00000016-0000-7000-8000-000000000030",
      "00000016-0000-7000-8000-000000000031",
    ]);
    expect(
      detail?.proposals.find(
        (proposal) => proposal.documentId === "00000016-0000-7000-8000-000000000030",
      )?.hasCopy,
    ).toBe(true);
    expect(p1?.lists.length).toBeGreaterThan(0);
    expect(p1?.funded.length).toBe(p1?.row.fundedCount);
    const times = p1?.log.map((entry) => entry.at) ?? [];
    expect(times).toEqual(times.toSorted().toReversed());
  });

  it("is null for a missing project", async () => {
    signInAs("curator");

    expect(await findProject("00000006-0000-7000-8000-000000000404")).toBeNull();
  });

  it("offers every group as a possible member", async () => {
    signInAs("digitization");

    expect((await listGroups()).map((group) => group.id)).toEqual([
      "00000003-0000-7000-8000-000000000001",
      "00000003-0000-7000-8000-000000000002",
      "00000003-0000-7000-8000-000000000003",
    ]);
  });
});

describe("starting and running a project", () => {
  it("starts Proposed, the creator its manager and only member, logged", async () => {
    signInAs("curator");
    const created = await createProject(draft);

    expect(created.row.project).toMatchObject({
      state: "Proposed",
      managerId: "00000001-0000-7000-8000-000000000008",
      memberIds: ["00000001-0000-7000-8000-000000000008"],
      memberGroupIds: [],
    });
    expect(eventEntries(created.log).map((entry) => entry.code)).toEqual(["project.created"]);
    expect(created.row.intention.targetPages).toBe(1000);
    // Listed on Intentions only once the project is decided.
    signInAs("digitization");
    expect(intentionRowOf(await listIntentionIndex(), created.row.intention.id)).toBeUndefined();
  });

  it("starts one without a target, whose intention then only counts output", async () => {
    signInAs("curator");
    const created = await createProject({ ...draft, name: "Bez cíle", targetPages: null });

    expect(created.row).toMatchObject({ intention: { targetPages: null }, verdict: null });
  });

  it("refuses an end before the start, and starting without project.create", async () => {
    signInAs("curator");
    expect(await statusOf(createProject({ ...draft, endsOn: "2026-01-01" }))).toBe(422);

    signInAs("staff");
    expect(await statusOf(createProject(draft))).toBe(403);
  });

  it("lets the manager edit what they manage, and nothing else", async () => {
    signInAs("curator");
    const created = await createProject(draft);
    const saved = await saveProject(created.row.project.id, {
      ...draft,
      name: "Brněnské kalendáře",
      endsOn: "2027-12-31",
    });

    expect(saved.row.project.endsOn).toBe("2027-12-31");
    // LOG-one-act-one-story: one save, one time, the entries in the order they were written.
    expect(
      eventEntries(saved.log)
        .slice(0, 2)
        .map((entry) => entry.code),
    ).toEqual(["project.dates_changed", "project.details_changed"]);
    expect(saved.log[1]?.at).toBe(saved.log[0]?.at);
    expect(await statusOf(saveProject("00000006-0000-7000-8000-000000000001", draft))).toBe(403);
  });

  it("says what new dates do to its intention's figures, then moves its window", async () => {
    signInAs("digitization");
    const p1 = {
      name: "NDK Periodika",
      description: "National Digital Library grant.",
      startsOn: "2026-07-01",
      endsOn: "2027-06-30",
      targetPages: 5000,
    };
    const before = (await listProjectIndex()).rows.find(
      (row) => row.project.id === "00000006-0000-7000-8000-000000000001",
    );
    const change = await previewProjectChange("00000006-0000-7000-8000-000000000001", p1);

    expect(change.plannedPages.before).toBe(before?.plannedPages);
    expect(change.plannedPages.after).toBeLessThan(change.plannedPages.before);

    const saved = await saveProject("00000006-0000-7000-8000-000000000001", p1);

    expect(saved.row).toMatchObject({
      intention: { id: "00000007-0000-7000-8000-000000000012", targetPages: 5000 },
      plannedPages: change.plannedPages.after,
    });
    expect(
      intentionRowOf(await listIntentionIndex(), "00000007-0000-7000-8000-000000000012")?.intention,
    ).toMatchObject({
      countsFrom: "2026-07-01",
      endsOn: "2027-06-30",
      targetPages: 5000,
    });
  });

  it("hands over the manager role; the old manager stays a member", async () => {
    signInAs("digitization");
    const created = await createProject(draft);
    const projectId = created.row.project.id;
    const saved = await saveProjectMembers(projectId, {
      managerId: "00000001-0000-7000-8000-000000000004",
      memberIds: ["00000001-0000-7000-8000-000000000002", "00000001-0000-7000-8000-000000000004"],
      memberGroupIds: ["00000003-0000-7000-8000-000000000003"],
    });

    expect(saved.row.project).toMatchObject({
      managerId: "00000001-0000-7000-8000-000000000004",
      memberIds: ["00000001-0000-7000-8000-000000000002", "00000001-0000-7000-8000-000000000004"],
    });
    expect(saved.row.memberGroups.map((group) => group.id)).toEqual([
      "00000003-0000-7000-8000-000000000003",
    ]);
    expect(eventEntries(saved.log).map((entry) => entry.code)).toContain("project.manager_changed");
    expect(
      await statusOf(
        saveProjectMembers(projectId, {
          managerId: "00000001-0000-7000-8000-000000000005",
          memberIds: ["00000001-0000-7000-8000-000000000004"],
          memberGroupIds: [],
        }),
      ),
    ).toBe(422);
  });

  it("deletes only a project nothing was proposed into", async () => {
    signInAs("digitization");
    const created = await createProject(draft);

    expect(await statusOf(deleteProject("00000006-0000-7000-8000-000000000008"))).toBe(409);
    expect(await statusOf(deleteProject(created.row.project.id))).toBeNull();
    expect(await findProject(created.row.project.id)).toBeNull();
    expect(intentionRowOf(await listIntentionIndex(), created.row.intention.id)).toBeUndefined();
  });
});

describe("deciding a project", () => {
  it("is refused without project.decide", async () => {
    signInAs("staff");

    expect(await statusOf(previewDecision("00000006-0000-7000-8000-000000000008"))).toBe(404);
    expect(
      await statusOf(approveProject("00000006-0000-7000-8000-000000000008", { priority: "High" })),
    ).toBe(404);
  });

  it("says what approving takes and skips, then approves at the priority it picks", async () => {
    signInAs("curator");
    const dryRun = await previewDecision("00000006-0000-7000-8000-000000000008");

    expect(dryRun.approves.map((document) => document.documentId)).toEqual([
      "00000016-0000-7000-8000-000000000031",
    ]);
    expect(dryRun.skips.map((document) => document.documentId)).toEqual([
      "00000016-0000-7000-8000-000000000030",
    ]);

    const approved = await approveProject("00000006-0000-7000-8000-000000000008", {
      priority: "High",
    });

    expect(approved.row.project).toMatchObject({ state: "Approved", priority: "High" });
    const r35 = approved.proposals.find(
      (row) => row.documentId === "00000016-0000-7000-8000-000000000031",
    );
    const r34 = approved.proposals.find(
      (row) => row.documentId === "00000016-0000-7000-8000-000000000030",
    );
    expect(r35).toMatchObject({ decision: "Pending" });
    signInAs("admin");
    const afterApproval = await listRequests({ afterProjectApproval: ["Yes"] }, { limit: 200 });
    expect(
      afterApproval.items.some(
        (row) => row.record.document.id === "00000016-0000-7000-8000-000000000031",
      ),
    ).toBe(true);
    expect(r34).toMatchObject({ decision: "Pending", hasCopy: true });
    const notAfterApproval = await listRequests({ afterProjectApproval: ["No"] }, { limit: 200 });
    expect(
      notAfterApproval.items.some(
        (row) => row.record.document.id === "00000016-0000-7000-8000-000000000030",
      ),
    ).toBe(true);
    expect(
      approved.funded.some((item) => item.document.id === "00000016-0000-7000-8000-000000000031"),
    ).toBe(false);
    expect(approved.log[0]).toMatchObject({ code: "project.approved" });
    expect(
      await statusOf(rejectProject("00000006-0000-7000-8000-000000000008", { reason: "Too late" })),
    ).toBe(409);
  });

  it("rejects with a reason, which is required", async () => {
    signInAs("curator");

    expect(
      await statusOf(rejectProject("00000006-0000-7000-8000-000000000004", { reason: " " })),
    ).toBe(422);

    const rejected = await rejectProject("00000006-0000-7000-8000-000000000004", {
      reason: "The call was not won.",
    });
    expect(rejected.row.project).toMatchObject({
      state: "Rejected",
      reason: "The call was not won.",
    });
    expect(rejected.row.verdict).toBeNull();
    signInAs("digitization");
    expect(
      intentionRowOf(await listIntentionIndex(), rejected.row.intention.id)?.intention.archived,
    ).not.toBeNull();
  });
});

// Schedules end to end against the mock server over HTTP: who sees them, each row's last and next
// run and its runs over the timeline's window, the repeats beside them, and making, editing,
// pausing, resuming, running and deleting one. The mock's clock stands still at the demo's moment,
// Thursday 2026-06-25 10:40. The acts change the mock's state, so they come last.

import type { ScheduleIndex } from "@vera/contract/schedules";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { ApiError } from "@/api/http";
import {
  createSchedule,
  deleteSchedule,
  listSchedules,
  pauseSchedule,
  resumeSchedule,
  runScheduleNow,
  saveSchedule,
} from "@/api/schedules";
import { listRuns } from "@/api/tasks";
import type { MockUserProfile } from "@/config/env";
import { i18n } from "@/i18n";
import { historicalRuns } from "@/mocks/fixtures/tasks";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function signInAs(profile: MockUserProfile): void {
  server.use(...createHandlers(profile));
}

async function refusalOf(
  call: Promise<unknown>,
): Promise<{ status: number; code?: string } | null> {
  try {
    await call;
    return null;
  } catch (error) {
    return error instanceof ApiError ? { status: error.status, code: error.problem?.code } : null;
  }
}

const rowOf = (index: ScheduleIndex, scheduleId: string) =>
  index.schedules.find((row) => row.id === scheduleId);

const draft = {
  names: { en: "RDCZ — nightly check" },
  cadence: { every: "day" as const, at: "03:30" },
  overlap: "wait" as const,
};

describe("listSchedules", () => {
  it("resolves schedule and repeat names in the request language", async () => {
    signInAs("admin");
    await i18n.changeLanguage("cs");
    try {
      const index = await listSchedules("day");
      expect(rowOf(index, "00000012-0000-7000-8000-000000000001")?.name).toBe(
        "MZK Aleph — synchronizace katalogu",
      );
      expect(rowOf(index, "00000008-0000-7000-8000-000000000001")?.name).toBe(
        "Měsíční výstup — next period",
      );
    } finally {
      await i18n.changeLanguage("en");
    }
  });

  it("is task.read's", async () => {
    signInAs("curator");

    expect(await refusalOf(listSchedules("day"))).toMatchObject({ status: 403 });
  });

  it("lists the plugin schedules, then the intention repeats", async () => {
    signInAs("admin");
    const index = await listSchedules("day");

    expect(index.schedules.map((row) => row.id)).toEqual([
      "00000012-0000-7000-8000-000000000001",
      "00000012-0000-7000-8000-000000000006",
      "00000012-0000-7000-8000-000000000007",
      "00000012-0000-7000-8000-000000000002",
      "00000012-0000-7000-8000-000000000003",
      "00000012-0000-7000-8000-000000000004",
      "00000012-0000-7000-8000-000000000005",
      "00000008-0000-7000-8000-000000000001",
    ]);
    expect(rowOf(index, "00000008-0000-7000-8000-000000000001")).toMatchObject({
      name: "Monthly output — next period",
      source: { kind: "repeat", templateId: "00000008-0000-7000-8000-000000000001" },
    });
    expect(new Date(rowOf(index, "00000008-0000-7000-8000-000000000001")?.nextAt ?? "")).toEqual(
      new Date(2026, 6, 1),
    );
    expect(index.runningCount).toBe(2);
  });

  it("gives each its last run, its next, and none while paused", async () => {
    signInAs("admin");
    const index = await listSchedules("day");

    expect(rowOf(index, "00000012-0000-7000-8000-000000000002")?.lastRun).toMatchObject({
      id: "00000013-0000-7000-8000-000000009916",
      state: "Running",
    });
    // Two runs by hand, and the generated history.
    const history = historicalRuns.filter(
      (run) => run.instanceId === "00000010-0000-7000-8000-000000000004",
    ).length;
    expect(rowOf(index, "00000012-0000-7000-8000-000000000002")?.runCount).toBe(2 + history);
    expect(new Date(rowOf(index, "00000012-0000-7000-8000-000000000001")?.nextAt ?? "")).toEqual(
      new Date(2026, 5, 25, 10, 45),
    );
    expect(rowOf(index, "00000012-0000-7000-8000-000000000007")).toMatchObject({
      nextAt: null,
      window: { runCount: 0 },
    });
    expect(rowOf(index, "00000012-0000-7000-8000-000000000007")?.pause?.reason).toBe(
      "VKOL is migrating its catalog until 1 July.",
    );
  });

  it("lists the runs over the window, and only counts a crowded one", async () => {
    signInAs("admin");
    const day = await listSchedules("day");
    const week = await listSchedules("week");

    expect(
      rowOf(day, "00000012-0000-7000-8000-000000000003")?.window.runsAt.map((at) =>
        new Date(at).getHours(),
      ),
    ).toEqual([12, 18, 0, 6]);
    expect(rowOf(day, "00000012-0000-7000-8000-000000000001")?.window).toEqual({
      runCount: 96,
      runsAt: [],
    });
    expect(rowOf(day, "00000012-0000-7000-8000-000000000005")?.window.runCount).toBe(0);
    expect(rowOf(week, "00000012-0000-7000-8000-000000000005")?.window.runCount).toBe(1);
  });
});

describe("changing a schedule", () => {
  it("is task.schedule's", async () => {
    signInAs("digitization");

    expect(
      await refusalOf(
        createSchedule({ ...draft, instanceId: "00000010-0000-7000-8000-000000000005" }),
      ),
    ).toMatchObject({
      status: 403,
    });
  });

  it("refuses an interval under 5 minutes", async () => {
    signInAs("admin");
    const tooOften = {
      ...draft,
      instanceId: "00000010-0000-7000-8000-000000000005",
      cadence: { every: "minutes" as const, interval: 3 },
    };

    expect(await refusalOf(createSchedule(tooOften))).toMatchObject({
      status: 422,
      code: "schedule.too_often",
    });
  });

  it("refuses a plugin that runs only while somebody uses it", async () => {
    signInAs("admin");

    expect(
      await refusalOf(
        createSchedule({ ...draft, instanceId: "00000010-0000-7000-8000-000000000014" }),
      ),
    ).toMatchObject({
      status: 422,
      code: "schedule.not_schedulable",
    });
  });

  it("makes a schedule and edits it", async () => {
    signInAs("admin");
    const made = await createSchedule({
      ...draft,
      instanceId: "00000010-0000-7000-8000-000000000005",
    });

    expect(made).toMatchObject({
      names: { en: "RDCZ — nightly check" },
      createdBy: "00000001-0000-7000-8000-000000000003",
      since: "2026-06-25",
    });
    expect(made.id).toMatch(/^[\da-f-]{36}$/i);
    expect(new Date(made.nextAt ?? "")).toEqual(new Date(2026, 5, 26, 3, 30));

    const saved = await saveSchedule(made.id, {
      ...draft,
      cadence: { every: "week", weekday: 0, at: "04:00" },
    });

    expect(new Date(saved.nextAt ?? "")).toEqual(new Date(2026, 5, 28, 4, 0));
  });

  it("writes both names and resolves a schedule response in the request language", async () => {
    signInAs("admin");
    await i18n.changeLanguage("cs");
    try {
      const made = await createSchedule({
        names: { cs: "Noční kontrola RDCZ", en: "RDCZ night check" },
        instanceId: "00000010-0000-7000-8000-000000000005",
        cadence: { every: "day", at: "03:30" },
        overlap: "wait",
      });
      expect(made).toMatchObject({
        name: "Noční kontrola RDCZ",
        names: { cs: "Noční kontrola RDCZ", en: "RDCZ night check" },
      });
    } finally {
      await i18n.changeLanguage("en");
    }
  });

  it("never changes a repeat here", async () => {
    signInAs("admin");

    expect(
      await refusalOf(saveSchedule("00000008-0000-7000-8000-000000000001", draft)),
    ).toMatchObject({ status: 404 });
  });

  it("pauses with a reason and resumes", async () => {
    signInAs("admin");

    expect(
      await refusalOf(pauseSchedule("00000012-0000-7000-8000-000000000003", { reason: " " })),
    ).toMatchObject({ status: 422 });

    const paused = await pauseSchedule("00000012-0000-7000-8000-000000000003", {
      reason: "RDCZ maintenance window.",
    });

    expect(paused).toMatchObject({
      nextAt: null,
      pause: { pausedBy: "00000001-0000-7000-8000-000000000003" },
    });
    expect(
      await refusalOf(pauseSchedule("00000012-0000-7000-8000-000000000003", { reason: "Again." })),
    ).toMatchObject({
      status: 409,
      code: "schedule.already_paused",
    });
    expect((await resumeSchedule("00000012-0000-7000-8000-000000000003")).pause).toBeNull();
  });

  it("runs one now by hand, leaving the schedule as it was", async () => {
    signInAs("admin");
    const run = await runScheduleNow("00000012-0000-7000-8000-000000000003");

    expect(run).toMatchObject({
      state: "Running",
      itemCount: 41,
      doneCount: 0,
      secondsLeft: null,
      trigger: {
        kind: "manual",
        scheduleId: "00000012-0000-7000-8000-000000000003",
        from: { entry: "schedules", path: "/schedules?s=00000012-0000-7000-8000-000000000003" },
      },
    });
    expect((await listRuns({})).running.map(({ id }) => id)).toContain(run.id);
  });

  it("deletes one, and its runs stay", async () => {
    signInAs("admin");
    await deleteSchedule("00000012-0000-7000-8000-000000000004");

    expect(
      rowOf(await listSchedules("day"), "00000012-0000-7000-8000-000000000004"),
    ).toBeUndefined();
    expect((await listRuns({})).finished.map(({ id }) => id)).toContain(
      "00000013-0000-7000-8000-000000009905",
    );
  });
});

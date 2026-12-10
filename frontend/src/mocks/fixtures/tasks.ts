// Runs and schedules, from [ENT-run] `tasks`, `schedules` and
// `taskRetention`, dated around the demo's moment (mocks/today.ts, 2026-06-25 10:40) in the
// library's own time. A run still going holds its pace instead of a count, so the mock works out
// how far it is at any moment, and when it finishes. The curator's re-check (T-9915) is theirs
// here, not Jana's as in the demo, so a curator sees one run of their own going.

import type { Place, Retention, RunTitle, RunTrigger } from "@vera/contract/tasks";
import type { Cadence, Overlap } from "@vera/domain/schedules";

export interface StoredRunError {
  readonly iterationId: string;
  readonly message: string;
  // The item it was found on, so a running run shows only the errors so far.
  readonly atItem: number;
}

// How a run ended; a run with none is still going.
export interface RunEnding {
  readonly state: "Done" | "Failed" | "Cancelled" | "Skipped";
  readonly finishedAt: Date;
  readonly doneCount: number;
}

export interface StoredRun {
  readonly id: string;
  readonly number: string;
  readonly what: string | RunTitle;
  readonly instanceId: string | null;
  // A core job's name, when no plugin ran.
  readonly coreName: string | null;
  readonly trigger: RunTrigger;
  readonly startedBy: string | null;
  readonly startedAt: Date;
  readonly itemCount: number;
  // A seeded run's progress at the seed's moment; new runs begin at zero.
  readonly doneCount?: number;
  // The measured pace for a seeded run still going; new runs have no pace.
  readonly itemsPerMinute: number | null;
  readonly ending: RunEnding | null;
  readonly errors: readonly StoredRunError[];
  // What it changes, shown once it has finished.
  readonly changes: readonly Place[];
  readonly mirror?: { readonly stored: number; readonly dropped: number } | null;
  readonly failure: string | null;
  readonly note: string | null;
  readonly cancelledBy: string | null;
  readonly rerunOf: string | null;
}

export interface StoredSchedule {
  readonly id: string;
  readonly instanceId: string;
  readonly names: { cs?: string; en?: string };
  readonly cadence: Cadence;
  readonly overlap: Overlap;
  readonly pause: {
    readonly pausedBy: string;
    readonly pausedAt: Date;
    readonly reason: string;
  } | null;
  readonly createdBy: string;
  readonly since: string;
}

// June 2026, in the library's own time.
function june(day: number, hours: number, minutes: number, seconds = 0): Date {
  return new Date(2026, 5, day, hours, minutes, seconds);
}

const every15Minutes = { every: "minutes", interval: 15 } as const;

export const schedules: readonly StoredSchedule[] = [
  {
    id: "00000012-0000-7000-8000-000000000001",
    instanceId: "00000010-0000-7000-8000-000000000001",
    names: { cs: "MZK Aleph — synchronizace katalogu", en: "MZK Aleph — catalog resync" },
    cadence: every15Minutes,
    overlap: "skip",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-01-15",
  },
  {
    id: "00000012-0000-7000-8000-000000000006",
    instanceId: "00000010-0000-7000-8000-000000000002",
    names: { cs: "NKP Aleph — synchronizace katalogu", en: "NKP Aleph — catalog resync" },
    cadence: every15Minutes,
    overlap: "skip",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-01-15",
  },
  {
    id: "00000012-0000-7000-8000-000000000007",
    instanceId: "00000010-0000-7000-8000-000000000003",
    names: { cs: "VKOL Aleph — synchronizace katalogu", en: "VKOL Aleph — catalog resync" },
    cadence: every15Minutes,
    overlap: "skip",
    pause: {
      pausedBy: "00000001-0000-7000-8000-000000000003",
      pausedAt: june(18, 9, 12),
      reason: "VKOL is migrating its catalog until 1 July.",
    },
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-02-20",
  },
  {
    id: "00000012-0000-7000-8000-000000000002",
    instanceId: "00000010-0000-7000-8000-000000000004",
    names: { cs: "Kramerius — aktualizace registru", en: "Kramerius — registry refresh" },
    cadence: { every: "minutes", interval: 30 },
    overlap: "skip",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-01-15",
  },
  {
    id: "00000012-0000-7000-8000-000000000003",
    instanceId: "00000010-0000-7000-8000-000000000005",
    names: { cs: "RDCZ — aktualizace registru", en: "RDCZ — registry refresh" },
    cadence: { every: "hours", interval: 6 },
    overlap: "skip",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-01-15",
  },
  {
    id: "00000012-0000-7000-8000-000000000004",
    instanceId: "00000010-0000-7000-8000-000000000009",
    names: {
      cs: "Kontrola platnosti katalogu — noční běh",
      en: "Catalog validity — nightly sweep",
    },
    cadence: { every: "day", at: "02:00" },
    overlap: "wait",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000003",
    since: "2026-01-15",
  },
  {
    id: "00000012-0000-7000-8000-000000000005",
    instanceId: "00000010-0000-7000-8000-000000000008",
    names: { cs: "Sklizeň ISSN — týdně", en: "ISSN harvest — weekly" },
    cadence: { every: "week", weekday: 1, at: "06:00" },
    overlap: "skip",
    pause: null,
    createdBy: "00000001-0000-7000-8000-000000000002",
    since: "2026-04-11",
  },
];

const cadenceOf = (scheduleId: string): Cadence => {
  const schedule = schedules.find((candidate) => candidate.id === scheduleId);
  if (schedule === undefined) {
    throw new Error(`Run fixture names unknown schedule "${scheduleId}"`);
  }

  return schedule.cadence;
};

const onSchedule = (scheduleId: string): RunTrigger => ({
  kind: "schedule",
  scheduleId,
  cadence: cadenceOf(scheduleId),
});

const notEnded = {
  ending: null,
  failure: null,
  note: null,
  cancelledBy: null,
  rerunOf: null,
} as const;

const settled = {
  itemsPerMinute: null,
  failure: null,
  note: null,
  cancelledBy: null,
  rerunOf: null,
};

const historicalSources = [
  {
    scheduleId: "00000012-0000-7000-8000-000000000001",
    instanceId: "00000010-0000-7000-8000-000000000001",
    what: "MZK Aleph — catalog resync",
  },
  {
    scheduleId: "00000012-0000-7000-8000-000000000002",
    instanceId: "00000010-0000-7000-8000-000000000004",
    what: "Kramerius — registry refresh",
  },
  {
    scheduleId: "00000012-0000-7000-8000-000000000003",
    instanceId: "00000010-0000-7000-8000-000000000005",
    what: "RDCZ — registry refresh",
  },
  {
    scheduleId: "00000012-0000-7000-8000-000000000004",
    instanceId: "00000010-0000-7000-8000-000000000009",
    what: "Catalog validity — nightly sweep",
  },
] as const;

// Enough retained history to exercise long scrolling and incremental rendering on Tasks. Tests
// set it apart from the runs written by hand.
export const historicalRuns: readonly StoredRun[] = Array.from({ length: 80 }, (_, index) => {
  const source = historicalSources[
    index % historicalSources.length
  ] as (typeof historicalSources)[number];
  const startedAt = june(24 - Math.floor(index / 2), index % 2 === 0 ? 9 : 15, 0);
  const skipped = index > 14 && index % 19 === 0;
  const failed = index > 14 && index % 23 === 0;
  const state = skipped ? "Skipped" : failed ? "Failed" : "Done";
  const doneCount = state === "Done" ? 120 + (index % 5) * 24 : 0;
  const number = 9700 - index;
  return {
    ...settled,
    id: `00000013-0000-7000-8000-${String(number).padStart(12, "0")}`,
    number: `T-${number}`,
    what: source.what,
    instanceId: source.instanceId,
    coreName: null,
    trigger: onSchedule(source.scheduleId),
    startedBy: null,
    startedAt,
    itemCount: state === "Done" ? doneCount : state === "Skipped" ? 0 : 240,
    ending: {
      state,
      finishedAt: new Date(startedAt.getTime() + (state === "Skipped" ? 0 : 3 * 60_000)),
      doneCount,
    },
    errors: [],
    changes:
      state === "Done" ? [{ label: `${doneCount} records refreshed`, path: "/documents" }] : [],
    failure: state === "Failed" ? "The source did not answer after three attempts." : null,
    note: state === "Skipped" ? "The previous run was still going." : null,
  };
});

const runFixtures: readonly StoredRun[] = [
  {
    ...notEnded,
    id: "00000013-0000-7000-8000-000000009916",
    number: "00000013-0000-7000-8000-000000009916",
    what: "Kramerius — registry refresh",
    instanceId: "00000010-0000-7000-8000-000000000004",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000002"),
    startedBy: null,
    startedAt: june(25, 10, 38),
    itemCount: 1204,
    doneCount: 88,
    itemsPerMinute: 44,
    errors: [],
    changes: [{ label: "2 registry states", path: "/documents" }],
  },
  {
    ...notEnded,
    id: "00000013-0000-7000-8000-000000009915",
    number: "00000013-0000-7000-8000-000000009915",
    what: "Re-check — 12 documents in Periodicals",
    instanceId: "00000010-0000-7000-8000-000000000009",
    coreName: null,
    trigger: {
      kind: "manual",
      from: {
        label: "Documents",
        path: "/documents?category=00000005-0000-7000-8000-000000000002",
      },
    },
    startedBy: "00000001-0000-7000-8000-000000000008",
    startedAt: june(25, 10, 37),
    itemCount: 12,
    doneCount: 7,
    itemsPerMinute: 2.4,
    errors: [
      {
        iterationId: "00000018-0000-7000-8000-000000000018",
        message: "R07 — publication year not resolvable (260$c “190-?”)",
        atItem: 3,
      },
    ],
    changes: [
      {
        label: "1 document newly failing a rule",
        path: "/review/documents?defect=00000010-0000-7000-8000-000000000009",
      },
    ],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009914",
    number: "00000013-0000-7000-8000-000000009914",
    what: "Kramerius — registry refresh",
    instanceId: "00000010-0000-7000-8000-000000000004",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000002"),
    startedBy: null,
    startedAt: june(25, 10, 8),
    itemCount: 0,
    ending: { state: "Skipped", finishedAt: june(25, 10, 8), doneCount: 0 },
    errors: [],
    changes: [],
    note: "The 09:38 run was still going, and this schedule skips an overlapping run.",
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009912",
    number: "00000013-0000-7000-8000-000000009912",
    what: "MZK Aleph — catalog resync",
    instanceId: "00000010-0000-7000-8000-000000000001",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000001"),
    startedBy: null,
    startedAt: june(25, 10, 30),
    itemCount: 214,
    ending: { state: "Done", finishedAt: june(25, 10, 30, 38), doneCount: 214 },
    errors: [],
    changes: [{ label: "3 page counts, 1 title", path: "/documents" }],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009909",
    number: "00000013-0000-7000-8000-000000009909",
    what: "RDCZ — registry refresh",
    instanceId: "00000010-0000-7000-8000-000000000005",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000003"),
    startedBy: null,
    startedAt: june(25, 6, 0),
    itemCount: 1204,
    ending: { state: "Done", finishedAt: june(25, 6, 4, 12), doneCount: 1204 },
    errors: [],
    changes: [
      {
        label: "1 state — Moravská orlice → Revision",
        path: "/documents?category=00000005-0000-7000-8000-000000000021",
      },
    ],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009905",
    number: "00000013-0000-7000-8000-000000009905",
    what: "Catalog validity — nightly sweep",
    instanceId: "00000010-0000-7000-8000-000000000009",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000004"),
    startedBy: null,
    startedAt: june(25, 2, 0),
    itemCount: 1204,
    ending: { state: "Done", finishedAt: june(25, 2, 21, 40), doneCount: 1204 },
    errors: [
      {
        iterationId: "00000018-0000-7000-8000-000000000010",
        message: "R03 — unbalanced bracket in 245$a",
        atItem: 212,
      },
      {
        iterationId: "00000018-0000-7000-8000-000000000013",
        message: "R07 — publication years not resolvable (260$c “190u-191u”)",
        atItem: 640,
      },
      {
        iterationId: "00000018-0000-7000-8000-000000000012",
        message: "R11 — extent 16 ff., 18 images delivered",
        atItem: 931,
      },
    ],
    changes: [
      {
        label: "3 documents newly failing a rule",
        path: "/review/documents?defect=00000010-0000-7000-8000-000000000009",
      },
    ],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009893",
    number: "00000013-0000-7000-8000-000000009893",
    what: "Re-check — 3 maps",
    instanceId: "00000010-0000-7000-8000-000000000009",
    coreName: null,
    trigger: {
      kind: "manual",
      from: {
        label: "Documents",
        path: "/documents?category=00000005-0000-7000-8000-000000000004",
      },
    },
    startedBy: "00000001-0000-7000-8000-000000000008",
    startedAt: june(23, 9, 12),
    itemCount: 3,
    ending: { state: "Done", finishedAt: june(23, 9, 12, 20), doneCount: 3 },
    errors: [],
    changes: [],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009901",
    number: "00000013-0000-7000-8000-000000009901",
    what: "Generate list — Regional catch-up, 4 000 pp",
    instanceId: "00000010-0000-7000-8000-000000000014",
    coreName: null,
    trigger: { kind: "manual", from: { label: "Digitization Lists", path: "/lists" } },
    startedBy: "00000001-0000-7000-8000-000000000002",
    startedAt: june(22, 14, 5),
    itemCount: 186,
    ending: { state: "Done", finishedAt: june(22, 14, 5, 9), doneCount: 186 },
    errors: [],
    changes: [
      {
        label: "Draft list Regional weeklies",
        path: "/lists?id=00000015-0000-7000-8000-000002026015",
      },
    ],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009890",
    number: "00000013-0000-7000-8000-000000009890",
    what: "ISSN harvest — weekly",
    instanceId: "00000010-0000-7000-8000-000000000008",
    coreName: null,
    trigger: onSchedule("00000012-0000-7000-8000-000000000005"),
    startedBy: null,
    startedAt: june(22, 6, 0),
    itemCount: 50,
    ending: { state: "Done", finishedAt: june(22, 6, 3, 51), doneCount: 50 },
    errors: [],
    changes: [{ label: "2 proposals raised", path: "/requests" }],
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009884",
    number: "00000013-0000-7000-8000-000000009884",
    what: "Kramerius — full re-harvest",
    instanceId: "00000010-0000-7000-8000-000000000004",
    coreName: null,
    trigger: { kind: "manual", from: { label: "Plugins", path: "/plugins" } },
    startedBy: "00000001-0000-7000-8000-000000000003",
    startedAt: june(20, 15, 0),
    itemCount: 1204,
    ending: { state: "Cancelled", finishedAt: june(20, 15, 1, 5), doneCount: 112 },
    errors: [],
    changes: [],
    cancelledBy: "00000001-0000-7000-8000-000000000003",
    note: "Stopped after 112 of 1 204; what it had already read stays.",
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009897",
    number: "00000013-0000-7000-8000-000000009897",
    what: "Ingest batch B-0138 — 1 item",
    instanceId: "00000010-0000-7000-8000-000000000001",
    coreName: null,
    trigger: { kind: "approval", from: { label: "Requests", path: "/requests" } },
    startedBy: "00000001-0000-7000-8000-000000000001",
    startedAt: june(14, 10, 31),
    itemCount: 1,
    ending: { state: "Failed", finishedAt: june(14, 10, 33, 2), doneCount: 0 },
    errors: [],
    changes: [],
    failure: "Catalog adapter returned HTTP 502 after 3 attempts.",
  },
  {
    ...settled,
    id: "00000013-0000-7000-8000-000000009850",
    number: "00000013-0000-7000-8000-000000009850",
    what: "Monthly output — made June 2026",
    instanceId: null,
    coreName: "Intention repeat",
    trigger: {
      kind: "repeat",
      templateId: "00000008-0000-7000-8000-000000000001",
      name: "Monthly output — {period}",
      cadence: { every: "month", day: 1, at: "00:00" },
    },
    startedBy: null,
    startedAt: june(1, 0, 0),
    itemCount: 1,
    ending: { state: "Done", finishedAt: june(1, 0, 0, 1), doneCount: 1 },
    errors: [],
    changes: [
      {
        label: "Made Monthly output — June 2026",
        path: "/intentions?i=00000007-0000-7000-8000-000000000006",
      },
      { label: "Archived May 2026", path: "/intentions?i=00000007-0000-7000-8000-000000000010" },
    ],
  },
  ...historicalRuns,
];

export const runs: readonly StoredRun[] = runFixtures.map((run) => ({
  ...run,
  number: `T-${Number(run.id.slice(-12))}`,
}));

// Runs 90 days, failed and cancelled ones a year ([ENT-run] "Tasks").
export const retention: Retention = { days: 90, failedDays: 365 };

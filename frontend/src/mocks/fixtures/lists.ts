// Generated once from docs/demos/shared/vera-data.js so the mock API serves the same coherent
// dataset the demos were designed against; edit by hand from here on. The demo's "today" is
// 2026-06-25: list dates and relative observations were resolved against it. Date-only demo
// values became 09:00 UTC.

import type { DigitizationList } from "@vera/domain/entities";

export const lists: readonly DigitizationList[] = [
  {
    id: "00000015-0000-7000-8000-000002026014",
    number: "00000015-0000-7000-8000-000002026014",
    name: "Periodika — summer run",
    startsOn: "2026-06-22",
    endsOn: "2026-07-10",
    targetPages: 3500,
    generated: null,
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-06-15T09:00:00Z",
    done: null,
  },
  {
    id: "00000015-0000-7000-8000-000002026015",
    number: "00000015-0000-7000-8000-000002026015",
    name: "Regional weeklies",
    startsOn: "2026-10-05",
    endsOn: "2026-10-23",
    targetPages: 4000,
    generated: {
      intentionId: "00000007-0000-7000-8000-000000000003",
      mixRevision: 2,
      pages: 4000,
      allocation: null,
      generator: "PriorityThenMix 1.2.0",
      at: "2026-06-22T09:00:00Z",
    },
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-06-22T09:00:00Z",
    done: null,
  },
  {
    id: "00000015-0000-7000-8000-000002026016",
    number: "00000015-0000-7000-8000-000002026016",
    name: "Manuscripts — November",
    startsOn: "2026-11-02",
    endsOn: "2026-11-20",
    targetPages: null,
    generated: null,
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-06-24T09:00:00Z",
    done: null,
  },
  {
    id: "00000015-0000-7000-8000-000002026012",
    number: "00000015-0000-7000-8000-000002026012",
    name: "Moravica — June",
    startsOn: "2026-06-01",
    endsOn: "2026-06-19",
    targetPages: 3000,
    generated: null,
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-05-20T09:00:00Z",
    done: {
      actorId: "00000001-0000-7000-8000-000000000002",
      at: "2026-06-20T09:00:00Z",
    },
  },
]
  .toSorted(byDisplayOrder)
  .map((list) => {
    const value = Number(list.id.slice(-12));
    const year = Math.floor(value / 1000);
    const sequence = String(value % 1000).padStart(3, "0");
    return { ...list, number: `L-${year}-${sequence}` };
  });

export function byDisplayOrder(first: DigitizationList, second: DigitizationList): number {
  if ((first.done === null) !== (second.done === null)) return first.done === null ? -1 : 1;
  return second.createdAt.localeCompare(first.createdAt) || second.id.localeCompare(first.id);
}

// Watchlists the emulated users start with, so the Documents, Requests and Validations tabs have
// something to show. Validations seeds Page counts and Denied in review ([ENT-list]), and
// Review needed, the queue it opens on in the demo.
// Written by hand; the demos keep none. Filters are in the URL form of each view. The shared
// ones were saved by the administrator (u3): most for everyone who opens their view, Periodicals
// for the Periodicals Curators group and Page counts for the curator role ([ENT-list], [WATCH-personal-system]).

import type { WatchlistAudience, WatchlistView } from "@vera/domain/entities";
import type { StoredWatchlist } from "@/mocks/database";

const staffIds = [
  "00000001-0000-7000-8000-000000000001",
  "00000001-0000-7000-8000-000000000002",
  "00000001-0000-7000-8000-000000000003",
  "00000001-0000-7000-8000-000000000008",
] as const;
const readerIds = [
  "00000001-0000-7000-8000-000000000004",
  "00000001-0000-7000-8000-000000000005",
  "00000001-0000-7000-8000-000000000006",
  "00000001-0000-7000-8000-000000000007",
  "00000001-0000-7000-8000-000000000009",
] as const;
// Those who decide proposals.
const deciderIds = [
  "00000001-0000-7000-8000-000000000001",
  "00000001-0000-7000-8000-000000000003",
  "00000001-0000-7000-8000-000000000008",
] as const;
const sharedOwnerId = "00000001-0000-7000-8000-000000000003";

const sharedIds = [
  "ff000026-0000-7000-8000-b4c877cae7f2",
  "ff000026-0000-7000-8000-c831c8e53d5c",
  "ff000026-0000-7000-8000-3180294a9e15",
  "ff000026-0000-7000-8000-97239db3d73b",
  "ff000026-0000-7000-8000-9ed1130ef088",
  "ff000026-0000-7000-8000-e0cc5d9a13f9",
  "ff000026-0000-7000-8000-74be0e49f9c9",
  "ff000026-0000-7000-8000-6b3e3957d937",
  "ff000026-0000-7000-8000-47c7438d9f5d",
  "ff000026-0000-7000-8000-f04fefd67757",
  "ff000026-0000-7000-8000-ad502550c0ef",
  "ff000026-0000-7000-8000-7b165fcf9aa9",
  "ff000026-0000-7000-8000-c1091ab07c45",
  "ff000026-0000-7000-8000-b05c107c588e",
  "ff000026-0000-7000-8000-7fafcee03e31",
  "ff000026-0000-7000-8000-7a36fd520327",
  "ff000026-0000-7000-8000-781d0fe2ae7a",
  "ff000026-0000-7000-8000-0e55d2be4945",
  "ff000026-0000-7000-8000-ffce0e384d10",
  "ff000026-0000-7000-8000-dd85dcc78655",
] as const;

const personalIds: Record<string, readonly string[]> = {
  "00000001-0000-7000-8000-000000000001": [
    "ff000026-0000-7000-8000-9ef8f41eff30",
    "ff000026-0000-7000-8000-d3854ec02109",
    "ff000026-0000-7000-8000-68a62b472a6e",
  ],
  "00000001-0000-7000-8000-000000000002": [
    "ff000026-0000-7000-8000-752894b9f98c",
    "ff000026-0000-7000-8000-66e0c10aea37",
    "ff000026-0000-7000-8000-6128db68f247",
  ],
  "00000001-0000-7000-8000-000000000003": [
    "ff000026-0000-7000-8000-10322b9e2b33",
    "ff000026-0000-7000-8000-49dcd7a68e21",
    "ff000026-0000-7000-8000-60a7923cec99",
  ],
  "00000001-0000-7000-8000-000000000008": [
    "ff000026-0000-7000-8000-150c755ab27b",
    "ff000026-0000-7000-8000-6b8a10d5ac73",
    "ff000026-0000-7000-8000-a91148308f84",
  ],
  "00000001-0000-7000-8000-000000000004": ["ff000026-0000-7000-8000-bcf1f75c1668"],
  "00000001-0000-7000-8000-000000000005": ["ff000026-0000-7000-8000-d6dbba1a293e"],
  "00000001-0000-7000-8000-000000000006": ["ff000026-0000-7000-8000-dfdca909eb03"],
  "00000001-0000-7000-8000-000000000007": ["ff000026-0000-7000-8000-43d04852deab"],
  "00000001-0000-7000-8000-000000000009": ["ff000026-0000-7000-8000-9647151505ff"],
};

const requestIds: Record<string, string> = {
  "00000001-0000-7000-8000-000000000001": "ff000026-0000-7000-8000-a1ee3e757da5",
  "00000001-0000-7000-8000-000000000003": "ff000026-0000-7000-8000-bd6328b3446e",
  "00000001-0000-7000-8000-000000000008": "ff000026-0000-7000-8000-6ae4efb5167f",
};

interface Lens {
  name: string;
  filter: Record<string, string>;
  view?: WatchlistView;
  // Shared ones only; everyone who opens the view when absent.
  audience?: WatchlistAudience;
}

const sharedLenses: readonly Lens[] = [
  { name: "Awaiting a decision", filter: { decision: "Pending" } },
  { name: "Forbidden", filter: { forbidden: "Yes" } },
  { name: "Awaiting a decision", filter: { decision: "Pending" }, view: "requests" },
  {
    name: "Periodicals",
    filter: { decision: "Pending", type: "Periodical" },
    view: "requests",
    audience: { kind: "some", groupIds: ["00000003-0000-7000-8000-000000000001"], roleIds: [] },
  },
  { name: "Review needed", filter: { review: "Needed" }, view: "validations" },
  {
    name: "Page counts",
    filter: { review: "Needed", defect: "00000010-0000-7000-8000-000000000009" },
    view: "validations",
    audience: { kind: "some", groupIds: [], roleIds: ["curator"] },
  },
  { name: "Denied in review", filter: { review: "Denied" }, view: "validations" },
  { name: "Current", filter: { state: "Planned,InProgress" }, view: "lists" },
  { name: "Proposed", filter: { state: "Proposed" }, view: "projects" },
  { name: "Active", filter: { state: "Approved", period: "Active" }, view: "projects" },
  { name: "Ended", filter: { period: "Ended" }, view: "projects" },
  { name: "Rejected", filter: { state: "Rejected" }, view: "projects" },
  { name: "Repeats", filter: { type: "Repeat" }, view: "intentions" },
  { name: "Targets", filter: { type: "Target" }, view: "intentions" },
  { name: "Output", filter: { type: "Output" }, view: "intentions" },
  { name: "Running", filter: { state: "Running" }, view: "tasks" },
  {
    name: "Failed in last 7 days",
    filter: { state: "Failed", started: "last-7-days" },
    view: "tasks",
  },
  { name: "Without custody", filter: { custody: "Unheld" }, view: "categories" },
  {
    name: "Mix gaps",
    filter: { attention: "Unallocated,NoShare" },
    view: "categories",
  },
  {
    name: "Waiting for review",
    filter: { status: "WaitingForReview" },
    view: "my-documents",
  },
];

const staffLenses = [
  { name: "Urgent, no copy", filter: { priority: "Urgent,High", copy: "None" } },
  { name: "Review needed", filter: { validation: "Needed" } },
  { name: "Could not be added", filter: { progress: "IngestFailed" } },
] as const satisfies readonly Lens[];

const deciderLenses = [
  {
    name: "More than one asker",
    filter: { decision: "Pending", askers: "Several" },
    view: "requests",
  },
] as const satisfies readonly Lens[];

const readerLenses = [
  { name: "Ready to read", filter: { status: "Available" } },
] as const satisfies readonly Lens[];

export const watchlists: readonly StoredWatchlist[] = [
  ...sharedLenses.map(
    (lens, index): StoredWatchlist => ({
      ...watchlistOf(lens),
      id: sharedIds[index] as string,
      audience: lens.audience ?? { kind: "everyone" },
      ownerId: sharedOwnerId,
    }),
  ),
  ...staffIds.flatMap((ownerId) =>
    personalLensesFor(ownerId, staffLenses, "documents", personalIds[ownerId]),
  ),
  ...deciderIds.flatMap((ownerId) =>
    personalLensesFor(ownerId, deciderLenses, "requests", [requestIds[ownerId]]),
  ),
  ...readerIds.flatMap((ownerId) =>
    personalLensesFor(ownerId, readerLenses, "my-documents", personalIds[ownerId]),
  ),
];

function personalLensesFor(
  ownerId: string,
  lenses: readonly Lens[],
  view: WatchlistView = "documents",
  ids: readonly string[],
): StoredWatchlist[] {
  return lenses.map((lens, index) => ({
    ...watchlistOf(lens),
    view: lens.view ?? view,
    id: ids[index] as string,
    audience: { kind: "personal" },
    ownerId,
  }));
}

function watchlistOf(lens: Lens) {
  return {
    name: lens.name,
    names: { cs: czechNameOf(lens.name), en: lens.name },
    filter: { ...lens.filter },
    view: lens.view ?? "documents",
    createdAt: "2026-06-01T09:00:00Z",
  };
}

function czechNameOf(name: string): string {
  const translations: Record<string, string> = {
    Active: "Aktivní",
    "Awaiting a decision": "Čeká na rozhodnutí",
    "Could not be added": "Nelze přidat",
    Current: "Aktuální",
    "Denied in review": "Zamítnuto při kontrole",
    Ended: "Ukončené",
    "Failed in last 7 days": "Selhalo za posledních 7 dní",
    Forbidden: "Zakázáno",
    "Mix gaps": "Nedostatky v mixu",
    "More than one asker": "Více než jeden žadatel",
    Output: "Výstup",
    "Page counts": "Počty stran",
    Periodicals: "Periodika",
    Proposed: "Navržené",
    "Ready to read": "Dostupné ke čtení",
    Rejected: "Zamítnuté",
    Repeats: "Opakování",
    "Review needed": "Vyžaduje kontrolu",
    Running: "Běžící",
    Targets: "Cíle",
    "Urgent, no copy": "Urgentní, bez kopie",
    "Waiting for review": "Čeká na kontrolu",
    "Without custody": "Bez správce",
  };
  return translations[name] ?? name;
}

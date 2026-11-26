// The intentions, their mixes and the one repeat, from docs/demos/shared/vera-data.js (i1–i11,
// d1–d2, t1); edit by hand from here on. Overall output selects the House mix; Periodicals push
// is another mix several intentions use (PLAN-mix). Every project has one intention of its own
// without a mix, holding the target the demo gave the project (§3.4, decided 2026-10-07); VISK 7
// backlog became VISK 7 / 2026's. The demo's "today" is 2026-06-25.

import type { Distribution, Intention, IntentionTemplate } from "@vera/domain/entities";
import { projects } from "@/mocks/fixtures/projects";

const initialDistributions: readonly Distribution[] = [
  {
    id: "00000009-0000-7000-8000-000000000001",
    name: "House mix",
    names: { en: "House mix", cs: "Domácí mix" },
    isPrimary: true,
    archivedAt: null,
    shares: {
      "00000005-0000-7000-8000-000000000001": 35,
      "00000005-0000-7000-8000-000000000002": 45,
      "00000005-0000-7000-8000-000000000003": 15,
      "00000005-0000-7000-8000-000000000004": 5,
      "00000005-0000-7000-8000-000000000011": 40,
      "00000005-0000-7000-8000-000000000012": 60,
      "00000005-0000-7000-8000-000000000021": 30,
      "00000005-0000-7000-8000-000000000022": 50,
      "00000005-0000-7000-8000-000000000023": 20,
      "00000005-0000-7000-8000-000000000031": 60,
      "00000005-0000-7000-8000-000000000032": 40,
    },
    revision: 4,
    revisions: [],
  },
  {
    id: "00000009-0000-7000-8000-000000000002",
    name: "Periodicals push",
    names: { en: "Periodicals push", cs: "Podpora periodik" },
    isPrimary: false,
    archivedAt: null,
    // Maps deliberately excluded; Specialist has no share, so 10% of Periodicals is unallocated.
    shares: {
      "00000005-0000-7000-8000-000000000001": 20,
      "00000005-0000-7000-8000-000000000002": 70,
      "00000005-0000-7000-8000-000000000003": 10,
      "00000005-0000-7000-8000-000000000004": 0,
      "00000005-0000-7000-8000-000000000011": 50,
      "00000005-0000-7000-8000-000000000012": 50,
      "00000005-0000-7000-8000-000000000021": 55,
      "00000005-0000-7000-8000-000000000022": 35,
      "00000005-0000-7000-8000-000000000031": 50,
      "00000005-0000-7000-8000-000000000032": 50,
    },
    revision: 2,
    revisions: [],
  },
];

export const distributions: readonly Distribution[] = initialDistributions.map((mix) => ({
  ...mix,
  revisions: [
    {
      revision: mix.revision,
      shares: { ...mix.shares },
      at: "2026-06-25T10:40:00Z",
      label: null,
    },
  ],
}));

const everything = { kind: "any" } as const;

const intentionBase = {
  description: "",
  funding: everything,
  projectId: null,
  scopeCategoryId: null,
  distributionId: "00000009-0000-7000-8000-000000000001",
  targetPages: null,
  endsOn: null,
  isOverall: false,
  templateId: null,
  archived: null,
} as const satisfies Partial<Intention>;

export const intentions: readonly Intention[] = [
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000004",
    name: "Overall output",
    description: "All digitized work from the reporting baseline.",
    countsFrom: "2019-01-01",
    isOverall: true,
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000001",
    name: "NDK Periodika — 2026 Q3",
    description: "The quarter of the NDK grant that goes to periodicals.",
    funding: { kind: "project", projectId: "00000006-0000-7000-8000-000000000001" },
    scopeCategoryId: "00000005-0000-7000-8000-000000000002",
    distributionId: "00000009-0000-7000-8000-000000000002",
    targetPages: 7500,
    countsFrom: "2026-07-01",
    endsOn: "2026-09-30",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000005",
    name: "Moravica — closing year",
    description: "The extension year of the Moravica grant.",
    funding: { kind: "project", projectId: "00000006-0000-7000-8000-000000000003" },
    targetPages: 800,
    countsFrom: "2026-01-01",
    endsOn: "2026-12-31",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000003",
    name: "Regional catch-up",
    description: "Regional weeklies we are behind on. No deadline — done when done.",
    scopeCategoryId: "00000005-0000-7000-8000-000000000021",
    distributionId: "00000009-0000-7000-8000-000000000002",
    targetPages: 4000,
    countsFrom: "2026-03-12",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000006",
    name: "Monthly output — June 2026",
    description: "What the scanning room should deliver this month.",
    templateId: "00000008-0000-7000-8000-000000000001",
    targetPages: 3000,
    countsFrom: "2026-06-01",
    endsOn: "2026-06-30",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000010",
    name: "Monthly output — May 2026",
    description: "What the scanning room should deliver this month.",
    templateId: "00000008-0000-7000-8000-000000000001",
    targetPages: 3000,
    countsFrom: "2026-05-01",
    endsOn: "2026-05-31",
    archived: { actor: { kind: "system" }, at: "2026-05-31T22:00:00Z" },
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000007",
    name: "June catch-up run",
    description: "One run, one target: the first three weeks of June.",
    targetPages: 3000,
    countsFrom: "2026-06-01",
    endsOn: "2026-06-19",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000008",
    name: "Periodicals push — watch",
    description: "Is what we deliver inside Periodicals shaped the way the push says?",
    scopeCategoryId: "00000005-0000-7000-8000-000000000002",
    distributionId: "00000009-0000-7000-8000-000000000002",
    countsFrom: "2026-01-01",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000011",
    name: "Unfunded work — 2027",
    description: "The mix of what we digitize on our own budget next year.",
    funding: { kind: "none" },
    countsFrom: "2027-01-01",
    endsOn: "2027-12-31",
  },
  {
    ...intentionBase,
    id: "00000007-0000-7000-8000-000000000009",
    name: "Maps watch",
    description: "Kept while the large-format scanner was out. Nothing to watch until Q4.",
    scopeCategoryId: "00000005-0000-7000-8000-000000000004",
    countsFrom: "2026-01-01",
    archived: {
      actor: { kind: "user", userId: "00000001-0000-7000-8000-000000000002" },
      at: "2026-06-12T09:00:00Z",
    },
  },
  projectIntention(
    "00000007-0000-7000-8000-000000000002",
    "00000006-0000-7000-8000-000000000002",
    3000,
    {
      description: "Clearing the approved backlog the VISK 7 grant pays for.",
    },
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000012",
    "00000006-0000-7000-8000-000000000001",
    6000,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000013",
    "00000006-0000-7000-8000-000000000003",
    1200,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000014",
    "00000006-0000-7000-8000-000000000004",
    2000,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000015",
    "00000006-0000-7000-8000-000000000008",
    800,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000016",
    "00000006-0000-7000-8000-000000000009",
    1500,
    {
      archived: {
        actor: { kind: "user", userId: "00000001-0000-7000-8000-000000000001" },
        at: "2026-03-16T09:00:00Z",
      },
    },
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000017",
    "00000006-0000-7000-8000-000000000005",
    2500,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000018",
    "00000006-0000-7000-8000-000000000006",
    1200,
  ),
  projectIntention(
    "00000007-0000-7000-8000-000000000019",
    "00000006-0000-7000-8000-000000000007",
    900,
  ),
];

// A project's own intention: its name, funding and window are the project's; a rejected
// project's is archived with it.
function projectIntention(
  id: string,
  projectId: string,
  targetPages: number,
  fields: Partial<Intention> = {},
): Intention {
  const project = projects.find((candidate) => candidate.id === projectId);
  if (project === undefined) {
    throw new Error(`No project ${projectId}`);
  }

  return {
    ...intentionBase,
    id,
    name: project.name,
    funding: { kind: "project", projectId },
    projectId,
    distributionId: null,
    targetPages,
    countsFrom: project.startsOn,
    endsOn: project.endsOn,
    ...fields,
  };
}

export const intentionTemplates: readonly IntentionTemplate[] = [
  {
    id: "00000008-0000-7000-8000-000000000001",
    description: "What the scanning room should deliver this month.",
    namePattern: "Monthly output — {period}",
    namePatterns: { cs: "Měsíční výstup — {period}", en: "Monthly output — {period}" },
    every: "month",
    funding: everything,
    scopeCategoryId: null,
    distributionId: "00000009-0000-7000-8000-000000000001",
    targetPages: 3000,
    isArchivingPrevious: true,
    since: "2026-05-01",
    nextOn: "2026-07-01",
    createdBy: "00000001-0000-7000-8000-000000000003",
  },
];

// The Projects resource ([ENT-project], [ENT-project] PJ1–PJ6, D11, D12): every project the caller may
// see with its period, and its own intention's target, numbers and pace (§1.1), all worked out by
// the server; one project with its proposals, the lists carrying what it funded, the iterations it
// funded and its history; and what is done to one: start, edit (with what a change does to its
// intention's figures), members, approve, reject, delete. The bare `/projects` stays the
// reference data other views name a project by.

import {
  digitizationListSchema,
  documentSchema,
  iterationSchema,
  prioritySchema,
  projectSchema,
  statusLogEntrySchema,
} from "@vera/domain/entities";
import { targetVerdicts } from "@vera/domain/intentions";
import { listStateSchema } from "@vera/domain/lists";
import { projectPeriods } from "@vera/domain/projects";
import type { DayRange, ValueRange } from "@vera/domain/value-range";
import {
  formatDayRange,
  formatRange,
  parseCount,
  parseDayRange,
  parseRange,
} from "@vera/domain/value-range";
import { z } from "zod";
import { facetCountsOf } from "./facets";
import type { Group } from "./reference";
import { groupSchema } from "./reference";

const count = z.int32().nonnegative();

const pages = z.int32().nonnegative();

export const projectPeriodSchema = z.enum(projectPeriods);

export const projectStates = ["Proposed", "Approved", "Rejected"] as const;

export const projectStateSchema = z.enum(projectStates);

// A member without project.read may learn only which project it is.
export const projectNameOnlySchema = z.object({
  id: z.uuid(),
  name: z.string(),
  state: projectStateSchema,
});

export const projectReferenceSchema = z.union([projectSchema, projectNameOnlySchema]);
export type ProjectReference = z.infer<typeof projectReferenceSchema>;
export const projectReferencesSchema = z.array(projectReferenceSchema);

export const projectPaces = ["BehindPace", "OnTrack"] as const;

export const projectPaceSchema = z.enum(projectPaces);

export type ProjectPace = z.infer<typeof projectPaceSchema>;

// Time elapsed is a whole percentage, matching the cards; delivered is pages.
export interface ProjectQuery {
  readonly search?: string;
  readonly states?: readonly z.infer<typeof projectStateSchema>[];
  readonly periods?: readonly z.infer<typeof projectPeriodSchema>[];
  readonly paces?: readonly ProjectPace[];
  readonly dates?: DayRange;
  readonly timeElapsed?: ValueRange<number>;
  readonly delivered?: ValueRange<number>;
}

export const projectQueryParams = {
  search: "q",
  states: "state",
  periods: "period",
  paces: "pace",
  dates: "dates",
  timeElapsed: "elapsed",
  delivered: "delivered",
} as const satisfies Record<keyof ProjectQuery, string>;

export function toProjectSearchParams(query: ProjectQuery): URLSearchParams {
  const params = new URLSearchParams();
  const search = query.search?.trim();
  if (search) params.set(projectQueryParams.search, search);
  if (query.states?.length) params.set(projectQueryParams.states, query.states.join(","));
  if (query.periods?.length) params.set(projectQueryParams.periods, query.periods.join(","));
  if (query.paces?.length) params.set(projectQueryParams.paces, query.paces.join(","));
  const dates = formatDayRange(query.dates);
  if (dates !== null) params.set(projectQueryParams.dates, dates);
  const elapsed = formatRange(query.timeElapsed);
  if (elapsed !== null) params.set(projectQueryParams.timeElapsed, elapsed);
  const delivered = formatRange(query.delivered);
  if (delivered !== null) params.set(projectQueryParams.delivered, delivered);
  return params;
}

export function parseProjectSearchParams(params: URLSearchParams): ProjectQuery {
  const valuesOf = <Value extends string>(
    key: string,
    schema: z.ZodType<Value>,
  ): Value[] | undefined => {
    const values = (params.get(key) ?? "").split(",").flatMap((raw) => {
      const parsed = schema.safeParse(raw.trim());
      return parsed.success ? [parsed.data] : [];
    });
    return values.length === 0 ? undefined : [...new Set(values)];
  };
  return {
    search: params.get(projectQueryParams.search)?.trim() || undefined,
    states: valuesOf(projectQueryParams.states, projectStateSchema),
    periods: valuesOf(projectQueryParams.periods, projectPeriodSchema),
    paces: valuesOf(projectQueryParams.paces, projectPaceSchema),
    dates: parseDayRange(params.get(projectQueryParams.dates)),
    timeElapsed: parseRange(params.get(projectQueryParams.timeElapsed), parseCount),
    delivered: parseRange(params.get(projectQueryParams.delivered), parseCount),
  };
}

export function isSameProjectQuery(first: ProjectQuery, second: ProjectQuery): boolean {
  const canonical = (query: ProjectQuery) => {
    const params = toProjectSearchParams({
      ...query,
      states: query.states?.toSorted(),
      periods: query.periods?.toSorted(),
      paces: query.paces?.toSorted(),
    });
    params.sort();
    return params.toString();
  };
  return canonical(first) === canonical(second);
}

// ---------------------------------------------------------------- index

// A group on a project: everyone in it is a member while they are in it.
export const memberGroupSchema = groupSchema;

export type MemberGroup = Group;

// The intention made with the project ([ENT-project] §3.4): its name and window are the
// project's; the target is entered on the project form and stored on it.
export const projectIntentionSchema = z.object({
  id: z.uuid(),
  // None: it only counts output.
  targetPages: pages.nullable(),
});

export type ProjectIntention = z.infer<typeof projectIntentionSchema>;

// Planned and delivered are its intention's, counted over the project's period by the intention
// rules; they are never added ([ENT-project], *Planned counts only items on a list that still exists*).
export const projectRowSchema = z.object({
  project: projectSchema,
  intention: projectIntentionSchema,
  period: projectPeriodSchema,
  // 0 to 1, the share of the period gone by today.
  timeElapsed: z.number().min(0).max(1),
  // Today counts as left; both are 0 once past.
  daysToStart: count,
  daysLeft: count,
  // Where planned and delivered would be at an even pace; only while an Approved project with a
  // target runs.
  evenPace: z.number().min(0).max(1).nullable(),
  // Its intention's, only once the project is Approved.
  verdict: z.enum(targetVerdicts).nullable(),
  fundedCount: count,
  plannedPages: pages,
  deliveredPages: pages,
  // Approved and funded, not on a list yet.
  waiting: z.object({ itemCount: count, pages }),
  // What a decision would act on, one per document ([ENT-project] D11).
  pending: z.object({ documentCount: count, withCopyCount: count }),
  // Any decision; a project with none can be deleted.
  proposalCount: count,
  listCount: count,
  memberGroups: z.array(memberGroupSchema),
});

export type ProjectRow = z.infer<typeof projectRowSchema>;

// Few projects run at once ([ENT-project] "Projects"): the whole index, not a page of it.
export const projectIndexSchema = z.object({
  rows: z.array(projectRowSchema),
  total: count,
  facets: z.object({
    states: facetCountsOf(projectStateSchema),
    periods: facetCountsOf(projectPeriodSchema),
    paces: facetCountsOf(projectPaceSchema),
  }),
});

export type ProjectIndex = z.infer<typeof projectIndexSchema>;

// ---------------------------------------------------------------- detail

// One row per document, as on Requests: one decision covers every asker.
export const projectProposalSchema = z.object({
  documentId: z.uuid(),
  title: z.string(),
  // Catalog ID, and the unit for one part of a larger record.
  identifier: z.string(),
  requesterId: z.uuid(),
  at: z.iso.datetime(),
  decision: z.enum(["Pending", "Approved", "Denied", "Withdrawn", "Duplicate"]),
  isAfterProjectApproval: z.boolean(),
  hasCopy: z.boolean(),
});

export type ProjectProposal = z.infer<typeof projectProposalSchema>;

// A list reaches a project only through the iterations it funds ([ENT-project] §4).
export const projectListSchema = z.object({
  list: digitizationListSchema,
  state: listStateSchema,
  itemCount: count,
  pages,
});

export type ProjectList = z.infer<typeof projectListSchema>;

export const fundedItemSchema = z.object({
  iteration: iterationSchema,
  document: documentSchema,
  pages: pages.nullable(),
  // The list it is on, or the name of the deleted one it was on.
  listName: z.string().nullable(),
});

export type FundedItem = z.infer<typeof fundedItemSchema>;

export const projectDetailSchema = z.object({
  row: projectRowSchema,
  memberReadAccess: z.record(z.uuid(), z.boolean()),
  proposals: z.array(projectProposalSchema),
  lists: z.array(projectListSchema),
  // A deleted list's items stop counting; its name is all that is left.
  formerLists: z.array(z.object({ name: z.string(), itemCount: count })),
  funded: z.array(fundedItemSchema),
  log: z.array(statusLogEntrySchema),
});

export type ProjectDetail = z.infer<typeof projectDetailSchema>;

// ---------------------------------------------------------------- acts

const calendarDate = z.iso.date();

// Start or edit ([ENT-project] PJ1, PJ2). The manager and members are their own act.
export const projectDraftSchema = z
  .object({
    name: z.string().trim().min(1, "A project needs a name"),
    description: z.string().trim(),
    startsOn: calendarDate,
    endsOn: calendarDate,
    // Its intention's target; none, and the intention only counts output.
    targetPages: z.int32().positive().nullable(),
  })
  .refine((draft) => draft.endsOn >= draft.startsOn, {
    message: "It cannot end before it starts",
    path: ["endsOn"],
  });

export type ProjectDraft = z.infer<typeof projectDraftSchema>;

const beforeAfterSchema = z.object({ before: pages, after: pages });

// What an edit does to its intention's figures, said before saving: new dates move its window and
// recount it ([ENT-project] §3.4).
export const projectChangeSchema = z.object({
  plannedPages: beforeAfterSchema,
  deliveredPages: beforeAfterSchema,
});

export type ProjectChange = z.infer<typeof projectChangeSchema>;

// The whole set at once, the manager among the people ([ENT-project] §3).
export const projectMembersSchema = z
  .object({
    managerId: z.uuid(),
    memberIds: z.array(z.uuid()),
    memberGroupIds: z.array(z.uuid()),
  })
  .refine((members) => members.memberIds.includes(members.managerId), {
    message: "The manager is always a member",
    path: ["managerId"],
  });

export type ProjectMembers = z.infer<typeof projectMembersSchema>;

const decidedDocumentSchema = z.object({
  documentId: z.uuid(),
  title: z.string(),
  // Somebody outside the project asked for it too: rejecting leaves their ask Pending.
  isAskedByOthers: z.boolean(),
});

export type DecidedDocument = z.infer<typeof decidedDocumentSchema>;

// What a decision would do, said before it is made ([ENT-project] D11, D12): approving takes the
// pending documents without a copy and skips those with one; rejecting declines the project's
// own asks.
export const decisionDryRunSchema = z.object({
  approves: z.array(decidedDocumentSchema),
  skips: z.array(decidedDocumentSchema),
  pending: z.array(decidedDocumentSchema),
});

export type DecisionDryRun = z.infer<typeof decisionDryRunSchema>;

export const projectApprovalSchema = z.object({ priority: prioritySchema });

export type ProjectApproval = z.infer<typeof projectApprovalSchema>;

export const projectRejectionSchema = z.object({
  reason: z.string().trim().min(1, "Say why: every member reads it"),
});

export type ProjectRejection = z.infer<typeof projectRejectionSchema>;

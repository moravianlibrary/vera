// The Documents resource (ENT-document): one row per document within the caller's reach, and one document's
// full record with its history. The server decides the reach and the audience: with
// `iteration.read` the caller sees every document in the staff vocabulary; with only
// `request.read_mine` they see their own asks in the public vocabulary (VIEW-documents-audience).

import type { AskDecision, ExistingCopyState } from "@vera/domain/documents";
import {
  additionStates,
  askDecisionSchema,
  audienceSchema,
  documentRecordSchema,
  existingCopyStateSchema,
} from "@vera/domain/documents";
import type { CatalogRecord, Priority, Progress } from "@vera/domain/entities";
import {
  batchSchema,
  catalogRecordSchema,
  prioritySchema,
  progressSchema,
  projectSchema,
  statusLogEntrySchema,
} from "@vera/domain/entities";
import type { PublicStatus, Validation } from "@vera/domain/status";
import { displayStatuses, publicStatuses, validations } from "@vera/domain/status";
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
import type { PropertyParams } from "./properties";
import {
  canonicalPropertyParams,
  propertyFacetsSchema,
  propertyParamsOf,
  writePropertyParams,
} from "./properties";

// A display status for staff, a public status for a requester.
export const recordStatusSchema = z.enum([...new Set([...displayStatuses, ...publicStatuses])]);

export type RecordStatus = z.infer<typeof recordStatusSchema>;

// ---------------------------------------------------------------- query

// The answers to a yes-or-no field, as a list so that either, both or neither can be picked.
export const answers = ["Yes", "No"] as const;

export const answerSchema = z.enum(answers);

export type Answer = z.infer<typeof answerSchema>;

export const publicStatusSchema = z.enum(publicStatuses);

export const validationSchema = z.enum(validations);

// Each list matches any of its values; the fields together match all of them (UI-filters).
export interface DocumentQuery {
  readonly search?: string;
  // A requester's one field: their own ask's status, in the public vocabulary.
  readonly statuses?: readonly PublicStatus[];
  // Narrows a staff reach to documents the caller asked for.
  readonly isMine?: boolean;
  // The stored dimensions a staff status is derived from (STAT-axes). A document holds
  // the decisions of its current askers; the rest belong to its current iteration, so a
  // document with none yet holds no progress, validation, restriction or cancellation.
  readonly decisions?: readonly AskDecision[];
  readonly progress?: readonly Progress[];
  readonly validations?: readonly Validation[];
  readonly forbidden?: readonly Answer[];
  readonly cancelled?: readonly Answer[];
  // A category matches its whole subtree.
  readonly categoryIds?: readonly string[];
  readonly projectIds?: readonly string[];
  readonly priorities?: readonly Priority[];
  readonly existingCopies?: readonly ExistingCopyState[];
  readonly catalogRecord?: readonly CatalogRecord[];
  readonly askerIds?: readonly string[];
  // Advanced, ranges rather than values (UI-filters): the page count in use, and the day
  // any current asker asked.
  readonly pages?: ValueRange<number>;
  readonly asked?: DayRange;
  // DOC-property-filter: a condition per property, as `p.<key>` writes it.
  readonly properties?: PropertyParams;
}

// The fields that are lists of values, each counted as a facet.
export type DocumentListField = Exclude<
  keyof DocumentQuery,
  "search" | "isMine" | "properties" | DocumentRangeField
>;

export type DocumentRangeField = "pages" | "asked";

// Query-string names; the same names address the filter in the page URL.
export const documentQueryParams = {
  search: "q",
  statuses: "status",
  isMine: "mine",
  decisions: "decision",
  progress: "progress",
  validations: "validation",
  forbidden: "forbidden",
  cancelled: "cancelled",
  categoryIds: "category",
  projectIds: "project",
  priorities: "priority",
  existingCopies: "copy",
  catalogRecord: "catalogRecord",
  askerIds: "asker",
  pages: "pages",
  asked: "asked",
  // A prefix: `p.size`, `p.size.none`.
  properties: "p.",
} as const satisfies Record<keyof DocumentQuery, string>;

const mineValue = "1";

const listSeparator = ",";

const idValueSchema = z.uuid();

const listFields = [
  "statuses",
  "decisions",
  "progress",
  "validations",
  "forbidden",
  "cancelled",
  "categoryIds",
  "projectIds",
  "priorities",
  "existingCopies",
  "catalogRecord",
  "askerIds",
] as const satisfies readonly DocumentListField[];

export function toDocumentSearchParams(query: DocumentQuery): URLSearchParams {
  const params = new URLSearchParams();
  const search = query.search?.trim();
  if (search) {
    params.set(documentQueryParams.search, search);
  }

  if (query.isMine === true) {
    params.set(documentQueryParams.isMine, mineValue);
  }

  for (const field of listFields) {
    const values = query[field];
    if (values !== undefined && values.length > 0) {
      params.set(documentQueryParams[field], values.join(listSeparator));
    }
  }

  const pages = formatRange(query.pages);
  if (pages !== null) {
    params.set(documentQueryParams.pages, pages);
  }

  const asked = formatDayRange(query.asked);
  if (asked !== null) {
    params.set(documentQueryParams.asked, asked);
  }

  writePropertyParams(params, query.properties);
  return params;
}

// Unknown or malformed values are dropped, so a stale link still opens the view.
export function parseDocumentSearchParams(params: URLSearchParams): DocumentQuery {
  const listOf = <Value extends string>(field: DocumentListField, schema: z.ZodType<Value>) => {
    const raw = params.get(documentQueryParams[field]) ?? "";
    const values = raw.split(listSeparator).flatMap((value) => {
      const parsed = schema.safeParse(value.trim());
      return parsed.success ? [parsed.data] : [];
    });
    return values.length === 0 ? undefined : [...new Set(values)];
  };

  return {
    search: params.get(documentQueryParams.search)?.trim() || undefined,
    statuses: listOf("statuses", publicStatusSchema),
    isMine: params.get(documentQueryParams.isMine) === mineValue || undefined,
    decisions: listOf("decisions", askDecisionSchema),
    progress: listOf("progress", progressSchema),
    validations: listOf("validations", validationSchema),
    forbidden: listOf("forbidden", answerSchema),
    cancelled: listOf("cancelled", answerSchema),
    categoryIds: listOf("categoryIds", idValueSchema),
    projectIds: listOf("projectIds", idValueSchema),
    priorities: listOf("priorities", prioritySchema),
    existingCopies: listOf("existingCopies", existingCopyStateSchema),
    catalogRecord: listOf("catalogRecord", catalogRecordSchema),
    askerIds: listOf("askerIds", idValueSchema),
    pages: parseRange(params.get(documentQueryParams.pages), parseCount),
    asked: parseDayRange(params.get(documentQueryParams.asked)),
    properties: propertyParamsOf(params),
  };
}

// True when the two name the same filter, however their lists are ordered.
export function isSameDocumentQuery(first: DocumentQuery, second: DocumentQuery): boolean {
  const canonical = (query: DocumentQuery) => {
    const params = toDocumentSearchParams({ ...query, properties: undefined });
    for (const field of listFields) {
      const values = query[field];
      if (values !== undefined && values.length > 0) {
        params.set(documentQueryParams[field], values.toSorted().join(listSeparator));
      }
    }

    params.sort();
    return `${params.toString()}&${canonicalPropertyParams(query.properties)}`;
  };

  return canonical(first) === canonical(second);
}

// ---------------------------------------------------------------- grouping

// How the rows are arranged. Not a filter: it keeps every row and is not saved in a watchlist
// (VIEW-ingest-detail). Batches need `request.read_ingest`; without it the server does not group by
// batch, and a requester's list is never grouped.
export const documentGroupings = ["batch", "project"] as const;

export const documentGroupingSchema = z.enum(documentGroupings);

export type DocumentGrouping = z.infer<typeof documentGroupingSchema>;

export const documentGroupingParam = "group";

export function parseDocumentGrouping(params: URLSearchParams): DocumentGrouping | null {
  const grouping = documentGroupingSchema.safeParse(params.get(documentGroupingParam));
  return grouping.success ? grouping.data : null;
}

export const documentSorts = ["urgent", "newest", "oldest", "title", "shelfMark"] as const;
export const publicDocumentSorts = ["latest", "oldest", "title"] as const;
export const documentSortSchema = z.enum([...documentSorts, ...publicDocumentSorts]);
export type DocumentSort = z.infer<typeof documentSortSchema>;
export const documentSortParam = "sort";
export function parseDocumentSort(params: URLSearchParams, isPublic = false): DocumentSort {
  const parsed = documentSortSchema.safeParse(params.get(documentSortParam));
  if (!parsed.success) return isPublic ? "latest" : "urgent";
  if (isPublic)
    return publicDocumentSorts.includes(parsed.data as (typeof publicDocumentSorts)[number])
      ? parsed.data
      : "latest";
  return documentSorts.includes(parsed.data as (typeof documentSorts)[number])
    ? parsed.data
    : "urgent";
}

export function writeDocumentSort(
  params: URLSearchParams,
  sort: DocumentSort,
  isPublic = false,
): void {
  const defaultSort = isPublic ? "latest" : "urgent";
  const allowed = isPublic ? publicDocumentSorts : documentSorts;
  if (!allowed.some((value) => value === sort) || sort === defaultSort)
    params.delete(documentSortParam);
  else params.set(documentSortParam, sort);
}

// ---------------------------------------------------------------- slices

// The list arrives a slice at a time. A cursor is opaque: null asks for the first slice, and
// each slice names the cursor of the next one. Not part of the page URL, which names the filter.
export interface DocumentSlice {
  readonly cursor: string | null;
  readonly limit?: number;
}

export const documentSliceParams = { cursor: "cursor", limit: "limit" } as const;

export const documentSliceSize = 50;

export const maximumDocumentSliceSize = 200;

export function parseDocumentSliceParams(params: URLSearchParams): Required<DocumentSlice> {
  const limit = z.coerce
    .number()
    .int()
    .min(1)
    .max(maximumDocumentSliceSize)
    .safeParse(params.get(documentSliceParams.limit) ?? undefined);
  return {
    cursor: params.get(documentSliceParams.cursor) || null,
    limit: limit.success ? limit.data : documentSliceSize,
  };
}

// ---------------------------------------------------------------- responses

const groupCounts = {
  // Rows of the group matching the whole filter, across every slice.
  total: z.int32(),
  // How many of this slice's rows, next in order, fall into the group.
  rowCount: z.int32(),
};

// A group header. A null batch or project gathers the rows that have none.
export const documentGroupSchema = z.discriminatedUnion("kind", [
  z.object({
    kind: z.literal("batch"),
    batch: batchSchema.nullable(),
    // Every document of the batch within reach, filtered or not, and how many are in each
    // addition state (additionStateOf in src/domain/documents.ts).
    size: z.int32(),
    additions: z.record(z.enum(additionStates), z.int32()),
    ...groupCounts,
  }),
  z.object({ kind: z.literal("project"), project: projectSchema.nullable(), ...groupCounts }),
]);

export type DocumentGroup = z.infer<typeof documentGroupSchema>;

export const documentPageSchema = z.object({
  audience: audienceSchema,
  // One slice of the rows, in the list's order.
  items: z.array(documentRecordSchema),
  // Rows matching the whole filter, across every slice.
  total: z.int32(),
  // Null on the last slice.
  nextCursor: z.string().nullable(),
  // When grouped, the groups this slice's rows fall into, in order; empty otherwise. The rows
  // are sorted by group first, so a group spans consecutive rows and maybe several slices.
  groups: z.array(documentGroupSchema),
  // Each field's values with a match, counted over every other active filter. A field the
  // audience does not have is empty: a requester has only the status, staff everything else.
  facets: z.object({
    statuses: facetCountsOf(publicStatusSchema),
    decisions: facetCountsOf(askDecisionSchema),
    progress: facetCountsOf(progressSchema),
    validations: facetCountsOf(validationSchema),
    forbidden: facetCountsOf(answerSchema),
    cancelled: facetCountsOf(answerSchema),
    categoryIds: facetCountsOf(z.uuid()),
    projectIds: facetCountsOf(z.uuid()),
    priorities: facetCountsOf(prioritySchema),
    existingCopies: facetCountsOf(existingCopyStateSchema),
    catalogRecord: facetCountsOf(catalogRecordSchema),
    askerIds: facetCountsOf(z.uuid()),
  } satisfies Record<DocumentListField, z.ZodType>),
  // DOC-property-filter: the enum and yes/no properties' values, by key.
  propertyFacets: propertyFacetsSchema,
});

export type DocumentPage = z.infer<typeof documentPageSchema>;

export const documentDetailSchema = z.object({
  audience: audienceSchema,
  record: documentRecordSchema,
  // Newest first.
  log: z.array(statusLogEntrySchema),
});

export type DocumentDetail = z.infer<typeof documentDetailSchema>;

export const documentRelinkSchema = z.object({ catalogId: z.string().trim().min(1) });
export type DocumentRelink = z.infer<typeof documentRelinkSchema>;

export const documentPerspectiveParam = "perspective";

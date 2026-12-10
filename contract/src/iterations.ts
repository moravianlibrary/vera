// What may be changed on a document's current iteration from the Documents and Validations panes:
// reclassify it, set where its scan is available, enter its
// page count, run the checks again over the record as the catalog has it now, cancel it and resume
// it (ACT-cancel, ACT-resume), and overrule its restriction (ACT-overrule). Each is its own
// permission, scoped by the iteration's category (PERM-self-scoped), and the server checks it
// again; a pane only leaves out what the caller may not do.

import { prioritySchema, progressSchema, publicationLinkSchema } from "@vera/domain/entities";
import { reviewStateSchema } from "@vera/domain/validations";
import { z } from "zod";

const idValueSchema = z.uuid();

// ---------------------------------------------------------------- reclassify

// Category and priority after approval, before the scan exists (LC-ITER-reclassify).
export const reclassificationSchema = z.object({
  categoryId: idValueSchema,
  priority: prioritySchema,
});

export type Reclassification = z.infer<typeof reclassificationSchema>;

export const reclassificationResultSchema = z.object({
  categoryId: z.uuid(),
  priority: prioritySchema,
  // Moved out of the caller's custody: it leaves their queues and they cannot move it back.
  isHandedOver: z.boolean(),
});

export type ReclassificationResult = z.infer<typeof reclassificationResultSchema>;

// ---------------------------------------------------------------- publish

// Where a reader opens the scan. Setting it is what makes the item Published (ACT-publish): a web
// address, or a PID or viewer's address an enabled Link instance turns into the canonical link,
// which the result carries (PLG-kinds).
export const publicationSchema = z.object({
  link: z.string().trim().min(1),
});

export type Publication = z.infer<typeof publicationSchema>;

export const publicationResultSchema = z.object({
  links: z.array(publicationLinkSchema),
  progress: progressSchema,
});

export type PublicationResult = z.infer<typeof publicationResultSchema>;

// ---------------------------------------------------------------- page count and recheck

// A page count someone counted: the manual source, above the catalog and the predictor
// (DOC-manual-page-count). The one value entered in VERA; entering it runs the checks again.
// Every other defect is repaired in the catalog and picked up by a recheck (decided 2026-10-06).
export const pageCountSchema = z
  .object({
    pages: z.int32().positive(),
  })
  .strict();

export type PageCount = z.infer<typeof pageCountSchema>;

// A recheck carries nothing: it pulls the record from the catalog and runs the checks.
export const recheckSchema = z.object({});

export type Recheck = z.infer<typeof recheckSchema>;

// What the checks found once they ran again. A defect they no longer find needs no verdict.
export const recheckResultSchema = z.object({
  clearedKeys: z.array(z.string()),
  // Where it stands in Validations now; null once nothing holds it there.
  review: reviewStateSchema.nullable(),
  progress: progressSchema,
});

export type RecheckResult = z.infer<typeof recheckResultSchema>;

export const bulkRecheckSchema = z.object({ ids: z.array(idValueSchema), query: z.string() }).strict();
export const bulkRecheckResultSchema = z.object({
  runId: idValueSchema,
  count: z.int32().nonnegative(),
  skipped: z.int32().nonnegative(),
});
export type BulkRecheck = z.infer<typeof bulkRecheckSchema>;
export type BulkRecheckResult = z.infer<typeof bulkRecheckResultSchema>;

// ---------------------------------------------------------------- cancel

// Held at the gate rather than moved; every asker reads why (STAT-gates).
export const cancellationRequestSchema = z.object({
  publicText: z.string().trim().min(1),
  internalText: z.string().trim().min(1).nullable(),
});

export type CancellationRequest = z.infer<typeof cancellationRequestSchema>;

export const cancellationResultSchema = z.object({
  progress: progressSchema,
  // How many askers are told.
  askerCount: z.int32(),
});

export type CancellationResult = z.infer<typeof cancellationResultSchema>;

// ---------------------------------------------------------------- resume and overrule

// Resume carries nothing: the hold is lifted and the item returns to the pool, not to its old
// list (LC-ITER-resume).
export const resumeSchema = z.object({});

export type Resume = z.infer<typeof resumeSchema>;

// Why an administrator lifts the restriction; staff read it (ACT-overrule).
export const overruleSchema = z.object({
  note: z.string().trim().min(1),
});

export type Overrule = z.infer<typeof overruleSchema>;

// Where the gates leave it once the hold or the restriction is gone.
export const releaseResultSchema = z.object({
  progress: progressSchema,
});

export type ReleaseResult = z.infer<typeof releaseResultSchema>;

// Independent mixes: proportions, revisions, snapshots, Primary designation and lifecycle.

import { distributionSchema } from "@vera/domain/entities";
import { z } from "zod";
import { namesSchema } from "./user-settings";

export const mixRecordSchema = distributionSchema.extend({
  everUsed: z.boolean(),
  usageCount: z.int32().nonnegative(),
  followers: z.array(z.object({ id: z.uuid(), name: z.string(), isArchived: z.boolean() })),
});

export type MixRecord = z.infer<typeof mixRecordSchema>;

export const mixDraftSchema = z.object({
  names: namesSchema,
  fromMixId: z.uuid().nullable(),
  fromRevision: z.int32().positive().nullable(),
});

export type MixDraft = z.infer<typeof mixDraftSchema>;

export const mixSetChangeSchema = z.object({
  parentId: z.uuid().nullable(),
  shares: z.record(z.string(), z.number().min(0).max(100).nullable()),
  revision: z.int32().positive(),
});

export type MixSetChange = z.infer<typeof mixSetChangeSchema>;

export const mixSnapshotDraftSchema = z.object({
  revision: z.int32().positive(),
  label: z.string().trim().min(1),
});

export type MixSnapshotDraft = z.infer<typeof mixSnapshotDraftSchema>;

// Export requests and the versioned field catalog contract.

import type { ExportField as DomainExportField } from "@vera/domain/plugin-api/export-profile";
import { exportFieldCatalogSchema } from "@vera/domain/plugin-api/export-profile";
import { z } from "zod";

export const exportFieldCatalogSchemaV1 = exportFieldCatalogSchema;
export type ExportField = DomainExportField;
export type ExportFieldCatalog = z.infer<typeof exportFieldCatalogSchemaV1>;

export const exportSourceSchema = z.discriminatedUnion("kind", [
  z.object({
    kind: z.literal("documents"),
    ids: z.array(z.uuid()).optional(),
    query: z.string().optional(),
  }),
  z.object({
    kind: z.literal("requests"),
    ids: z.array(z.uuid()).optional(),
    query: z.string().optional(),
  }),
  z.object({
    kind: z.literal("validations"),
    ids: z.array(z.uuid()).optional(),
    query: z.string().optional(),
  }),
  z.object({
    kind: z.literal("tasks"),
    ids: z.array(z.uuid()).optional(),
    query: z.string().optional(),
  }),
  z.object({ kind: z.literal("list"), listId: z.uuid() }),
]);
export const exportRequestSchema = z.object({ profileId: z.uuid(), source: exportSourceSchema });
export type ExportRequest = z.infer<typeof exportRequestSchema>;

// PLG-api-kinds: Export profile.
import { z } from "zod";

export const exportFieldAudiences = ["public", "staff"] as const;
export const exportFieldSchema = z.object({
  name: z.string().min(1),
  label: z.object({ en: z.string(), cs: z.string() }),
  audience: z.enum(exportFieldAudiences),
});
export const exportFieldCatalogSchema = z.object({
  version: z.literal(1),
  fields: z.array(exportFieldSchema),
});
export type ExportField = z.infer<typeof exportFieldSchema>;
export type ExportFieldCatalog = z.infer<typeof exportFieldCatalogSchema>;

export const exportFieldCatalogVersion = 1 as const;
export const exportFields = [
  ["document.title", "Document title", "Název dokumentu", "public"],
  ["document.catalogId", "Catalog ID", "ID katalogu", "public"],
  ["document.unit", "Volume", "Svazek", "staff"],
  ["document.barcode", "Barcode", "Čárový kód", "staff"],
  ["iteration.shelfMark", "Shelf mark", "Signatura", "staff"],
  ["iteration.pages", "Pages", "Počet stran", "staff"],
  ["iteration.category", "Category", "Kategorie", "staff"],
  ["iteration.priority", "Priority", "Priorita", "staff"],
  ["iteration.project", "Project", "Projekt", "staff"],
  ["iteration.status", "Status", "Stav", "staff"],
  ["list.number", "List number", "Číslo seznamu", "staff"],
  ["request.number", "Request number", "Číslo žádosti", "public"],
  ["request.askerCount", "People asking", "Počet žadatelů", "staff"],
] as const;

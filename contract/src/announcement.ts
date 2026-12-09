import { z } from "zod";

export const announcementTextsSchema = z
  .object({
    cs: z.string().trim().min(1).optional(),
    en: z.string().trim().min(1).optional(),
  })
  .refine((texts) => texts.cs !== undefined || texts.en !== undefined);

export const announcementDraftTextsSchema = z.object({
  cs: z.string().trim().optional(),
  en: z.string().trim().optional(),
});

export const announcementSeveritySchema = z.enum(["info", "warning", "outage"]);

export const announcementSchema = z.object({
  texts: announcementTextsSchema,
  severity: announcementSeveritySchema,
  showUntil: z.iso.datetime().nullable(),
});

export const announcementDraftSchema = z.object({
  texts: announcementDraftTextsSchema,
  severity: announcementSeveritySchema,
  showUntil: z.iso.datetime().nullable(),
});

export type Announcement = z.infer<typeof announcementSchema>;
export type AnnouncementDraft = z.infer<typeof announcementDraftSchema>;

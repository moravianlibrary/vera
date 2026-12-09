import type { Announcement, AnnouncementDraft } from "@vera/contract/announcement";
import { announcementSchema } from "@vera/contract/announcement";
import { apiRoutes } from "@vera/contract/routes";
import { deleteResource, getJson, putJson } from "@/api/http";

const currentSchema = announcementSchema.nullable();

export function getAnnouncement(): Promise<Announcement | null> {
  return getJson(apiRoutes.announcement, currentSchema);
}

export function setAnnouncement(value: AnnouncementDraft): Promise<Announcement> {
  return putJson(apiRoutes.announcement, value, announcementSchema);
}

export function removeAnnouncement(): Promise<void> {
  return deleteResource(apiRoutes.announcement);
}

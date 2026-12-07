import { z } from "zod";
import { notificationHookSchema } from "./hooks";

export const notificationChoicesSchema = z.object({
  doNotSend: z.boolean(),
  hooks: z.record(z.string(), z.boolean()),
  channelsOff: z.array(z.string()).optional(),
  noHookEmail: z.boolean().optional(),
});

export type NotificationChoices = z.infer<typeof notificationChoicesSchema>;

export const publicNotificationPreferencesSchema = z.object({
  userId: z.uuid(),
  email: z.string(),
  focusedHookId: z.uuid().nullable(),
  focusedWatchlistId: z.uuid().nullable(),
  focusedWatchlistName: z.string().nullable(),
  hooks: z.array(notificationHookSchema),
  channels: z.array(z.object({ id: z.string(), name: z.string() })),
  notifications: notificationChoicesSchema,
});

export type PublicNotificationPreferences = z.infer<typeof publicNotificationPreferencesSchema>;

// Opaque, server-side tokens for the mock email preference link. A production server signs or
// stores these outside the browser and verifies expiry before serving the limited preference API.

import { database } from "@/mocks/database";
import { sessionOf } from "@/mocks/session";
import { changeUserSettings, userSettingsOf } from "@/mocks/user-settings";
import { watchlistChannelsOf } from "@/mocks/watchlist-channels";
import { storeWatchlistViewers } from "@/mocks/watchlist-viewer-store";
import { findVisibleWatchlist, viewerOf } from "@/mocks/watchlists";

interface TokenGrant {
  userId: string;
  hookId: string | null;
  watchlistId: string | null;
  expiresAt: number;
}

const grants = new Map<string, TokenGrant>();
const lifetimeMilliseconds = 30 * 24 * 60 * 60_000;

export function issueNotificationToken(
  userId: string,
  hookId: string | null,
  watchlistId: string | null = null,
): string {
  const token = crypto.randomUUID();
  grants.set(token, { userId, hookId, watchlistId, expiresAt: Date.now() + lifetimeMilliseconds });
  return token;
}

export function notificationGrantOf(token: string): TokenGrant | null {
  const grant = grants.get(token);
  return grant !== undefined && grant.expiresAt > Date.now() ? grant : null;
}

export function publicNotificationChoices(token: string) {
  const grant = notificationGrantOf(token);
  if (grant === null) return null;
  const user = database.users.find((candidate) => candidate.id === grant.userId);
  if (user === undefined) return null;
  return {
    userId: grant.userId,
    email: user.email ?? "",
    focusedHookId: grant.hookId,
    focusedWatchlistId: grant.watchlistId,
    focusedWatchlistName:
      grant.watchlistId === null
        ? null
        : (() => {
            const session = sessionOf(grant.userId);
            return session === null
              ? null
              : (findVisibleWatchlist(session, grant.watchlistId)?.name ?? null);
          })(),
    channels: watchlistChannelsOf(grant.userId).map(({ id, name }) => ({ id, name })),
    hooks: database.hooks.flatMap((hook) =>
      hook.recipientPreference == null
        ? []
        : [
            {
              id: hook.id,
              label: hook.recipientPreference.label,
              events: hook.events,
              defaultEnabled: hook.recipientPreference.defaultEnabled,
              isActive: hook.state === "active",
            },
          ],
    ),
    notifications: userSettingsOf(grant.userId).notifications ?? {
      doNotSend: false,
      hooks: {},
      channelsOff: [],
      noHookEmail: false,
    },
  };
}

export function changePublicNotificationChoices(
  token: string,
  notifications: {
    doNotSend: boolean;
    hooks: Record<string, boolean>;
    channelsOff?: string[];
    noHookEmail?: boolean;
  },
) {
  const grant = notificationGrantOf(token);
  if (grant === null) return null;
  const allowedIds = new Set(
    database.hooks.filter((hook) => hook.recipientPreference != null).map((hook) => hook.id),
  );
  const permittedHooks = Object.fromEntries(
    Object.entries(notifications.hooks).filter(([id]) => allowedIds.has(id)),
  );
  const allowedChannels = new Set(watchlistChannelsOf(grant.userId).map((channel) => channel.id));
  changeUserSettings(grant.userId, {
    notifications: {
      ...userSettingsOf(grant.userId).notifications,
      doNotSend: notifications.doNotSend,
      hooks: permittedHooks,
      channelsOff: (notifications.channelsOff ?? []).filter((id) => allowedChannels.has(id)),
      noHookEmail: notifications.noHookEmail ?? false,
    },
  });
  return publicNotificationChoices(token);
}

export function stopPublicWatchlistNotifications(token: string) {
  const grant = notificationGrantOf(token);
  if (grant === null || grant.watchlistId === null) return null;
  const session = sessionOf(grant.userId);
  const watchlist = session === null ? null : findVisibleWatchlist(session, grant.watchlistId);
  if (watchlist === null) return null;
  viewerOf(grant.userId, watchlist);
  database.watchlistViewers = database.watchlistViewers.map((row) =>
    row.userId === grant.userId && row.watchlistId === grant.watchlistId
      ? {
          ...row,
          push: false,
          channels: Object.fromEntries(
            Object.keys(row.channels).map((id) => [
              id,
              {
                ...row.channels[id],
                isOn: false,
              },
            ]),
          ),
        }
      : row,
  );
  storeWatchlistViewers(database.watchlistViewers);
  return publicNotificationChoices(token);
}

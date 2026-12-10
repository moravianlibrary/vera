// Resolves the emulated user into a session the way the server would: roles held by hand or
// mapped by an Identity plugin, grants as the union of those roles, and category custody from
// groups plus direct membership ([UI-pages], [ACCESS-mapping-at-login]). Read afresh on every request, so a role
// changed on User management reaches the next one.

import type { AccessUser } from "@vera/domain/access";
import { grantsOf, heldRoleIdsOf, isSuspended } from "@vera/domain/access";
import type { Session } from "@vera/domain/entities";
import type { Permission } from "@vera/domain/permissions";
import type { MockUserProfile } from "@/config/env";
import { database } from "@/mocks/database";

const userIdsByProfile = {
  admin: "00000001-0000-7000-8000-000000000003",
  curator: "00000001-0000-7000-8000-000000000008",
  digitization: "00000001-0000-7000-8000-000000000002",
  staff: "00000001-0000-7000-8000-000000000004",
  reader: "00000001-0000-7000-8000-000000000005",
  "no-access": "00000001-0000-7000-8000-000000000010",
  "project-user": "00000001-0000-7000-8000-000000000009",
} as const satisfies Record<MockUserProfile, string>;

export function resolveSession(profile: MockUserProfile): Session {
  const session = sessionOf(userIdsByProfile[profile]);
  if (session === null) {
    throw new Error(`Mock profile "${profile}" points at an unknown user`);
  }

  return session;
}

// Anyone's session as the server would resolve it: what a shared watchlist reaches is asked
// for every person in its audience.
export function sessionOf(userId: string): Session | null {
  const user = database.users.find((candidate) => candidate.id === userId);
  if (user === undefined) {
    return null;
  }

  const roleIds = roleIdsOf(userId);
  return {
    user,
    roleIds,
    exportRowLimit: exportLimitOf(roleIds),
    grants: grantsOf(database.roles, roleIds),
    custodyCategoryIds: custodyOf(userId),
    groupIds: database.groups
      .filter((group) => group.memberIds.includes(userId))
      .map(({ id }) => id),
  };
}

function exportLimitOf(roleIds: readonly string[]): number | null {
  const limits = database.roles
    .filter((role) => roleIds.includes(role.id))
    .map((role) => role.exportRowLimit);
  return limits.includes(null)
    ? null
    : Math.max(0, ...limits.filter((value): value is number => value !== null));
}

// The roles a person holds now, however they hold them; none for somebody never given one, and
// none while they are suspended, though they are kept (ACCESS-suspend).
export function roleIdsOf(userId: string): string[] {
  const access = database.userAccess[userId];
  return access === undefined || isSuspended(access) ? [] : heldRoleIdsOf(access);
}

// ACCESS-suspend: their login is refused.
export function isSuspendedUser(userId: string): boolean {
  const access = database.userAccess[userId];
  return access !== undefined && isSuspended(access);
}

// Everyone holding the permission through some role, at any scope.
export function holdersOfPermission(permission: Permission): string[] {
  return database.users
    .filter((user) =>
      grantsOf(database.roles, roleIdsOf(user.id)).some((grant) => grant.permission === permission),
    )
    .map(({ id }) => id);
}

// A user as User management shows them: who they are, how they hold their roles and sign in.
export function accessUserOf(user: Session["user"]): AccessUser {
  const access = database.userAccess[user.id];
  return {
    ...user,
    entry: access?.entry ?? null,
    handRoleIds: [...(access?.handRoleIds ?? [])],
    mappedRoles: [...(access?.mappedRoles ?? [])],
    groupIds: database.groups
      .filter((group) => group.memberIds.includes(user.id))
      .map(({ id }) => id),
    identities: [...(access?.identities ?? [])],
    suspendedAt: access?.suspendedAt ?? null,
  };
}

function custodyOf(userId: string): string[] {
  const viaGroups = database.groups
    .filter((group) => group.memberIds.includes(userId))
    .flatMap((group) => group.categoryIds);
  const direct = Object.entries(database.categoryMembers)
    .filter(([, memberIds]) => memberIds.includes(userId))
    .map(([categoryId]) => categoryId);
  return [...new Set([...viaGroups, ...direct])];
}

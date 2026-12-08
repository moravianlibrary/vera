// What the server does for User management (view-catalog.md; permissions.md §1, §4; identity.md;
// proposal-custody.md §2, §7): with `access.read`, every user, role, group and request custody
// and what links them; with `access.manage`, changing them. It refuses whatever would leave
// nobody able to manage access, a grant at a scope its permission does not take, and a name or
// an identity already taken. Mapped roles are the providers' and are never written here. Deleting
// a custody starts a run to place its open proposals again (L8).
// TODO(rrandiak): log these as `access` events (status-log.md §3) once the log has subjects other
// than documents.

import type {
  AccessIndex,
  CustodyDraft,
  CustodyImpact,
  CustodyMembers,
  GroupMembers,
  HandRoles,
  IdentityLink,
  LocalAccount,
  RecordDraft,
  RoleDraft,
  RoleImpact,
  UserGroups,
} from "@vera/contract/access";
import { newId } from "@vera/contract/ids";
import {
  accessProposalsOf,
  custodyImpactOf,
  openProposalCountsByCustody,
  custodyRecordOf as sharedCustodyRecordOf,
} from "@vera/contract/queries/custodies";
import type {
  AccessGroup,
  AccessUser,
  CustodyRecord,
  Identity,
  IdentityInstance,
  Role,
} from "@vera/domain/access";
import { heldRoleIdsOf, holdersOf, managersOf, mappingsOf, roleNameOf } from "@vera/domain/access";
import type { Session } from "@vera/domain/entities";
import { isShared } from "@vera/domain/entities";
import { hasPermission, isAcceptedGrant, missingRequirementsOf } from "@vera/domain/permissions";
import { propertyNameOf } from "@/features/properties/property-names";
import { database, mockStore } from "@/mocks/database";
import type { UserAccess } from "@/mocks/fixtures/access";
import type { StoredRequestCustody } from "@/mocks/fixtures/request-custodies";
import type { Outcome, Refusal } from "@/mocks/mutations";
import { custodyRules, identityInstances } from "@/mocks/plugin-instances";
import { allPropertyDefinitions } from "@/mocks/properties";
import { mockRequestPlugins } from "@/mocks/requests";
import { accessUserOf } from "@/mocks/session";
import { startPlacingRun } from "@/mocks/tasks";
import { mockNow } from "@/mocks/today";
import { audienceReachOf } from "@/mocks/watchlists";

export function canReadAccess(session: Session): boolean {
  return hasPermission(session, "access.read");
}

export function exportRowLimitOf(session: Session): number | null {
  const limits = database.roles
    .filter((role) => session.roleIds.includes(role.id))
    .map((role) => role.exportRowLimit);
  return limits.includes(null)
    ? null
    : Math.max(0, ...limits.filter((limit): limit is number => limit !== null));
}

const mayNotManage: Refusal = { status: 403, message: "You may not change users, groups or roles" };

const lastManager: Refusal = {
  status: 409,
  code: "access.last_manager",
  message: "Nobody could manage access after this",
};

// ---------------------------------------------------------------- the page

export function accessIndex(): AccessIndex {
  const store = mockStore();
  const rules = custodyRules();
  const openCounts = openProposalCountsByCustody(store, mockRequestPlugins);
  return {
    properties: allPropertyDefinitions().map((definition) => ({
      key: definition.key,
      name: propertyNameOf(definition),
    })),
    asOf: mockNow().toISOString(),
    users: database.users.map(accessUserOf),
    roles: database.roles,
    groups: database.groups,
    custodies: database.requestCustodies
      .toSorted((first, second) => Number(second.isFallback) - Number(first.isFallback))
      .map((custody) => ({
        ...sharedCustodyRecordOf(custody, openCounts, rules),
        memberIds: [...custody.memberIds],
        groupIds: [...custody.groupIds],
      })),
    identityInstances: identityInstances(),
    categoryMemberships: Object.entries(database.categoryMembers).map(([categoryId, userIds]) => ({
      categoryId,
      userIds: [...userIds],
    })),
    categories: database.categories,
    proposals: accessProposalsOf(store, mockRequestPlugins),
    projects: database.projects.map(({ id, name, managerId, memberIds, memberGroupIds }) => ({
      id,
      name,
      managerId,
      memberIds: [...memberIds],
      memberGroupIds: [...memberGroupIds],
    })),
    sharedWatchlists: database.watchlists.filter(isShared).map((watchlist) => {
      const { reachedIds, outOfViewIds } = audienceReachOf(watchlist.audience, watchlist.view);
      return { ...watchlist, reachedUserIds: reachedIds, outOfViewUserIds: outOfViewIds };
    }),
  };
}

function custodyRecordOf(custody: StoredRequestCustody): CustodyRecord {
  const counts = openProposalCountsByCustody(mockStore(), mockRequestPlugins);
  return sharedCustodyRecordOf(custody, counts, custodyRules());
}

// ---------------------------------------------------------------- shared checks

function guard(session: Session): Refusal | null {
  return hasPermission(session, "access.manage") ? null : mayNotManage;
}

// Whether somebody could still manage access with these roles and these holdings.
function keepsManager(
  roles: readonly Role[],
  access: Readonly<Record<string, UserAccess>>,
): boolean {
  const holders = database.users.map((user) => ({
    handRoleIds: access[user.id]?.handRoleIds ?? [],
    mappedRoles: access[user.id]?.mappedRoles ?? [],
    suspendedAt: access[user.id]?.suspendedAt ?? null,
  }));
  return managersOf(holders, roles).length > 0;
}

function grantsRefusal(draft: RoleDraft): Refusal | null {
  const permissions = draft.grants.map((grant) => grant.permission);
  if (new Set(permissions).size !== permissions.length) {
    return {
      status: 422,
      code: "role.duplicate_permission",
      message: "Each permission is granted once, at one scope",
    };
  }

  const refused = draft.grants.find((grant) => !isAcceptedGrant(grant));
  if (refused !== undefined) {
    return {
      status: 422,
      message:
        refused.scope === null
          ? `${refused.permission} needs a scope`
          : `${refused.permission} does not take the scope ${refused.scope}`,
    };
  }

  const [missing] = missingRequirementsOf(draft.grants);
  if (missing !== undefined) {
    const { grant, needs } = missing;
    return {
      status: 422,
      code: "role.requires",
      message: `${grant.permission} needs ${needs.permission}${needs.scope === null ? "" : ` at ${needs.scope}`}`,
    };
  }

  return null;
}

function nameTaken(name: string): Refusal {
  return { status: 409, code: "access.name_taken", message: `There is already one called ${name}` };
}

function namesTaken(
  names: { cs?: string; en?: string },
  other: readonly { names: { cs?: string; en?: string } }[],
) {
  return Object.values(names).some(
    (name) =>
      name !== undefined &&
      other.some((record) =>
        Object.values(record.names).some(
          (candidate) => candidate?.toLocaleLowerCase() === name.toLocaleLowerCase(),
        ),
      ),
  );
}

function storedName(names: { cs?: string; en?: string }): string {
  return names.en ?? names.cs ?? "";
}

const unknownRecord = (what: string): Refusal => ({ status: 404, message: `No such ${what}` });

function nextIdOf(prefix: string, ids: readonly string[]): string {
  const numbers = ids
    .filter((candidate) => candidate.startsWith(prefix))
    .map((candidate) => Number(candidate.slice(prefix.length)))
    .filter(Number.isInteger);
  return `${prefix}${Math.max(0, ...numbers) + 1}`;
}

// ---------------------------------------------------------------- roles

export function createRole(session: Session, draft: RoleDraft): Outcome<Role> {
  const refusal = guard(session) ?? grantsRefusal(draft);
  if (refusal !== null) {
    return { refusal };
  }

  const name = roleNameOf(storedName(draft.names));
  if (namesTaken(draft.names, database.roles)) {
    return { refusal: nameTaken(name) };
  }

  const role: Role = {
    id: database.roles.some((candidate) => candidate.id === name)
      ? nextIdOf(
          `${name}-`,
          database.roles.map(({ id }) => id),
        )
      : name,
    name,
    names: draft.names,
    descriptions: draft.descriptions,
    isShipped: false,
    grants: draft.grants,
    proposalBatchLimit: draft.proposalBatchLimit,
    proposalDailyLimit: draft.proposalDailyLimit,
    listItemLimit: draft.listItemLimit,
    exportRowLimit: draft.exportRowLimit,
  };
  database.roles = [...database.roles, role];
  return { value: role };
}

export function saveRole(session: Session, roleId: string, draft: RoleDraft): Outcome<Role> {
  const refusal = guard(session) ?? grantsRefusal(draft);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.roles.find((role) => role.id === roleId);
  if (stored === undefined) {
    return { refusal: unknownRecord("role") };
  }

  const name = roleNameOf(storedName(draft.names));
  if (
    namesTaken(
      draft.names,
      database.roles.filter((role) => role.id !== roleId),
    )
  ) {
    return { refusal: nameTaken(name) };
  }

  const role: Role = {
    ...stored,
    name,
    names: draft.names,
    descriptions: draft.descriptions,
    grants: draft.grants,
    proposalBatchLimit: draft.proposalBatchLimit,
    proposalDailyLimit: draft.proposalDailyLimit,
    listItemLimit: draft.listItemLimit,
    exportRowLimit: draft.exportRowLimit,
  };
  const roles = database.roles.map((candidate) => (candidate.id === roleId ? role : candidate));
  if (!keepsManager(roles, database.userAccess)) {
    return { refusal: lastManager };
  }

  database.roles = roles;
  return { value: role };
}

function withoutRole(roleId: string) {
  return {
    roles: database.roles.filter((role) => role.id !== roleId),
    access: Object.fromEntries(
      Object.entries(database.userAccess).map(([userId, held]) => [
        userId,
        {
          ...held,
          handRoleIds: held.handRoleIds.filter((id) => id !== roleId),
          mappedRoles: held.mappedRoles.filter((mapped) => mapped.roleId !== roleId),
        },
      ]),
    ),
  };
}

// Whoever held it keeps their other roles; a mapping still naming it gives nothing until the
// Identity instance is changed on Plugins.
export function deleteRole(session: Session, roleId: string): Outcome<null> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (!database.roles.some((role) => role.id === roleId)) {
    return { refusal: unknownRecord("role") };
  }

  const { roles, access } = withoutRole(roleId);
  if (!keepsManager(roles, access)) {
    return { refusal: lastManager };
  }

  database.roles = roles;
  database.userAccess = access;
  return { value: null };
}

// What deleting the role does: what each holder keeps, the mappings that stop giving anything,
// and whether it would leave nobody able to manage access.
export function roleImpact(session: Session, roleId: string): Outcome<RoleImpact> {
  if (!canReadAccess(session)) {
    return { refusal: mayNotManage };
  }

  if (!database.roles.some((role) => role.id === roleId)) {
    return { refusal: unknownRecord("role") };
  }

  const outcome = withoutRole(roleId);
  return {
    value: {
      holders: holdersOf(database.users.map(accessUserOf), roleId).map(({ user }) => ({
        userId: user.id,
        keptRoleIds: heldRoleIdsOf(outcome.access[user.id] ?? user),
      })),
      mappings: mappingsOf(identityInstances(), roleId),
      leavesNoManager: !keepsManager(outcome.roles, outcome.access),
    },
  };
}

// ---------------------------------------------------------------- users

function accessOf(userId: string): UserAccess {
  return (
    database.userAccess[userId] ?? { handRoleIds: [], mappedRoles: [], identities: [], entry: null }
  );
}

function findUser(userId: string): AccessUser | null {
  const user = database.users.find((candidate) => candidate.id === userId);
  return user === undefined ? null : accessUserOf(user);
}

export function addLocalAccountUser(
  name: string,
  email: string,
  instanceId: string,
  username: string,
  roleIds: string[],
): AccessUser {
  const id = newId();
  database.users = [...database.users, { id, name, kind: "person", email: email || null }];
  database.userAccess = {
    ...database.userAccess,
    [id]: {
      handRoleIds: [...new Set(roleIds)],
      mappedRoles: [],
      identities: [{ instanceId, externalId: username, lastLoginAt: null }],
      entry: null,
    },
  };
  return findUser(id) as AccessUser;
}

export function setHandRoles(
  session: Session,
  userId: string,
  body: HandRoles,
): Outcome<AccessUser> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (findUser(userId) === null) {
    return { refusal: unknownRecord("user") };
  }

  if (body.roleIds.some((roleId) => !database.roles.some((role) => role.id === roleId))) {
    return { refusal: unknownRecord("role") };
  }

  const access = {
    ...database.userAccess,
    [userId]: { ...accessOf(userId), handRoleIds: [...new Set(body.roleIds)] },
  };
  if (!keepsManager(database.roles, access)) {
    return { refusal: lastManager };
  }

  database.userAccess = access;
  return { value: findUser(userId) as AccessUser };
}

export function setIdentityDefaultRole(
  session: Session,
  instanceId: string,
  body: { roleId: string | null },
): Outcome<IdentityInstance> {
  const { roleId } = body;
  const refusal = guard(session);
  if (refusal !== null) return { refusal };
  const identity = identityInstances().find(
    (instance) => instance.id === instanceId && instance.isEnabled,
  );
  if (!identity) return { refusal: unknownRecord("Identity instance") };
  if (roleId !== null && !database.roles.some((role) => role.id === roleId))
    return {
      refusal: {
        status: 422,
        code: "role.not_found",
        message: "Choose an existing role",
      },
    };
  database.pluginInstances = database.pluginInstances.map((instance) =>
    instance.id === instanceId && instance.settings?.kind === "Identity"
      ? { ...instance, settings: { ...instance.settings, defaultRoleId: roleId } }
      : instance,
  );
  return {
    value: identityInstances().find((instance) => instance.id === instanceId) as IdentityInstance,
  };
}

export function setUserGroups(
  session: Session,
  userId: string,
  body: UserGroups,
): Outcome<AccessUser> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (findUser(userId) === null) {
    return { refusal: unknownRecord("user") };
  }

  if (body.groupIds.some((groupId) => !database.groups.some((group) => group.id === groupId))) {
    return { refusal: unknownRecord("group") };
  }

  database.groups = database.groups.map((group) => {
    const others = group.memberIds.filter((id) => id !== userId);
    return { ...group, memberIds: body.groupIds.includes(group.id) ? [...others, userId] : others };
  });
  return { value: findUser(userId) as AccessUser };
}

function identityHolder(instanceId: string, externalId: string): AccessUser | null {
  const holder = database.users.find((user) =>
    accessOf(user.id).identities.some(
      (identity) => identity.instanceId === instanceId && identity.externalId === externalId,
    ),
  );
  return holder === undefined ? null : accessUserOf(holder);
}

// Another way in for the same person: their record, roles and history stay one (identity.md §2).
export function linkIdentity(
  session: Session,
  userId: string,
  link: IdentityLink,
): Outcome<Identity> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const user = findUser(userId);
  if (user === null) {
    return { refusal: unknownRecord("user") };
  }

  if (user.kind === "agent") {
    return {
      refusal: { status: 422, code: "access.agent_no_login", message: "An agent never logs in" },
    };
  }

  const instance = identityInstances().find((candidate) => candidate.id === link.instanceId);
  if (instance === undefined) {
    return { refusal: unknownRecord("identity provider") };
  }

  const holder = identityHolder(link.instanceId, link.externalId);
  if (holder !== null) {
    return {
      refusal: {
        status: 409,
        code: "access.identity_taken",
        message: `${instance.name} ${link.externalId} is already ${holder.name}`,
      },
    };
  }

  const identity: Identity = { ...link, lastLoginAt: null };
  const held = accessOf(userId);
  database.userAccess = {
    ...database.userAccess,
    [userId]: { ...held, identities: [...held.identities, identity] },
  };
  return { value: identity };
}

// ACCESS-link-identity: one way in less. Never their last: suspending is how to stop somebody
// logging in (ACCESS-suspend). Their record, roles and history stay.
export function unlinkIdentity(
  session: Session,
  userId: string,
  instanceId: string,
  externalId: string,
): Outcome<null> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (findUser(userId) === null) {
    return { refusal: unknownRecord("user") };
  }

  const held = accessOf(userId);
  const isIt = (identity: Identity) =>
    identity.instanceId === instanceId && identity.externalId === externalId;
  if (!held.identities.some(isIt)) {
    return { refusal: unknownRecord("identity") };
  }

  if (held.identities.length === 1) {
    return {
      refusal: {
        status: 409,
        code: "access.last_identity",
        message: "It is their only way in; suspend them instead",
      },
    };
  }

  database.userAccess = {
    ...database.userAccess,
    [userId]: { ...held, identities: held.identities.filter((identity) => !isIt(identity)) },
  };
  return { value: null };
}

// ACCESS-suspend: their login is refused and their roles give nothing until restored; the roles,
// groups, history and open asks stay. A person only: an agent never logs in.
export function suspendUser(session: Session, userId: string): Outcome<AccessUser> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const user = findUser(userId);
  if (user === null) {
    return { refusal: unknownRecord("user") };
  }

  if (user.kind === "agent") {
    return {
      refusal: { status: 422, code: "access.agent_no_login", message: "An agent never logs in" },
    };
  }

  if (user.suspendedAt !== null) {
    return {
      refusal: { status: 409, code: "access.suspended", message: `${user.name} is suspended` },
    };
  }

  const access = {
    ...database.userAccess,
    [userId]: { ...accessOf(userId), suspendedAt: mockNow().toISOString() },
  };
  if (!keepsManager(database.roles, access)) {
    return { refusal: lastManager };
  }

  database.userAccess = access;
  return { value: findUser(userId) as AccessUser };
}

export function restoreUser(session: Session, userId: string): Outcome<AccessUser> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const user = findUser(userId);
  if (user === null) {
    return { refusal: unknownRecord("user") };
  }

  if (user.suspendedAt === null) {
    return {
      refusal: {
        status: 409,
        code: "access.not_suspended",
        message: `${user.name} is not suspended`,
      },
    };
  }

  database.userAccess = {
    ...database.userAccess,
    [userId]: { ...accessOf(userId), suspendedAt: null },
  };
  return { value: findUser(userId) as AccessUser };
}

// Somebody with no institutional account; everyone else appears at their first login.
export function createLocalAccount(
  session: Session,
  account: LocalAccount,
): Outcome<AccessUser & { passwordLink: "sent" | "no_mail" }> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const local = identityInstances().find((instance) => instance.isLocal);
  if (local === undefined) {
    return {
      refusal: {
        status: 422,
        code: "access.local_accounts_off",
        message: "Local accounts are switched off",
      },
    };
  }

  if (identityHolder(local.id, account.username) !== null) {
    return {
      refusal: {
        status: 409,
        code: "access.identity_taken",
        message: `${account.username} is taken`,
      },
    };
  }

  if (!account.email.trim()) {
    return {
      refusal: { status: 422, code: "access.email_required", message: "An email is required" },
    };
  }

  if (account.roleIds.some((roleId) => !database.roles.some((role) => role.id === roleId))) {
    return { refusal: unknownRecord("role") };
  }

  return {
    value: {
      ...addLocalAccountUser(
        account.name,
        account.email,
        local.id,
        account.username,
        account.roleIds,
      ),
      passwordLink: "sent",
    },
  };
}

// ---------------------------------------------------------------- groups

export function createGroup(session: Session, draft: RecordDraft): Outcome<AccessGroup> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (database.groups.some((group) => group.name === draft.name)) {
    return { refusal: nameTaken(draft.name) };
  }

  const group: AccessGroup = {
    id: newId(),
    ...draft,
    memberIds: [],
    categoryIds: [],
  };
  database.groups = [...database.groups, group];
  return { value: group };
}

export function saveGroup(
  session: Session,
  groupId: string,
  draft: RecordDraft,
): Outcome<AccessGroup> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.groups.find((group) => group.id === groupId);
  if (stored === undefined) {
    return { refusal: unknownRecord("group") };
  }

  if (database.groups.some((group) => group.id !== groupId && group.name === draft.name)) {
    return { refusal: nameTaken(draft.name) };
  }

  const group = { ...stored, ...draft };
  database.groups = database.groups.map((candidate) =>
    candidate.id === groupId ? group : candidate,
  );
  return { value: group };
}

export function setGroupMembers(
  session: Session,
  groupId: string,
  body: GroupMembers,
): Outcome<AccessGroup> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.groups.find((group) => group.id === groupId);
  if (stored === undefined) {
    return { refusal: unknownRecord("group") };
  }

  if (body.userIds.some((userId) => findUser(userId) === null)) {
    return { refusal: unknownRecord("user") };
  }

  const group = { ...stored, memberIds: [...new Set(body.userIds)] };
  database.groups = database.groups.map((candidate) =>
    candidate.id === groupId ? group : candidate,
  );
  return { value: group };
}

// ---------------------------------------------------------------- request custodies

export function createCustody(session: Session, draft: CustodyDraft): Outcome<CustodyRecord> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  if (namesTaken(draft.names, database.requestCustodies)) {
    return { refusal: nameTaken(storedName(draft.names)) };
  }

  const custody: StoredRequestCustody = {
    id: newId(),
    ...draft,
    name: storedName(draft.names),
    isFallback: false,
    memberIds: [],
    groupIds: [],
  };
  database.requestCustodies = [...database.requestCustodies, custody];
  return { value: custodyRecordOf(custody) };
}

// Renamed, the rules still returning the old name stop placing proposals in it until changed.
export function saveCustody(
  session: Session,
  custodyId: string,
  draft: CustodyDraft,
): Outcome<CustodyRecord> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.requestCustodies.find((custody) => custody.id === custodyId);
  if (stored === undefined) {
    return { refusal: unknownRecord("custody") };
  }

  if (stored.isFallback && JSON.stringify(draft.names) !== JSON.stringify(stored.names)) {
    return {
      refusal: { status: 422, code: "access.fallback", message: "The fallback keeps its name" },
    };
  }

  if (
    namesTaken(
      draft.names,
      database.requestCustodies.filter((custody) => custody.id !== custodyId),
    )
  ) {
    return { refusal: nameTaken(storedName(draft.names)) };
  }

  const custody = { ...stored, ...draft, name: storedName(draft.names) };
  replaceCustody(custody);
  return { value: custodyRecordOf(custody) };
}

export function setCustodyMembers(
  session: Session,
  custodyId: string,
  body: CustodyMembers,
): Outcome<CustodyRecord> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.requestCustodies.find((custody) => custody.id === custodyId);
  if (stored === undefined) {
    return { refusal: unknownRecord("custody") };
  }

  // People only: an agent never decides.
  if (body.userIds.some((userId) => findUser(userId)?.kind !== "person")) {
    return { refusal: unknownRecord("person") };
  }

  if (body.groupIds.some((groupId) => !database.groups.some((group) => group.id === groupId))) {
    return { refusal: unknownRecord("group") };
  }

  const custody = {
    ...stored,
    memberIds: [...new Set(body.userIds)],
    groupIds: [...new Set(body.groupIds)],
  };
  replaceCustody(custody);
  return { value: custodyRecordOf(custody) };
}

// What deleting the custody does: its open proposals are placed again, and those it alone held
// land in the fallback.
export function custodyImpact(session: Session, custodyId: string): Outcome<CustodyImpact> {
  if (!canReadAccess(session)) {
    return { refusal: mayNotManage };
  }

  const custody = database.requestCustodies.find((candidate) => candidate.id === custodyId);
  if (custody === undefined) {
    return { refusal: unknownRecord("custody") };
  }

  return {
    value: custodyImpactOf(mockStore(), mockRequestPlugins, custodyId, custodyRules()),
  };
}

// The server deletes the custody and queues a run over open proposals (ACCESS-custody-delete, L8).
export function deleteCustody(session: Session, custodyId: string): Outcome<null> {
  const refusal = guard(session);
  if (refusal !== null) {
    return { refusal };
  }

  const stored = database.requestCustodies.find((custody) => custody.id === custodyId);
  if (stored === undefined) {
    return { refusal: unknownRecord("custody") };
  }

  if (stored.isFallback) {
    return {
      refusal: { status: 422, code: "access.fallback", message: "The fallback cannot be deleted" },
    };
  }

  database.requestCustodies = database.requestCustodies.filter(
    (custody) => custody.id !== custodyId,
  );
  startPlacingRun(session, {
    label: "User management",
    path: `/access?c=${custodyId}&view=custodies&type=proposals`,
  });
  return { value: null };
}

function replaceCustody(custody: StoredRequestCustody): void {
  database.requestCustodies = database.requestCustodies.map((candidate) =>
    candidate.id === custody.id ? custody : candidate,
  );
}

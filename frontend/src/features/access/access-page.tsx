// Shape: Master–detail.
import type { AccessIndex } from "@vera/contract/access";
import type { AccessUser, Identity, IdentityInstance } from "@vera/domain/access";
import {
  categoryCustodyOf,
  heldRoleIdsOf,
  holdersOf,
  projectsOf,
  requestCustodyOf,
} from "@vera/domain/access";
import { textIn } from "@vera/domain/names";
import { hasPermission } from "@vera/domain/permissions";
import { useState } from "react";
import { useSearchParams } from "react-router";
import { restoreUser, unlinkIdentity } from "@/api/access";
import { ActionBar } from "@/components/actions/action-bar";
import { DataTable } from "@/components/data-table";
import { FilterBar } from "@/components/filters/filter-bar";
import { TabButton, TabStrip } from "@/components/filters/tab-strip";
import { MasterDetail } from "@/components/layout/master-detail";
import { PageHeader } from "@/components/layout/page-header";
import type { ColumnDefinition } from "@/components/lists/record-list";
import { NoticeLine } from "@/components/notice-line";
import { failureOf } from "@/components/query-state";
import { AgentBadge, SuspendedBadge } from "@/components/status-badge";
import { Button } from "@/components/ui/button";
import type { AccessDialog } from "@/features/access/access-acts";
import {
  AccessDialogView,
  headerActionsFor,
  recordActionsFor,
} from "@/features/access/access-acts";
import type { AccessNotice } from "@/features/access/access-dialogs";
import { accessRefusalTexts, IdentityDefaultRoleDialog } from "@/features/access/access-dialogs";
import { CategoryAccessDetail } from "@/features/access/access-management-detail";
import {
  CustodyRecordView,
  GroupRecord,
  namesOf,
  RoleRecord,
  UserRecord,
} from "@/features/access/access-records";
import { AccessRelationships } from "@/features/access/access-relationships";
import { categoryPath, categorySourcesOf, uniquePeople } from "@/features/access/access-resources";
import type { AccessQuery, AccessSelection } from "@/features/access/access-view";
import {
  accessView,
  selectionParams,
  userShowLabels,
  userShows,
} from "@/features/access/access-view";
import { accessInvalidations, useAccessQuery } from "@/features/access/use-access-query";
import { useActionMutation } from "@/hooks/use-action-mutation";
import { useLoadMore } from "@/hooks/use-load-more";
import { usePluginInstancesQuery } from "@/hooks/use-reference-query";
import { useSessionQuery } from "@/hooks/use-session-query";
import { i18n } from "@/i18n";
import type { ListFieldDefinition } from "@/lib/view-definition";
import { vocabulary } from "@/lib/view-definition";

type View = "users" | "roles" | "groups" | "custodies" | "ways-in";
type CustodyType = "proposals" | "categories";
type Selected = AccessSelection | { kind: "categories"; id: string };
type Row = {
  id: string;
  title: string;
  secondary: string;
  third: string;
  groups?: string;
  placement?: string;
  access: string;
  kind: Selected["kind"];
};
const views: View[] = ["users", "roles", "groups", "custodies", "ways-in"];
const loadSize = 25;
const message = (key: string, options?: Record<string, unknown>) =>
  i18n.t(key, { ns: "access", ...options });
const viewName = (view: View) => message(`managementView.${view}`);

function selectionFrom(params: URLSearchParams): Selected | null {
  for (const [kind, key] of Object.entries({
    users: "u",
    roles: "r",
    groups: "g",
    custodies: "c",
    categories: "category",
    "identity-instances": "identity",
    watchlists: "w",
  })) {
    const id = params.get(key);
    if (id) return { kind: kind as Selected["kind"], id };
  }
  return null;
}

function viewOf(params: URLSearchParams, selected: Selected | null): View {
  if (selected?.kind === "identity-instances") return "ways-in";
  if (selected?.kind === "roles") return "roles";
  if (selected?.kind === "groups") return "groups";
  if (["custodies", "categories"].includes(selected?.kind ?? "")) return "custodies";
  if (selected?.kind === "users") return "users";
  const explicit = params.get("view");
  if (views.includes(explicit as View)) return explicit as View;
  return "users";
}

function rowsOf(
  index: AccessIndex,
  view: View,
  type: CustodyType,
  pluginNames: (id: string) => string,
): Row[] {
  if (view === "users")
    return index.users.map((user) => ({
      id: user.id,
      kind: "users",
      title: user.name,
      secondary: user.email || user.entry || "—",
      third:
        heldRoleIdsOf(user)
          .map((id) => index.roles.find((role) => role.id === id)?.name ?? id)
          .join(", ") || "—",
      groups:
        user.groupIds
          .map((id) => index.groups.find((group) => group.id === id)?.name ?? id)
          .join(", ") || "—",
      access: [
        message("managementRow.projects", {
          count: new Set(
            projectsOf(user.id, index.groups, index.projects).map((entry) => entry.projectId),
          ).size,
        }),
        message("managementRow.proposalSets", {
          count: new Set(
            requestCustodyOf(user.id, index.groups, index.custodies).map(
              (entry) => entry.custodyId,
            ),
          ).size,
        }),
        message("managementRow.categories", {
          count: new Set(
            categoryCustodyOf(user.id, index.groups, index.categoryMemberships).map(
              (entry) => entry.categoryId,
            ),
          ).size,
        }),
      ].join(" · "),
    }));
  if (view === "roles")
    return index.roles.map((role) => ({
      id: role.id,
      kind: "roles",
      title: role.name,
      secondary: textIn(role.descriptions, i18n.language.startsWith("cs") ? "cs" : "en"),
      third: message("managementRow.grants", { count: role.grants.length }),
      access: `${message("managementRow.holders", { count: holdersOf(index.users, role.id).length })}${role.isShipped ? ` · ${message("managementRow.shipped")}` : ""}`,
    }));
  if (view === "groups")
    return index.groups.map((group) => ({
      id: group.id,
      kind: "groups",
      title: group.name,
      secondary: group.description,
      third: message("managementRow.members", { count: group.memberIds.length }),
      access: message("managementRow.groupAccess", {
        custodies: message("managementRow.proposalSets", {
          count: index.custodies.filter((custody) => custody.groupIds.includes(group.id)).length,
        }),
        categories: message("managementRow.categories", { count: group.categoryIds.length }),
        projects: message("managementRow.projects", {
          count: index.projects.filter((project) => project.memberGroupIds.includes(group.id))
            .length,
        }),
      }),
    }));
  if (view === "ways-in")
    return index.identityInstances.map((instance) => ({
      id: instance.id,
      kind: "identity-instances",
      title: pluginNames(instance.id),
      secondary: message(instance.isLocal ? "managementRow.form" : "managementRow.redirect"),
      third:
        index.roles.find((role) => role.id === instance.defaultRoleId)?.name ??
        message("record.noAccessYet"),
      access: message("managementRow.signIns", {
        count: index.users.filter((user) =>
          user.identities.some((identity) => identity.instanceId === instance.id),
        ).length,
      }),
    }));
  if (type === "proposals")
    return index.custodies.map((custody) => ({
      id: custody.id,
      kind: "custodies",
      title: custody.name,
      secondary: textIn(custody.descriptions, i18n.language.startsWith("cs") ? "cs" : "en"),
      third: message("managementRow.custodyMembers", {
        direct: custody.memberIds.length,
        groups: custody.groupIds.length,
      }),
      placement: custody.isFallback
        ? message("managementRow.fallback")
        : custody.placedByIds.map(pluginNames).join(", ") || message("managementRow.noRuleNamesIt"),
      access: `${message("managementRow.openProposals", { count: custody.openCount })}${custody.isFallback ? ` · ${message("managementRow.fallback")}` : ""}`,
    }));
  return index.categories.map((category) => ({
    id: category.id,
    kind: "categories",
    title: categoryPath(index, category.id),
    secondary: "",
    third: message("managementRow.categorySources", {
      direct: categorySourcesOf(index, category.id).filter((source) => source.viaGroupId === null)
        .length,
      groups: new Set(
        categorySourcesOf(index, category.id).flatMap((source) => source.viaGroupId ?? []),
      ).size,
    }),
    access: message("managementRow.people", {
      count: uniquePeople(categorySourcesOf(index, category.id)).length,
    }),
  }));
}

function matches(row: Row, query: AccessQuery, index: AccessIndex): boolean {
  const search = query.search?.trim().toLowerCase();
  if (
    search &&
    ![row.title, row.secondary, row.third, row.placement ?? "", row.access, row.id].some((part) =>
      part.toLowerCase().includes(search),
    )
  )
    return false;
  if (row.kind === "users") {
    const user = index.users.find((candidate) => candidate.id === row.id);
    if (!user) return false;
    const shows = [user.kind, ...(heldRoleIdsOf(user).length === 0 ? ["none"] : [])];
    if (query.show?.length && !query.show.some((value) => shows.includes(value))) return false;
    if (query.roleIds?.length && !query.roleIds.some((id) => heldRoleIdsOf(user).includes(id)))
      return false;
    if (query.groupIds?.length && !query.groupIds.some((id) => user.groupIds.includes(id)))
      return false;
    if (
      query.projectIds?.length &&
      !query.projectIds.some((id) =>
        projectsOf(user.id, index.groups, index.projects).some((entry) => entry.projectId === id),
      )
    )
      return false;
    if (
      query.custodyIds?.length &&
      !query.custodyIds.some((id) =>
        requestCustodyOf(user.id, index.groups, index.custodies).some(
          (entry) => entry.custodyId === id,
        ),
      )
    )
      return false;
    if (
      query.categoryIds?.length &&
      !query.categoryIds.some((id) =>
        categorySourcesOf(index, id).some((source) => source.userId === user.id),
      )
    )
      return false;
  }
  if (row.kind === "custodies" || row.kind === "categories") {
    const custody = index.custodies.find((item) => item.id === row.id);
    const sources =
      row.kind === "custodies"
        ? custody === undefined
          ? []
          : [
              ...custody.memberIds.map((userId) => ({ userId, viaGroupId: null })),
              ...index.groups
                .filter((group) => custody.groupIds.includes(group.id))
                .flatMap((group) =>
                  group.memberIds.map((userId) => ({ userId, viaGroupId: group.id })),
                ),
            ]
        : categorySourcesOf(index, row.id);
    if (
      query.sources?.length &&
      !query.sources.some((source) =>
        source === "none"
          ? sources.length === 0
          : sources.some((item) =>
              source === "direct" ? item.viaGroupId === null : item.viaGroupId !== null,
            ),
      )
    )
      return false;
    if (
      row.kind === "custodies" &&
      query.pluginIds?.length &&
      !query.pluginIds.some((id) => custody?.placedByIds.includes(id))
    )
      return false;
  }
  return true;
}

function fieldsFor(
  index: AccessIndex,
  view: View,
  type: CustodyType,
  pluginInstances: readonly { id: string; name: string }[],
) {
  const field = (
    key: ListFieldDefinition<AccessQuery>["key"],
    label: string,
    records: readonly { id: string; name: string }[],
  ): ListFieldDefinition<AccessQuery> => ({
    key,
    label,
    field: vocabulary(
      records.map((record) => record.id),
      Object.fromEntries(records.map((record) => [record.id, record.name])),
    ),
  });
  if (view === "users")
    return [
      {
        key: "show" as const,
        label: message("managementField.show"),
        field: vocabulary(userShows, userShowLabels),
        isQuick: true,
      },
      field("roleIds", message("managementField.role"), index.roles),
      field("groupIds", message("managementField.group"), index.groups),
      field("projectIds", message("managementField.project"), index.projects),
      field("custodyIds", message("managementField.requestCustody"), index.custodies),
      field("categoryIds", message("managementField.categoryCustody"), index.categories),
    ];
  if (view === "custodies")
    return [
      {
        key: "sources" as const,
        label: message("managementField.custodians"),
        field: vocabulary(["direct", "group", "none"], {
          direct: message("managementField.direct"),
          group: message("managementField.viaGroup"),
          none: message("record.none"),
        }),
        isQuick: true,
      },
      ...(type === "proposals"
        ? [field("pluginIds", message("managementField.custodyPlugin"), pluginInstances)]
        : []),
    ];
  return [];
}

export function AccessPage() {
  const [params, setParams] = useSearchParams();
  const accessQuery = useAccessQuery();
  const { data: index } = accessQuery;
  const { data: session } = useSessionQuery();
  const { data: pluginInstances = [] } = usePluginInstancesQuery();
  const [dialog, setDialog] = useState<AccessDialog | null>(null);
  const [defaultRoleInstance, setDefaultRoleInstance] = useState<IdentityInstance | null>(null);
  const [notice, setNotice] = useState<AccessNotice | null>(null);
  const restore = useActionMutation({
    call: restoreUser,
    invalidates: accessInvalidations,
    refusalTexts: accessRefusalTexts,
  });
  const unlink = useActionMutation({
    call: unlinkIdentity,
    invalidates: accessInvalidations,
    refusalTexts: accessRefusalTexts,
  });
  // ACCESS-link-identity: Link identity… gives it back, so it asks nothing.
  const unlinkNow = async (user: AccessUser, identity: Identity) => {
    const result = await unlink.run({ userId: user.id, identity });
    const provider = pluginInstances.find((item) => item.id === identity.instanceId)?.name;
    const way = `${provider ?? identity.instanceId} ${identity.externalId}`;
    setNotice(
      result.isDone
        ? {
            title: message("managementNotice.identityUnlinked"),
            text: message("managementNotice.identityUnlinkedText", { name: user.name, way }),
          }
        : {
            title: message("managementNotice.notUnlinked"),
            text: result.refusal.message,
            isRefusal: true,
          },
    );
  };
  // ACCESS-suspend: Restore gives back everything suspending held, so it asks nothing.
  const restoreNow = async (userId: string) => {
    const name =
      index?.users.find((user) => user.id === userId)?.name ?? message("managementNotice.they");
    const result = await restore.run(userId);
    setNotice(
      result.isDone
        ? {
            title: message("managementNotice.restored", { name }),
            text: message("managementNotice.restoredText"),
          }
        : {
            title: message("managementNotice.notRestored", { name }),
            text: result.refusal.message,
            isRefusal: true,
          },
    );
  };
  const [exploring, setExploring] = useState(false);
  const [savedFilters, setSavedFilters] = useState<Record<string, string>>({});
  const [loaded, setLoaded] = useState({ key: "", count: loadSize });
  const selected = selectionFrom(params);
  const view = viewOf(params, selected);
  const type: CustodyType =
    params.get("type") === "categories" || selected?.kind === "categories"
      ? "categories"
      : "proposals";
  const query = accessView.parseSearchParams(params);
  const listKey = `${view}:${type}:${accessView.toSearchParams(query).toString()}`;
  const loadedCount = loaded.key === listKey ? loaded.count : loadSize;
  const names =
    index &&
    namesOf(index, {
      categoryOf: (id) => categoryPath(index, id),
      instanceOf: (id) => pluginInstances.find((item) => item.id === id)?.name ?? id,
    });
  const pluginName = (id: string) => pluginInstances.find((item) => item.id === id)?.name ?? id;
  const allRows = index ? rowsOf(index, view, type, pluginName) : [];
  const visible = index ? allRows.filter((row) => matches(row, query, index)) : [];
  const shown = visible.slice(0, loadedCount);
  const sentinelRef = useLoadMore(
    shown.length < visible.length,
    false,
    () => setLoaded({ key: listKey, count: loadedCount + loadSize }),
    `${listKey}:${shown.length}`,
  );
  const selectedRow =
    selected && index
      ? (allRows.find((row) => row.id === selected.id && row.kind === selected.kind) ??
        (selected.kind === "watchlists"
          ? (() => {
              const watchlist = index.sharedWatchlists.find((item) => item.id === selected.id);
              return watchlist
                ? {
                    id: watchlist.id,
                    kind: "watchlists" as const,
                    title: watchlist.name,
                    secondary: "",
                    third: "",
                    access: "",
                  }
                : undefined;
            })()
          : undefined))
      : undefined;
  const canManage = session ? hasPermission(session, "access.manage") : false;
  const setQuery = (next: AccessQuery) => {
    const changed = new URLSearchParams(params);
    for (const key of [
      "q",
      "show",
      "role",
      "group",
      "project",
      "custody",
      "plugin",
      "categoryCustody",
      "source",
    ])
      changed.delete(key);
    accessView.toSearchParams(next).forEach((value, key) => {
      changed.set(key, value);
    });
    changed.delete("page");
    setParams(changed, { replace: true });
  };
  const open = (choice: Selected | null) => {
    const targetView =
      choice?.kind === "roles"
        ? "roles"
        : choice?.kind === "groups"
          ? "groups"
          : choice?.kind === "identity-instances"
            ? "ways-in"
            : choice?.kind === "watchlists"
              ? "users"
              : choice?.kind === "custodies" || choice?.kind === "categories"
                ? "custodies"
                : "users";
    const targetType = choice?.kind === "categories" ? "categories" : "proposals";
    const targetKey = `${targetView}:${targetType}`;
    const currentKey = `${view}:${type}`;
    if (choice && targetView !== view) {
      setSavedFilters((old) => ({
        ...old,
        [currentKey]: accessView.toSearchParams(query).toString(),
      }));
    }
    const next =
      choice && targetView !== view
        ? new URLSearchParams(savedFilters[targetKey] ?? "")
        : new URLSearchParams(params);
    next.delete("page");
    for (const key of Object.values({
      ...selectionParams,
      categories: "category",
    }))
      next.delete(key);
    if (choice) {
      const key = ({ ...selectionParams, categories: "category" } as Record<string, string>)[
        choice.kind
      ];
      next.set(key, choice.id);
      next.set(
        "view",
        choice.kind === "users"
          ? "users"
          : choice.kind === "roles"
            ? "roles"
            : choice.kind === "identity-instances"
              ? "ways-in"
              : choice.kind === "watchlists"
                ? "users"
                : choice.kind === "groups"
                  ? "groups"
                  : "custodies",
      );
      if (choice.kind === "custodies") next.set("type", "proposals");
      if (choice.kind === "categories") next.set("type", "categories");
      next.delete("sets");
    }
    setExploring(false);
    setParams(next, { replace: true });
  };
  const changeView = (nextView: View, nextType: CustodyType = type) => {
    const currentKey = `${view}:${type}`;
    const nextKey = `${nextView}:${nextType}`;
    setSavedFilters((old) => ({
      ...old,
      [currentKey]: accessView.toSearchParams(query).toString(),
    }));
    const next = new URLSearchParams(savedFilters[nextKey] ?? "");
    next.delete("page");
    if (nextView !== "users") next.set("view", nextView);
    if (nextView === "custodies") next.set("type", nextType);
    setExploring(false);
    setParams(next);
  };
  const fields = index
    ? fieldsFor(
        index,
        view,
        type,
        pluginInstances.filter((instance) =>
          index.custodies.some((custody) => custody.placedByIds.includes(instance.id)),
        ),
      )
    : [];
  const facets = index
    ? Object.fromEntries(
        fields.map(({ key, field }) => [
          key,
          field.kind === "vocabulary"
            ? field.values.map((value) => ({
                value,
                count: allRows.filter((row) => matches(row, { ...query, [key]: [value] }, index))
                  .length,
              }))
            : [],
        ]),
      )
    : {};
  const selectedUser =
    selected?.kind === "users" ? index?.users.find((user) => user.id === selected.id) : undefined;
  const selectedRole =
    selected?.kind === "roles" ? index?.roles.find((role) => role.id === selected.id) : undefined;
  const selectedGroup =
    selected?.kind === "groups"
      ? index?.groups.find((group) => group.id === selected.id)
      : undefined;
  const selectedCustody =
    selected?.kind === "custodies"
      ? index?.custodies.find((custody) => custody.id === selected.id)
      : undefined;
  const selectedIdentity =
    view === "ways-in" && selected
      ? index?.identityInstances.find((instance) => instance.id === selected.id)
      : undefined;
  const columns: ColumnDefinition<Row>[] = [
    {
      key: "name",
      header:
        view === "users"
          ? message("managementColumn.user")
          : view === "roles"
            ? message("managementColumn.role")
            : view === "groups"
              ? message("managementColumn.group")
              : type === "proposals"
                ? message("managementColumn.proposalCustody")
                : message("managementColumn.category"),
      track: "minmax(14rem,2fr)",
      cell: (row) => (
        <div>
          <span className="font-medium">{row.title}</span>
          {row.kind === "users" &&
            index?.users.find((user) => user.id === row.id)?.kind === "agent" && (
              <>
                {" "}
                <AgentBadge />
              </>
            )}
          {row.kind === "users" &&
            index?.users.find((user) => user.id === row.id)?.suspendedAt != null && (
              <>
                {" "}
                <SuspendedBadge />
              </>
            )}
          <p className="text-xs text-muted-foreground">{row.secondary}</p>
        </div>
      ),
    },
    {
      key: "third",
      header:
        view === "users"
          ? message("managementColumn.roles")
          : view === "roles"
            ? message("managementColumn.grants")
            : view === "groups"
              ? message("managementColumn.members")
              : message("managementColumn.membership"),
      track: "minmax(8rem,1fr)",
      cell: (row) => row.third,
    },
    ...(view === "users"
      ? [
          {
            key: "groups",
            header: message("managementColumn.groups"),
            track: "minmax(8rem,1fr)",
            cell: (row: Row) => row.groups ?? "—",
          },
        ]
      : []),
    ...(view === "custodies" && type === "proposals"
      ? [
          {
            key: "placement",
            header: message("managementColumn.custodyPlugins"),
            track: "minmax(9rem,1fr)",
            cell: (row: Row) => row.placement ?? "—",
          },
        ]
      : []),
    {
      key: "access",
      header:
        view === "users"
          ? message("managementColumn.resourceAccess")
          : message("managementColumn.access"),
      track: "minmax(11rem,1fr)",
      cell: (row) => row.access,
    },
  ];
  const detailActions =
    selectedRow && selected && selected.kind !== "categories" && index
      ? recordActionsFor(index, selected as AccessSelection, setDialog, {
          canManageAccess: canManage,
          canManageShared: false,
          onRestore: (userId) => void restoreNow(userId),
        })
      : [];
  const detail =
    selectedRow && selected && index && names ? (
      exploring ? (
        <div>
          <Button variant="outline" size="sm" onClick={() => setExploring(false)}>
            {message("management.backToDetails")}
          </Button>
          <h2 className="mt-4 text-base font-semibold">{selectedRow?.title ?? selected.id}</h2>
          <p className="mt-1 text-xs text-muted-foreground">{message("relationships.immediate")}</p>
          {selected.kind !== "watchlists" && selected.kind !== "identity-instances" && (
            <div className="mt-4">
              <AccessRelationships
                index={index}
                names={names}
                selected={{ kind: selected.kind, id: selected.id }}
                onSelect={open}
              />
            </div>
          )}
        </div>
      ) : (
        <>
          <div className="mb-3 flex flex-wrap gap-2">
            <Button variant="outline" size="sm" onClick={() => setExploring(true)}>
              {message("management.exploreRelationships")}
            </Button>
            <ActionBar
              actions={detailActions}
              cap={1}
              menuLabel={message("categoryPane.more", { ns: "categories" })}
            />
          </div>
          {selectedUser && (
            <UserRecord
              index={index}
              names={names}
              onSelect={open}
              user={selectedUser}
              onUnlink={
                canManage ? (identity) => void unlinkNow(selectedUser, identity) : undefined
              }
            />
          )}
          {selectedRole && (
            <RoleRecord index={index} names={names} onSelect={open} role={selectedRole} />
          )}
          {selectedGroup && (
            <GroupRecord index={index} names={names} onSelect={open} group={selectedGroup} />
          )}
          {selectedCustody && (
            <CustodyRecordView
              index={index}
              names={names}
              onSelect={open}
              custody={selectedCustody}
            />
          )}
          {selectedIdentity && (
            <section className="rounded-lg border bg-card p-5">
              <h2 className="text-base font-semibold">{names.instance(selectedIdentity.id)}</h2>
              <ActionBar
                actions={
                  canManage
                    ? [
                        {
                          id: "default-role",
                          label: message("management.defaultRole"),
                          onSelect: () => setDefaultRoleInstance(selectedIdentity),
                        },
                      ]
                    : []
                }
                cap={1}
                menuLabel={message("categoryPane.more", { ns: "categories" })}
              />
              <p>
                {selectedIdentity.defaultRoleId
                  ? index.roles.find((role) => role.id === selectedIdentity.defaultRoleId)?.name
                  : message("record.noAccessYet")}
              </p>
              <h3>{message("management.claimMappings")}</h3>
              {selectedIdentity.mappings.length === 0 && <p>{message("record.none")}</p>}
              {selectedIdentity.mappings.map((mapping) => (
                <p key={`${mapping.claim}:${mapping.roleId}`}>
                  {mapping.claim} →{" "}
                  {index.roles.find((role) => role.id === mapping.roleId)?.name ?? mapping.roleId}
                </p>
              ))}
              <p>
                {message(
                  selectedIdentity.isLocal ? "managementRow.form" : "managementRow.redirect",
                )}
              </p>
              <a
                className="underline"
                href={`/plugins?i=${encodeURIComponent(selectedIdentity.id)}`}
              >
                {message("management.editInPlugins")}
              </a>
            </section>
          )}
          {selected.kind === "categories" && (
            <CategoryAccessDetail
              index={index}
              names={names}
              onSelect={open}
              categoryId={selected.id}
            />
          )}
        </>
      )
    ) : (
      <p className="text-sm text-muted-foreground">{message("management.recordUnavailable")}</p>
    );
  if (!session) return null;
  return (
    <>
      <PageHeader
        title={message("management.title")}
        actions={canManage ? headerActionsFor(setDialog) : []}
      />
      <TabStrip label={message("management.viewsLabel")}>
        {views.map((item) => (
          <TabButton key={item} selected={view === item} onClick={() => changeView(item)}>
            {viewName(item)}
          </TabButton>
        ))}
      </TabStrip>
      {view === "custodies" && (
        <TabStrip label={message("management.custodyResources")}>
          {(
            [
              [message("management.proposalSets"), "proposals"],
              [message("management.categories"), "categories"],
            ] as const
          ).map(([label, nextType]) => (
            <TabButton
              key={label}
              selected={type === nextType}
              onClick={() => changeView("custodies", nextType)}
            >
              {label}
            </TabButton>
          ))}
        </TabStrip>
      )}
      <FilterBar
        key={`${view}:${type}`}
        fields={fields}
        query={query}
        facets={facets}
        onQueryChange={setQuery}
        searchLabel={message("management.searchLabel", { view: viewName(view) })}
        searchPlaceholder={message("management.searchPlaceholder", { view: viewName(view) })}
      />
      <MasterDetail
        key={listKey}
        master={
          <>
            {notice && (
              <NoticeLine
                tone={notice.isRefusal ? "red" : "green"}
                title={notice.title}
                onDismiss={() => setNotice(null)}
                className="mx-4 mt-4 sm:mx-6"
              >
                {notice.text}
              </NoticeLine>
            )}
            {!index ? (
              <DataTable<Row>
                rows={[]}
                rowId={(row) => row.id}
                columns={{ notebook: columns }}
                emptyText={message("management.noMatches")}
                isLoading={accessQuery.isLoading}
                loadingText={message("management.loading")}
                failure={failureOf(accessQuery, message("management.loadError"))}
              />
            ) : (
              <>
                <div className="flex items-center justify-between border-b px-4 py-2 text-xs text-muted-foreground sm:px-6">
                  <span>
                    {visible.length}{" "}
                    {message("management.countLabel", {
                      count: visible.length,
                      item:
                        view === "custodies"
                          ? type === "proposals"
                            ? message("management.proposalSets")
                            : message("management.categories")
                          : viewName(view),
                    })}
                  </span>
                  <span>{message("management.shown", { count: shown.length })}</span>
                </div>
                <div data-swipe="off" className="overflow-x-auto">
                  <DataTable
                    rows={shown}
                    rowId={(row) => row.id}
                    columns={{
                      phone: columns,
                      small: [columns[0], ...columns.slice(-1)].filter(
                        (column): column is ColumnDefinition<Row> => column !== undefined,
                      ),
                      notebook: columns,
                      large: columns,
                    }}
                    onOpen={(id) => {
                      const row = shown.find((item) => item.id === id);
                      if (row) open({ kind: row.kind, id });
                    }}
                    emptyText={message("management.noMatches")}
                    focusedId={selected?.id}
                    cardOf={(row) => (
                      <button
                        type="button"
                        className="w-full text-left"
                        onClick={() => open({ kind: row.kind, id: row.id })}
                      >
                        <b>{row.title}</b>
                        <p className="text-xs text-muted-foreground">{row.secondary}</p>
                        <p className="mt-1 text-xs">
                          {row.third} · {row.groups ? `${row.groups} · ` : ""}
                          {row.access}
                        </p>
                      </button>
                    )}
                    flush
                  />
                </div>
                <div ref={sentinelRef} className="h-px" aria-hidden="true" />
                {shown.length < visible.length && (
                  <p className="px-4 py-3 text-center text-xs text-muted-foreground">
                    {message("management.loadingMore")}
                  </p>
                )}
              </>
            )}
          </>
        }
        detail={
          selected ? (
            detail
          ) : (
            <p className="text-sm text-muted-foreground">
              {message("management.selectToInspect", {
                item:
                  view === "custodies"
                    ? message("management.resource")
                    : viewName(view).toLowerCase().replace(/s$/, ""),
              })}
            </p>
          )
        }
        detailTitle={selectedRow?.title ?? message("management.recordUnavailable")}
        detailDescription={selectedRow?.secondary}
        detailOpen={selected !== null}
        onDetailOpenChange={(isOpen) => {
          if (!isOpen) open(null);
        }}
        swipe={{
          items: shown,
          idOf: (row) => row.id,
          labelOf: (row) => row.title,
          currentId: selected?.id ?? null,
          onSelect: (id) => {
            const row = shown.find((item) => item.id === id);
            if (row !== undefined) open({ kind: row.kind, id: row.id });
          },
          onNearEnd: () => {
            if (shown.length < visible.length) {
              setLoaded({ key: listKey, count: loadedCount + loadSize });
            }
          },
        }}
      />
      {dialog && index && names && (
        <AccessDialogView
          dialog={dialog}
          index={index}
          names={names}
          onClose={() => setDialog(null)}
          onDone={(nextNotice, nextSelection) => {
            setNotice(nextNotice);
            setDialog(null);
            if (nextSelection) open(nextSelection);
          }}
        />
      )}
      {defaultRoleInstance && index && (
        <IdentityDefaultRoleDialog
          isOpen
          onClose={() => setDefaultRoleInstance(null)}
          index={index}
          names={
            names ??
            namesOf(index, { categoryOf: (id) => categoryPath(index, id), instanceOf: pluginName })
          }
          instance={defaultRoleInstance}
          onSaved={(saved) => {
            setNotice(saved);
            setDefaultRoleInstance(null);
          }}
        />
      )}
    </>
  );
}

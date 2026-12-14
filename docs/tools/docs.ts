// Keeps the reference honest (docs/structure.md §4). `bun docs/tools/docs.ts` rewrites every
// generated block from the frontend's code; `--check` writes nothing and fails when a block is
// stale, when a rule ID is defined twice or cited without being defined, or when a relative link
// in the new docs points nowhere. It also counts the code comments that still cite the old
// design documents, which must reach zero before those are removed.
//
// A generated block sits between `<!-- generated:name -->` and `<!-- /generated:name -->`;
// everything around it is written by hand. A rule is a heading whose whole text is its ID.

import { existsSync, readdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { announcementSeveritySchema } from "../../contract/src/announcement.ts";
import { hookDeliverySchema } from "../../contract/src/hooks.ts";
import { intentionKinds } from "../../contract/src/intention-filters.ts";
import { projectStates } from "../../contract/src/projects.ts";
import { type Role, roleSchema } from "../../domain/src/access.ts";
import { askDecisions, existingCopyStates } from "../../domain/src/documents.ts";
import {
  documentTypeSchema,
  priorities,
  progressValues,
  watchlistAudienceSchema,
} from "../../domain/src/entities.ts";
import { identifierTypes } from "../../domain/src/identifiers.ts";
import { intentionStates } from "../../domain/src/intentions.ts";
import { listStates } from "../../domain/src/lists.ts";
import type {
  PermissionEntry,
  Requirement,
  StaticPermission,
} from "../../domain/src/permissions.ts";
import {
  catalogEntryOf,
  grantScopeSchema,
  permissionCatalog,
  permissionGroups,
  permissionKeys,
  permissionRequires,
  propertyEditRequires,
} from "../../domain/src/permissions.ts";
import { pluginKinds, pluginTriggers } from "../../domain/src/plugins.ts";
import { projectPeriods } from "../../domain/src/projects.ts";
import {
  editPermissionOf,
  propertyTypeKinds,
  propertyVisibilities,
} from "../../domain/src/properties.ts";
import { displayStatuses, validations } from "../../domain/src/status.ts";
import { runStates, triggerKinds } from "../../domain/src/tasks.ts";
import { reviewStates } from "../../domain/src/validations.ts";
import {
  navigationEntries,
  visibleNavigation,
} from "../../frontend/src/components/layout/navigation.ts";
import type { ColumnDefinition } from "../../frontend/src/components/lists/record-list.tsx";
import { accessView } from "../../frontend/src/features/access/access-view.ts";
import { permissionLineOf } from "../../frontend/src/features/access/access-words.ts";
import { categoriesView } from "../../frontend/src/features/categories/categories-view.ts";
import {
  publicDocumentColumns,
  staffDocumentColumns,
} from "../../frontend/src/features/documents/document-list.tsx";
import {
  documentsView,
  myDocumentsView,
} from "../../frontend/src/features/documents/documents-view.ts";
import { hookColumns } from "../../frontend/src/features/hooks/hooks-page.tsx";
import { hooksView } from "../../frontend/src/features/hooks/hooks-view.ts";
import { intentionsView } from "../../frontend/src/features/intentions/intentions-board-view.ts";
import { mixesView } from "../../frontend/src/features/intentions/mixes-view.ts";
import { listEditorColumns } from "../../frontend/src/features/lists/list-editor.tsx";
import { listColumns } from "../../frontend/src/features/lists/list-rows.tsx";
import { listsView } from "../../frontend/src/features/lists/lists-view.ts";
import { instanceColumns } from "../../frontend/src/features/plugins/plugin-table.tsx";
import { pluginsView } from "../../frontend/src/features/plugins/plugins-view.ts";
import {
  endedProjectColumns,
  rejectedProjectColumns,
} from "../../frontend/src/features/projects/projects-page.tsx";
import { projectsView } from "../../frontend/src/features/projects/projects-view.ts";
import { propertyColumns } from "../../frontend/src/features/properties/properties-page.tsx";
import { requestColumns } from "../../frontend/src/features/requests/request-list.tsx";
import { requestsView } from "../../frontend/src/features/requests/requests-view.ts";
import { runColumns } from "../../frontend/src/features/tasks/run-parts.tsx";
import { scheduleColumns } from "../../frontend/src/features/tasks/schedules-page.tsx";
import { tasksView } from "../../frontend/src/features/tasks/tasks-view.ts";
import { validationColumns } from "../../frontend/src/features/validations/validation-list.tsx";
import { validationsView } from "../../frontend/src/features/validations/validations-view.ts";
import type { PerTier } from "../../frontend/src/hooks/use-tier.ts";
import { tiers, valueForTier } from "../../frontend/src/hooks/use-tier.ts";
import { i18n } from "../../frontend/src/i18n/index.ts";
import type { FilterFieldDefinition } from "../../frontend/src/lib/view-definition.ts";

// L11: the shipped roles are what the installation seed installs.
const roles = roleSchema
  .array()
  .parse(
    JSON.parse(readFileSync(join(import.meta.dir, "../../seeds/installation.json"), "utf8"))
      .collections.roles,
  );

const root = resolve(import.meta.dir, "../..");
const docs = join(root, "docs");
const isCheck = process.argv.includes("--check");

// ---------------------------------------------------------------- generated blocks

// Each property's own permission, one row for them all (PERM-property-edit).
const propertyEditKey = "property.<key>.edit";
const propertyEditEntry = catalogEntryOf(editPermissionOf("key"));

const acceptedText = ({ scopes }: PermissionEntry) =>
  scopes.map((scope) => (scope === "own" ? "own" : `\`${scope}\``)).join(" · ");

function permissionCatalogTable(): string {
  return permissionGroups
    .map((group) => {
      const rows = [
        ...permissionKeys
          .filter((permission) => permissionCatalog[permission].group === group)
          .map(
            (permission) =>
              `| \`${permission}\` | ${acceptedText(permissionCatalog[permission])} | ${permissionLineOf(permission)} |`,
          ),
        ...(propertyEditEntry.group === group
          ? [
              `| \`${propertyEditKey}\` | ${acceptedText(propertyEditEntry)} | ${permissionLineOf(editPermissionOf("key"))}, one per property |`,
            ]
          : []),
      ];
      return [
        `### ${group}`,
        "",
        "| Permission | Scopes | What it lets you do |",
        "|---|---|---|",
        ...rows,
      ].join("\n");
    })
    .join("\n\n");
}

// What each permission needs, permissions with the same needs on one row, in catalog order.
function permissionRequiresTable(): string {
  const needText = ({ permission, at }: Requirement) =>
    at === "any"
      ? `\`${permission}@any\``
      : at === "held"
        ? `\`${permission}\` (any scope)`
        : `\`${permission}\``;
  const rows = new Map<string, string[]>();
  const add = (permission: string, needs: readonly Requirement[]) => {
    const text = needs.map(needText).join(", ");
    rows.set(text, [...(rows.get(text) ?? []), permission]);
  };
  for (const permission of permissionKeys) {
    const needs = permissionRequires[permission];
    if (needs !== undefined) {
      add(permission, needs);
    }
  }
  add(propertyEditKey, propertyEditRequires);
  return [
    "| Permission | Needs |",
    "|---|---|",
    ...[...rows].map(
      ([needs, permissions]) =>
        `| ${permissions.map((permission) => `\`${permission}\``).join(", ")} | ${needs} |`,
    ),
  ].join("\n");
}

const valueMeanings: Record<string, Record<string, string>> = {
  "Request decision": {
    Pending: "open for a curator to decide",
    Approved: "curator chose a category; VERA starts the work",
    Denied: "curator declined it and records a reason for askers",
    Withdrawn: "asker cancelled the open request",
  },
  "Iteration progress": {
    Enqueued: "approved; waiting for VERA to read its catalog record",
    IngestFailed: "catalog ingest failed; retry or correct the source before work proceeds",
    Ready: "ingest completed and gates permit scheduling",
    Planned: "placed on a digitization list or schedule",
    InProgress: "a worker is scanning the item",
    Digitized: "scanning finished; validation and publication can follow",
    Published: "the digitized result is available to readers",
  },
  "Displayed status badge": {
    Declined: "the request was denied before an iteration existed",
    Withdrawn: "the requester withdrew the ask before work began",
    AwaitingReview: "a curator has not decided the request",
    BeingAdded: "an approved request is waiting for catalog ingest",
    Cancelled: "work was cancelled by a decision",
    NotDigitizable: "work was stopped because the item cannot be digitized",
    Forbidden: "a restriction blocks work until an administrator overrides it",
    ValidationDenied: "a validator denied a current defect",
    ReviewNeeded: "current defects still need validation",
    Enqueued: "approved; waiting for VERA to read its catalog record",
    IngestFailed: "catalog ingest failed and needs retry",
    Ready: "ingest completed and gates permit scheduling",
    Planned: "placed in a digitization schedule",
    InProgress: "a worker is scanning the item",
    Digitized: "scanning finished; publication can follow",
    Published: "the digitized result is available to readers",
  },
  Validation: {
    Needed: "one or more current defects lack an accepted verdict",
    Denied: "a current defect has a denied verdict",
    Approved: "every current defect has an accepted verdict",
    NotRequired: "the iteration has no defects to review",
  },
  Review: {
    Needed: "the iteration has defects not yet accepted",
    Denied: "a current defect was ruled substantial",
    Approved: "all current defects were accepted",
    Forbidden: "a restriction prevents the iteration from proceeding",
  },
  Priority: {
    Low: "schedule after higher urgency work",
    Normal: "use the ordinary scheduling order",
    High: "schedule ahead of normal work",
    Urgent: "schedule ahead of all lower priorities",
  },
  "Identifier type": {
    catalogId: "the catalog record's identifier",
    nbn: "the Czech National Bibliography number",
    isbn: "a book's international identifier",
    issn: "a serial publication's international identifier",
    barcode: "the library's barcode value",
    shelfMark: "the item's shelf location",
  },
  "Material type": {
    Periodical: "a serial publication with issues",
    Monograph: "a standalone publication",
    Manuscript: "a manuscript or archival item",
    Map: "a cartographic publication",
  },
  "List state": {
    Planned: "created for future work; members are not yet being processed",
    InProgress: "members are being digitized; newly taken items join this list",
    Done: "marked done; open items became Digitized and the list is history",
  },
  "Project state": {
    Proposed: "awaiting the deciding curator",
    Approved: "approved; its intentions can guide work",
    Rejected: "declined; it cannot guide work",
  },
  "Project period": {
    Upcoming: "the start date is in the future",
    Active: "today falls within the project's dates",
    Ended: "the end date has passed",
  },
  "Intention kind": {
    Target: "sets a page target used to measure pace",
    Output: "records intended output without a target",
    Repeat: "creates a separate intention for each period",
  },
  "Intention state": {
    Running: "its period includes today",
    Upcoming: "its period starts later",
    Ended: "its period has passed and its result is retained",
  },
  "Existing copy": {
    CheckFailed: "the registry could not be checked; retry the lookup",
    Unmapped: "the registry returned a state VERA does not map",
    Planned: "another copy is scheduled for digitization",
    InProgress: "another copy is being digitized",
    Digitized: "another copy has been scanned",
    Published: "another copy is already available",
    None: "the registry found no digital copy",
  },
  "Run state": {
    Running: "work is still executing and may change records",
    Done: "all run work finished without errors",
    DoneWithErrors: "run work finished but some items need attention",
    Failed: "the run stopped on an error and may be rerun",
    Cancelled: "a person stopped the run before completion",
    Skipped: "the run did not start because its overlap rule skipped it",
  },
  "Run trigger": {
    schedule: "started when its configured cadence came due",
    approval: "started by a curator's approval",
    manual: "started by a person from its available action",
    repeat: "started when a repeating intention produced an occurrence",
  },
  "Plugin kind": {
    Identity: "authenticates people and supplies their identity",
    Input: "collects a proposed item from a person",
    Identifier: "recognizes and normalizes one identifier type",
    Harvester: "finds records and proposes them",
    CatalogAdapter: "reads catalog records and can keep a searchable mirror",
    PropertySource: "fills a property when the catalog has no value",
    Registry: "checks whether a digital copy already exists",
    Validation: "checks whether a record is complete enough to digitize",
    Restriction: "blocks digitization under rights or embargo rules",
    Custody: "routes approved requests to a responsible custody",
    Classifier: "suggests the category for an approval decision",
    ListGenerator: "selects eligible work for a digitization list",
    Link: "turns an identifier or URL into a canonical record link",
    PublicationDetector: "finds where a scanned item was published",
    Message: "hands a conversation to a mail or chat service",
    DeliveryChannel: "sends hook notifications through a configured channel",
    ExportProfile: "chooses export fields and format options",
  },
  "Plugin trigger": {
    OnProposal: "lets proposal handling call the plugin as it evaluates an ask",
    OnIngest: "lets ingest handling call the plugin after reading a catalog record",
    OnRecordChange: "calls the plugin after a watched record changes",
    OnSchedule:
      "starts the plugin automatically at its configured cadence; its overlap rule applies",
    OnDemand: "makes the plugin available to an action that requests it",
    OnLogin: "calls the plugin while VERA resolves a person's sign-in",
    OnEvent: "calls the plugin for an event declared by its subscription",
  },
  "Property type": {
    text: "stores words; filters match text values",
    number: "stores a number with an optional unit; filters can use a range",
    yesNo: "stores a true or false fact",
    date: "stores a calendar date and supports date-range filters",
    enum: "stores one configured value, or several when the property is a list",
  },
  "Property visibility": {
    public: "readable wherever the record is visible, including My Documents",
    staff: "readable only in staff record details",
  },
  "Permission scope": {
    custody: "limits the grant to records in the named custody",
    project: "limits the grant to records belonging to the named project",
    managed: "limits the grant to projects held by the role",
    any: "lets the grant reach every record of its kind",
  },
  "Hook delivery state": {
    waiting: "queued for its due time or a retry",
    gave_up: "every attempt failed; waits for a person to retry or discard",
    sent: "the channel accepted the delivery",
    discarded: "a person discarded it; no more retries will run",
    suppressed: "delivery was withheld by a recipient or hook rule",
  },
  "Watchlist audience kind": {
    personal: "only its owner sees the saved filter",
    everyone: "anyone with access to the source view can use it",
    some: "only selected groups and role holders can use it",
  },
  "Announcement severity": {
    info: "adds a general service update without signaling urgency",
    warning: "asks people to take notice of a service condition",
    outage: "tells people to expect the affected service to be unavailable",
  },
};

const values = [
  ["Request decision", askDecisions, "decision"],
  [
    "Iteration progress",
    progressValues,
    "progress",
    "The iteration’s progress along digitization.",
  ],
  ["Displayed status badge", displayStatuses, "progress", "[`STAT-badge`](status.md#stat-badge)"],
  ["Validation", validations, "validation", "Validation status for an iteration."],
  ["Review", reviewStates, "review", "The review queue state."],
  ["Priority", priorities, "priority", "The urgency assigned to an iteration."],
  ["Identifier type", identifierTypes, "identifier", "A value used to identify a document."],
  ["Material type", documentTypeSchema.options, "material", "The document’s material type."],
  ["List state", listStates, "listState", "The lifecycle state of a digitization list."],
  ["Project state", projectStates, "projectState", "The project’s decision state."],
  ["Project period", projectPeriods, "projectPeriod", "The project’s time period."],
  ["Intention kind", intentionKinds, "intentionKind", "The kind of planning intention."],
  ["Intention state", intentionStates, "intentionState", "The intention’s period state."],
  [
    "Existing copy",
    existingCopyStates,
    "existingCopy",
    "The registry evidence about an existing copy.",
  ],
  ["Run state", runStates, "runState", "The state of a plugin or job run."],
  ["Run trigger", triggerKinds, "triggerKind", "What starts a run."],
  ["Plugin kind", pluginKinds, "pluginKind", "The kind of integration plugin."],
  ["Plugin trigger", pluginTriggers, "trigger", "How a plugin run is started."],
  ["Property type", propertyTypeKinds, "propertyType", "The type of a document property."],
  [
    "Property visibility",
    propertyVisibilities,
    "propertyVisibility",
    "Who can see a property value.",
  ],
  [
    "Permission scope",
    grantScopeSchema.unwrap().options,
    "permissionScope",
    "Where a permission grant applies.",
  ],
  [
    "Hook delivery state",
    hookDeliverySchema.shape.state.options,
    "hookDelivery",
    "The delivery state of a hook notification.",
  ],
  [
    "Watchlist audience kind",
    watchlistAudienceSchema.options.map((option) => option.shape.kind.value),
    "watchlistAudience",
    "Who a shared watchlist reaches.",
  ],
  [
    "Announcement severity",
    announcementSeveritySchema.options,
    "announcement",
    "How prominently an announcement is shown.",
  ],
] as const;

const valueLabel = (labelKey: string, value: string, namespace: string, language: "cs" | "en") => {
  const label = i18n.t(labelKey, { lng: language, ns: namespace });
  return label === labelKey ? "—" : label;
};

const identifierLabels = {
  catalogId: { cs: "ID v katalogu", en: "Catalog ID" },
  nbn: { cs: "ČNB", en: "NBN" },
  isbn: { cs: "ISBN", en: "ISBN" },
  issn: { cs: "ISSN", en: "ISSN" },
  barcode: { cs: "Čárový kód", en: "Barcode" },
  shelfMark: { cs: "Signatura", en: "Shelf mark" },
} as const;

function valuesTable(): string {
  return values
    .map(([name, entries, key, meaning]) =>
      [
        `### ${name}`,
        "",
        "| Machine value | Česky | English | Meaning |",
        "|---|---|---|---|",
        ...entries.map((value) => {
          const machine = String(value);
          const meaning = valueMeanings[name]?.[machine];
          if (meaning === undefined) throw new Error(`Missing meaning for ${name}: ${machine}`);
          const ruleLink =
            name === "Displayed status badge" ? "[`STAT-badge`](status.md#stat-badge) — " : "";
          const labelKey = `${key}.${machine}`;
          const namespace =
            key === "decision" || key === "validation"
              ? "documents"
              : key === "review"
                ? "validations"
                : key === "material"
                  ? "requests"
                  : key === "projectPeriod" || key === "projectState"
                    ? "projects"
                    : key === "listState"
                      ? "lists"
                      : key === "propertyType" || key === "propertyVisibility"
                        ? "properties"
                        : key === "intentionKind" || key === "intentionState"
                          ? "intentions"
                          : key === "permissionScope"
                            ? "access"
                            : key === "triggerKind"
                              ? "tasks"
                              : key === "pluginKind" || key === "trigger"
                                ? "plugins"
                                : key === "watchlistAudience"
                                  ? "common"
                                  : key === "announcement"
                                    ? "system"
                                    : "common";
          const translatedKey =
            key === "material"
              ? `${key}.${machine.toLowerCase()}`
              : key === "review"
                ? `review.${machine === "Approved" ? "accepted" : machine.toLowerCase()}`
                : key === "pluginKind"
                  ? `pluginWords.kind.${machine}`
                  : key === "trigger"
                    ? `pluginWords.trigger.${machine}`
                    : key === "triggerKind"
                      ? `taskWords.${machine}`
                      : key === "propertyType"
                        ? `type.${machine}`
                        : key === "propertyVisibility"
                          ? `visibility.${machine}`
                          : key === "permissionScope"
                            ? `record.scope.${machine}`
                            : key === "watchlistAudience"
                              ? `watchlist.${machine === "personal" ? "onlyMe" : machine === "some" ? "someGroupsRoles" : "everyone"}`
                              : key === "intentionKind"
                                ? `kind.${machine === "Target" ? "targets" : machine === "Output" ? "output" : "repeats"}`
                                : key === "intentionState"
                                  ? `state.${machine.toLowerCase()}`
                                  : key === "review" && machine === "Forbidden"
                                    ? "progress.Forbidden"
                                    : labelKey;
          const labelFor = (language: "cs" | "en") =>
            name === "Identifier type"
              ? identifierLabels[machine as keyof typeof identifierLabels][language]
              : valueLabel(translatedKey, machine, namespace, language);
          return `| \`${machine}\` | ${labelFor("cs")} | ${labelFor("en")} | ${ruleLink}${meaning} |`;
        }),
      ].join("\n"),
    )
    .join("\n\n");
}

function scopeCell(role: Role, permission: StaticPermission): string {
  const grant = role.grants.find((candidate) => candidate.permission === permission);
  if (grant === undefined) {
    return "";
  }

  return grant.scope === null ? "own" : grant.scope;
}

function roleGrantsTable(): string {
  const header = `| Permission | ${roles.map((role) => `\`${role.name}\``).join(" | ")} |`;
  const rule = `|---|${roles.map(() => "---").join("|")}|`;
  // A shipped role holds no property's permission: properties are defined after it ships.
  const rows = permissionGroups.flatMap((group) => [
    `| **${group}** |${roles.map(() => " ").join("|")}|`,
    ...(propertyEditEntry.group === group
      ? [`| \`${propertyEditKey}\` | ${roles.map(() => "").join(" | ")} |`]
      : []),
    ...permissionKeys
      .filter((permission) => permissionCatalog[permission].group === group)
      .map(
        (permission) =>
          `| \`${permission}\` | ${roles.map((role) => scopeCell(role, permission)).join(" | ")} |`,
      ),
  ]);
  return [header, rule, ...rows].join("\n");
}

const limitText = (limit: number | null) => (limit === null ? "unlimited" : String(limit));

function roleLimitsTable(): string {
  return [
    "| Role | Description | Items per submission | Accepted items per day | Items per list |",
    "|---|---|---|---|---|",
    ...roles.map(
      (role) =>
        `| \`${role.name}\` | ${role.descriptions.en ?? ""} | ${limitText(role.proposalBatchLimit)} | ${limitText(role.proposalDailyLimit)} | ${role.grants.some((grant) => grant.permission === "list.create") ? limitText(role.listItemLimit) : "—"} |`,
    ),
  ].join("\n");
}

// Each sidebar entry, what reveals it, and the label each shipped role sees, by itself.
function sidebarTable(): string {
  const sessionOf = (role: Role) => ({
    user: { id: "u", name: "", kind: "person" as const, email: null },
    roleIds: [role.id],
    grants: role.grants,
    custodyCategoryIds: [],
    groupIds: [],
  });
  const visible = roles.map((role) => visibleNavigation(sessionOf(role)));
  return [
    `| Entry | Path | Shown with any of | ${roles.map((role) => `\`${role.name}\``).join(" | ")} |`,
    `|---|---|---|${roles.map(() => "---").join("|")}|`,
    ...navigationEntries.map((entry) => {
      const cells = visible.map((entries) => {
        const label = entries.find((shown) => shown.id === entry.id)?.visibleLabel;
        return label === undefined ? "" : i18n.t(label, { lng: "en" });
      });
      const requires = entry.requires.map((permission) => `\`${permission}\``).join(" · ");
      return `| ${i18n.t(entry.label, { lng: "en" })} | \`${entry.path}\` | ${requires} | ${cells.join(" | ")} |`;
    }),
  ].join("\n");
}

// Each page's filter bar and groupings, as its view definition declares them.
const pageViews = [
  ["Documents", documentsView],
  ["My Documents", myDocumentsView],
  ["Requests", requestsView],
  ["Validations", validationsView],
  ["Digitization Lists", listsView],
  ["Projects", projectsView],
  ["Categories", categoriesView],
  ["Category mixes", mixesView],
  ["Intentions", intentionsView],
  ["Tasks", tasksView],
  ["User management", accessView],
  ["Plugins", pluginsView],
  ["Hooks", hooksView],
] as const;

function fieldText(field: FilterFieldDefinition<unknown>): string {
  const kind = field.field.kind;
  const where = "isQuick" in field && field.isQuick === true ? " (on the bar)" : "";
  const range = kind === "numberRange" || kind === "dateRange" ? " (range)" : "";
  return `${i18n.t(field.label, { lng: "en" })}${where}${range}`;
}

function pageFiltersTable(): string {
  return [
    "| Page | Watchlists | Filters | Groupings |",
    "|---|---|---|---|",
    ...pageViews.map(([page, definition]) => {
      const fields = [
        ...(definition.fields as readonly FilterFieldDefinition<unknown>[]).map(fieldText),
        ...("filtersProperties" in definition && definition.filtersProperties === true
          ? ["each property (by its type)"]
          : []),
      ];
      const groupings = definition.groupings.map((option) => i18n.t(option.label, { lng: "en" }));
      return `| ${page} | ${definition.view === undefined ? "no" : `\`${definition.view}\``} | ${fields.join(" · ") || "—"} | ${groupings.join(" · ") || "—"} |`;
    }),
  ].join("\n");
}

// Each page's list columns, as its code declares them: one set for a list that turns each row into
// a card when it is narrow, or a set per tier.
type ColumnSet = readonly Pick<ColumnDefinition<never>, "header">[];
const nobody = () => "";
const pageColumns: readonly (readonly [string, ColumnSet | PerTier<ColumnSet>])[] = [
  ["Documents", staffDocumentColumns([])],
  ["My Documents", publicDocumentColumns("")],
  ["Requests", requestColumns({ users: [], projects: [], custodies: [] })],
  ["Validations", validationColumns(nobody)],
  ["Digitization Lists", listColumns],
  ["List editor, pool and members", listEditorColumns(nobody)],
  ["Projects, ended", endedProjectColumns],
  ["Projects, rejected", rejectedProjectColumns(nobody)],
  ["Tasks, finished runs", runColumns({ asOf: "", nameOf: nobody, onOpen: () => {} })],
  ["Schedules", scheduleColumns({ asOf: "", acts: {} })],
  [
    "Plugins, instances",
    instanceColumns({
      asOf: "",
      implementationOf: () => undefined,
      categoryOf: nobody,
      custodyOf: () => undefined,
    }),
  ],
  ["Properties", propertyColumns],
  ["Hooks", hookColumns(undefined)],
];

const headersText = (columns: ColumnSet) =>
  columns
    .map(({ header }) => header)
    .filter((header): header is string => typeof header === "string" && header !== "")
    .map((header) => i18n.t(header, { lng: "en" }))
    .join(" · ");

function columnsText(columns: ColumnSet | PerTier<ColumnSet>): string {
  if (Array.isArray(columns)) {
    return `${headersText(columns as ColumnSet)}; a card per row when the list is narrow`;
  }

  // Tiers that show the same columns share a line, widest first.
  const lines: { tiers: string[]; text: string }[] = [];
  for (const tier of tiers.toReversed()) {
    const text = headersText(valueForTier(columns as PerTier<ColumnSet>, tier));
    const last = lines.at(-1);
    if (last?.text === text) {
      last.tiers.push(tier);
    } else {
      lines.push({ tiers: [tier], text });
    }
  }

  return lines.map((line) => `${line.tiers.join(", ")}: ${line.text}`).join("<br>");
}

function pageColumnsTable(): string {
  return [
    "| List | Columns |",
    "|---|---|",
    ...pageColumns.map(([page, columns]) => `| ${page} | ${columnsText(columns)} |`),
  ].join("\n");
}

const generators: Record<string, () => string> = {
  values: valuesTable,
  "page-columns": pageColumnsTable,
  "page-filters": pageFiltersTable,
  sidebar: sidebarTable,
  "permission-catalog": permissionCatalogTable,
  "permission-requires": permissionRequiresTable,
  "role-grants": roleGrantsTable,
  "role-limits": roleLimitsTable,
};

// ---------------------------------------------------------------- files

function markdownFiles(directory: string): string[] {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name);
    if (statSync(path).isDirectory()) {
      return name === "node_modules" ? [] : markdownFiles(path);
    }

    return name.endsWith(".md") ? [path] : [];
  });
}

// The new documentation; the old design material is left alone until it is removed.
const newDocs = [
  ...["README.md", "AGENTS.md", "structure.md", "ledger.md", "glossary.md"]
    .map((name) => join(docs, name))
    .filter(existsSync),
  ...["reference", "user-journeys", "develop", "decisions", "guide"]
    .map((name) => join(docs, name))
    .filter(existsSync)
    .flatMap(markdownFiles),
];

const failures: string[] = [];

// ---------------------------------------------------------------- generated blocks

const blockPattern = /<!-- generated:([a-z-]+) -->\n[\s\S]*?<!-- \/generated:\1 -->/g;

for (const file of newDocs) {
  const text = readFileSync(file, "utf8");
  const updated = text.replace(blockPattern, (_, name: string) => {
    const generate = generators[name];
    if (generate === undefined) {
      failures.push(`${relative(root, file)}: no generator called ${name}`);
      return _;
    }

    return `<!-- generated:${name} -->\n${generate()}\n<!-- /generated:${name} -->`;
  });
  if (updated !== text) {
    if (isCheck) {
      failures.push(`${relative(root, file)}: a generated block is stale; run make docs`);
    } else {
      writeFileSync(file, updated);
      console.log(`wrote ${relative(root, file)}`);
    }
  }
}

// ---------------------------------------------------------------- rule IDs

const prefixes = [
  "ENT",
  "REL",
  "DOC",
  "STAT",
  "EVENT",
  "LOG",
  "LC-REQ",
  "LC-ITER",
  "LC-LIST",
  "LC-PROJ",
  "LC-INT",
  "PLAN",
  "PERM",
  "SCOPE",
  "ROLE",
  "ACCESS",
  "VIEW",
  "ACT",
  "PLG",
  "REG",
  "HOOK",
  "MSG",
  "WATCH",
  "OBS",
  "UI",
];
const idPattern = `(?:${prefixes.join("|")})-[a-z0-9]+(?:-[a-z0-9]+)*`;
// A heading whose whole text is the ID, or a table row whose first cell is the ID in backticks.
const definition = new RegExp(`^(?:#{2,5} (${idPattern})|\\| \`(${idPattern})\` \\|.*)$`, "gm");
// A decision's ID is the start of its file name: `DEC-0001` for `decisions/DEC-0001-title.md`.
const decisionPattern = "DEC-[0-9]{4}";
const citation = new RegExp(`(?<![\\w-])(${idPattern}|${decisionPattern})(?![\\w-])`, "g");

const defined = new Map<string, string>();
for (const file of markdownFiles(join(docs, "reference"))) {
  for (const [, heading, row] of readFileSync(file, "utf8").matchAll(definition)) {
    const id = heading ?? row ?? "";
    const where = relative(root, file);
    const earlier = defined.get(id);
    if (earlier !== undefined) {
      failures.push(`${where}: ${id} is already defined in ${earlier}`);
    }

    defined.set(id, where);
  }
}

const decisions = join(docs, "decisions");
for (const name of existsSync(decisions) ? readdirSync(decisions) : []) {
  const id = name.match(new RegExp(`^(${decisionPattern})-`))?.[1];
  if (id === undefined) {
    if (name !== "README.md") {
      failures.push(`docs/decisions/${name}: a decision's file name starts with DEC-NNNN-`);
    }
    continue;
  }

  const where = `docs/decisions/${name}`;
  const earlier = defined.get(id);
  if (earlier !== undefined) {
    failures.push(`${where}: ${id} is already defined in ${earlier}`);
  }

  defined.set(id, where);
}

function sourceFiles(directory: string, extensions = /\.(tsx?|md)$/): string[] {
  return readdirSync(directory).flatMap((name) => {
    const path = join(directory, name);
    if (statSync(path).isDirectory()) {
      return name === "node_modules" ? [] : sourceFiles(path, extensions);
    }

    return extensions.test(name) ? [path] : [];
  });
}

// The structure and the reference's own README name example IDs that are not rules.
const examples = [join(docs, "structure.md"), join(docs, "reference/README.md")];
// The code: the frontend, shared packages and backend sources.
const codeFiles = ["frontend/src", "contract/src", "domain/src"].flatMap((dir) =>
  sourceFiles(join(root, dir)),
);
codeFiles.push(...sourceFiles(join(root, "backend"), /\.java$/));
const citing = [...codeFiles, ...newDocs.filter((file) => !examples.includes(file))];
for (const file of citing) {
  for (const [, id] of readFileSync(file, "utf8").matchAll(citation)) {
    if (!defined.has(id)) {
      failures.push(`${relative(root, file)}: cites ${id}, which no reference file defines`);
    }
  }
}

// ---------------------------------------------------------------- relative links

// GitHub's anchor for a heading: lower case, punctuation dropped, spaces as hyphens.
function anchorOf(heading: string): string {
  return heading
    .trim()
    .toLowerCase()
    .replace(/[^\p{L}\p{N} _-]/gu, "")
    .replace(/ /g, "-");
}

// MkDocs' anchor, for the user guide it builds: accents and other non-ASCII dropped, runs of
// spaces and hyphens as one hyphen (Python-Markdown's slugify).
function siteAnchorOf(heading: string): string {
  return heading
    .normalize("NFKD")
    .replace(/[^\x00-\x7f]/g, "")
    .replace(/[^\w\s-]/g, "")
    .trim()
    .toLowerCase()
    .replace(/[-\s]+/g, "-");
}

function anchorsIn(file: string): Set<string> {
  const text = readFileSync(file, "utf8").replace(/```[\s\S]*?```/g, "");
  const anchor = relative(root, file).startsWith("docs/guide/") ? siteAnchorOf : anchorOf;
  return new Set([...text.matchAll(/^#{1,6} (.+)$/gm)].map(([, heading]) => anchor(heading ?? "")));
}

const linkPattern = /\]\(([^)\s#]*)(?:#([^)\s]*))?\)/g;
for (const file of newDocs) {
  for (const [, target = "", fragment] of readFileSync(file, "utf8").matchAll(linkPattern)) {
    if (/^[a-z]+:/.test(target)) {
      continue;
    }

    const linked = target === "" ? file : resolve(dirname(file), target);
    if (!existsSync(linked)) {
      failures.push(`${relative(root, file)}: links to ${target}, which does not exist`);
      continue;
    }

    if (fragment !== undefined && linked.endsWith(".md") && !anchorsIn(linked).has(fragment)) {
      failures.push(
        `${relative(root, file)}: links to ${target}#${fragment}, which has no such heading`,
      );
    }
  }
}

// ---------------------------------------------------------------- old citations

const oldSources =
  /docs\/demos|docs\/design|\b(?:component-interfaces|component-inventory|continuation|intentions|flows|plugins|permissions|filtering|view-map|status-model|projects|view-rules|navigation|messaging|concepts|proposal-custody|identity|page-composition|view-catalog|status-log|document-properties|relationships|document-identity|registry-status|priority-levels|identifier-types|watchlists-and-notifications|users-management-redesign)\.md\b|docs\/demos\/[^\s`]*|page-[a-z]+\.js|vera-[a-z]+\.(?:js|css)(?![a-z])/g;
let oldCitations = 0;
let oldFiles = 0;
for (const file of codeFiles) {
  const count = readFileSync(file, "utf8").match(oldSources)?.length ?? 0;
  oldCitations += count;
  oldFiles += count > 0 ? 1 : 0;
}

console.log(
  `${defined.size} rules defined; ${oldCitations} citations of old documents in ${oldFiles} files`,
);
for (const failure of failures) {
  console.error(failure);
}

if (failures.length > 0) {
  process.exit(1);
}

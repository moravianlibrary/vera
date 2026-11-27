// What the server does for Digitization Lists: keep the lists to the caller's reach, work out
// each one's state and counts from its dates and members, gather the pool a list draws from with
// what review still holds back, and save what the editor built. Saving writes the members'
// progress as the list's start says (flows.md L1, L2): a real server derives it on read.

import { parseDocumentSearchParams } from "@vera/contract/documents";
import { newId } from "@vera/contract/ids";
import type {
  DeletionDryRun,
  ListAttention,
  ListDetail,
  ListDraft,
  ListIntakeAnswer,
  ListIntakeRequest,
  ListItem,
  ListPage,
  ListQuery,
  ListRow,
  MarkDoneDryRun,
  NotDigitizableRequest,
  PoolPage,
  PoolQuery,
} from "@vera/contract/lists";
import { listAttentions, listSliceSize } from "@vera/contract/lists";
import type { RefusalCode } from "@vera/contract/refusal-codes";
import { countValues, sliceOf } from "@vera/domain/arrangement";
import { categoryPathOf } from "@vera/domain/categories";
import type { DocumentRecord } from "@vera/domain/documents";
import { currentIterationOf, effectivePageCount } from "@vera/domain/documents";
import type { DigitizationList, Iteration, Session } from "@vera/domain/entities";
import { priorities } from "@vera/domain/entities";
import type { HistoryCode } from "@vera/domain/events";
import { progressAfterGates, scopeOfIteration } from "@vera/domain/iterations";
import type { ListState } from "@vera/domain/lists";
import {
  isInPool,
  isOverdue,
  isScanned,
  listStateOf,
  listStates,
  memberBlockerOf,
  progressOnList,
} from "@vera/domain/lists";
import type { Permission } from "@vera/domain/permissions";
import { can, hasPermission, scopesOf } from "@vera/domain/permissions";
import { scopeOfProject } from "@vera/domain/projects";
import { pageCountKey } from "@vera/domain/properties";
import { isRestricted, statusFootnoteOf, validationOf } from "@vera/domain/status";
import { dayOf, isReversedRange, resolveDayRange } from "@vera/domain/value-range";
import { database } from "@/mocks/database";
import { queryDocuments } from "@/mocks/documents";
import { recordHookEvent } from "@/mocks/hooks";
import {
  countingMembersOf,
  countsTowardsRowsOf,
  generatedWithOf,
  savedListMixOf,
} from "@/mocks/intention-lists";
import type { Outcome } from "@/mocks/mutations";
import { replaceIteration, writeLog } from "@/mocks/mutations";
import { allPropertyDefinitions, propertyFacetsOf, propertyPredicatesOf } from "@/mocks/properties";
import { mockToday } from "@/mocks/today";

const today = () => dayOf(mockToday);

type Slice = { cursor: string | null; limit: number };

// ---------------------------------------------------------------- reach

export function canReadLists(session: Session): boolean {
  return can(session, "list.read");
}

// Building a list needs the pool; either grant opens it.
export function canBuildLists(session: Session): boolean {
  return hasPermission(session, "list.create") || hasPermission(session, "list.edit");
}

export function listItemLimitOf(session: Session): number | null {
  const limits = database.roles
    .filter(
      (role) =>
        session.roleIds.includes(role.id) &&
        role.grants.some((grant) => grant.permission === "list.create"),
    )
    .map((role) => role.listItemLimit);
  return limits.includes(null)
    ? null
    : Math.max(0, ...limits.filter((limit): limit is number => limit !== null));
}

export function intakeList(
  session: Session,
  request: ListIntakeRequest,
):
  | { value: ListIntakeAnswer }
  | { refusal: { status: 403 | 404 | 409; code?: RefusalCode; message: string } } {
  if (!hasPermission(session, "list.create")) {
    return { refusal: { status: 403, message: "You may not create lists" } };
  }
  const target =
    request.listId === null ? null : database.lists.find((list) => list.id === request.listId);
  if (request.listId !== null && target === undefined) {
    return { refusal: { status: 404, message: "List not found" } };
  }
  if (target !== null && target !== undefined && target.done !== null) {
    return { refusal: { status: 409, code: "list.done", message: "This list is done" } };
  }
  const documents = new Map<string, DocumentRecord>();
  let cursor: string | null = null;
  do {
    const page = queryDocuments(
      session,
      request.selection.kind === "filter"
        ? parseDocumentSearchParams(new URLSearchParams(request.selection.query))
        : {},
      { cursor, limit: 200 },
    );
    page.items.forEach((record) => {
      documents.set(record.document.id, record);
    });
    cursor = page.nextCursor;
  } while (cursor !== null);
  const selected =
    request.selection.kind === "ids" ? request.selection.documentIds : [...documents.keys()];
  const reasons = new Map<string, string[]>();
  const takeableIterationIds: string[] = [];
  let total = 0;
  for (const documentId of new Set(selected)) {
    const record = documents.get(documentId);
    if (record === undefined) continue;
    total++;
    const iteration = currentIterationOf(record);
    let reason: "not_ready" | "on_another_list" | "on_this_list" | "gate" | null = null;
    if (iteration === null) reason = "not_ready";
    else if (request.listId !== null && iteration.listId === request.listId)
      reason = "on_this_list";
    else if (iteration.listId !== null) reason = "on_another_list";
    else if (iteration.progress !== "Ready") reason = "not_ready";
    else if (isInPool(iteration)) takeableIterationIds.push(iteration.id);
    else reason = "gate";
    if (reason !== null) reasons.set(reason, [...(reasons.get(reason) ?? []), documentId]);
  }
  const limit = listItemLimitOf(session);
  const currentSize =
    request.listId === null
      ? 0
      : database.iterations.filter((item) => item.listId === request.listId).length;
  const takeable = takeableIterationIds.length;
  const overLimit = limit !== null && currentSize + takeable > limit;
  return {
    value: {
      total,
      takeable,
      takeableIterationIds: overLimit ? [] : takeableIterationIds,
      notTaken: [...reasons].map(([reason, documentIds]) => ({
        reason: reason as "not_ready" | "on_another_list" | "on_this_list" | "gate",
        count: documentIds.length,
        documentIds: documentIds.slice(0, 50),
      })),
      limit,
      overLimit,
    },
  };
}

function membersOf(listId: string): Iteration[] {
  return database.iterations.filter((iteration) => iteration.listId === listId);
}

// SCOPE-list: custody or project reaches a list through any reached member; empty lists need `any`.
function isInReach(session: Session, list: DigitizationList): boolean {
  if (scopesOf(session, "list.read").includes("any")) {
    return true;
  }

  return membersOf(list.id).some((iteration) => {
    if (can(session, "list.read", scopeOfIteration(database.categories, iteration.categoryId))) {
      return true;
    }

    const project = database.projects.find((candidate) => candidate.id === iteration.projectId);
    return project !== undefined && can(session, "list.read", scopeOfProject(project));
  });
}

// ---------------------------------------------------------------- rows

function pagesOf(iteration: Iteration): number | null {
  const document = database.documents.find((candidate) => candidate.id === iteration.documentId);
  return document === undefined ? null : (effectivePageCount(document)?.value ?? null);
}

const sumPages = (iterations: readonly Iteration[]) =>
  iterations.reduce((sum, iteration) => sum + (pagesOf(iteration) ?? 0), 0);

function originatingRequestOf(iteration: Iteration) {
  return database.requests.find((request) => request.id === iteration.requestId);
}

function lateCopyOf(iteration: Iteration) {
  const copies = originatingRequestOf(iteration)?.existingCopies ?? [];
  return copies.find((copy) => copy.foundAfterApproval) ?? null;
}

function rowOf(list: DigitizationList): ListRow {
  const members = membersOf(list.id);
  const scanned = members.filter(isScanned);
  return {
    list,
    state: listStateOf(list, today()),
    isOverdue: isOverdue(list, today()),
    itemCount: members.length,
    pages: sumPages(members),
    scannedItemCount: scanned.length,
    scannedPages: sumPages(scanned),
    blockedCount: members.filter((iteration) => memberBlockerOf(iteration) !== null).length,
    lateCopyCount: members.filter((iteration) => lateCopyOf(iteration) !== null).length,
    reviewNeededCount: members.filter((iteration) => statusFootnoteOf(iteration) !== null).length,
    notDigitizableCount: members.filter(
      (iteration) => iteration.cancellation?.cause === "NotDigitizable",
    ).length,
    cancelledCount: members.filter((iteration) => iteration.cancellation?.cause === "Decided")
      .length,
    countsTowards: countsTowardsRowsOf(countingMembersOf(list.id), list.startsOn).map((row) => ({
      id: row.intentionId,
      name: row.name,
      isOverall: row.isOverall,
    })),
    generatedWith: (() => {
      const intention = generatedWithOf(list);
      return intention === null ? null : { id: intention.id, name: intention.name };
    })(),
  };
}

export function itemOf(iteration: Iteration): ListItem | null {
  const document = database.documents.find((candidate) => candidate.id === iteration.documentId);
  const request = originatingRequestOf(iteration);
  if (document === undefined || request === undefined) {
    return null;
  }

  return {
    iteration,
    document,
    pages: pagesOf(iteration),
    askedAt: request.at,
    blocker: memberBlockerOf(iteration),
    lateCopy: lateCopyOf(iteration),
  };
}

// Highest priority first, then the oldest ask: the reference generator's order (intentions.md
// §4.2), so a hand-built list reads the same way.
export function byPriorityThenAge(first: ListItem, second: ListItem): number {
  const rankOf = (item: ListItem) => priorities.indexOf(item.iteration.priority);
  return rankOf(second) - rankOf(first) || first.askedAt.localeCompare(second.askedAt);
}

// Running first, then what is coming by start, then what is done, latest first.
function byState(first: ListRow, second: ListRow): number {
  const order: readonly ListState[] = ["InProgress", "Planned", "Done"];
  const rank = order.indexOf(first.state) - order.indexOf(second.state);
  if (rank !== 0) {
    return rank;
  }

  return first.state === "Done"
    ? second.list.endsOn.localeCompare(first.list.endsOn)
    : first.list.startsOn.localeCompare(second.list.startsOn);
}

// ---------------------------------------------------------------- list and detail

export function queryLists(
  session: Session,
  query: ListQuery,
  slice: Slice = { cursor: null, limit: listSliceSize },
): ListPage {
  const search = query.search?.trim().toLowerCase();
  const runs = query.runs === undefined ? undefined : resolveDayRange(query.runs, mockToday);
  const searched = database.lists
    .filter((list) => isInReach(session, list))
    .map(rowOf)
    .filter(
      (row) =>
        search === undefined ||
        row.list.name.toLowerCase().includes(search) ||
        row.list.number.toLowerCase().includes(search) ||
        row.list.id.toLowerCase().includes(search),
    )
    .filter((row) =>
      runs === undefined
        ? true
        : !isReversedRange(runs) &&
          (runs.from === undefined || row.list.endsOn >= runs.from) &&
          (runs.to === undefined || row.list.startsOn <= runs.to),
    );
  const wantedStates = new Set(query.states ?? []);
  const wantedAttention = new Set(query.attention ?? []);
  const hasAttention = (row: ListRow, reason: ListAttention) => {
    switch (reason) {
      case "Overdue":
        return row.isOverdue;
      case "Blocked":
        return row.blockedCount > 0;
      case "ReviewNeeded":
        return row.reviewNeededCount > 0;
      case "LateCopy":
        return row.lateCopyCount > 0;
      case "Empty":
        return row.itemCount === 0;
    }
  };
  const matchesState = (row: ListRow) => wantedStates.size === 0 || wantedStates.has(row.state);
  const matchesAttention = (row: ListRow) =>
    wantedAttention.size === 0 || [...wantedAttention].some((reason) => hasAttention(row, reason));
  const matching = searched
    .filter((row) => matchesState(row) && matchesAttention(row))
    .toSorted(byState);
  const { items, nextCursor } = sliceOf(matching, (row) => row.list.id, slice);
  const states = countValues(searched.filter(matchesAttention).map((row) => row.state));
  const attentionRows = searched.filter(matchesState);

  return {
    items,
    total: matching.length,
    nextCursor,
    // A facet counts over every other filter, so picking a state never hides the others.
    facets: {
      states: listStates.flatMap((value) => {
        const found = states.find((entry) => entry.value === value);
        return found === undefined ? [] : [{ value, count: found.count }];
      }),
      attention: listAttentions.flatMap((value) => {
        const count = attentionRows.filter((row) => hasAttention(row, value)).length;
        return count === 0 ? [] : [{ value, count }];
      }),
    },
  };
}

function findReachableList(session: Session, listId: string): DigitizationList | null {
  const list = database.lists.find((candidate) => candidate.id === listId);
  return list === undefined || !isInReach(session, list) ? null : list;
}

function detailOf(list: DigitizationList): ListDetail {
  return {
    row: rowOf(list),
    members: membersOf(list.id)
      .flatMap((iteration) => itemOf(iteration) ?? [])
      .toSorted(byPriorityThenAge),
    // The list's own entries; each member keeps its own story in Documents.
    log: database.statusLog
      .filter((entry) => entry.subjectKind === "list" && entry.subjectId === list.id)
      .toSorted((first, second) => second.at.localeCompare(first.at)),
    countsTowards: countsTowardsRowsOf(countingMembersOf(list.id), list.startsOn),
    mix: savedListMixOf(list),
  };
}

export function findListDetail(session: Session, listId: string): ListDetail | null {
  const list = findReachableList(session, listId);
  return list === null ? null : detailOf(list);
}

// ---------------------------------------------------------------- the pool

export function topCategoryOf(categoryId: string): string {
  return categoryPathOf(database.categories, categoryId)[0]?.id ?? categoryId;
}

// Approved, on no list, and held only by a defect still to rule on or denied.
export function isHeldInReview(iteration: Iteration): boolean {
  return (
    iteration.listId === null &&
    iteration.progress === "Enqueued" &&
    iteration.cancellation === null &&
    !isRestricted(iteration) &&
    ["Needed", "Denied"].includes(validationOf(iteration))
  );
}

export function queryPool(
  query: PoolQuery,
  slice: Slice = { cursor: null, limit: listSliceSize },
  session?: Session,
): PoolPage {
  // DOC-property-filter: the pool is read with `list.read`, which needs `iteration.read`.
  const properties = allPropertyDefinitions().filter(
    (definition) => definition.key !== pageCountKey,
  );
  const propertyPredicates =
    session === undefined ? propertyPredicatesOf(query.properties, properties) : [];
  const documentsMatching = new Set<string>();
  if (session !== undefined) {
    let cursor: string | null = null;
    do {
      const page = queryDocuments(session, query, { cursor, limit: 200 });
      page.items.forEach((record) => {
        documentsMatching.add(record.document.id);
      });
      cursor = page.nextCursor;
    } while (cursor !== null);
  }
  const ready = database.iterations
    .filter(isInPool)
    .flatMap((iteration) => itemOf(iteration) ?? [])
    .filter((item) => session === undefined || documentsMatching.has(item.document.id));
  const matchingAllBut = (key: string | null) =>
    ready.filter((item) =>
      propertyPredicates.every((predicate) => predicate.key === key || predicate.matches(item)),
    );
  const matching = matchingAllBut(null).toSorted(byPriorityThenAge);
  const { items, nextCursor } = sliceOf(matching, (item) => item.iteration.id, slice);

  const inReview = database.iterations.filter(isHeldInReview);
  const tops = [...new Set(inReview.map((iteration) => topCategoryOf(iteration.categoryId)))];
  const undecided = database.requests
    .filter((request) => request.decision === "Pending")
    .map((request) => request.documentId);

  return {
    items,
    total: matching.length,
    pages: matching.reduce((sum, item) => sum + (item.pages ?? 0), 0),
    nextCursor,
    inReview: database.categories
      .filter((category) => tops.includes(category.id))
      .map((category) => {
        const held = inReview.filter(
          (iteration) => topCategoryOf(iteration.categoryId) === category.id,
        );
        return { categoryId: category.id, itemCount: held.length, pages: sumPages(held) };
      }),
    undecidedCount: new Set(undecided).size,
    cancelledCount: database.iterations.filter(
      (iteration) =>
        iteration.progress === "Ready" &&
        iteration.listId === null &&
        iteration.cancellation !== null,
    ).length,
    propertyFacets: propertyFacetsOf(properties, matchingAllBut),
  };
}

// ---------------------------------------------------------------- saving

// Creates a list from the editor's draft (flows.md L1, L2).
export function createList(session: Session, draft: ListDraft): Outcome<ListDetail> {
  if (!hasPermission(session, "list.create")) {
    return { refusal: { status: 403, message: "You may not create lists" } };
  }
  const limit = listItemLimitOf(session);
  if (limit !== null && new Set(draft.memberIds).size > limit) {
    return {
      refusal: {
        status: 422,
        code: "list.too_large",
        message: "This list exceeds your role's item limit.",
      },
    };
  }

  const startsOn = draft.startsOn ?? today();
  if (draft.endsOn < startsOn) {
    return {
      refusal: {
        status: 422,
        code: "list.ends_before_start",
        message: "It cannot end before it starts",
      },
    };
  }

  const refusal = membersRefusal(draft.memberIds, null);
  if (refusal !== null) {
    return refusal;
  }

  const now = new Date().toISOString();
  const list: DigitizationList = {
    id: nextListId(),
    number: nextListNumber(startsOn.slice(0, 4)),
    name: draft.name,
    startsOn,
    endsOn: draft.endsOn,
    targetPages: draft.targetPages,
    generated: draft.generated ?? null,
    createdBy: session.user.id,
    createdAt: now,
    done: null,
  };
  database.lists.push(list);
  const correlationId = newId();
  logList(
    session,
    list,
    correlationId,
    "list.created",
    {
      generator:
        list.generated === null
          ? null
          : {
              name: list.generated.generator.replace(/\s+\d+(?:\.\d+)*$/, ""),
              version: list.generated.generator.match(/\d+(?:\.\d+)*$/)?.[0] ?? "",
            },
      members: draft.memberIds.length,
    },
    null,
  );
  moveMembers(session, list, draft.memberIds, correlationId);
  recordHookEvent("list.created", list.id, "", `New list ${list.name} starts ${list.startsOn}`);
  if (list.startsOn === today()) {
    recordHookEvent("list.started", list.id, "", `${list.name} started`);
  }
  return { value: detailOf(list) };
}

// Saves the editor's draft over a list: name, dates, target and the whole set of members. Taking
// one off returns it to the pool, with no reason (flows.md L9).
export function saveList(session: Session, listId: string, draft: ListDraft): Outcome<ListDetail> {
  if (!hasPermission(session, "list.edit")) {
    return { refusal: { status: 403, message: "You may not edit lists" } };
  }
  const limit = listItemLimitOf(session);
  if (limit !== null && new Set(draft.memberIds).size > limit) {
    return {
      refusal: {
        status: 422,
        code: "list.too_large",
        message: "This list exceeds your role's item limit.",
      },
    };
  }

  const list = findReachableList(session, listId);
  if (list === null) {
    return { refusal: { status: 404, message: "List not found" } };
  }

  if (list.done !== null) {
    return {
      refusal: {
        status: 409,
        message: "A Done list is history: its members and dates no longer change",
        code: "list.done",
      },
    };
  }

  const startsOn = draft.startsOn ?? today();
  if (draft.endsOn < startsOn) {
    return {
      refusal: {
        status: 422,
        code: "list.ends_before_start",
        message: "It cannot end before it starts",
      },
    };
  }

  const refusal = membersRefusal(draft.memberIds, list.id);
  if (refusal !== null) {
    return refusal;
  }

  const saved: DigitizationList = {
    ...list,
    name: draft.name,
    startsOn,
    endsOn: draft.endsOn,
    targetPages: draft.targetPages,
    generated: draft.generated ?? list.generated,
  };
  database.lists.splice(database.lists.indexOf(list), 1, saved);
  const correlationId = newId();
  if (saved.startsOn !== list.startsOn || saved.endsOn !== list.endsOn) {
    logList(
      session,
      saved,
      correlationId,
      "list.dates_moved",
      {
        starts: { from: list.startsOn, to: saved.startsOn },
        ends: { from: list.endsOn, to: saved.endsOn },
      },
      null,
    );
  }

  if (saved.name !== list.name) {
    logList(
      session,
      saved,
      correlationId,
      "list.renamed",
      { name: { from: list.name, to: saved.name } },
      null,
    );
  }

  moveMembers(session, saved, draft.memberIds, correlationId);
  return { value: detailOf(saved) };
}

// Each one must be on this list already or in the pool now; one another list took meanwhile is
// refused, so two editors never list the same item twice.
function membersRefusal(
  memberIds: readonly string[],
  listId: string | null,
): { refusal: { status: 409 | 422; message: string; code?: RefusalCode } } | null {
  for (const memberId of new Set(memberIds)) {
    const iteration = database.iterations.find((candidate) => candidate.id === memberId);
    if (iteration === undefined) {
      return {
        refusal: { status: 422, code: "list.member_unknown", message: `No item ${memberId}` },
      };
    }

    const isOnThisList = listId !== null && iteration.listId === listId;
    if (!isOnThisList && !isInPool(iteration)) {
      return {
        refusal: {
          status: 409,
          message: `${memberId} is no longer ready to list: another list took it, or a gate holds it`,
          code: "list.member_unavailable",
        },
      };
    }
  }

  return null;
}

// Puts the new members on, takes the missing ones off, and has every unscanned member read what
// the list's start says. A scanned or cancelled member keeps its written value.
function moveMembers(
  session: Session,
  list: DigitizationList,
  memberIds: readonly string[],
  correlationId: string,
): void {
  const wanted = new Set(memberIds);
  const before = membersOf(list.id);
  const progress = progressOnList(list, today());
  let added = 0;
  let removed = 0;
  const addedIds: string[] = [];
  const removedIds: string[] = [];

  for (const iteration of before.filter((member) => !wanted.has(member.id))) {
    if (isScanned(iteration)) {
      continue;
    }

    removed += 1;
    removedIds.push(iteration.id);
    replaceIteration({
      ...iteration,
      listId: null,
      progress: progressAfterGates({ ...iteration, progress: "Ready" }),
    });
    logIteration(
      session,
      iteration,
      correlationId,
      "iteration.unlisted",
      { list: { id: list.id, name: list.name }, why: "edited" },
      { public: null, internal: "Back in the pool." },
    );
  }

  for (const memberId of wanted) {
    const iteration = database.iterations.find((candidate) => candidate.id === memberId);
    if (iteration === undefined || isScanned(iteration) || iteration.cancellation !== null) {
      continue;
    }

    if (iteration.listId !== list.id) {
      added += 1;
      addedIds.push(iteration.id);
      logIteration(
        session,
        iteration,
        correlationId,
        "iteration.listed",
        { list: { id: list.id, name: list.name } },
        null,
      );
    }

    replaceIteration({ ...iteration, listId: list.id, progress });
  }

  if (added > 0 || removed > 0) {
    logList(
      session,
      list,
      correlationId,
      "list.members_changed",
      { added: addedIds, removed: removedIds },
      null,
    );
  }
}

// ---------------------------------------------------------------- acting on a list

const doneRefusal = {
  refusal: {
    status: 409,
    message: "A Done list is history: it no longer changes and is not deleted",
    code: "list.done",
  },
} as const;

// A list within reach, not Done, and the grant to act on it.
function actionableList(
  session: Session,
  listId: string,
  permission: Permission,
): Outcome<DigitizationList> {
  if (!hasPermission(session, permission)) {
    return { refusal: { status: 403, message: "You may not do this to lists" } };
  }

  const list = findReachableList(session, listId);
  if (list === null) {
    return { refusal: { status: 404, message: "List not found" } };
  }

  return list.done === null ? { value: list } : doneRefusal;
}

// Only a list that has started can be through: one still Planned has nothing scanned.
function runningList(session: Session, listId: string): Outcome<DigitizationList> {
  const found = actionableList(session, listId, "list.edit");
  if ("refusal" in found || listStateOf(found.value, today()) === "InProgress") {
    return found;
  }

  return {
    refusal: {
      status: 409,
      message: "It has not started yet: nothing on it is being scanned",
      code: "list.not_started",
    },
  };
}

// Not scanned and not stopped: what Done moves, and what deleting returns to the pool.
const isOpenMember = (iteration: Iteration) =>
  !isScanned(iteration) && iteration.cancellation === null;

// Started early (ACT-list-start): its start date becomes today, so its open members read In
// progress, and the log keeps the date it replaced (LC-LIST-start-now). The state follows the
// date, so nothing else is written.
export function startListNow(session: Session, listId: string): Outcome<ListDetail> {
  const found = actionableList(session, listId, "list.edit");
  if ("refusal" in found) {
    return found;
  }

  const list = found.value;
  if (listStateOf(list, today()) !== "Planned") {
    return {
      refusal: {
        status: 409,
        message: "It has started already",
        code: "list.already_started",
      },
    };
  }

  const oldStart = list.startsOn;
  const started: DigitizationList = { ...list, startsOn: today() };
  database.lists.splice(database.lists.indexOf(list), 1, started);
  const progress = progressOnList(started, today());
  for (const iteration of membersOf(started.id).filter(isOpenMember)) {
    replaceIteration({ ...iteration, progress });
  }

  logList(session, started, newId(), "list.started_early", { starts: oldStart }, null);
  recordHookEvent("list.started", started.id, "", `${started.name} started`);
  return { value: detailOf(started) };
}

export function previewMarkDone(session: Session, listId: string): Outcome<MarkDoneDryRun> {
  const found = runningList(session, listId);
  if ("refusal" in found) {
    return found;
  }

  const members = membersOf(found.value.id);
  const moving = members.filter(isOpenMember);
  return {
    value: {
      toDigitized: { itemCount: moving.length, pages: sumPages(moving) },
      alreadyScannedCount: members.filter(isScanned).length,
      notDigitizableCount: members.filter(
        (iteration) => iteration.cancellation?.cause === "NotDigitizable",
      ).length,
      blocked: moving
        .filter((iteration) => memberBlockerOf(iteration) !== null)
        .map((iteration) => ({
          iterationId: iteration.id,
          title: itemOf(iteration)?.document.title ?? iteration.id,
        })),
    },
  };
}

// Done is an act (flows.md L14): every open member moves to Digitized, and the list's dates are
// fixed from then on.
export function markListDone(session: Session, listId: string): Outcome<ListDetail> {
  const found = runningList(session, listId);
  if ("refusal" in found) {
    return found;
  }

  const list = found.value;
  const now = new Date().toISOString();
  const correlationId = newId();
  const members = membersOf(list.id);
  const moving = members.filter(isOpenMember);
  for (const iteration of moving) {
    replaceIteration({ ...iteration, progress: "Digitized", digitizedAt: now });
    logIteration(
      session,
      iteration,
      correlationId,
      "iteration.digitized",
      { list: { id: list.id, name: list.name } },
      null,
    );
  }

  const done: DigitizationList = { ...list, done: { actorId: session.user.id, at: now } };
  database.lists.splice(database.lists.indexOf(list), 1, done);
  const notDigitizable = members.filter(
    (iteration) => iteration.cancellation?.cause === "NotDigitizable",
  ).length;
  logList(
    session,
    done,
    correlationId,
    "list.marked_done",
    { digitized: moving.length },
    {
      public: null,
      internal:
        [
          `${moving.length} moved to Digitized`,
          notDigitizable > 0 ? `${notDigitizable} could not be digitized` : null,
        ]
          .filter((part) => part !== null)
          .join(" · ") || null,
    },
  );
  recordHookEvent("list.marked_done", done.id, "", `${done.name} marked done`);
  return { value: detailOf(done) };
}

// Where a member goes when its list is deleted: Ready, or Enqueued where a gate now fails.
const progressOffList = (iteration: Iteration) =>
  isScanned(iteration)
    ? iteration.progress
    : progressAfterGates({ ...iteration, progress: "Ready" });

export function previewDeletion(session: Session, listId: string): Outcome<DeletionDryRun> {
  const found = actionableList(session, listId, "list.delete");
  if ("refusal" in found) {
    return found;
  }

  const members = membersOf(found.value.id);
  const open = members.filter(isOpenMember);
  const toReady = open.filter((iteration) => progressOffList(iteration) === "Ready");
  return {
    value: {
      toReady: { itemCount: toReady.length, pages: sumPages(toReady) },
      toEnqueuedCount: open.length - toReady.length,
      scannedCount: members.filter(isScanned).length,
      heldCount: members.filter(
        (iteration) => !isScanned(iteration) && iteration.cancellation !== null,
      ).length,
    },
  };
}

// Lists are deleted, not cancelled (flows.md L15): no reason, and each member's history keeps
// that it was listed, by the list's name.
export function deleteList(session: Session, listId: string): Outcome<null> {
  const found = actionableList(session, listId, "list.delete");
  if ("refusal" in found) {
    return found;
  }

  const list = found.value;
  const correlationId = newId();
  const members = membersOf(list.id);
  for (const iteration of members) {
    const progress = progressOffList(iteration);
    replaceIteration({ ...iteration, listId: null, formerListName: list.name, progress });
    logIteration(
      session,
      iteration,
      correlationId,
      "iteration.unlisted",
      { list: { id: list.id, name: list.name }, why: "list_deleted" },
      {
        public: null,
        internal: progress === "Enqueued" ? "Enqueued until its gate clears." : "Keeps its status.",
      },
    );
  }

  database.lists.splice(database.lists.indexOf(list), 1);
  logList(session, list, correlationId, "list.deleted", { returned: members.length }, null);
  return { value: null };
}

// It stays on the list, marked, with a message every asker reads (flows.md L13); Done does not
// move it, and Resume in Documents brings it back to Ready.
export function markNotDigitizable(
  session: Session,
  listId: string,
  iterationId: string,
  request: NotDigitizableRequest,
): Outcome<ListDetail> {
  const found = runningList(session, listId);
  if ("refusal" in found) {
    return found;
  }

  const list = found.value;
  const iteration = membersOf(list.id).find((member) => member.id === iterationId);
  if (iteration === undefined) {
    return {
      refusal: { status: 404, code: "list.member_not_found", message: "It is not on this list" },
    };
  }

  if (!isOpenMember(iteration)) {
    return {
      refusal: {
        status: 409,
        message: "It is already scanned, or already stopped",
        code: "iteration.stopped",
      },
    };
  }

  const now = new Date().toISOString();
  replaceIteration({
    ...iteration,
    cancellation: {
      cause: "NotDigitizable",
      actorId: session.user.id,
      at: now,
      publicText: request.message,
      internalText: null,
    },
  });
  logIteration(
    session,
    iteration,
    newId(),
    "iteration.not_digitizable",
    { list: { id: list.id, name: list.name } },
    { public: request.message, internal: null },
  );
  return { value: detailOf(list) };
}

function nextListId(): string {
  return newId();
}

function nextListNumber(year: string): string {
  const prefix = `L-${year}-`;
  const numbers = database.lists
    .filter((list) => list.number.startsWith(prefix))
    .map((list) => Number(list.number.slice(prefix.length)) || 0);
  return `${prefix}${String(Math.max(0, ...numbers) + 1).padStart(3, "0")}`;
}

function logList(
  session: Session,
  list: DigitizationList,
  correlationId: string,
  code: HistoryCode,
  data: unknown,
  reason: { public: string | null; internal: string | null } | null,
): void {
  writeLog(entryOf(session, "list", list.id, correlationId, code, data, reason));
}

function logIteration(
  session: Session,
  iteration: Iteration,
  correlationId: string,
  code: HistoryCode,
  data: unknown,
  reason: { public: string | null; internal: string | null } | null,
): void {
  writeLog(entryOf(session, "iteration", iteration.id, correlationId, code, data, reason));
}

function entryOf(
  session: Session,
  subjectKind: "list" | "iteration",
  subjectId: string,
  correlationId: string,
  code: HistoryCode,
  data: unknown,
  reason: { public: string | null; internal: string | null } | null,
): Parameters<typeof writeLog>[0] {
  return {
    subjectKind,
    subjectId,
    at: new Date().toISOString(),
    actor: { kind: "user", userId: session.user.id },
    correlationId,
    code,
    data: data as never,
    reason: reason ?? { public: null, internal: null },
  } as unknown as Parameters<typeof writeLog>[0];
}

import { currentIterationOf, type DocumentRecord } from "@vera/domain/documents";
import { isInPool } from "@vera/domain/lists";
import { afterEach, describe, expect, it } from "vitest";
import { database } from "@/mocks/database";
import { queryDocuments } from "@/mocks/documents";
import { intakeList } from "@/mocks/lists";
import { resolveSession } from "@/mocks/session";

const admin = resolveSession("admin");
const originalRoles = database.roles;
const records = () => {
  const result: DocumentRecord[] = [];
  let cursor: string | null = null;
  do {
    const page = queryDocuments(admin, {}, { cursor, limit: 200 });
    result.push(...page.items);
    cursor = page.nextCursor;
  } while (cursor !== null);
  return result;
};

afterEach(() => {
  database.roles = originalRoles;
});

describe("Documents list intake mock", () => {
  it("counts takeable documents and groups each pool exclusion reason", () => {
    const all = records();
    const readyRecord = all.find((record) => {
      const iteration = currentIterationOf(record);
      return iteration !== null && isInPool(iteration);
    })!;
    const notReadyRecord = all.find((record) => {
      const iteration = currentIterationOf(record);
      return iteration === null || iteration.progress !== "Ready";
    })!;
    const gateRecord = all.find((record) => {
      const iteration = currentIterationOf(record);
      return (
        iteration !== null &&
        iteration.progress === "Ready" &&
        iteration.listId === null &&
        !isInPool(iteration)
      );
    })!;
    // Two open lists with documents on them, whatever order the lists come in.
    const [firstList, otherList] = database.lists.filter(
      (list) =>
        list.done === null && all.some((record) => currentIterationOf(record)?.listId === list.id),
    );
    const onThisRecord = all.find((record) => currentIterationOf(record)?.listId === firstList.id)!;
    const onAnotherRecord = all.find(
      (record) => currentIterationOf(record)?.listId === otherList.id,
    )!;
    const result = intakeList(admin, {
      listId: firstList.id,
      selection: {
        kind: "ids",
        documentIds: [
          readyRecord.document.id,
          notReadyRecord.document.id,
          gateRecord.document.id,
          onThisRecord.document.id,
          onAnotherRecord.document.id,
        ],
      },
    });
    expect("value" in result).toBe(true);
    if (!("value" in result)) return;
    expect(result.value.total).toBe(5);
    expect(result.value.takeable).toBe(1);
    expect(result.value.notTaken.map(({ reason }) => reason).toSorted()).toEqual([
      "gate",
      "not_ready",
      "on_another_list",
      "on_this_list",
    ]);
  });

  it("uses the Documents filter and reports limit and overLimit", () => {
    const matching = intakeList(admin, {
      listId: null,
      selection: { kind: "filter", query: "progress=Ready" },
    });
    expect("value" in matching && matching.value.total).toBeGreaterThan(0);
    if (!("value" in matching)) throw new Error("Expected intake answer");

    const createRoles = new Set(
      database.roles
        .filter((role) => role.grants.some((grant) => grant.permission === "list.create"))
        .map((role) => role.id),
    );
    database.roles = database.roles.map((role) =>
      createRoles.has(role.id) ? { ...role, listItemLimit: 1 } : role,
    );
    const takeable = matching.value.takeableIterationIds;
    expect(takeable.length).toBeGreaterThan(1);
    const overLimit = intakeList(admin, {
      listId: null,
      selection: {
        kind: "ids",
        documentIds: records()
          .filter((record) => takeable.includes(currentIterationOf(record)?.id ?? ""))
          .map((record) => record.document.id),
      },
    });
    expect("value" in overLimit && overLimit.value.overLimit).toBe(true);
    if ("value" in overLimit) expect(overLimit.value.takeableIterationIds).toEqual([]);
  });

  it("refuses a Done target list", () => {
    const done = database.lists.find((list) => list.done !== null)!;
    const result = intakeList(admin, {
      listId: done.id,
      selection: { kind: "filter", query: "" },
    });
    expect("refusal" in result && result.refusal.code).toBe("list.done");
  });
});

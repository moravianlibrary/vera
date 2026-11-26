// What every action of the mock server shares: its answer is a value or a refusal the handler
// turns into an HTTP status, the status log it writes (status-log.md), the records it replaces
// and the checks more than one action makes. Kept apart from the resources so each of them
// reads only its own rules.

import { newId } from "@vera/contract/ids";
import type { RefusalCode } from "@vera/contract/refusal-codes";
import { categoryPathOf, leafCategoriesOf } from "@vera/domain/categories";
import type { Iteration } from "@vera/domain/entities";
import type { EventEntry } from "@vera/domain/events";
import { database } from "@/mocks/database";

// Answered as RFC 9457 Problem Details (problem.ts): the message is its detail, and the code, when
// a refusal has one of its own, lets the frontend word it.
export type Refusal = {
  status: 403 | 404 | 409 | 410 | 422 | 429;
  message: string;
  code?: RefusalCode;
};
export type Outcome<Value> = { value: Value } | { refusal: Refusal };

type EventEntryInput = EventEntry extends infer Entry
  ? Entry extends { id: string }
    ? Omit<Entry, "id">
    : never
  : never;

export function writeLog(entry: EventEntryInput): void {
  database.statusLog.push({ ...entry, id: newId() });
}

export function replaceIteration(iteration: Iteration): void {
  const index = database.iterations.findIndex((candidate) => candidate.id === iteration.id);
  database.iterations.splice(index, 1, iteration);
}

// An item is classified only into a category with no subcategories.
export function leafCategoryRefusal(categoryId: string): Refusal | null {
  const isKnown = categoryPathOf(database.categories, categoryId).length > 0;
  const isLeaf = leafCategoriesOf(database.categories).some(
    (category) => category.id === categoryId,
  );
  if (!isKnown || !isLeaf) {
    return {
      status: 422,
      code: "category.not_leaf",
      message: "Choose a category with no subcategories",
    };
  }

  return null;
}

// Said in the entry of the act that moved progress, since the move is that act's effect
// (status-log.md: causes, not derivations).
export function progressNote(
  before: Iteration["progress"],
  after: Iteration["progress"],
): string | null {
  if (before === after) {
    return null;
  }

  return after === "Ready" ? "Every gate passes: Ready." : `Back to ${after}: a gate holds it.`;
}

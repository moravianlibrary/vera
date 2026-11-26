import { isGeneratedUuid } from "./mask";

const uuidLike = (value: string) => /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(value);

export type TokenBindings = {
  idsByToken: Map<string, string>;
  tokensById: Map<string, string>;
};

export function tokenBindings(): TokenBindings {
  return { idsByToken: new Map(), tokensById: new Map() };
}

export function matchRecorded(
  expected: unknown,
  actual: unknown,
  bindings: TokenBindings,
  path = "$",
): void {
  // A recorded token (<U3>, <B1>, <R2>…) stands for a value generated at run time: a uuid not
  // in the seed, or a number; it binds once and for the whole recording.
  if (typeof expected === "string" && /^<[A-Z]+\d+>$/.test(expected)) {
    if (typeof actual === "string" && (!uuidLike(actual) || isGeneratedUuid(actual))) {
      const previousId = bindings.idsByToken.get(expected);
      if (previousId !== undefined && previousId !== actual) {
        throw new Error(
          `Replay mismatch at ${path}: token ${expected} bound to both ${previousId} and ${actual}`,
        );
      }
      const previousToken = bindings.tokensById.get(actual);
      if (previousToken !== undefined && previousToken !== expected) {
        throw new Error(
          `Replay mismatch at ${path}: tokens ${previousToken} and ${expected} both bind to ${actual}`,
        );
      }
      bindings.idsByToken.set(expected, actual);
      bindings.tokensById.set(actual, expected);
      return;
    }
  }

  // The recorder writes every timestamp as <time>: any ISO instant matches it.
  if (expected === "<time>") {
    if (typeof actual === "string" && /^\d{4}-\d\d-\d\dT/.test(actual)) return;
    mismatch(path, expected, actual);
  }

  if (Array.isArray(expected)) {
    if (!Array.isArray(actual)) mismatch(path, expected, actual);
    if (expected.length !== actual.length)
      mismatch(`${path}.length`, expected.length, actual.length);
    expected.forEach((item, index) => {
      matchRecorded(item, actual[index], bindings, `${path}[${index}]`);
    });
    return;
  }

  if (expected !== null && typeof expected === "object") {
    if (actual === null || typeof actual !== "object" || Array.isArray(actual)) {
      mismatch(path, expected, actual);
    }
    const expectedObject = expected as Record<string, unknown>;
    const actualObject = actual as Record<string, unknown>;
    const expectedKeys = Object.keys(expectedObject);
    const actualKeys = Object.keys(actualObject);
    if (expectedKeys.length !== actualKeys.length)
      mismatch(`${path} keys`, expectedKeys, actualKeys);
    for (const key of expectedKeys) {
      if (!Object.hasOwn(actualObject, key))
        mismatch(`${path}.${key}`, expectedObject[key], undefined);
      matchRecorded(expectedObject[key], actualObject[key], bindings, `${path}.${key}`);
    }
    return;
  }

  if (expected !== actual) mismatch(path, expected, actual);
}

function mismatch(path: string, expected: unknown, actual: unknown): never {
  throw new Error(
    `Replay mismatch at ${path}: expected ${JSON.stringify(expected)}, received ${JSON.stringify(actual)}`,
  );
}

import { readFileSync } from "node:fs";

type MaskKind = "decisions" | "proposals";

const uuidPattern = /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i;

function seedIdsIn(value: unknown, ids = new Set<string>()): Set<string> {
  if (typeof value === "string") {
    if (uuidPattern.test(value)) {
      ids.add(value);
    }
  } else if (Array.isArray(value)) {
    value.forEach((item) => {
      seedIdsIn(item, ids);
    });
  } else if (value !== null && typeof value === "object") {
    Object.values(value).forEach((item) => {
      seedIdsIn(item, ids);
    });
  }
  return ids;
}

const seedIds = seedIdsIn(
  JSON.parse(readFileSync(new URL("../../seeds/base.json", import.meta.url), "utf8")),
);

export function isGeneratedUuid(value: string): boolean {
  return uuidPattern.test(value) && !seedIds.has(value);
}

export function mask(
  value: unknown,
  kind: MaskKind,
  ids = new Map<string, string>(),
  field?: string,
): unknown {
  if (Array.isArray(value)) return value.map((item) => mask(item, kind, ids));
  if (value !== null && typeof value === "object")
    return Object.fromEntries(
      Object.entries(value).map(([key, item]) => [key, mask(item, kind, ids, key)]),
    );
  if (typeof value !== "string") return value;

  // DEC-0024: generated values are uuids and the numbers of lists, batches, runs and requests;
  // nothing else is masked (a rule code such as R12 is data).
  const isUuid = uuidPattern.test(value);
  const isRequestNumber = field === "number" && /^\d+$/.test(value);
  const isMaskableId = isUuid || field === "number";
  if (isMaskableId && !seedIds.has(value)) {
    const key = isRequestNumber ? `request-number:${value}` : value;
    let token = ids.get(key);
    if (token === undefined) {
      const prefix = value.startsWith("B-")
        ? "B"
        : value.startsWith("T-")
          ? "T"
          : value.startsWith("L-")
            ? "L"
            : isRequestNumber
              ? "R"
              : value.startsWith("IT")
                ? "IT"
                : value.startsWith("E")
                  ? "E"
                  : kind === "decisions" && value.startsWith("C-")
                    ? "C"
                    : kind === "decisions" && value.startsWith("HX-")
                      ? "HX"
                      : kind === "decisions" && value.startsWith("H-")
                        ? "H"
                        : value.startsWith("D")
                          ? "D"
                          : value.startsWith("R")
                            ? "R"
                            : "U";
      const count = [...ids.values()].filter((entry) => entry.startsWith(`<${prefix}`)).length + 1;
      token = `<${prefix}${count}>`;
      ids.set(key, token);
    }
    return token;
  }
  return /^\d{4}-\d\d-\d\dT/.test(value) ? "<time>" : value;
}

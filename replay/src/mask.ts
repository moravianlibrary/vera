type MaskKind = "decisions" | "proposals";

const idPatterns: Record<MaskKind, RegExp> = {
  decisions:
    /^(?:B-[\w-]+|T-\d+|L-20\d{2}-\d{3}|D\d+|R\d+|IT-[\da-f-]+|E(?:\d+|-[\da-f-]+)|C-[\da-f-]{36}|HX-[\da-f-]{36}|H-[\da-f-]{36}|[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12})$/i,
  proposals:
    /^(?:B-[\w-]+|T-\d+|L-20\d{2}-\d{3}|D(?:\d+|-[\da-f-]{36})|R(?:\d+|-[\da-f-]{36})|IT(?:\d+|-[\da-f-]{36})|E-[\da-f-]{36}|[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12})$/i,
};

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

  const isUuid = /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(value);
  const isRequestNumber = field === "number" && /^\d+$/.test(value);
  if (isUuid || isRequestNumber || idPatterns[kind].test(value)) {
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

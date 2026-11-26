import { describe, expect, it } from "bun:test";
import { matchRecorded, tokenBindings } from "./matching";

describe("matchRecorded", () => {
  it("matches swapped generated ids by binding tokens instead of numbering order", () => {
    const bindings = tokenBindings();
    matchRecorded(
      { correlationId: "<U1>", id: "<U2>" },
      {
        id: "019efdef-9f00-7000-8000-000000000001",
        correlationId: "019efdef-9f00-7000-8000-000000000002",
      },
      bindings,
    );
  });

  it("rejects one token bound to two different ids", () => {
    const bindings = tokenBindings();
    matchRecorded("<U1>", "019efdef-9f00-7000-8000-000000000001", bindings);

    expect(() =>
      matchRecorded("<U1>", "019efdef-9f00-7000-8000-000000000002", bindings, "$.id"),
    ).toThrow(
      "Replay mismatch at $.id: token <U1> bound to both 019efdef-9f00-7000-8000-000000000001 and 019efdef-9f00-7000-8000-000000000002",
    );
  });

  it("rejects two tokens bound to the same id", () => {
    const bindings = tokenBindings();
    const id = "019efdef-9f00-7000-8000-000000000001";
    matchRecorded("<U1>", id, bindings);

    expect(() => matchRecorded("<U2>", id, bindings, "$.id")).toThrow(
      `Replay mismatch at $.id: tokens <U1> and <U2> both bind to ${id}`,
    );
  });

  it("compares seed UUIDs literally", () => {
    const seedId = "00000005-0000-7000-8000-000000000022";
    expect(() =>
      matchRecorded(seedId, "019efdef-9f00-7000-8000-000000000001", tokenBindings()),
    ).toThrow(
      `Replay mismatch at $: expected "${seedId}", received "019efdef-9f00-7000-8000-000000000001"`,
    );
  });
});

describe("matchRecorded timestamps", () => {
  it("accepts any instant where the recording has <time>", () => {
    expect(() =>
      matchRecorded({ at: "<time>" }, { at: "2026-06-25T08:40:00.000Z" }, tokenBindings()),
    ).not.toThrow();
  });

  it("refuses a non-instant where the recording has <time>", () => {
    expect(() => matchRecorded({ at: "<time>" }, { at: "soon" }, tokenBindings())).toThrow();
  });
});

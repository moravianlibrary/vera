import { describe, expect, it } from "bun:test";
import { newId } from "./ids";

describe("newId", () => {
  it("makes a version 7 uuid with the RFC variant", () => {
    const id = newId();
    expect(id).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
    expect(id).toHaveLength(36);
  });

  it("increases within one millisecond", () => {
    const ids = Array.from({ length: 10_001 }, () => newId(1_800_000_000_000));
    for (let index = 1; index < ids.length; index++) expect(ids[index] > ids[index - 1]).toBe(true);
  });
});

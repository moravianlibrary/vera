// A category's effective share is the product of the shares down its path, and nothing when a
// share on the way is missing.

import { effectiveShareOf, siblingSetOf } from "@vera/domain/mixes";
import { describe, expect, it } from "vitest";
import { categories } from "@/mocks/fixtures/categories";

describe("effectiveShareOf", () => {
  const shares = {
    "00000005-0000-7000-8000-000000000002": 45,
    "00000005-0000-7000-8000-000000000021": 30,
    "00000005-0000-7000-8000-000000000022": 50,
  };

  it("multiplies the shares from the top down", () => {
    expect(
      effectiveShareOf(categories, shares, "00000005-0000-7000-8000-000000000021"),
    ).toBeCloseTo(13.5);
    expect(effectiveShareOf(categories, shares, "00000005-0000-7000-8000-000000000002")).toBe(45);
  });

  it("is null where the category or one above it has no share", () => {
    expect(effectiveShareOf(categories, shares, "00000005-0000-7000-8000-000000000023")).toBeNull();
    expect(effectiveShareOf(categories, shares, "00000005-0000-7000-8000-000000000011")).toBeNull();
    expect(effectiveShareOf(categories, shares, "00000005-0000-7000-8000-000000000099")).toBeNull();
  });
});

describe("siblingSetOf", () => {
  it("flags what the children leave unallocated, and those with no share", () => {
    expect(
      siblingSetOf(
        categories,
        { "00000005-0000-7000-8000-000000000021": 55, "00000005-0000-7000-8000-000000000022": 35 },
        "00000005-0000-7000-8000-000000000002",
      ),
    ).toEqual({
      unallocated: 10,
      noShareIds: ["00000005-0000-7000-8000-000000000023"],
    });
  });

  it("reads the top level for no parent, and nothing for a leaf", () => {
    expect(
      siblingSetOf(
        categories,
        {
          "00000005-0000-7000-8000-000000000001": 35,
          "00000005-0000-7000-8000-000000000002": 45,
          "00000005-0000-7000-8000-000000000003": 15,
          "00000005-0000-7000-8000-000000000004": 5,
        },
        null,
      ),
    ).toEqual({
      unallocated: 0,
      noShareIds: [],
    });
    expect(siblingSetOf(categories, {}, "00000005-0000-7000-8000-000000000004")).toEqual({
      unallocated: 0,
      noShareIds: [],
    });
  });
});

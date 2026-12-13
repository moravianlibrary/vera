import { describe, expect, it } from "vitest";
import { hasViewFilters } from "@/lib/view-definition";

describe("hasViewFilters", () => {
  it("recognizes searches, selected values and ranges", () => {
    expect(hasViewFilters({ search: "   ", states: [], pages: {} })).toBe(false);
    expect(hasViewFilters({ search: "catalog", states: [], pages: {} })).toBe(true);
    expect(hasViewFilters({ search: "", states: ["open"], pages: {} })).toBe(true);
    expect(hasViewFilters({ search: "", states: [], pages: { from: 100 } })).toBe(true);
  });
});

// The category tree: custody reaches down from where it was granted, by the grant nearest the
// root, and the gaps nobody holds are reported at their highest point; a search keeps what is
// above a match; a scope holds its own subtree; a category moves only where its documents stay
// on leaves, and siblings differ by name.

import type { CustodyHolders } from "@vera/domain/categories";
import {
  custodyReachOf,
  isNameTaken,
  isOutsideScope,
  placesFor,
  scopeOfCategory,
  searchedCategoriesOf,
  unheldCategoriesOf,
} from "@vera/domain/categories";
import { describe, expect, it } from "vitest";
import { categories } from "@/mocks/fixtures/categories";

const holders: CustodyHolders = {
  groups: [
    {
      id: "00000003-0000-7000-8000-000000000001",
      name: "Periodicals Curators",
      categoryIds: ["00000005-0000-7000-8000-000000000002"],
      memberIds: ["00000001-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000008"],
    },
  ],
  members: {
    "00000005-0000-7000-8000-000000000021": [
      "00000001-0000-7000-8000-000000000001",
      "00000001-0000-7000-8000-000000000003",
    ],
    "00000005-0000-7000-8000-000000000011": ["00000001-0000-7000-8000-000000000004"],
  },
};

describe("custodyReachOf", () => {
  it("names each person once, by the grant nearest the root", () => {
    expect(custodyReachOf(categories, holders, "00000005-0000-7000-8000-000000000021")).toEqual([
      {
        userId: "00000001-0000-7000-8000-000000000001",
        groupId: "00000003-0000-7000-8000-000000000001",
        categoryId: "00000005-0000-7000-8000-000000000002",
      },
      {
        userId: "00000001-0000-7000-8000-000000000008",
        groupId: "00000003-0000-7000-8000-000000000001",
        categoryId: "00000005-0000-7000-8000-000000000002",
      },
      {
        userId: "00000001-0000-7000-8000-000000000003",
        groupId: null,
        categoryId: "00000005-0000-7000-8000-000000000021",
      },
    ]);
  });

  it("reaches nobody where nothing is granted on the way down", () => {
    expect(custodyReachOf(categories, holders, "00000005-0000-7000-8000-000000000003")).toEqual([]);
  });
});

describe("unheldCategoriesOf", () => {
  it("reports an unheld top level whole, and a branch held below at its gaps", () => {
    expect(unheldCategoriesOf(categories, holders).map(({ id }) => id)).toEqual([
      "00000005-0000-7000-8000-000000000012",
      "00000005-0000-7000-8000-000000000003",
      "00000005-0000-7000-8000-000000000004",
    ]);
  });
});

describe("searchedCategoriesOf", () => {
  it("keeps the matches and every category above them", () => {
    expect([...(searchedCategoriesOf(categories, " regional") ?? [])]).toEqual([
      "00000005-0000-7000-8000-000000000002",
      "00000005-0000-7000-8000-000000000021",
    ]);
    expect(searchedCategoriesOf(categories, "  ")).toBeNull();
    expect(searchedCategoriesOf(categories, "nothing")?.size).toBe(0);
  });
});

describe("isOutsideScope", () => {
  it("puts the root and everything outside a scope out of it, the scope itself in", () => {
    expect(isOutsideScope(categories, "00000005-0000-7000-8000-000000000002", null)).toBe(true);
    expect(
      isOutsideScope(
        categories,
        "00000005-0000-7000-8000-000000000002",
        "00000005-0000-7000-8000-000000000001",
      ),
    ).toBe(true);
    expect(
      isOutsideScope(
        categories,
        "00000005-0000-7000-8000-000000000002",
        "00000005-0000-7000-8000-000000000002",
      ),
    ).toBe(false);
    expect(
      isOutsideScope(
        categories,
        "00000005-0000-7000-8000-000000000002",
        "00000005-0000-7000-8000-000000000021",
      ),
    ).toBe(false);
    expect(isOutsideScope(categories, null, null)).toBe(false);
  });
});

describe("placesFor", () => {
  it("offers the top level and every category but its own subtree and a leaf holding documents", () => {
    const holdsDocuments = (id: string) => id === "00000005-0000-7000-8000-000000000021";

    expect(placesFor(categories, "00000005-0000-7000-8000-000000000002", holdsDocuments)).toEqual([
      null,
      "00000005-0000-7000-8000-000000000001",
      "00000005-0000-7000-8000-000000000011",
      "00000005-0000-7000-8000-000000000012",
      "00000005-0000-7000-8000-000000000003",
      "00000005-0000-7000-8000-000000000031",
      "00000005-0000-7000-8000-000000000032",
      "00000005-0000-7000-8000-000000000004",
    ]);
  });
});

describe("isNameTaken", () => {
  it("tells siblings apart by name, whatever the case, but not the category itself", () => {
    expect(
      isNameTaken(categories, "00000005-0000-7000-8000-000000000002", " regional ", null),
    ).toBe(true);
    expect(
      isNameTaken(
        categories,
        "00000005-0000-7000-8000-000000000002",
        "Regional",
        "00000005-0000-7000-8000-000000000021",
      ),
    ).toBe(false);
    expect(isNameTaken(categories, "00000005-0000-7000-8000-000000000001", "Regional", null)).toBe(
      false,
    );
  });
});

describe("scopeOfCategory", () => {
  it("reads a category with every one above it, and the root as no category", () => {
    expect(scopeOfCategory(categories, "00000005-0000-7000-8000-000000000021")).toEqual({
      kind: "category",
      categoryPathIds: [
        "00000005-0000-7000-8000-000000000002",
        "00000005-0000-7000-8000-000000000021",
      ],
    });
    expect(scopeOfCategory(categories, null)).toEqual({ kind: "unscoped" });
  });
});

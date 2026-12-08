// User management' state and links: which record the URL selects, what the search and Show leave
// in the columns, and what a selected record lights up and draws, over the mock's index.

import { describe, expect, it } from "vitest";
import { linksOf } from "@/features/access/access-links";
import { filteredIndex, selectionOf, showFacetsOf } from "@/features/access/access-view";
import { accessIndex } from "@/mocks/access";

const index = accessIndex();

describe("selectionOf", () => {
  it("takes the record the URL names, and the first user otherwise", () => {
    expect(selectionOf(new URLSearchParams("r=curator"), index)).toEqual({
      kind: "roles",
      id: "curator",
    });
    expect(selectionOf(new URLSearchParams("g=nowhere"), index)).toEqual({
      kind: "users",
      id: "00000001-0000-7000-8000-000000000001",
    });
  });
});

describe("filteredIndex", () => {
  it("narrows every column by the search, and users by Show", () => {
    const shown = filteredIndex(index, { search: "period", show: undefined });

    expect(shown.groups.map(({ id }) => id)).toEqual(["00000003-0000-7000-8000-000000000001"]);
    expect(shown.custodies.map(({ id }) => id)).toEqual(["00000004-0000-7000-8000-000000000001"]);
    expect(filteredIndex(index, { show: ["none"] }).users.map(({ id }) => id)).toEqual([
      "00000001-0000-7000-8000-000000000010",
    ]);
    expect(filteredIndex(index, { show: ["agent"] }).users.map(({ id }) => id)).toEqual([
      "00000002-0000-7000-8000-000000000001",
      "00000002-0000-7000-8000-000000000002",
      "00000002-0000-7000-8000-000000000003",
    ]);
  });

  it("counts what each Show would find", () => {
    expect(showFacetsOf(index, {}).show).toEqual([
      { value: "person", count: 10 },
      { value: "agent", count: 3 },
      { value: "none", count: 1 },
    ]);
  });
});

describe("linksOf", () => {
  it("draws a person's roles from the left, dashed when only mapped, and their groups to the right", () => {
    const { tags, lines } = linksOf(index, {
      kind: "users",
      id: "00000001-0000-7000-8000-000000000003",
    });

    expect(tags.get("roles:admin")).toEqual({ text: "by hand", isDirect: true });
    expect(tags.get("roles:staff")).toEqual({ text: "mapped", isDirect: false });
    expect(lines).toContainEqual({
      from: "roles:staff",
      to: "users:00000001-0000-7000-8000-000000000003",
      isDashed: true,
    });
    expect(lines).toContainEqual({
      from: "users:00000001-0000-7000-8000-000000000003",
      to: "custodies:00000004-0000-7000-8000-000000000000",
      isDashed: false,
    });
  });

  it("names how each member reaches a custody, dashing the way through a group", () => {
    const { tags, lines } = linksOf(index, {
      kind: "custodies",
      id: "00000004-0000-7000-8000-000000000001",
    });

    expect(tags.get("users:00000001-0000-7000-8000-000000000008")?.text).toBe("member");
    expect(tags.get("users:00000001-0000-7000-8000-000000000001")?.text).toBe(
      "via Periodicals Curators",
    );
    expect(tags.get("groups:00000003-0000-7000-8000-000000000001")?.text).toBe("member of it");
    expect(lines).toContainEqual({
      from: "users:00000001-0000-7000-8000-000000000001",
      to: "groups:00000003-0000-7000-8000-000000000001",
      isDashed: true,
    });
  });
});

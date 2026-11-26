import type { AccessIndex } from "@vera/contract/access";
import { describe, expect, it } from "vitest";
import {
  categorySourcesOf,
  proposalSourcesOf,
  uniquePeople,
} from "@/features/access/access-resources";

const index = {
  categories: [
    { id: "root", name: "Root", parentId: null },
    { id: "child", name: "Child", parentId: "root" },
  ],
  categoryMemberships: [{ categoryId: "root", userIds: ["00000001-0000-7000-8000-000000000001"] }],
  groups: [
    {
      id: "00000003-0000-7000-8000-000000000001",
      name: "Team",
      memberIds: ["00000001-0000-7000-8000-000000000001", "00000001-0000-7000-8000-000000000002"],
      categoryIds: ["root"],
    },
  ],
  custodies: [
    {
      id: "set",
      memberIds: ["00000001-0000-7000-8000-000000000001"],
      groupIds: ["00000003-0000-7000-8000-000000000001"],
    },
  ],
} as AccessIndex;

describe("resource access provenance", () => {
  it("keeps direct and group assignments inherited from an ancestor", () => {
    expect(categorySourcesOf(index, "child")).toEqual([
      { userId: "00000001-0000-7000-8000-000000000001", viaGroupId: null, grantedOnId: "root" },
      {
        userId: "00000001-0000-7000-8000-000000000001",
        viaGroupId: "00000003-0000-7000-8000-000000000001",
        grantedOnId: "root",
      },
      {
        userId: "00000001-0000-7000-8000-000000000002",
        viaGroupId: "00000003-0000-7000-8000-000000000001",
        grantedOnId: "root",
      },
    ]);
  });

  it("keeps every set membership source while counting people once", () => {
    const sources = proposalSourcesOf(index, {
      id: "proposal",
      title: "Proposal",
      custodyIds: ["set"],
    });
    expect(sources).toEqual([
      { userId: "00000001-0000-7000-8000-000000000001", viaGroupId: null, custodyId: "set" },
      {
        userId: "00000001-0000-7000-8000-000000000001",
        viaGroupId: "00000003-0000-7000-8000-000000000001",
        custodyId: "set",
      },
      {
        userId: "00000001-0000-7000-8000-000000000002",
        viaGroupId: "00000003-0000-7000-8000-000000000001",
        custodyId: "set",
      },
    ]);
    expect(uniquePeople(sources)).toEqual([
      "00000001-0000-7000-8000-000000000001",
      "00000001-0000-7000-8000-000000000002",
    ]);
  });
});

// Categories end to end against the mock server over HTTP: who may read the tree, what custody
// reaches and from where, and the selected mix over the tree, the Primary one by default; then
// changing the tree, inside custody: creating, moving, deleting, refining a leaf that holds
// documents, and writing a category's custody set. The changes stay in the mock's state, so each
// test changes its own categories.

import type { CategoryIndex } from "@vera/contract/categories";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import {
  createCategory,
  deleteCategory,
  getCategoryImpact,
  getCategoryIndex,
  refineCategory,
  saveCategory,
  saveCategoryCustody,
} from "@/api/categories";
import { ApiError } from "@/api/http";
import { listCategories } from "@/api/reference";
import { getSession } from "@/api/session";
import type { MockUserProfile } from "@/config/env";
import { i18n } from "@/i18n";
import { database } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function signInAs(profile: MockUserProfile): void {
  server.use(...createHandlers(profile));
}

async function statusOf(call: Promise<unknown>): Promise<number | null> {
  try {
    await call;
    return null;
  } catch (error) {
    return error instanceof ApiError ? error.status : null;
  }
}

function nodeOf(index: CategoryIndex, categoryId: string) {
  const node = index.nodes.find((candidate) => candidate.categoryId === categoryId);
  if (node === undefined) {
    throw new Error(`No category ${categoryId}`);
  }

  return node;
}

function mixNodeOf(index: CategoryIndex, categoryId: string) {
  const node = index.mix?.nodes.find((candidate) => candidate.categoryId === categoryId);
  if (node === undefined) {
    throw new Error(`No mix for ${categoryId}`);
  }

  return node;
}

describe("getCategoryIndex", () => {
  it("is refused to someone without category.read", async () => {
    signInAs("reader");

    expect(await statusOf(getCategoryIndex())).toBe(403);
    signInAs("staff");
    expect(await statusOf(getCategoryIndex())).toBe(403);
  });

  it("PLAN-house-mix: gives the tree and custody without a mix to someone without mix.read", async () => {
    signInAs("curator");

    const index = await getCategoryIndex();

    expect(index.mix).toBeNull();
    expect(index.nodes).toHaveLength(11);
  });

  it("totals a branch from its leaves", async () => {
    signInAs("digitization");

    const index = await getCategoryIndex();
    const branch = nodeOf(index, "00000005-0000-7000-8000-000000000002");
    const leaves = [
      "00000005-0000-7000-8000-000000000021",
      "00000005-0000-7000-8000-000000000022",
      "00000005-0000-7000-8000-000000000023",
    ].map((id) => nodeOf(index, id));

    expect(branch.documentCount).toBe(leaves.reduce((sum, leaf) => sum + leaf.documentCount, 0));
    expect(branch.pages).toBe(leaves.reduce((sum, leaf) => sum + leaf.pages, 0));
    expect(index.totals.documentCount).toBeGreaterThan(branch.documentCount);
  });

  it("names who custody reaches, from the group or directly, and where it was granted", async () => {
    signInAs("digitization");

    const index = await getCategoryIndex();

    expect(nodeOf(index, "00000005-0000-7000-8000-000000000002").grants).toEqual([
      { kind: "group", id: "00000003-0000-7000-8000-000000000001", name: "Periodicals Curators" },
    ]);
    expect(nodeOf(index, "00000005-0000-7000-8000-000000000021").grants).toEqual([]);
    expect(
      nodeOf(index, "00000005-0000-7000-8000-000000000021").reach.map((reach) => [
        reach.userId,
        reach.grantedOn.id,
      ]),
    ).toEqual([
      ["00000001-0000-7000-8000-000000000001", "00000005-0000-7000-8000-000000000002"],
      ["00000001-0000-7000-8000-000000000008", "00000005-0000-7000-8000-000000000002"],
    ]);
    expect(nodeOf(index, "00000005-0000-7000-8000-000000000004").reach).toEqual([
      expect.objectContaining({
        userId: "00000001-0000-7000-8000-000000000008",
        group: null,
        grantedOn: { id: "00000005-0000-7000-8000-000000000004", name: "Maps" },
      }),
    ]);
    expect(index.unheldIds).toEqual([
      "00000005-0000-7000-8000-000000000001",
      "00000005-0000-7000-8000-000000000003",
    ]);
  });

  it("reads the Primary mix, of the whole", async () => {
    signInAs("digitization");

    const index = await getCategoryIndex();

    expect(index.mix?.intention.id).toBe("00000007-0000-7000-8000-000000000004");
    expect(index.mix?.mixId).toBe("00000009-0000-7000-8000-000000000001");
    expect(mixNodeOf(index, "00000005-0000-7000-8000-000000000002")).toMatchObject({
      share: 45,
      ofWhole: 45,
    });
    expect(mixNodeOf(index, "00000005-0000-7000-8000-000000000021").ofWhole).toBeCloseTo(13.5);
  });

  it("shows a mix definition without inventing actual output", async () => {
    signInAs("digitization");

    const index = await getCategoryIndex();
    const tops = [
      "00000005-0000-7000-8000-000000000001",
      "00000005-0000-7000-8000-000000000002",
      "00000005-0000-7000-8000-000000000003",
      "00000005-0000-7000-8000-000000000004",
    ].map((id) => mixNodeOf(index, id).actual ?? 0);

    expect(index.mix?.outputPages).toBe(0);
    expect(tops.reduce((sum, actual) => sum + actual, 0)).toBe(0);
  });
});

describe("the session's custody", () => {
  it("includes what is granted to the person directly", async () => {
    signInAs("curator");

    expect((await getSession()).custodyCategoryIds.toSorted()).toEqual([
      "00000005-0000-7000-8000-000000000002",
      "00000005-0000-7000-8000-000000000004",
    ]);
  });
});

// The mock database starts from the same fixtures in every file, so a test reads what it changed.
const sharesOf = (distributionId: string) =>
  database.distributions.find((distribution) => distribution.id === distributionId)?.shares ?? {};

describe("changing the tree", () => {
  it("reads the Czech name and round-trips both names", async () => {
    signInAs("admin");
    await i18n.changeLanguage("cs");
    try {
      const categories = await listCategories();
      expect(
        categories.find(({ id }) => id === "00000005-0000-7000-8000-000000000001"),
      ).toMatchObject({
        name: "Monografie",
        names: { en: "Monographs", cs: "Monografie" },
      });
      const created = await createCategory({
        names: { en: "Test category", cs: "Zkušební kategorie" },
        parentId: null,
      });
      expect(created).toMatchObject({
        name: "Zkušební kategorie",
        names: { en: "Test category", cs: "Zkušební kategorie" },
      });
    } finally {
      await i18n.changeLanguage("en");
    }
  });

  it("keeps sibling uniqueness within each language", async () => {
    signInAs("admin");
    const translated = await createCategory({
      names: { cs: "Regional" },
      parentId: "00000005-0000-7000-8000-000000000002",
    });
    expect(translated.names).toEqual({ cs: "Regional" });
    expect(
      await statusOf(
        createCategory({
          names: { cs: "Regionální" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
      ),
    ).toBe(409);
  });

  it("lets a curator add a category inside their custody only, with no share anywhere", async () => {
    signInAs("curator");

    const created = await createCategory({
      names: { en: " Moravian " },
      parentId: "00000005-0000-7000-8000-000000000002",
    });

    expect(created).toMatchObject({
      names: { en: "Moravian" },
      parentId: "00000005-0000-7000-8000-000000000002",
    });
    expect(sharesOf("00000009-0000-7000-8000-000000000001")[created.id]).toBeUndefined();
    expect(
      await statusOf(
        createCategory({
          names: { en: "Atlases" },
          parentId: "00000005-0000-7000-8000-000000000001",
        }),
      ),
    ).toBe(403);
    expect(await statusOf(createCategory({ names: { en: "Atlases" }, parentId: null }))).toBe(403);
  });

  it("refuses a name a sibling has, and a child under a leaf that holds documents", async () => {
    signInAs("admin");

    expect(
      await statusOf(
        createCategory({
          names: { en: "regional" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
      ),
    ).toBe(409);
    expect(
      await statusOf(
        createCategory({ names: { en: "Brno" }, parentId: "00000005-0000-7000-8000-000000000021" }),
      ),
    ).toBe(409);
  });

  it("moves a category with its share left unallocated where it was", async () => {
    signInAs("admin");

    const periodicals = database.distributions.find(
      (mix) => mix.id === "00000009-0000-7000-8000-000000000002",
    );
    const house = database.distributions.find(
      (mix) => mix.id === "00000009-0000-7000-8000-000000000001",
    );
    if (periodicals === undefined || house === undefined) throw new Error("Missing fixture mix");
    const previousPeriodicals = periodicals;
    database.distributions = database.distributions.map((mix) =>
      mix.id === "00000009-0000-7000-8000-000000000002"
        ? {
            ...mix,
            archivedAt: "2026-11-09T00:00:00Z",
            shares: { ...mix.shares, "00000005-0000-7000-8000-000000000023": 10 },
          }
        : mix,
    );

    await saveCategory("00000005-0000-7000-8000-000000000023", {
      names: { en: "Specialist press" },
      parentId: "00000005-0000-7000-8000-000000000001",
    });
    const index = await getCategoryIndex();

    expect(sharesOf("00000009-0000-7000-8000-000000000001").c23).toBeUndefined();
    expect(
      database.distributions.find((mix) => mix.id === "00000009-0000-7000-8000-000000000001"),
    ).toMatchObject({
      revision: house.revision + 1,
      revisions: [
        ...house.revisions,
        {
          revision: house.revision + 1,
          shares: expect.not.objectContaining({
            "00000005-0000-7000-8000-000000000023": expect.anything(),
          }),
          at: expect.any(String),
          label: null,
        },
      ],
    });
    expect(
      database.distributions.find((mix) => mix.id === "00000009-0000-7000-8000-000000000002"),
    ).toEqual({
      ...previousPeriodicals,
      archivedAt: "2026-11-09T00:00:00Z",
      shares: { ...previousPeriodicals.shares, "00000005-0000-7000-8000-000000000023": 10 },
    });
    database.distributions = database.distributions.map((mix) =>
      mix.id === "00000009-0000-7000-8000-000000000002" ? previousPeriodicals : mix,
    );
    expect(
      index.mix?.nodes.find((node) => node.categoryId === "00000005-0000-7000-8000-000000000002"),
    ).toMatchObject({
      unallocated: 20,
    });
    expect(
      index.mix?.nodes.find((node) => node.categoryId === "00000005-0000-7000-8000-000000000001")
        ?.noShareIds,
    ).toContain("00000005-0000-7000-8000-000000000023");
    expect(
      await statusOf(
        saveCategory("00000005-0000-7000-8000-000000000001", {
          names: { en: "Monographs" },
          parentId: "00000005-0000-7000-8000-000000000011",
        }),
      ),
    ).toBe(422);
  });

  it("renames a category without writing a mix revision", async () => {
    signInAs("admin");
    const category = database.categories.find(
      (candidate) => candidate.id === "00000005-0000-7000-8000-000000000023",
    );
    if (category === undefined) throw new Error("No Specialist press category");
    const before = database.distributions.map((mix) => ({
      id: mix.id,
      revision: mix.revision,
      revisions: mix.revisions,
    }));

    await saveCategory("00000005-0000-7000-8000-000000000023", {
      names: { en: "Specialist newspapers" },
      parentId: category.parentId,
    });

    expect(
      database.distributions.map(({ id, revision, revisions }) => ({ id, revision, revisions })),
    ).toEqual(before);
  });

  it("says which mixes give a share, naming only those the caller may read", async () => {
    signInAs("admin");
    const admin = await getCategoryImpact("00000005-0000-7000-8000-000000000022");
    signInAs("curator");
    const curator = await getCategoryImpact("00000005-0000-7000-8000-000000000022");

    expect(admin.shares.map((share) => [share.mix.name, share.share])).toEqual([
      ["House mix", 50],
      ["Periodicals push", 35],
    ]);
    expect(admin).toMatchObject({ documentCount: 6, otherMixCount: 0 });
    expect(curator).toMatchObject({ shares: [], otherMixCount: 2 });
  });

  it("deletes only an empty leaf, its custody going with it", async () => {
    signInAs("admin");
    const empty = await createCategory({ names: { en: "Posters" }, parentId: null });
    await saveCategoryCustody(empty.id, {
      groupIds: ["00000003-0000-7000-8000-000000000003"],
      userIds: [],
    });
    const house = database.distributions.find(
      (mix) => mix.id === "00000009-0000-7000-8000-000000000001",
    );
    const periodicals = database.distributions.find(
      (mix) => mix.id === "00000009-0000-7000-8000-000000000002",
    );
    if (house === undefined || periodicals === undefined) throw new Error("Missing fixture mix");
    database.distributions = database.distributions.map((mix) =>
      mix.id === "00000009-0000-7000-8000-000000000001"
        ? { ...mix, shares: { ...mix.shares, [empty.id]: 25 } }
        : mix.id === "00000009-0000-7000-8000-000000000002"
          ? {
              ...mix,
              archivedAt: "2026-11-09T00:00:00Z",
              shares: { ...mix.shares, [empty.id]: 75 },
            }
          : mix,
    );

    await deleteCategory(empty.id);

    expect(sharesOf("00000009-0000-7000-8000-000000000001")[empty.id]).toBeUndefined();
    expect(
      database.distributions.find((mix) => mix.id === "00000009-0000-7000-8000-000000000001")
        ?.revision,
    ).toBe(house.revision + 1);
    expect(
      database.distributions
        .find((mix) => mix.id === "00000009-0000-7000-8000-000000000001")
        ?.revisions.at(-1),
    ).toMatchObject({
      revision: house.revision + 1,
      shares: expect.not.objectContaining({ [empty.id]: expect.anything() }),
      at: expect.any(String),
      label: null,
    });
    expect(
      database.distributions.find((mix) => mix.id === "00000009-0000-7000-8000-000000000002"),
    ).toMatchObject({
      ...periodicals,
      archivedAt: "2026-11-09T00:00:00Z",
      shares: { ...periodicals.shares, [empty.id]: 75 },
    });
    database.distributions = database.distributions.map((mix) =>
      mix.id === "00000009-0000-7000-8000-000000000002" ? periodicals : mix,
    );
    expect(database.categories.some((category) => category.id === empty.id)).toBe(false);
    expect(
      database.groups.find((group) => group.id === "00000003-0000-7000-8000-000000000003")
        ?.categoryIds,
    ).toEqual([]);
    expect(await statusOf(deleteCategory("00000005-0000-7000-8000-000000000021"))).toBe(409); // holds documents
    expect(await statusOf(deleteCategory("00000005-0000-7000-8000-000000000003"))).toBe(409); // has children
  });

  it("writes custody whole, within the curator's own subtree, and the session follows", async () => {
    signInAs("curator");

    const node = await saveCategoryCustody("00000005-0000-7000-8000-000000000022", {
      groupIds: [],
      userIds: ["00000001-0000-7000-8000-000000000004"],
    });
    signInAs("staff");
    const session = await getSession();

    expect(node.grants).toEqual([
      { kind: "person", id: "00000001-0000-7000-8000-000000000004", name: expect.any(String) },
    ]);
    expect(session.custodyCategoryIds).toContain("00000005-0000-7000-8000-000000000022");
    signInAs("curator");
    expect(
      await statusOf(
        saveCategoryCustody("00000005-0000-7000-8000-000000000011", {
          groupIds: [],
          userIds: ["00000001-0000-7000-8000-000000000004"],
        }),
      ),
    ).toBe(403);
  });

  it("refines a leaf: a child takes every document and all of the leaf's share", async () => {
    signInAs("curator");
    const documentCount = database.iterations.filter(
      ({ categoryId }) => categoryId === "00000005-0000-7000-8000-000000000032",
    ).length;

    expect(
      await statusOf(
        refineCategory("00000005-0000-7000-8000-000000000032", { names: { en: "Brno" } }),
      ),
    ).toBe(403); // not theirs
    signInAs("admin");
    const child = await refineCategory("00000005-0000-7000-8000-000000000032", {
      names: { en: "Before 1800" },
    });

    expect(child.parentId).toBe("00000005-0000-7000-8000-000000000032");
    expect(database.iterations.filter(({ categoryId }) => categoryId === child.id)).toHaveLength(
      documentCount,
    );
    expect(sharesOf("00000009-0000-7000-8000-000000000001")[child.id]).toBe(100);
    expect(sharesOf("00000009-0000-7000-8000-000000000002")[child.id]).toBe(100);
    expect(
      await statusOf(
        refineCategory("00000005-0000-7000-8000-000000000003", { names: { en: "Any" } }),
      ),
    ).toBe(409); // not a leaf
  });
});

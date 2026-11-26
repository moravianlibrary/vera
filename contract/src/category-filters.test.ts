// Categories match their own facts, while the tree keeps ancestor paths for context.

import { describe, expect, it } from "bun:test";
import type { Category } from "@vera/domain/entities";
import type { CategoryIndex } from "./categories";
import {
  isSameCategoryQuery,
  parseCategorySearchParams,
  toCategorySearchParams,
} from "./categories";
import { categoryFacets, matchingCategoryIds, visibleCategoryIds } from "./category-filters";

const categories = [
  {
    id: "00000005-0000-7000-8000-000000000001",
    name: "Humanities",
    names: { en: "Humanities", cs: "Humanitní vědy" },
    parentId: null,
  },
  {
    id: "00000005-0000-7000-8000-000000000002",
    name: "Legal history",
    names: { en: "Legal history", cs: "Právní dějiny" },
    parentId: "00000005-0000-7000-8000-000000000001",
  },
  {
    id: "00000005-0000-7000-8000-000000000003",
    name: "Philosophy",
    names: { en: "Philosophy", cs: "Filozofie" },
    parentId: "00000005-0000-7000-8000-000000000001",
  },
] as const satisfies readonly Category[];

const index = {
  nodes: [
    {
      categoryId: "00000005-0000-7000-8000-000000000001",
      documentCount: 5,
      readyPages: 200,
      grants: [{ kind: "person", id: "00000001-0000-7000-8000-000000000001", name: "Alice" }],
      reach: [
        {
          userId: "00000001-0000-7000-8000-000000000001",
          grantedOn: { id: "00000005-0000-7000-8000-000000000001", name: "Humanities" },
        },
      ],
    },
    {
      categoryId: "00000005-0000-7000-8000-000000000002",
      documentCount: 3,
      readyPages: 120,
      grants: [],
      reach: [
        {
          userId: "00000001-0000-7000-8000-000000000001",
          grantedOn: { id: "00000005-0000-7000-8000-000000000001", name: "Humanities" },
        },
      ],
    },
    {
      categoryId: "00000005-0000-7000-8000-000000000003",
      documentCount: 2,
      readyPages: 0,
      grants: [],
      reach: [],
    },
  ],
  mix: {
    intention: { scopeCategoryId: null },
    nodes: [
      { categoryId: "00000005-0000-7000-8000-000000000001", share: 100, unallocated: 0 },
      { categoryId: "00000005-0000-7000-8000-000000000002", share: 70, unallocated: 30 },
      { categoryId: "00000005-0000-7000-8000-000000000003", share: null, unallocated: 0 },
    ],
  },
} as unknown as CategoryIndex;

describe("category filters", () => {
  it("matches category facts and keeps only ancestors as tree context", () => {
    const matches = matchingCategoryIds(categories, index, {
      search: "00000005-0000-7000-8000-000000000002",
      kinds: ["Leaf"],
      custodies: ["Inherited"],
      attentions: ["Unallocated"],
      documents: { from: 3 },
    });

    expect([...matches]).toEqual(["00000005-0000-7000-8000-000000000002"]);
    expect([...visibleCategoryIds(categories, matches)]).toEqual([
      "00000005-0000-7000-8000-000000000001",
      "00000005-0000-7000-8000-000000000002",
    ]);
    expect([...matchingCategoryIds(categories, index, { custodies: ["Unheld"] })]).toEqual([
      "00000005-0000-7000-8000-000000000003",
    ]);
    expect([...matchingCategoryIds(categories, index, { attentions: ["NoShare"] })]).toEqual([
      "00000005-0000-7000-8000-000000000003",
    ]);
  });

  it("counts each facet value against the other fields", () => {
    const facets = categoryFacets(categories, index, {
      kinds: ["Branch"],
      custodies: ["Unheld"],
    });

    expect(facets.kinds).toEqual([
      { value: "Branch", count: 0 },
      { value: "Leaf", count: 1 },
    ]);
    expect(facets.custodies).toEqual([
      { value: "Unheld", count: 0 },
      { value: "Direct", count: 1 },
      { value: "Inherited", count: 0 },
    ]);
  });

  it("searches Czech category names while the interface is in English", () => {
    expect([...matchingCategoryIds(categories, index, { search: "právní" })]).toEqual([
      "00000005-0000-7000-8000-000000000002",
    ]);
  });

  it("does not infer mix attention without permission to read the mix", () => {
    const withoutMix = { ...index, mix: null };

    expect(categoryFacets(categories, withoutMix, {}).attentions).toEqual([]);
    expect(matchingCategoryIds(categories, withoutMix, { attentions: ["NoShare"] }).size).toBe(0);
  });

  it("does not call categories outside a scoped mix missing shares", () => {
    const mix = index.mix;
    if (mix === null) throw new Error("The fixture needs a mix");
    const scoped = {
      ...index,
      mix: {
        ...mix,
        intention: { ...mix.intention, scopeCategoryId: "00000005-0000-7000-8000-000000000002" },
      },
    };

    expect(matchingCategoryIds(categories, scoped, { attentions: ["NoShare"] }).size).toBe(0);
  });

  it("round-trips filters in the URL and compares them without value order", () => {
    const query = {
      search: "legal",
      mixId: "00000007-0000-7000-8000-000000000008",
      kinds: ["Leaf", "Branch"] as const,
      attentions: ["NoShare", "Unallocated"] as const,
      readyPages: { from: 100 },
    };
    expect(parseCategorySearchParams(toCategorySearchParams(query))).toEqual(query);
    expect(
      isSameCategoryQuery(query, {
        ...query,
        kinds: ["Branch", "Leaf"],
        attentions: ["Unallocated", "NoShare"],
      }),
    ).toBe(true);
  });
});

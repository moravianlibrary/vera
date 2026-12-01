import { mkdirSync, writeFileSync } from "node:fs";
import type { GenerateInput } from "@vera/domain/plugin-api/list-generator";
import { generate } from "@/mocks/list-generator";

const iteration = (id: string, categoryId: string, priority = "Normal") =>
  ({ id, categoryId, priority }) as GenerateInput["pool"][number]["iteration"];
const base: GenerateInput = {
  intention: { id: "I1", name: "Case intention" },
  hasMix: true,
  leaves: [
    {
      id: "00000005-0000-7000-8000-000000000001",
      name: "North",
      parentId: "top",
      topCategoryId: "top",
      share: 50,
      nodeId: null,
    },
    {
      id: "00000005-0000-7000-8000-000000000002",
      name: "South",
      parentId: "top",
      topCategoryId: "top",
      share: 50,
      nodeId: null,
    },
  ],
  nodes: [],
  pool: [],
  members: [],
  pages: 100,
  topCategoryIds: [],
  allocation: null,
};
const item = (id: string, categoryId: string, pages: number, priority = "Normal") => ({
  iteration: iteration(id, categoryId, priority),
  pages,
  askedAt: "2026-05-11T08:00:00.000Z",
});
const cases: Array<{
  name: string;
  input: GenerateInput;
  configuration: Record<string, string>;
  isAdvisor: boolean;
}> = [
  {
    name: "no-mix-closest",
    input: {
      ...base,
      hasMix: false,
      pool: [
        item("a", "00000005-0000-7000-8000-000000000001", 40),
        item("b", "00000005-0000-7000-8000-000000000002", 30),
      ],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "mix-filled",
    input: {
      ...base,
      pool: [
        item("a", "00000005-0000-7000-8000-000000000001", 50),
        item("b", "00000005-0000-7000-8000-000000000002", 50),
      ],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "short-leaf-rerespread",
    input: {
      ...base,
      leaves: [
        ...base.leaves,
        {
          id: "00000005-0000-7000-8000-000000000003",
          name: "East",
          parentId: "top",
          topCategoryId: "top",
          share: 0,
          nodeId: null,
        },
      ],
      pool: [
        item("a", "00000005-0000-7000-8000-000000000001", 20),
        item("b", "00000005-0000-7000-8000-000000000002", 30),
      ],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "top-category-left-out",
    input: {
      ...base,
      topCategoryIds: ["other"],
      pool: [item("a", "00000005-0000-7000-8000-000000000001", 40)],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "correction-stays-short",
    input: {
      ...base,
      nodes: [{ id: "n1", share: 100 }],
      leaves: base.leaves.map((leaf) => ({ ...leaf, nodeId: "n1" })),
      allocation: { n1: 80 },
      pool: [item("a", "00000005-0000-7000-8000-000000000001", 20)],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "members-count-toward-goal",
    input: {
      ...base,
      members: [{ iteration: iteration("m", "00000005-0000-7000-8000-000000000001"), pages: 50 }],
      pool: [item("a", "00000005-0000-7000-8000-000000000002", 50)],
    },
    configuration: {},
    isAdvisor: false,
  },
  {
    name: "overfill-zero-stays-under",
    input: {
      ...base,
      pool: [
        item("a", "00000005-0000-7000-8000-000000000001", 55),
        item("b", "00000005-0000-7000-8000-000000000002", 45),
      ],
    },
    configuration: { overfill: "0" },
    isAdvisor: false,
  },
  {
    name: "overfill-fills-up",
    input: {
      ...base,
      pool: [
        item("a", "00000005-0000-7000-8000-000000000001", 30),
        item("b", "00000005-0000-7000-8000-000000000001", 45),
        item("c", "00000005-0000-7000-8000-000000000002", 50),
      ],
    },
    configuration: { overfill: "100" },
    isAdvisor: false,
  },
  {
    name: "advisor-with-reason",
    input: {
      ...base,
      pool: [
        item("00000018-0000-7000-8000-000000000003", "00000005-0000-7000-8000-000000000001", 50),
      ],
    },
    configuration: {},
    isAdvisor: true,
  },
  {
    name: "advisor-without-reason",
    input: { ...base, pool: [item("unknown", "00000005-0000-7000-8000-000000000001", 50)] },
    configuration: {},
    isAdvisor: true,
  },
];

const directory = new URL(
  "../../backend/testing/src/test/resources/list-generator/",
  import.meta.url,
);
mkdirSync(directory, { recursive: true });
for (const testCase of cases) {
  const answer = generate(testCase.input, testCase.configuration, testCase.isAdvisor);
  writeFileSync(
    new URL(`${testCase.name}.json`, directory),
    `${JSON.stringify({ ...testCase, answer }, null, 2)}\n`,
  );
}

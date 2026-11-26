// Generated once from docs/demos/shared/vera-data.js so the mock API serves the same coherent
// dataset the demos were designed against; edit by hand from here on. The demo's "today" is
// 2026-06-25: list dates and relative observations were resolved against it. Date-only demo
// values became 09:00 UTC.

import type { Category } from "@vera/domain/entities";

export const categories: readonly Category[] = [
  {
    id: "00000005-0000-7000-8000-000000000001",
    name: "Monographs",
    names: { en: "Monographs", cs: "Monografie" },
    parentId: null,
  },
  {
    id: "00000005-0000-7000-8000-000000000011",
    name: "19th century",
    names: { en: "19th century", cs: "19. století" },
    parentId: "00000005-0000-7000-8000-000000000001",
  },
  {
    id: "00000005-0000-7000-8000-000000000012",
    name: "20th century",
    names: { en: "20th century", cs: "20. století" },
    parentId: "00000005-0000-7000-8000-000000000001",
  },
  {
    id: "00000005-0000-7000-8000-000000000002",
    name: "Periodicals",
    names: { en: "Periodicals", cs: "Periodika" },
    parentId: null,
  },
  {
    id: "00000005-0000-7000-8000-000000000021",
    name: "Regional",
    names: { en: "Regional", cs: "Regionální" },
    parentId: "00000005-0000-7000-8000-000000000002",
  },
  {
    id: "00000005-0000-7000-8000-000000000022",
    name: "National",
    names: { en: "National", cs: "Národní" },
    parentId: "00000005-0000-7000-8000-000000000002",
  },
  {
    id: "00000005-0000-7000-8000-000000000023",
    name: "Specialist",
    names: { en: "Specialist", cs: "Odborné" },
    parentId: "00000005-0000-7000-8000-000000000002",
  },
  {
    id: "00000005-0000-7000-8000-000000000003",
    name: "Manuscripts",
    names: { en: "Manuscripts", cs: "Rukopisy" },
    parentId: null,
  },
  {
    id: "00000005-0000-7000-8000-000000000031",
    name: "Medieval",
    names: { en: "Medieval", cs: "Středověké" },
    parentId: "00000005-0000-7000-8000-000000000003",
  },
  {
    id: "00000005-0000-7000-8000-000000000032",
    name: "Early modern",
    names: { en: "Early modern", cs: "Raně novověké" },
    parentId: "00000005-0000-7000-8000-000000000003",
  },
  {
    id: "00000005-0000-7000-8000-000000000004",
    name: "Maps",
    names: { en: "Maps", cs: "Mapy" },
    parentId: null,
  },
];

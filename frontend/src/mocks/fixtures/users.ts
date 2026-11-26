// Generated once from docs/demos/shared/vera-data.js so the mock API serves the same coherent
// dataset the demos were designed against; edit by hand from here on. The demo's "today" is
// 2026-06-25: list dates and relative observations were resolved against it. Date-only demo
// values became 09:00 UTC.

import type { User } from "@vera/domain/entities";

export const users: readonly User[] = [
  {
    id: "00000001-0000-7000-8000-000000000001",
    name: "Jana Nováková",
    kind: "person",
    email: "jana.novakova@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000002",
    name: "Martin Svoboda",
    kind: "person",
    email: "martin.svoboda@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000003",
    name: "Petr Dvořák",
    kind: "person",
    email: "petr.dvorak@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000004",
    name: "Eva Horáková",
    kind: "person",
    email: "eva.horakova@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000008",
    name: "Kateřina Novotná",
    kind: "person",
    email: "katerina.novotna@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000009",
    name: "Radek Šimek",
    kind: "person",
    email: "radek.simek@mzk.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000005",
    name: "Tomáš Marek",
    kind: "person",
    email: "tomas.marek@muni.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000006",
    name: "Lucie Benešová",
    kind: "person",
    email: "lucie.benesova@gmail.com",
  },
  {
    id: "00000001-0000-7000-8000-000000000007",
    name: "Ondřej Krejčí",
    kind: "person",
    email: "ondrej.krejci@seznam.cz",
  },
  {
    id: "00000001-0000-7000-8000-000000000010",
    name: "Adam Kolář",
    kind: "person",
    email: "adam.kolar@post.cz",
  },
  {
    id: "00000002-0000-7000-8000-000000000001",
    name: "Kramerius sweep",
    kind: "agent",
    email: null,
  },
  {
    id: "00000002-0000-7000-8000-000000000002",
    name: "Periodical gaps",
    kind: "agent",
    email: null,
  },
  // MZK Kramerius publications' agent: what it sets is logged as it (PLG-kinds).
  {
    id: "00000002-0000-7000-8000-000000000003",
    name: "Publication detector",
    kind: "agent",
    email: null,
  },
];

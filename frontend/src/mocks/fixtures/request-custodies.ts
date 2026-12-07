// Request custodies and where the Custody plugins placed each open proposal, after
// docs/demos/shared/vera-data.js (proposal-custody.md). Members come directly or through a
// group. A placement is the plugins' last answer, by the custody each matching rule picked; a
// proposal not listed here is placed by `houseRuleOf`, the mock's stand-in for the jq rules.

import type { Document, Request } from "@vera/domain/entities";
import type { StoredRequestCustody } from "@vera/domain/request-custody";

export type { StoredRequestCustody };

export const requestCustodies: readonly StoredRequestCustody[] = [
  {
    id: "00000004-0000-7000-8000-000000000000",
    name: "Fallback",
    names: { cs: "Výchozí", en: "Fallback" },
    descriptions: {
      cs: "Žádosti, které nezařadilo žádné pravidlo správy.",
      en: "What no Custody rule placed.",
    },
    isFallback: true,
    memberIds: ["00000001-0000-7000-8000-000000000003"],
    groupIds: [],
  },
  {
    id: "00000004-0000-7000-8000-000000000001",
    name: "Periodicals",
    names: { cs: "Periodika", en: "Periodicals" },
    descriptions: { en: "Serials and newspapers, by material type." },
    isFallback: false,
    memberIds: ["00000001-0000-7000-8000-000000000008"],
    groupIds: ["00000003-0000-7000-8000-000000000001"],
  },
  {
    id: "00000004-0000-7000-8000-000000000002",
    name: "19th-century prints",
    names: { cs: "Tisky 19. století", en: "19th-century prints" },
    descriptions: { en: "Anything published 1800–1899, from field 260." },
    isFallback: false,
    memberIds: ["00000001-0000-7000-8000-000000000001"],
    groupIds: [],
  },
  {
    id: "00000004-0000-7000-8000-000000000003",
    name: "Moravica",
    names: { cs: "Moravica", en: "Moravica" },
    descriptions: { en: "Proposals into the Moravica project." },
    isFallback: false,
    memberIds: ["00000001-0000-7000-8000-000000000002"],
    groupIds: ["00000003-0000-7000-8000-000000000002"],
  },
];

export const custodyPlacements: Readonly<Record<string, readonly string[]>> = {
  "00000017-0000-7000-8000-000000000016": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000017": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000018": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000019": ["00000004-0000-7000-8000-000000000001"],
  "00000017-0000-7000-8000-000000000020": ["00000004-0000-7000-8000-000000000003"],
  "00000017-0000-7000-8000-000000000028": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000029": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000030": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000031": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000032": [
    "00000004-0000-7000-8000-000000000001",
    "00000004-0000-7000-8000-000000000002",
  ],
  "00000017-0000-7000-8000-000000000033": ["00000004-0000-7000-8000-000000000001"],
  "00000017-0000-7000-8000-000000000034": ["00000004-0000-7000-8000-000000000001"],
  "00000017-0000-7000-8000-000000000035": [],
  "00000017-0000-7000-8000-000000000036": ["00000004-0000-7000-8000-000000000001"],
  "00000017-0000-7000-8000-000000000037": ["00000004-0000-7000-8000-000000000001"],
};

// The custodies whose rules match a proposal made since: serials by material type, and the
// Moravica project's proposals.
export function houseRuleOf(request: Request, document: Document): string[] {
  return [
    ...(document.type === "Periodical" ? ["00000004-0000-7000-8000-000000000001"] : []),
    ...(request.projectId === "00000006-0000-7000-8000-000000000003"
      ? ["00000004-0000-7000-8000-000000000003"]
      : []),
  ];
}

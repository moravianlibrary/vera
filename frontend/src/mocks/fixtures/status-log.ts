// The demo’s log converted to event codes; data is retained with each cause.

import type { EventEntry } from "@vera/domain/events";
import { KRAMERIUS_REGISTRY_INSTANCE_NAME } from "@/mocks/fixtures/plugins";

const statusLogFixtures: readonly EventEntry[] = [
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa01",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000003",
    at: "2026-06-20T14:02:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000001",
    reason: {
      public: null,
      internal: "accepted, 22-page difference is not material.",
    },
    code: "iteration.verdict_accepted",
    data: {
      defects: [
        {
          instance: {
            id: "00000010-0000-7000-8000-000000000001",
            name: "MZK Aleph",
          },
          rule: "R02",
        },
      ],
    },
  },
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa02",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000003",
    at: "2026-06-19T09:14:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000024-0000-7000-8000-000000000002",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.page_count_entered",
    data: {
      pages: 1120,
      previous: 1098,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000108",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000003",
    at: "2026-06-17T16:40:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000003",
    reason: {
      public: null,
      internal: "Category Periodicals / Regional, priority Urgent.",
    },
    code: "request.approved",
    data: {
      suggestion: null,
      iterationId: "00000018-0000-7000-8000-000000000003",
      isRescan: false,
      batchSize: 3,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000109",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000014",
    at: "2026-06-17T16:40:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000003",
    reason: {
      public: null,
      internal: "Category Periodicals / Regional, priority Urgent.",
    },
    code: "request.approved",
    data: {
      suggestion: null,
      iterationId: "00000018-0000-7000-8000-000000000003",
      isRescan: false,
      batchSize: 3,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000110",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000015",
    at: "2026-06-17T16:40:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000003",
    reason: {
      public: null,
      internal: "Category Periodicals / Regional, priority Urgent.",
    },
    code: "request.approved",
    data: {
      suggestion: null,
      iterationId: "00000018-0000-7000-8000-000000000003",
      isRescan: false,
      batchSize: 3,
    },
  },
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa04",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000014",
    at: "2026-06-21T06:04:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000015",
    reason: {
      public: null,
      internal: "editor-in-chief died 1961, protected until 2031.",
    },
    code: "iteration.restricted",
    data: {
      rule: {
        id: "copyright",
        name: "Copyright",
      },
      outcome: "forbidden",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000111",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000008",
    at: "2026-06-19T11:20:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000004",
    reason: {
      public: null,
      internal:
        "Over VERA 2019 and Kramerius: published. 300 dpi greyscale is not enough for the regional project.",
    },
    code: "request.approved",
    data: {
      suggestion: null,
      iterationId: "00000018-0000-7000-8000-000000000008",
      isRescan: true,
      batchSize: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa06",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000000",
    at: "2019-11-14T09:30:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000000",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.published",
    data: {
      link: {
        id: "ff000025-0000-7000-8000-9c99dc43857a",
        url: "https://kramerius.mzk.cz/view/uuid:demo8",
      },
    },
  },
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa08",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000020",
    at: "2026-06-23T06:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000011",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000042",
        number: "00000014-0000-7000-8000-000000000042",
        name: "harvest-2026-06-23",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-aaaaaaaaaa09",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000017",
    at: "2026-06-19T08:41:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000012",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.ingest_failed",
    data: {
      attempt: 1,
      error: "Catalog record has no 245 field.",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000112",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000026",
    at: "2026-06-22T15:10:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000013",
    reason: {
      public: null,
      internal: "Over Kramerius: published. Existing scan is 150 dpi.",
    },
    code: "request.approved",
    data: {
      suggestion: null,
      iterationId: "00000018-0000-7000-8000-000000000016",
      isRescan: true,
      batchSize: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000011",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000015",
    at: "2026-06-24T07:00:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000014",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.copy_found",
    data: {
      registry: KRAMERIUS_REGISTRY_INSTANCE_NAME,
      state: "Published",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000012",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000009",
    at: "2026-06-21T08:55:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000005",
    reason: {
      public: null,
      internal: "Large-format scanner unavailable until Q4.",
    },
    code: "iteration.cancelled",
    data: {
      list: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000013",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000009",
    at: "2026-06-20T17:02:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000006",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.unlisted",
    data: {
      list: {
        id: "00000015-0000-7000-8000-000002026014",
        name: "Periodika — summer run",
      },
      why: "cancelled",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000014",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000007",
    at: "2026-06-14T10:31:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000007",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.ingest_failed",
    data: {
      attempt: 3,
      error: "Catalog adapter returned HTTP 502 after 3 attempts.",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000015",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000011",
    at: "2026-06-20T13:44:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000008",
    reason: {
      public: null,
      internal: "cannot plan capacity without a page count.",
    },
    code: "iteration.verdict_denied",
    data: {
      defects: [
        {
          instance: {
            id: "00000010-0000-7000-8000-000000000001",
            name: "MZK Aleph",
          },
          rule: "R01",
        },
      ],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000016",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000012",
    at: "2026-06-12T09:00:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000009",
    reason: {
      public: null,
      internal: "18 images delivered.",
    },
    code: "iteration.digitized",
    data: {
      list: {
        id: "00000015-0000-7000-8000-000002026012",
        name: "Moravica — June",
      },
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000017",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000018",
    at: "2026-06-24T06:15:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000015",
    reason: {
      public: null,
      internal: "New: Default ruleset R07 on 260$c. Page count R03 found again, still accepted.",
    },
    code: "iteration.rechecked",
    data: {
      by: "catalog_change",
      found: 1,
      gone: 0,
      changed: [],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000018",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000018",
    at: "2026-06-18T10:20:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000016",
    reason: {
      public: null,
      internal: "an estimate is enough to plan a regional run.",
    },
    code: "iteration.verdict_accepted",
    data: {
      defects: [
        {
          instance: {
            id: "00000010-0000-7000-8000-000000000001",
            name: "MZK Aleph",
          },
          rule: "R03",
        },
      ],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000019",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000019",
    at: "2026-06-23T09:02:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000017",
    reason: {
      public: null,
      internal: "Approved on arrival from Periodical gaps.",
    },
    code: "iteration.ingested",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000020",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026015",
    at: "2026-06-22T14:05:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000020",
    reason: {
      public: null,
      internal:
        "pages 4 000 · Periodicals only · 3 picked · 1 460 pp short: the rest of Periodicals was still in review",
    },
    code: "list.created",
    data: {
      generator: {
        name: "PriorityThenMix",
        version: "1.2.0",
      },
      members: 3,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000022",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026014",
    at: "2026-06-15T09:30:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000021",
    reason: {
      public: null,
      internal: "22 Jun → 10 Jul · built by hand",
    },
    code: "list.created",
    data: {
      generator: null,
      members: 4,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000023",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026014",
    at: "2026-06-15T09:30:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000021",
    reason: {
      public: null,
      internal: null,
    },
    code: "list.members_changed",
    data: {
      added: [
        "00000018-0000-7000-8000-000000000005",
        "00000018-0000-7000-8000-000000000021",
        "00000018-0000-7000-8000-000000000022",
        "00000018-0000-7000-8000-000000000023",
        "00000018-0000-7000-8000-000000000009",
      ],
      removed: [],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000024",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026014",
    at: "2026-06-20T17:02:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000006",
    reason: {
      public: null,
      internal: "Mapa Moravy 1846 — large-format scanner unavailable until Q4",
    },
    code: "list.members_changed",
    data: {
      added: [],
      removed: ["00000018-0000-7000-8000-000000000009"],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000025",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026016",
    at: "2026-06-24T15:40:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000022",
    reason: {
      public: null,
      internal: "2 → 20 Nov · built by hand · empty",
    },
    code: "list.created",
    data: {
      generator: null,
      members: 0,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000026",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026012",
    at: "2026-05-20T10:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000023",
    reason: {
      public: null,
      internal: "1 → 19 Jun · built by hand",
    },
    code: "list.created",
    data: {
      generator: null,
      members: 3,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000027",
    subjectKind: "list",
    subjectId: "00000015-0000-7000-8000-000002026012",
    at: "2026-05-20T10:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000023",
    reason: {
      public: null,
      internal: null,
    },
    code: "list.members_changed",
    data: {
      added: [
        "00000018-0000-7000-8000-000000000001",
        "00000018-0000-7000-8000-000000000012",
        "00000018-0000-7000-8000-000000000020",
      ],
      removed: [],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000028",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000001",
    at: "2025-06-12T10:15:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000030",
    reason: {
      public: null,
      internal: "1 Jul 2025 → 30 Jun 2027 · 6 000 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000029",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000001",
    at: "2025-06-30T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000031",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.member_added",
    data: {
      userId: "00000001-0000-7000-8000-000000000001",
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000031",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000002",
    at: "2025-12-04T13:40:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000033",
    reason: {
      public: null,
      internal: "1 Jan → 31 Dec 2026 · 3 000 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000032",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000003",
    at: "2023-11-20T11:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000034",
    reason: {
      public: null,
      internal: "1 Jan 2024 → 31 Dec 2025 · 1 200 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000033",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000003",
    at: "2025-12-08T09:30:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000035",
    reason: {
      public: null,
      internal: "the provider granted a closing year",
    },
    code: "project.dates_changed",
    data: {
      changes: [
        {
          field: "ends",
          from: "2025-12-31",
          to: "2026-12-31",
        },
      ],
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000034",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000004",
    at: "2026-06-18T14:20:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000036",
    reason: {
      public: null,
      internal: "1 Sep 2026 → 31 Aug 2028 · 2 000 pp · no intention yet",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000035",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000005",
    at: "2024-12-02T10:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000037",
    reason: {
      public: null,
      internal: "1 Jan → 31 Dec 2025 · 2 500 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000036",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000006",
    at: "2024-02-14T09:10:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000002",
    },
    correlationId: "00000024-0000-7000-8000-000000000038",
    reason: {
      public: null,
      internal: "1 Mar 2024 → 30 Jun 2025 · 1 200 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000037",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000007",
    at: "2021-12-10T15:30:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000003",
    },
    correlationId: "00000024-0000-7000-8000-000000000039",
    reason: {
      public: null,
      internal: "1 Jan 2022 → 31 Dec 2024 · 900 pp",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000038",
    subjectKind: "iteration",
    subjectId: "00000018-0000-7000-8000-000000000001",
    at: "2026-04-02T08:12:00Z",
    actor: {
      kind: "system",
    },
    correlationId: "00000024-0000-7000-8000-000000000010",
    reason: {
      public: null,
      internal: null,
    },
    code: "iteration.published",
    data: {
      link: {
        id: "ff000025-0000-7000-8000-2ece1ed609af",
        url: "https://kramerius.mzk.cz/view/uuid:demo",
      },
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000039",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000001",
    at: "2025-06-30T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000040",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "High",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000040",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000002",
    at: "2025-12-15T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000041",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "Normal",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000041",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000003",
    at: "2023-12-04T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000003",
    },
    correlationId: "00000024-0000-7000-8000-000000000042",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "High",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000042",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000005",
    at: "2024-12-09T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000043",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "Normal",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000043",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000006",
    at: "2024-02-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000003",
    },
    correlationId: "00000024-0000-7000-8000-000000000044",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "Urgent",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000044",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000007",
    at: "2021-12-10T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000003",
    },
    correlationId: "00000024-0000-7000-8000-000000000045",
    reason: {
      public: null,
      internal: null,
    },
    code: "project.approved",
    data: {
      priority: "Normal",
      approved: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000045",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000008",
    at: "2026-06-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000024-0000-7000-8000-000000000046",
    reason: {
      public: null,
      internal: "1 Sep 2026 → 31 Aug 2027 · 800 pp · proposed",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000046",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000009",
    at: "2026-03-02T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000024-0000-7000-8000-000000000047",
    reason: {
      public: null,
      internal: "1 Apr → 31 Dec 2026 · 1 500 pp · proposed",
    },
    code: "project.created",
    data: {},
  },
  {
    id: "00000019-0000-7000-8000-000000000047",
    subjectKind: "project",
    subjectId: "00000006-0000-7000-8000-000000000009",
    at: "2026-03-16T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000024-0000-7000-8000-000000000048",
    reason: {
      public: null,
      internal:
        "The postcard collection is not catalogued yet, so nothing in it can be proposed. Start a new project once it is in the catalog.",
    },
    code: "project.rejected",
    data: {
      declined: 1,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000048",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000001",
    at: "2026-03-11T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000009",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000009",
        number: "00000014-0000-7000-8000-000000000009",
        name: "proposals-2026-03-11",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000049",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000002",
    at: "2026-05-02T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000012",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000012",
        number: "00000014-0000-7000-8000-000000000012",
        name: "proposals-2026-05-02",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000050",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000003",
    at: "2026-06-17T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000031",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000031",
        number: "00000014-0000-7000-8000-000000000031",
        name: "proposals-2026-06-17",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000051",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000004",
    at: "2026-06-09T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000029",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000029",
        number: "00000014-0000-7000-8000-000000000029",
        name: "proposals-2026-06-09",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000052",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000005",
    at: "2026-06-21T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000037",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000037",
        number: "00000014-0000-7000-8000-000000000037",
        name: "harvest-2026-06-21",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000053",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000006",
    at: "2026-04-02T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000120",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000120",
        number: "00000014-0000-7000-8000-000000000120",
        name: "proposals-2026-04-02.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000054",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000007",
    at: "2026-06-14T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000007",
    },
    correlationId: "00000014-0000-7000-8000-000000000138",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000138",
        number: "00000014-0000-7000-8000-000000000138",
        name: "harvest / Periodical gaps",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000055",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000000",
    at: "2019-03-12T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000001",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000001",
        number: "00000014-0000-7000-8000-000000000001",
        name: "proposals-2019-03-12",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000056",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000008",
    at: "2026-06-03T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000025",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000025",
        number: "00000014-0000-7000-8000-000000000025",
        name: "harvest-2026-06-03",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000057",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000009",
    at: "2026-06-08T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000028",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000028",
        number: "00000014-0000-7000-8000-000000000028",
        name: "proposals-2026-06-08",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000058",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000010",
    at: "2026-06-19T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000141",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000141",
        number: "00000014-0000-7000-8000-000000000141",
        name: "proposals-2026-06-19.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000059",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000011",
    at: "2026-06-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000141",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000141",
        number: "00000014-0000-7000-8000-000000000141",
        name: "proposals-2026-06-19.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000060",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000012",
    at: "2026-05-28T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000022",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000022",
        number: "00000014-0000-7000-8000-000000000022",
        name: "proposals-2026-05-28",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000061",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000023",
    at: "2026-06-21T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000142",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000142",
        number: "00000014-0000-7000-8000-000000000142",
        name: "proposals-2026-06-21.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000062",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000024",
    at: "2026-06-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000142",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000142",
        number: "00000014-0000-7000-8000-000000000142",
        name: "proposals-2026-06-21.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000063",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000025",
    at: "2026-06-22T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000040",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000040",
        number: "00000014-0000-7000-8000-000000000040",
        name: "proposals-2026-06-22",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000064",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000026",
    at: "2026-06-22T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000007",
    },
    correlationId: "00000014-0000-7000-8000-000000000142",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000142",
        number: "00000014-0000-7000-8000-000000000142",
        name: "proposals-2026-06-21.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000065",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000027",
    at: "2026-06-18T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000141",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000141",
        number: "00000014-0000-7000-8000-000000000141",
        name: "proposals-2026-06-19.csv",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000066",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000038",
    at: "2026-06-17T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000032",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000032",
        number: "00000014-0000-7000-8000-000000000032",
        name: "proposals-2026-06-17",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000067",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000039",
    at: "2026-06-23T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000043",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000043",
        number: "00000014-0000-7000-8000-000000000043",
        name: "harvest-2026-06-23",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000068",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000040",
    at: "2026-05-12T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000017",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000017",
        number: "00000014-0000-7000-8000-000000000017",
        name: "proposals-2026-05-12",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000069",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000041",
    at: "2026-04-28T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000010",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000010",
        number: "00000014-0000-7000-8000-000000000010",
        name: "harvest-2026-04-28",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000070",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000042",
    at: "2026-05-06T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000014",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000014",
        number: "00000014-0000-7000-8000-000000000014",
        name: "proposals-2026-05-06",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000071",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000043",
    at: "2026-05-14T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000018",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000018",
        number: "00000014-0000-7000-8000-000000000018",
        name: "proposals-2026-05-14",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000072",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000044",
    at: "2026-04-30T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000011",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000011",
        number: "00000014-0000-7000-8000-000000000011",
        name: "proposals-2026-04-30",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000073",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000045",
    at: "2026-05-02T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000013",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000013",
        number: "00000014-0000-7000-8000-000000000013",
        name: "harvest-2026-05-02",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000074",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000046",
    at: "2026-05-26T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000021",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000021",
        number: "00000014-0000-7000-8000-000000000021",
        name: "proposals-2026-05-26",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000075",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000047",
    at: "2026-05-09T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000015",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000015",
        number: "00000014-0000-7000-8000-000000000015",
        name: "proposals-2026-05-09",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000076",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000048",
    at: "2026-06-01T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000023",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000023",
        number: "00000014-0000-7000-8000-000000000023",
        name: "harvest-2026-06-01",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000077",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000049",
    at: "2026-06-04T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000007",
    },
    correlationId: "00000014-0000-7000-8000-000000000027",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000027",
        number: "00000014-0000-7000-8000-000000000027",
        name: "proposals-2026-06-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000078",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000050",
    at: "2026-05-21T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000020",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000020",
        number: "00000014-0000-7000-8000-000000000020",
        name: "proposals-2026-05-21",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000079",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000051",
    at: "2026-05-18T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000019",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000019",
        number: "00000014-0000-7000-8000-000000000019",
        name: "proposals-2026-05-18",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000080",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000052",
    at: "2026-05-11T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000016",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000016",
        number: "00000014-0000-7000-8000-000000000016",
        name: "proposals-2026-05-11",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000081",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000053",
    at: "2026-06-03T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000024",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000024",
        number: "00000014-0000-7000-8000-000000000024",
        name: "proposals-2026-06-03",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000082",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000054",
    at: "2025-01-14T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000006",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000006",
        number: "00000014-0000-7000-8000-000000000006",
        name: "proposals-2025-01-14",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000083",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000055",
    at: "2025-03-03T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000007",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000007",
        number: "00000014-0000-7000-8000-000000000007",
        name: "proposals-2025-03-03",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000084",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000056",
    at: "2025-03-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000008",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000008",
        number: "00000014-0000-7000-8000-000000000008",
        name: "proposals-2025-03-20",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000085",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000057",
    at: "2024-03-11T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000004",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000004",
        number: "00000014-0000-7000-8000-000000000004",
        name: "proposals-2024-03-11",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000086",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000058",
    at: "2024-10-09T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000005",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000005",
        number: "00000014-0000-7000-8000-000000000005",
        name: "proposals-2024-10-09",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000087",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000059",
    at: "2022-02-02T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000002",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000002",
        number: "00000014-0000-7000-8000-000000000002",
        name: "proposals-2022-02-02",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000088",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000060",
    at: "2023-05-15T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000001",
    },
    correlationId: "00000014-0000-7000-8000-000000000003",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000003",
        number: "00000014-0000-7000-8000-000000000003",
        name: "proposals-2023-05-15",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000089",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000013",
    at: "2026-06-04T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000007",
    },
    correlationId: "00000014-0000-7000-8000-000000000026",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000026",
        number: "00000014-0000-7000-8000-000000000026",
        name: "proposals-2026-06-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000090",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000014",
    at: "2026-06-19T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000034",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000034",
        number: "00000014-0000-7000-8000-000000000034",
        name: "proposals-2026-06-19",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000091",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000015",
    at: "2026-06-20T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000035",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000035",
        number: "00000014-0000-7000-8000-000000000035",
        name: "proposals-2026-06-20",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000092",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000016",
    at: "2026-06-22T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000038",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000038",
        number: "00000014-0000-7000-8000-000000000038",
        name: "proposals-2026-06-22",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000093",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000017",
    at: "2026-06-22T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000039",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000039",
        number: "00000014-0000-7000-8000-000000000039",
        name: "proposals-2026-06-22",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000094",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000018",
    at: "2026-06-23T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000007",
    },
    correlationId: "00000014-0000-7000-8000-000000000041",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000041",
        number: "00000014-0000-7000-8000-000000000041",
        name: "proposals-2026-06-23",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000095",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000019",
    at: "2026-06-21T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000036",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000036",
        number: "00000014-0000-7000-8000-000000000036",
        name: "proposals-2026-06-21",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000096",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000021",
    at: "2026-06-18T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000006",
    },
    correlationId: "00000014-0000-7000-8000-000000000033",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000033",
        number: "00000014-0000-7000-8000-000000000033",
        name: "proposals-2026-06-18",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000097",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000022",
    at: "2026-06-10T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000030",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000030",
        number: "00000014-0000-7000-8000-000000000030",
        name: "proposals-2026-06-10",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000098",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000028",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000143",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000143",
        number: "00000014-0000-7000-8000-000000000143",
        name: "shelf ST1-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000099",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000029",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000143",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000143",
        number: "00000014-0000-7000-8000-000000000143",
        name: "shelf ST1-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000100",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000030",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000143",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000143",
        number: "00000014-0000-7000-8000-000000000143",
        name: "shelf ST1-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000101",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000031",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000143",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000143",
        number: "00000014-0000-7000-8000-000000000143",
        name: "shelf ST1-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000102",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000032",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000004",
    },
    correlationId: "00000014-0000-7000-8000-000000000143",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000143",
        number: "00000014-0000-7000-8000-000000000143",
        name: "shelf ST1-04",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000103",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000033",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000144",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000144",
        number: "00000014-0000-7000-8000-000000000144",
        name: "brno-almanacs.txt",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000104",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000034",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000144",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000144",
        number: "00000014-0000-7000-8000-000000000144",
        name: "brno-almanacs.txt",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000105",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000035",
    at: "2026-06-24T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000001-0000-7000-8000-000000000005",
    },
    correlationId: "00000014-0000-7000-8000-000000000144",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000144",
        number: "00000014-0000-7000-8000-000000000144",
        name: "brno-almanacs.txt",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000106",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000036",
    at: "2026-06-25T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000145",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000145",
        number: "00000014-0000-7000-8000-000000000145",
        name: "ISSN sweep, 25 Jun",
      },
      source: null,
    },
  },
  {
    id: "00000019-0000-7000-8000-000000000107",
    subjectKind: "request",
    subjectId: "00000017-0000-7000-8000-000000000037",
    at: "2026-06-25T09:00:00Z",
    actor: {
      kind: "user",
      userId: "00000002-0000-7000-8000-000000000002",
    },
    correlationId: "00000014-0000-7000-8000-000000000145",
    reason: {
      public: null,
      internal: null,
    },
    code: "request.created",
    data: {
      batch: {
        id: "00000014-0000-7000-8000-000000000145",
        number: "00000014-0000-7000-8000-000000000145",
        name: "ISSN sweep, 25 Jun",
      },
      source: null,
    },
  },
];

export const statusLog: readonly EventEntry[] = statusLogFixtures.map((entry) => {
  if (entry.code !== "request.created" || entry.data?.batch === null) return entry;
  const batch = entry.data?.batch;
  if (batch === undefined) return entry;
  return {
    ...entry,
    data: {
      ...entry.data,
      batch: { ...batch, number: `B-${String(Number(batch.id.slice(-12))).padStart(4, "0")}` },
    },
  } as EventEntry;
});

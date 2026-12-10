const profiles = [
  "admin",
  "curator",
  "digitization",
  "staff",
  "reader",
  "no-access",
  "project-user",
] as const;
const taskRead = (as: (typeof profiles)[number]) =>
  as === "admin" || as === "curator" || as === "digitization";

export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "reads",
      calls: profiles.flatMap((as) => [
        { as, method: "GET", path: "/api/tasks", compare: taskRead(as) ? "body" : "code" },
        { as, method: "GET", path: "/api/tasks/running", compare: taskRead(as) ? "body" : "code" },
      ]),
    },
    {
      name: "run-detail-and-log",
      calls: [
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905",
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905",
          compare: "code",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009999",
          compare: "code",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905/log",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905/items.csv",
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905/log",
          compare: "code",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009999/log",
          compare: "code",
        },
      ],
    },
    {
      name: "exports",
      calls: [
        { as: "admin", method: "GET", path: "/api/exports/fields", compare: "body" },
        {
          as: "admin",
          method: "POST",
          path: "/api/exports",
          requestBody: {
            profileId: "00000010-0000-7000-8000-000000000047",
            source: { kind: "documents", ids: ["00000016-0000-7000-8000-000000000003"] },
          },
          compare: "status",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/exports",
          requestBody: {
            profileId: "00000010-0000-7000-8000-000000000047",
            source: { kind: "tasks" },
          },
          compare: "status",
        },
        // EXPORT-records: the scanning export is offered only on a digitization list.
        {
          as: "admin",
          method: "POST",
          path: "/api/exports",
          requestBody: {
            profileId: "00000010-0000-7000-8000-000000000046",
            source: { kind: "documents", ids: ["00000016-0000-7000-8000-000000000003"] },
          },
          compare: "status",
        },
      ],
    },
    {
      name: "change-retention",
      calls: [
        {
          as: "admin",
          method: "PUT",
          path: "/api/tasks/retention",
          requestBody: { days: 60, failedDays: 365 },
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/tasks", compare: "body" },
        {
          as: "admin",
          method: "PUT",
          path: "/api/tasks/retention",
          requestBody: { days: 90, failedDays: 30 },
          compare: "code",
        },
        {
          as: "curator",
          method: "PUT",
          path: "/api/tasks/retention",
          requestBody: { days: 60, failedDays: 365 },
          compare: "code",
        },
      ],
    },
    {
      name: "cancel-run",
      calls: [
        {
          as: "admin",
          method: "POST",
          path: "/api/tasks/00000013-0000-7000-8000-000000009916/cancel",
          requestBody: {},
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/tasks", compare: "body" },
        {
          as: "admin",
          method: "GET",
          path: "/api/tasks/00000013-0000-7000-8000-000000009916",
          compare: "body",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905/cancel",
          requestBody: {},
          compare: "code",
        },
      ],
    },
    {
      name: "rerun-failed-plugin-task",
      calls: [
        {
          as: "admin",
          method: "POST",
          path: "/api/tasks/00000013-0000-7000-8000-000000009897/rerun",
          requestBody: {},
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/tasks", compare: "body" },
        {
          as: "admin",
          method: "POST",
          path: "/api/tasks/00000013-0000-7000-8000-000000009905/rerun",
          requestBody: {},
          compare: "code",
        },
      ],
    },
  ],
} as const;

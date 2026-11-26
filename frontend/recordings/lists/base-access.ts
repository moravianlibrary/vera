export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "none",
  scenarios: [
    {
      name: "request-custodies-in-czech",
      calls: [
        {
          as: "admin",
          method: "GET",
          path: "/api/request-custodies",
          acceptLanguage: "cs",
          compare: "body",
        },
      ],
    },
    {
      name: "users-and-groups-index-impacts-and-accounts",
      calls: [
        {
          as: "admin",
          method: "GET",
          path: "/api/access",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/reader/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/staff/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/project-user/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/curator/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/dig-curator/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/roles/admin/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/custodies/00000004-0000-7000-8000-000000000000/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/custodies/00000004-0000-7000-8000-000000000001/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/custodies/00000004-0000-7000-8000-000000000002/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/access/custodies/00000004-0000-7000-8000-000000000003/impact",
          compare: "body",
        },
        {
          as: "admin",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "digitization",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "staff",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "reader",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "no-access",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
        {
          as: "project-user",
          method: "GET",
          path: "/api/session/account",
          compare: "body",
        },
      ],
    },
    {
      name: "suspend-user-twice",
      calls: [
        {
          as: "admin",
          method: "POST",
          path: "/api/access/users/00000001-0000-7000-8000-000000000005/suspend",
          requestBody: {},
          compare: "body",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/access/users/00000001-0000-7000-8000-000000000005/suspend",
          requestBody: {},
          compare: "code",
        },
      ],
    },
  ],
} as const;

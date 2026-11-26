const profiles = [
  "admin",
  "curator",
  "digitization",
  "staff",
  "reader",
  "no-access",
  "project-user",
] as const;
const get = (path: string, as: (typeof profiles)[number], compare: "body" | "code" = "body") => ({
  as,
  method: "GET",
  path,
  compare,
});
const act = (
  method: string,
  path: string,
  as: string,
  compare: "body" | "code" = "body",
  requestBody?: unknown,
) => ({ as, method, path, compare, ...(requestBody === undefined ? {} : { requestBody }) });
export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "reads",
      calls: [
        ...profiles.map((profile) =>
          get(
            "/api/mixes",
            profile,
            ["reader", "staff", "no-access", "project-user"].includes(profile) ? "code" : "body",
          ),
        ),
        get("/api/mixes/00000009-0000-7000-8000-000000000001", "curator"),
        get("/api/mixes/00000009-0000-7000-8000-000000000001", "reader", "code"),
        get("/api/mixes/unknown", "admin", "code"),
      ],
    },
    {
      name: "reads-czech-name",
      calls: [
        { as: "admin", method: "GET", path: "/api/mixes", acceptLanguage: "cs", compare: "body" },
      ],
    },
    {
      name: "create-save-snapshot-primary-archive",
      calls: [
        {
          ...act("POST", "/api/mixes", "admin", "body", {
            names: { en: "Recording mix" },
            fromMixId: "00000009-0000-7000-8000-000000000002",
            fromRevision: 2,
          }),
          capture: "$NEW_MIX",
        },
        act("GET", "/api/mixes/$NEW_MIX", "admin"),
        act("PUT", "/api/mixes/$NEW_MIX/sets", "admin", "body", {
          parentId: null,
          shares: {
            "00000005-0000-7000-8000-000000000001": 25,
            "00000005-0000-7000-8000-000000000002": 65,
            "00000005-0000-7000-8000-000000000003": 10,
            "00000005-0000-7000-8000-000000000004": 0,
          },
          revision: 1,
        }),
        act("GET", "/api/mixes/$NEW_MIX", "admin"),
        act("POST", "/api/mixes/$NEW_MIX/snapshots", "admin", "body", {
          revision: 1,
          label: "Approved",
        }),
        act("POST", "/api/mixes/$NEW_MIX/snapshots", "admin", "code", {
          revision: 1,
          label: "Duplicate label",
        }),
        act("GET", "/api/mixes/$NEW_MIX", "admin"),
        act("POST", "/api/mixes/$NEW_MIX/primary", "admin", "body", {}),
        act("GET", "/api/mixes", "admin"),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000001/primary", "admin", "body", {}),
        act("POST", "/api/mixes/$NEW_MIX/archive", "admin", "body", {}),
        act("GET", "/api/mixes/$NEW_MIX", "admin"),
      ],
    },
    {
      name: "delete-unused",
      calls: [
        {
          ...act("POST", "/api/mixes", "admin", "body", {
            names: { en: "Unused recording mix" },
            fromMixId: null,
            fromRevision: null,
          }),
          capture: "$NEW_MIX",
        },
        act("DELETE", "/api/mixes/$NEW_MIX", "admin", "body"),
        get("/api/mixes", "admin"),
      ],
    },
    {
      name: "mix-refusals",
      calls: [
        act("POST", "/api/mixes", "reader", "code", {
          names: { en: "Denied mix" },
          fromMixId: null,
          fromRevision: null,
        }),
        act("POST", "/api/mixes", "admin", "code", {
          names: { en: "House mix" },
          fromMixId: null,
          fromRevision: null,
        }),
        act("POST", "/api/mixes", "admin", "code", {
          names: { en: "Bad revision mix" },
          fromMixId: "00000009-0000-7000-8000-000000000001",
          fromRevision: 999,
        }),
        act("PUT", "/api/mixes/00000009-0000-7000-8000-000000000001/sets", "reader", "code", {
          parentId: null,
          shares: {
            "00000005-0000-7000-8000-000000000001": 25,
            "00000005-0000-7000-8000-000000000002": 65,
            "00000005-0000-7000-8000-000000000003": 10,
            "00000005-0000-7000-8000-000000000004": 0,
          },
          revision: 4,
        }),
        act("PUT", "/api/mixes/00000009-0000-7000-8000-000000000001/sets", "admin", "code", {
          parentId: null,
          shares: {
            "00000005-0000-7000-8000-000000000001": 25,
            "00000005-0000-7000-8000-000000000002": 65,
            "00000005-0000-7000-8000-000000000003": 10,
            "00000005-0000-7000-8000-000000000004": 0,
          },
          revision: 3,
        }),
        act("PUT", "/api/mixes/00000009-0000-7000-8000-000000000001/sets", "admin", "code", {
          parentId: null,
          shares: { "00000005-0000-7000-8000-000000000001": 30 },
          revision: 4,
        }),
        act("PUT", "/api/mixes/00000009-0000-7000-8000-000000000001/sets", "admin", "code", {
          parentId: null,
          shares: {
            "00000005-0000-7000-8000-000000000001": 50,
            "00000005-0000-7000-8000-000000000002": 50,
            "00000005-0000-7000-8000-000000000003": 10,
            "00000005-0000-7000-8000-000000000004": 0,
          },
          revision: 4,
        }),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000001/snapshots", "admin", "code", {
          revision: 999,
          label: "Missing",
        }),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000001/snapshots", "admin", "body", {
          revision: 1,
          label: "First label",
        }),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000001/snapshots", "admin", "code", {
          revision: 1,
          label: "Again",
        }),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000001/archive", "admin", "code", {}),
        act("DELETE", "/api/mixes/00000009-0000-7000-8000-000000000001", "admin", "code"),
        act("DELETE", "/api/mixes/00000009-0000-7000-8000-000000000002", "admin", "code"),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000002/archive", "admin", "body", {}),
        act("PUT", "/api/mixes/00000009-0000-7000-8000-000000000002/sets", "admin", "code", {
          parentId: null,
          shares: {
            "00000005-0000-7000-8000-000000000001": 25,
            "00000005-0000-7000-8000-000000000002": 65,
            "00000005-0000-7000-8000-000000000003": 10,
            "00000005-0000-7000-8000-000000000004": 0,
          },
          revision: 2,
        }),
        act("POST", "/api/mixes/00000009-0000-7000-8000-000000000002/primary", "admin", "code", {}),
      ],
    },
  ],
} as const;

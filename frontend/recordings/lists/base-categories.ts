const call = (method: string, path: string, as: string, requestBody?: unknown) => ({
  as,
  method,
  path,
  ...(requestBody === undefined ? {} : { requestBody }),
  compare: "body" as const,
});
const get = (path: string, as: string) => call("GET", path, as);
const people = ["admin", "curator", "digitization", "staff", "reader", "no-access", "project-user"];

export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "reads",
      calls: [
        ...people.flatMap((person) => [
          get("/api/categories", person),
          get("/api/categories/overview", person),
        ]),
        get("/api/categories/00000005-0000-7000-8000-000000000022/impact", "admin"),
        get("/api/categories/00000005-0000-7000-8000-000000000022/impact", "no-access"),
        get("/api/categories/00000005-0000-7000-8000-000000000404/impact", "admin"),
      ],
    },
    {
      name: "reads-czech-name",
      calls: [
        {
          as: "admin",
          method: "GET",
          path: "/api/categories",
          acceptLanguage: "cs",
          compare: "body",
        },
      ],
    },
    {
      name: "create-category",
      calls: [
        call("POST", "/api/categories", "curator", {
          names: { en: "Recording child" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        get("/api/categories", "curator"),
        get("/api/categories/overview", "curator"),
      ],
    },
    {
      name: "save-category",
      calls: [
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "admin", {
          names: { en: "Specialist press" },
          parentId: "00000005-0000-7000-8000-000000000001",
        }),
        get("/api/categories", "admin"),
        get("/api/categories/overview", "admin"),
      ],
    },
    {
      name: "delete-category",
      calls: [
        {
          ...call("POST", "/api/categories", "admin", {
            names: { en: "Disposable category" },
            parentId: null,
          }),
          capture: "$NEW_CATEGORY",
        },
        call("DELETE", "/api/categories/$NEW_CATEGORY", "admin"),
        get("/api/categories", "admin"),
        get("/api/categories/overview", "admin"),
      ],
    },
    {
      name: "refuse-delete-scoped-category",
      calls: [
        {
          ...call("POST", "/api/categories", "admin", {
            names: { en: "Scoped leaf" },
            parentId: null,
          }),
          capture: "$NEW_CATEGORY",
        },
        call("POST", "/api/intentions", "digitization", {
          name: "Scoped leaf intention",
          description: "",
          funding: { kind: "any" },
          scopeCategoryId: "$NEW_CATEGORY",
          countsFrom: "2026-07-01",
          endsOn: "2026-12-31",
          targetPages: 1000,
          mix: { kind: "use", mixId: "00000009-0000-7000-8000-000000000001", revision: null },
        }),
        { as: "admin", method: "DELETE", path: "/api/categories/$NEW_CATEGORY", compare: "code" },
      ],
    },
    {
      name: "set-category-custody",
      calls: [
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000022/custody", "curator", {
          groupIds: [],
          userIds: ["00000001-0000-7000-8000-000000000004"],
        }),
        get("/api/categories/overview", "curator"),
      ],
    },
    {
      name: "refine-category",
      calls: [
        call("POST", "/api/categories/00000005-0000-7000-8000-000000000032/refine", "admin", {
          names: { en: "Before 1800" },
        }),
        get("/api/categories", "admin"),
        get("/api/categories/overview", "admin"),
      ],
    },
    {
      name: "category-refusals",
      calls: [
        call("POST", "/api/categories", "reader", {
          names: { en: "No permission" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("POST", "/api/categories", "admin", {
          names: { en: "Missing parent" },
          parentId: "00000005-0000-7000-8000-000000000404",
        }),
        call("POST", "/api/categories", "admin", {
          names: { en: "Brno" },
          parentId: "00000005-0000-7000-8000-000000000021",
        }),
        call("POST", "/api/categories", "admin", {
          names: { en: "Regional" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("POST", "/api/categories", "admin", {
          names: { en: " " },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "reader", {
          names: { en: "No permission" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "admin", {
          names: { en: " " },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000001", "admin", {
          names: { en: "Monographs" },
          parentId: "00000005-0000-7000-8000-000000000011",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "admin", {
          names: { en: "Specialist" },
          parentId: "00000005-0000-7000-8000-000000000404",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "admin", {
          names: { en: "Specialist" },
          parentId: "00000005-0000-7000-8000-000000000021",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000023", "admin", {
          names: { en: "Regional" },
          parentId: "00000005-0000-7000-8000-000000000002",
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000021/custody", "admin", {
          groupIds: [],
          userIds: ["missing"],
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000011/custody", "curator", {
          groupIds: [],
          userIds: [],
        }),
        call("PUT", "/api/categories/00000005-0000-7000-8000-000000000022/custody", "curator", {
          groupIds: ["00000003-0000-7000-8000-000000000404"],
          userIds: [],
        }),
        call("DELETE", "/api/categories/00000005-0000-7000-8000-000000000022", "reader"),
        call("DELETE", "/api/categories/00000005-0000-7000-8000-000000000003", "admin"),
        call("DELETE", "/api/categories/00000005-0000-7000-8000-000000000021", "admin"),
        call("DELETE", "/api/categories/00000005-0000-7000-8000-000000000022", "admin"),
        call("POST", "/api/categories/00000005-0000-7000-8000-000000000003/refine", "admin", {
          names: { en: "Refined child" },
        }),
        call("POST", "/api/categories/00000005-0000-7000-8000-000000000003/refine", "reader", {
          names: { en: "No permission" },
        }),
        call("POST", "/api/categories/00000005-0000-7000-8000-000000000032/refine", "admin", {
          names: { en: " " },
        }),
        call("POST", "/api/categories/00000005-0000-7000-8000-000000000031/refine", "admin", {
          names: { en: "Medieval" },
        }),
      ],
    },
  ],
} as const;

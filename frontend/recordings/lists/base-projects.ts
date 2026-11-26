const project = (method: string, path: string, as: string, requestBody?: unknown) => ({
  as,
  method,
  path,
  ...(requestBody === undefined ? {} : { requestBody }),
  compare: "body" as const,
});
const get = (path: string, as: string) => project("GET", path, as);
const draft = {
  name: "Recorded project",
  description: "A project recorded for backend replay.",
  startsOn: "2026-09-01",
  endsOn: "2027-08-31",
  targetPages: 1000,
};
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
          get("/api/projects", person),
          get("/api/projects/overview", person),
        ]),
        get("/api/projects/00000006-0000-7000-8000-000000000001", "digitization"),
        get("/api/projects/00000006-0000-7000-8000-000000000001", "reader"),
        get("/api/projects/00000006-0000-7000-8000-000000000404", "curator"),
      ],
    },
    {
      name: "create-project",
      calls: [
        { ...project("POST", "/api/projects", "curator", draft), capture: "$NEW_PROJECT" },
        get("/api/projects", "curator"),
        get("/api/projects/overview", "curator"),
        get("/api/projects/$NEW_PROJECT", "curator"),
      ],
    },
    {
      name: "preview-project-change",
      calls: [
        project(
          "POST",
          "/api/projects/00000006-0000-7000-8000-000000000001/preview",
          "digitization",
          {
            ...draft,
            name: "Updated project",
          },
        ),
        get("/api/projects/overview", "digitization"),
        get("/api/projects/00000006-0000-7000-8000-000000000001", "digitization"),
      ],
    },
    {
      name: "save-project",
      calls: [
        project("PUT", "/api/projects/00000006-0000-7000-8000-000000000001", "digitization", {
          ...draft,
          name: "Updated project",
        }),
        get("/api/projects/overview", "digitization"),
        get("/api/projects/00000006-0000-7000-8000-000000000001", "digitization"),
      ],
    },
    {
      name: "set-project-members",
      calls: [
        project(
          "PUT",
          "/api/projects/00000006-0000-7000-8000-000000000001/members",
          "digitization",
          {
            managerId: "00000001-0000-7000-8000-000000000002",
            memberIds: [
              "00000001-0000-7000-8000-000000000002",
              "00000001-0000-7000-8000-000000000004",
            ],
            memberGroupIds: ["00000003-0000-7000-8000-000000000003"],
          },
        ),
        get("/api/projects/overview", "digitization"),
        get("/api/projects/00000006-0000-7000-8000-000000000001", "digitization"),
      ],
    },
    {
      name: "decide-project",
      calls: [
        get("/api/projects/00000006-0000-7000-8000-000000000008/decision", "curator"),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000008/approve", "curator", {
          priority: "High",
        }),
        get("/api/projects/overview", "curator"),
        get("/api/projects/00000006-0000-7000-8000-000000000008", "curator"),
      ],
    },
    {
      name: "reject-project",
      calls: [
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000004/reject", "curator", {
          reason: "The call was not won.",
        }),
        get("/api/projects/overview", "curator"),
        get("/api/projects/00000006-0000-7000-8000-000000000004", "curator"),
      ],
    },
    {
      name: "delete-project",
      calls: [
        { ...project("POST", "/api/projects", "digitization", draft), capture: "$NEW_PROJECT" },
        project("DELETE", "/api/projects/$NEW_PROJECT", "digitization"),
        get("/api/projects", "digitization"),
        get("/api/projects/overview", "digitization"),
      ],
    },
    {
      name: "project-refusals",
      calls: [
        project("POST", "/api/projects", "staff", draft),
        project("POST", "/api/projects", "curator", { ...draft, endsOn: "2026-01-01" }),
        project("POST", "/api/projects", "curator", { ...draft, name: " " }),
        project(
          "PUT",
          "/api/projects/00000006-0000-7000-8000-000000000001/members",
          "digitization",
          {
            managerId: "00000001-0000-7000-8000-000000000999",
            memberIds: ["00000001-0000-7000-8000-000000000999"],
            memberGroupIds: [],
          },
        ),
        project(
          "PUT",
          "/api/projects/00000006-0000-7000-8000-000000000001/members",
          "digitization",
          {
            managerId: "00000001-0000-7000-8000-000000000002",
            memberIds: ["00000001-0000-7000-8000-000000000002"],
            memberGroupIds: ["00000003-0000-7000-8000-000000000404"],
          },
        ),
        project(
          "POST",
          "/api/projects/00000006-0000-7000-8000-000000000001/preview",
          "staff",
          draft,
        ),
        project(
          "POST",
          "/api/projects/00000006-0000-7000-8000-000000000001/preview",
          "digitization",
          { ...draft, targetPages: 0 },
        ),
        project("PUT", "/api/projects/00000006-0000-7000-8000-000000000001", "staff", draft),
        project("PUT", "/api/projects/00000006-0000-7000-8000-000000000001", "digitization", {
          ...draft,
          name: " ",
        }),
        get("/api/projects/00000006-0000-7000-8000-000000000001/decision", "staff"),
        get("/api/projects/00000006-0000-7000-8000-000000000001/decision", "curator"),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000001/approve", "staff", {
          priority: "High",
        }),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000004/approve", "curator", {
          priority: "Unknown",
        }),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000001/approve", "curator", {
          priority: "High",
        }),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000004/reject", "staff", {
          reason: "Denied",
        }),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000004/reject", "curator", {
          reason: " ",
        }),
        project("POST", "/api/projects/00000006-0000-7000-8000-000000000001/reject", "curator", {
          reason: "Already decided",
        }),
        project("DELETE", "/api/projects/00000006-0000-7000-8000-000000000009", "staff"),
        project("DELETE", "/api/projects/00000006-0000-7000-8000-000000000001", "digitization"),
      ],
    },
  ],
} as const;

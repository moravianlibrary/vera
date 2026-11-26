const documentStaffFilters = [
  "q=Lidov%C3%A9",
  "status=Available",
  "mine=1@staff",
  "decision=Approved",
  "progress=Published",
  "validation=Needed",
  "forbidden=No",
  "cancelled=No",
  "category=00000005-0000-7000-8000-000000000022",
  "project=00000006-0000-7000-8000-000000000001",
  "priority=Normal",
  "copy=None",
  "asker=00000001-0000-7000-8000-000000000005",
  "pages=1000..3000",
  "asked=2026-03-01..2026-06-25",
  "p.size=A2",
  "p.size.none=1",
  "progress=Ready,Published",
  "progress=Ready&project=00000006-0000-7000-8000-000000000001",
  "group=batch",
  "group=project",
  "limit=2",
] as const;

const documentReaderFilters = [
  "q=Lidov%C3%A9",
  "status=Available",
  "perspective=my",
  "p.material_type=Periodical",
  "p.size.none=1",
  "status=Available,NotAvailable",
  "status=Available&perspective=my",
  "decision=Approved",
] as const;

const requestFilters = [
  "q=Ostravsk%C3%BD",
  "decision=Pending",
  "custody=00000004-0000-7000-8000-000000000001",
  "type=Periodical",
  "project=00000006-0000-7000-8000-000000000001",
  "copy=None",
  "asker=00000001-0000-7000-8000-000000000005",
  "batch=00000014-0000-7000-8000-000000000143",
  "source=00000010-0000-7000-8000-000000000001",
  "askers=One",
  "after=No",
  "asked=2026-06-17..2026-06-25",
  "p.size=A2",
  "p.size.none=1",
  "decision=Pending,Withdrawn",
  "decision=Pending&type=Periodical",
  "group=batch",
  "group=requester",
  "limit=2",
] as const;

function calls(profile: string, resource: "documents" | "requests", filters: readonly string[]) {
  const base = `/api/${resource}`;
  return [
    { as: profile, method: "GET", path: base, compare: "body" },
    ...filters.map((filter) => {
      const [query, as = profile] = filter.split("@");
      return {
        as,
        method: "GET",
        path: `${base}?${query}`,
        compare: "body",
      };
    }),
    ...(resource === "documents" && profile === "reader"
      ? [{ as: profile, method: "GET", path: `${base}?limit=2`, compare: "body" }]
      : []),
    {
      as: profile,
      method: "GET",
      path: `${base}?limit=2&cursor=${resource === "documents" ? (profile === "reader" ? "00000016-0000-7000-8000-000000000030" : "00000016-0000-7000-8000-000000000003") : "00000016-0000-7000-8000-000000000020"}`,
      compare: "body",
    },
  ];
}

export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "none",
  scenarios: [
    { name: "documents-admin", calls: calls("admin", "documents", documentStaffFilters) },
    { name: "documents-reader", calls: calls("reader", "documents", documentReaderFilters) },
    { name: "requests-admin", calls: calls("admin", "requests", requestFilters) },
    { name: "requests-curator", calls: calls("curator", "requests", requestFilters) },
  ],
};

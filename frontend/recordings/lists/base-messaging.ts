const profiles = [
  "admin",
  "curator",
  "digitization",
  "staff",
  "reader",
  "no-access",
  "project-user",
] as const;
export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "reads-and-message-scenarios",
      calls: [
        ...profiles.map((as) => ({
          as,
          method: "GET",
          path: "/api/message-channels",
          compare: "body",
        })),
        ...[
          ["admin", "proposal", "00000016-0000-7000-8000-000000000020"],
          ["admin", "overrule", "00000018-0000-7000-8000-000000000014"],
          ["admin", "forbiddenAskers", "00000018-0000-7000-8000-000000000006"],
          ["admin", "project", "00000006-0000-7000-8000-000000000001"],
          ["curator", "listedItem", "00000018-0000-7000-8000-000000000001"],
          ["staff", "proposal", "00000016-0000-7000-8000-000000000031"],
          ["curator", "overrule", "00000018-0000-7000-8000-000000000016"],
        ].map(([as, subject, id]) => ({
          as,
          method: "GET",
          path: `/api/messages/hand-off?subject=${subject}&id=${id}`,
          compare:
            (subject === "overrule" && id === "00000018-0000-7000-8000-000000000016") ||
            as === "staff"
              ? "code"
              : "body",
        })),
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
          compare: "body",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000026", text: "Please help" },
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000044", text: "" },
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000022",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
          compare: "code",
        },
        { as: "admin", method: "GET", path: "/api/messages/hand-off", compare: "code" },
        {
          as: "admin",
          method: "GET",
          path: "/api/messages/hand-off?subject=proposal&id=00000016-0000-7000-8000-000000000999",
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000999",
          requestBody: { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/messages/send?subject=proposal&id=00000016-0000-7000-8000-000000000020",
          requestBody: {},
          compare: "code",
        },
      ],
    },
  ],
} as const;

export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "a-curator-approves-multi-ask-row",
      calls: [
        {
          as: "curator",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000020/approve",
          requestBody: {
            categoryId: "00000005-0000-7000-8000-000000000021",
            priority: "Normal",
            rescanNote: null,
          },
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/requests/00000016-0000-7000-8000-000000000020",
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/requests?decision=Approved",
          compare: "body",
        },
        {
          as: "reader",
          method: "GET",
          path: "/api/documents/00000016-0000-7000-8000-000000000020?perspective=my",
          compare: "body",
        },
      ],
    },
    {
      name: "b-curator-declines-with-both-texts",
      calls: [
        {
          as: "curator",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000025/decline",
          requestBody: {
            publicText: "This title is already being digitized.",
            internalText: "The archive confirmed the planned run.",
          },
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/requests/00000016-0000-7000-8000-000000000025",
          compare: "body",
        },
        {
          as: "staff",
          method: "GET",
          path: "/api/documents/00000016-0000-7000-8000-000000000025?perspective=my",
          compare: "body",
        },
      ],
    },
    {
      name: "c-reader-withdraws-and-refusals",
      calls: [
        {
          as: "reader",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000021/withdraw",
          compare: "body",
        },
        {
          as: "reader",
          method: "GET",
          path: "/api/documents?perspective=my",
          compare: "body",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000021/withdraw",
          compare: "body",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000002/withdraw",
          compare: "body",
        },
      ],
    },
    {
      name: "d-curator-bulk-approves-batch-with-exclusion",
      calls: [
        {
          as: "curator",
          method: "POST",
          path: "/api/requests/batches/00000014-0000-7000-8000-000000000143/approve",
          requestBody: {
            categoryId: "00000005-0000-7000-8000-000000000021",
            priority: "Normal",
            excludedIds: ["00000016-0000-7000-8000-000000000028"],
          },
          compare: "body",
        },
        {
          as: "curator",
          method: "GET",
          path: "/api/requests?group=batch&batch=00000014-0000-7000-8000-000000000143",
          compare: "body",
        },
      ],
    },
    {
      name: "e-decision-refusals",
      calls: [
        {
          as: "curator",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000022/approve",
          requestBody: {
            categoryId: "00000005-0000-7000-8000-000000000021",
            priority: "Normal",
            rescanNote: null,
          },
          compare: "body",
        },
        {
          as: "curator",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000024/approve",
          requestBody: {
            categoryId: "00000005-0000-7000-8000-000000000021",
            priority: "Normal",
            rescanNote: null,
          },
          compare: "body",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/requests/00000016-0000-7000-8000-000000000025/approve",
          requestBody: {
            categoryId: "00000005-0000-7000-8000-000000000021",
            priority: "Normal",
            rescanNote: null,
          },
          compare: "body",
        },
      ],
    },
  ],
} as const;

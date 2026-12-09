export default {
  seed: "base",
  moment: "2026-12-09T08:00:00.000Z",
  mask: "none",
  scenarios: [
    {
      name: "reads-public-announcement-and-management",
      calls: [
        { as: "reader", method: "GET", path: "/api/announcement", compare: "body" },
        {
          as: "admin",
          method: "PUT",
          path: "/api/announcement",
          requestBody: {
            texts: { cs: " ", en: " " },
            severity: "warning",
            showUntil: null,
          },
          compare: "code",
        },
        {
          as: "admin",
          method: "PUT",
          path: "/api/announcement",
          requestBody: {
            texts: { cs: "Oznámení." },
            severity: "warning",
            showUntil: "2026-12-08T17:00:00.000Z",
          },
          compare: "code",
        },
        {
          as: "admin",
          method: "PUT",
          path: "/api/announcement",
          requestBody: {
            texts: { cs: "Katalog se kopíruje.", en: "The catalog is being copied." },
            severity: "warning",
            showUntil: "2026-12-12T17:00:00.000Z",
          },
          compare: "body",
        },
        { as: "reader", method: "GET", path: "/api/announcement", compare: "body" },
        { as: "admin", method: "DELETE", path: "/api/announcement", compare: "code" },
      ],
    },
  ],
};

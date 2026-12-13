const profiles = [
  "admin",
  "curator",
  "digitization",
  "staff",
  "reader",
  "no-access",
  "project-user",
] as const;
const watchlistRead = (as: (typeof profiles)[number]) => ({
  as,
  method: "GET",
  path: "/api/watchlists?view=documents",
  compare: "body",
});
const watchlistChangesRead = (as: (typeof profiles)[number]) => ({
  as,
  method: "GET",
  path: "/api/watchlists/changes",
  compare: "body",
});
const subscription = {
  endpoint: "https://push.example/recording-browser",
  keys: { p256dh: "recording-key", auth: "recording-secret" },
};
const draft = {
  names: { cs: "Záznamový seznam", en: "Recording watchlist" },
  view: "documents",
  audience: { kind: "personal" },
  filter: { q: "recording-watchlist-unique" },
};
const sharedDraft = {
  ...draft,
  names: { cs: "Sdílený záznamový seznam", en: "Recording shared watchlist" },
  audience: { kind: "everyone" },
};
const invalidFilter = { ...draft, filter: { status: "Available" } };
// Reach takes the view, the filter and the audience, not the names.
const reachOf = ({ names: _names, ...rest }: typeof draft) => ({ ...rest, watchlistId: null });
const reachDraft = reachOf(draft);
const sharedReachDraft = reachOf(sharedDraft);
export default {
  seed: "base",
  moment: "2026-06-25T08:40:00.000Z",
  mask: "decisions",
  scenarios: [
    {
      name: "reads",
      calls: [
        ...profiles.flatMap((as) => [
          watchlistRead(as),
          watchlistChangesRead(as),
          { as, method: "GET", path: "/api/session/watchlist-channels", compare: "body" },
          { as, method: "GET", path: "/api/session/push-devices", compare: "body" },
        ]),
      ],
    },
    {
      name: "browser-notification-test",
      calls: [
        {
          as: "reader",
          method: "POST",
          path: "/api/session/push-devices",
          requestBody: subscription,
          compare: "body",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/push-devices/test",
          requestBody: {},
          compare: "body",
        },
      ],
    },
    {
      name: "admin-watchlist-and-push-acts",
      calls: [
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists/reach",
          requestBody: reachDraft,
          compare: "body",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists",
          requestBody: draft,
          compare: "body",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33",
          requestBody: {
            names: { cs: "Přejmenovaný záznamový seznam", en: "Recording watchlist renamed" },
          },
          compare: "body",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/viewer",
          requestBody: { position: 2, channels: { "00000010-0000-7000-8000-000000000018": true } },
          compare: "body",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/seen",
          requestBody: {},
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/watchlists?view=documents", compare: "body" },
        {
          as: "admin",
          method: "POST",
          path: "/api/session/push-devices",
          requestBody: subscription,
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/session/push-devices", compare: "body" },
        {
          as: "reader",
          method: "POST",
          path: "/api/watchlists/reach",
          requestBody: reachDraft,
          compare: "code",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/watchlists",
          requestBody: draft,
          compare: "code",
        },
        {
          as: "curator",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-c831c8e53d5c",
          requestBody: { names: { en: "Changed" } },
          compare: "code",
        },
        {
          as: "curator",
          method: "DELETE",
          path: "/api/watchlists/ff000026-0000-7000-8000-c831c8e53d5c",
          compare: "code",
        },
        {
          as: "admin",
          method: "DELETE",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33",
          compare: "body",
        },
        { as: "admin", method: "GET", path: "/api/watchlists?view=documents", compare: "body" },
      ],
    },
    {
      name: "watchlist-refusals",
      calls: [
        {
          as: "reader",
          method: "GET",
          path: "/api/watchlists?view=documents&mode=manage-system",
          compare: "code",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/watchlists/reach",
          requestBody: sharedReachDraft,
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists/reach",
          requestBody: reachOf(invalidFilter),
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists",
          requestBody: invalidFilter,
          compare: "code",
        },
        { as: "admin", method: "POST", path: "/api/watchlists", requestBody: {}, compare: "code" },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists/reach",
          requestBody: {},
          compare: "code",
        },
        {
          as: "reader",
          method: "POST",
          path: "/api/watchlists",
          requestBody: sharedDraft,
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists",
          requestBody: { ...draft, copyOf: "not-a-watchlist" },
          compare: "code",
        },
        {
          as: "admin",
          method: "POST",
          path: "/api/watchlists",
          requestBody: {
            ...draft,
            names: { en: "Duplicate personal filter" },
            filter: { priority: "Urgent,High", copy: "None" },
          },
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33",
          requestBody: { filter: { status: "Available" } },
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33",
          requestBody: {},
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33/viewer",
          requestBody: { channels: { "00000010-0000-7000-8000-000000000018": "yes" } },
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-b4c877cae7f2",
          requestBody: { audience: { kind: "personal" } },
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-10322b9e2b33",
          requestBody: { audience: { kind: "everyone" } },
          compare: "code",
        },
        {
          as: "admin",
          method: "PATCH",
          path: "/api/watchlists/ff000026-0000-7000-8000-49dcd7a68e21",
          requestBody: { filter: { priority: "Urgent,High", copy: "None" } },
          compare: "code",
        },
      ],
    },
    {
      name: "czech-watchlist-name",
      calls: [
        {
          as: "admin",
          method: "GET",
          path: "/api/watchlists?view=documents",
          acceptLanguage: "cs",
          compare: "body",
        },
      ],
    },
  ],
} as const;

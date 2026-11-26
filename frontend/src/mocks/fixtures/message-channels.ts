// What the Message plugins (docs/demos/shared/vera-data.js pt23, pt24; messaging.md §2) need of a
// person to reach them; the instances are Plugins' (fixtures/plugins.ts). Email needs an address
// from the user record; Slack needs a handle, the `slack_id` claim of the person's MZK Keycloak
// identity, which only those who sign in with it carry. Both hand off as a redirect, pre-filled.

export type MessageImplementation = "mailto" | "slack" | "slackBot";

// The `slack_id` claim, by user: everyone signing in with MZK Keycloak (vera-data.js users).
export const slackHandles: Readonly<Record<string, string>> = {
  "00000001-0000-7000-8000-000000000001": "jnovakova",
  "00000001-0000-7000-8000-000000000002": "msvoboda",
  "00000001-0000-7000-8000-000000000003": "pdvorak",
  "00000001-0000-7000-8000-000000000004": "ehorakova",
  "00000001-0000-7000-8000-000000000008": "knovotna",
  "00000001-0000-7000-8000-000000000009": "rsimek",
};

export const slackWorkspace = "mzk";

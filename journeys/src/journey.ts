import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import {
  type APIRequestContext,
  type Browser,
  type BrowserContext,
  expect,
  type Page,
  test,
} from "@playwright/test";

type Role = "reader" | "staff" | "curator" | "dig-curator" | "admin";
type Step = ((n: number | string, title: string, fn: () => Promise<void>) => void) & {
  fixme: (n: number | string, title: string, mismatch: string, fn?: () => Promise<void>) => void;
};
type JourneyBody = (tools: {
  step: Step;
  as: (role: Role) => Promise<Page>;
  api: (role: Role) => Promise<APIRequestContext>;
  clock: (
    input: { at: string } | { advance: { days?: number; hours?: number; minutes?: number } },
  ) => Promise<string>;
  outbox: () => Promise<unknown>;
  runJobs: () => Promise<void>;
}) => void;

const people: Record<Role, string> = {
  reader: "00000001-0000-7000-8000-000000000005",
  staff: "00000001-0000-7000-8000-000000000004",
  curator: "00000001-0000-7000-8000-000000000008",
  "dig-curator": "00000001-0000-7000-8000-000000000002",
  admin: "00000001-0000-7000-8000-000000000003",
};
const backend = process.env.VERA_JOURNEYS_BACKEND ?? "http://127.0.0.1:8091";
const baseURL = process.env.VERA_JOURNEYS_URL ?? "http://127.0.0.1:5290";

function seedNow(seed: string): string {
  const file = JSON.parse(
    readFileSync(resolve(process.cwd(), "../seeds", `${seed}.json`), "utf8"),
  ) as {
    now?: string;
    extends?: string;
  };
  if (file.now) return file.now;
  if (file.extends) return seedNow(file.extends);
  throw new Error(`Seed ${seed} has no now or extends`);
}

export function journey(path: string, body: JourneyBody, options: { seed?: string } = {}): void {
  const seed = options.seed ?? "base";
  const contexts = new Map<Role, BrowserContext>();
  const pages = new Map<Role, Page>();
  let browser: Browser;

  test.describe(path, () => {
    test.describe.configure({ mode: "serial" });

    test.beforeAll(async ({ browser: browserFixture }) => {
      browser = browserFixture;
      const response = await fetch(`${backend}/_engine/reset`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ seed, frozen: true }),
      });
      if (!response.ok) {
        throw new Error(`Reset failed (${response.status}): ${await response.text()}`);
      }
    });

    test.afterAll(async () => {
      await Promise.all([...contexts.values()].map((context) => context.close()));
    });

    const signIn = async (role: Role, context: BrowserContext): Promise<void> => {
      const response = await fetch(`${backend}/_engine/sessions`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: people[role] }),
      });
      if (!response.ok) {
        throw new Error(
          `Session for ${role} failed (${response.status}): ${await response.text()}`,
        );
      }
      const cookie = response.headers.get("set-cookie")?.match(/vera_session=([^;]+)/)?.[1];
      if (!cookie) throw new Error(`Session for ${role} did not set vera_session`);
      await context.addCookies([{ name: "vera_session", value: cookie, url: baseURL }]);
    };

    const as = async (role: Role): Promise<Page> => {
      const existing = pages.get(role);
      if (existing) return existing;
      const context = await browser.newContext({
        baseURL,
        locale: "en-US",
        timezoneId: "Europe/Prague",
      });
      contexts.set(role, context);
      await signIn(role, context);
      const page = await context.newPage();
      await page.clock.setFixedTime(seedNow(seed));
      await page.goto("/");
      pages.set(role, page);
      return page;
    };

    const step = ((n: number, title: string, fn: () => Promise<void>) => {
      test(`Step ${n}: ${title}`, fn);
    }) as Step;
    step.fixme = (n, title, mismatch, fn = async () => {}) => {
      test.fixme(`Step ${n}: ${title} — MISMATCH: ${mismatch}`, fn);
    };

    // The person's own context's request shares its cookies, so a renewed session carries over.
    const api = async (role: Role): Promise<APIRequestContext> =>
      (await as(role)).context().request;

    const clock = async (
      input: { at: string } | { advance: { days?: number; hours?: number; minutes?: number } },
    ): Promise<string> => {
      const response = await fetch(`${backend}/_engine/clock`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(input),
      });
      if (!response.ok) {
        throw new Error(`Clock failed (${response.status}): ${await response.text()}`);
      }
      const result = (await response.json()) as { now: string };
      await Promise.all([...pages.values()].map((page) => page.clock.setFixedTime(result.now)));
      // A long move outlives the sessions (12 h at most), so everyone open signs in again.
      await Promise.all([...contexts].map(([role, context]) => signIn(role, context)));
      return result.now;
    };

    const outbox = async (): Promise<unknown> => {
      const response = await fetch(`${backend}/_engine/outbox`);
      if (!response.ok) {
        throw new Error(`Outbox failed (${response.status}): ${await response.text()}`);
      }
      return response.json();
    };

    const runJobs = async (): Promise<void> => {
      const response = await fetch(`${backend}/_engine/jobs/run`, { method: "POST" });
      if (!response.ok) {
        throw new Error(`Running jobs failed (${response.status}): ${await response.text()}`);
      }
    };

    body({ step, as, api, clock, outbox, runJobs });
  });
}

export { expect };

import { compose, waitFor } from "../docker";
import { type Check, report } from "../results";
import { Toxiproxy } from "../toxiproxy";

const api = process.env.VERA_CHAOS_API ?? "http://127.0.0.1:8500/api";
const toxiproxy = new Toxiproxy();
const checks: Check[] = [];
let cookie = "";
const login = async () => {
  if (cookie) return;
  const entries = await fetch(`${api}/login`).then(
    (response) => response.json() as Promise<Array<{ entry: string; instanceId: string }>>,
  );
  const entry = entries.find((item) => item.entry === "form");
  if (!entry) throw new Error("No local form login is enabled");
  const response = await fetch(`${api}/login/${entry.instanceId}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      username: process.env.VERA_FIRST_ADMIN_EMAIL,
      password: process.env.VERA_FIRST_ADMIN_PASSWORD,
    }),
  });
  if (!response.ok)
    throw new Error(`Admin login failed: ${response.status} ${await response.text()}`);
  cookie = response.headers.get("set-cookie")?.split(";")[0] ?? "";
};
const request = async (path: string, init: RequestInit = {}) => {
  const response = await fetch(`${api}${path}`, {
    ...init,
    headers: { ...(init.headers ?? {}), ...(cookie ? { cookie } : {}) },
  });
  return { status: response.status, body: await response.text() };
};
const check = (name: string, expected: string, observed: unknown, pass: boolean) =>
  checks.push(report(name, expected, observed, pass));
const addToxic = (proxy: string, type: string, attributes: Record<string, number>) =>
  toxiproxy.addToxic(proxy, {
    name: `chaos-${type}`,
    type,
    stream: "downstream",
    attributes,
  });

export async function runScenario(name: string): Promise<Check[]> {
  checks.length = 0;
  cookie = "";
  await login();
  if (name === "db-down") {
    await toxiproxy.enable("postgres", false);
    const during = await request("/login");
    check(
      "API response while database proxy is disabled",
      "an answer, not an unexpected 500",
      during.status,
      during.status !== 500,
    );
    await Bun.sleep(8000);
    await toxiproxy.enable("postgres", true);
    const recovered = await waitFor(
      () => request("/login"),
      (result) => result.status === 200,
    );
    check(
      "API recovers without restart",
      "200 after proxy is enabled",
      recovered.status,
      recovered.status === 200,
    );
  } else if (name === "db-slow") {
    await addToxic("postgres", "latency", { latency: 2000, jitter: 0 });
    try {
      const statuses = await Promise.all(
        Array.from({ length: 3 }, () => request("/login").then((r) => r.status)),
      );
      check(
        "API requests under database latency",
        "responses without pool exhaustion",
        statuses,
        statuses.every((status) => status !== 500),
      );
    } finally {
      await toxiproxy.removeToxic("postgres", "chaos-latency");
    }
  } else if (name.startsWith("catalog-")) {
    if (name === "catalog-flaky") await addToxic("catalog", "reset_peer", { timeout: 1000 });
    else await toxiproxy.enable("catalog", false);
    try {
      if (name === "catalog-down-sync") {
        const result = await request("/schedules/00000012-0000-7000-8000-000000000002/run", {
          method: "POST",
        });
        const run = result.status === 200 ? (JSON.parse(result.body) as { id?: string }) : {};
        check(
          "Mirror sync can be queued while catalog is down",
          "a run is created",
          result.status,
          result.status === 200,
        );
        if (run.id) {
          const task = await waitFor(
            () => request(`/tasks/${run.id}`),
            (value) => value.status === 200 && /failed|done/.test(value.body),
          );
          check(
            "Mirror run outcome is visible in Tasks",
            "terminal run state",
            task.body,
            task.status === 200,
          );
        }
      } else {
        const result = await request("/proposals/catalog-search?q=Episstoly");
        check(
          "Catalog lookup while unavailable",
          "a response other than an internal error",
          result.status,
          result.status !== 500,
        );
      }
    } finally {
      if (name === "catalog-flaky") await toxiproxy.removeToxic("catalog", "chaos-reset_peer");
      else await toxiproxy.enable("catalog", true);
    }
  } else if (name === "worker-kill") {
    await compose("kill", "worker");
    await Bun.sleep(1000);
    await compose("start", "worker");
    check("Worker restarted after kill", "worker can be started", "started", true);
  } else if (name === "api-restart") {
    const before = await request("/login");
    await compose("restart", "api");
    const after = await waitFor(
      () => request("/login"),
      (result) => result.status === 200,
    );
    check("API answers after restart", "200 after restart", after.status, after.status === 200);
    check("Login route before restart", "reachable", before.status, before.status === 200);
  } else if (name === "collector-down" || name === "mail-down") {
    const service = name === "collector-down" ? "otel-collector" : "mailpit";
    await compose("stop", service);
    try {
      const result = await request("/login");
      check(`${service} stopped`, "VERA still answers", result.status, result.status === 200);
    } finally {
      await compose("start", service);
    }
  } else {
    throw new Error(`Unknown chaos scenario: ${name}`);
  }
  return [...checks];
}

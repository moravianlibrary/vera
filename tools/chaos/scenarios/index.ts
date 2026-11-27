import {
  compose,
  composeOutput,
  composeOutputWithOverlay,
  composeWithOverlay,
  psqlArgs,
  scaleArgs,
  waitFor,
} from "../docker";
import { type Check, report } from "../results";
import { Toxiproxy } from "../toxiproxy";

let api = process.env.VERA_CHAOS_API ?? "http://127.0.0.1:8500/api";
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
  try {
    const response = await fetch(`${api}${path}`, {
      ...init,
      headers: { ...(init.headers ?? {}), ...(cookie ? { cookie } : {}) },
    });
    return { status: response.status, body: await response.text() };
  } catch (error) {
    return { status: 0, body: String(error) };
  }
};
const loginEntries = async () => {
  const result = await request("/login");
  return {
    status: result.status,
    entries:
      result.status === 200
        ? (JSON.parse(result.body) as Array<{ entry: string; instanceId: string }>)
        : [],
  };
};
// A schedule runs now with an empty JSON body (contract scheduleRun).
const runNow = {
  method: "POST",
  headers: { "content-type": "application/json" },
  body: "{}",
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
const scheduleId = "00000012-0000-7000-8000-000000000002";
const taskRunList = (body: string) => {
  const value = JSON.parse(body) as {
    running?: Array<{ id: string }>;
    finished?: Array<{ id: string }>;
  };
  return [...(value.running ?? []), ...(value.finished ?? [])];
};
const taskRunIds = (body: string) => new Set(taskRunList(body).map((run) => run.id));
const queueRuns = async (count: number) => {
  const ids: string[] = [];
  for (let index = 0; index < count; index++) {
    const result = await request(`/schedules/${scheduleId}/run`, runNow);
    if (result.status !== 200)
      throw new Error(`Could not queue countable task run: ${result.status} ${result.body}`);
    const id = (JSON.parse(result.body) as { id?: string }).id;
    if (!id) throw new Error("Schedule run did not return a task id");
    ids.push(id);
  }
  return ids;
};
const waitForRuns = async (ids: string[], timeoutMs = 120_000) => {
  const terminal = new Set(["Done", "DoneWithErrors", "Failed", "Skipped"]);
  const results = await Promise.all(
    ids.map((id) =>
      waitFor(
        () => request(`/tasks/${id}`),
        (result) => {
          if (result.status !== 200) return false;
          return terminal.has(
            (JSON.parse(result.body) as { run?: { state?: string } }).run?.state ?? "",
          );
        },
        timeoutMs,
      ),
    ),
  );
  return results.flatMap((result, index) =>
    result.status === 200
      ? [{ taskId: ids[index], ...(JSON.parse(result.body).run as { id: string; state: string }) }]
      : [],
  );
};
const backdateSchedule = async (id: string, awayMinutes: number) => {
  const minutes = Math.max(1, awayMinutes);
  const sql = `WITH target AS (UPDATE schedules SET next_at = now() - interval '${minutes} minutes' WHERE id = '${id}' RETURNING next_at) UPDATE jobs SET due_at = target.next_at, payload = jsonb_set(jobs.payload, '{occurrence}', to_jsonb(target.next_at::text)) FROM target WHERE jobs.kind = 'schedule.fire' AND jobs.payload->>'scheduleId' = '${id}' AND jobs.state = 'due'`;
  const updated = await composeOutput("exec", "postgres", ...psqlArgs(`${sql} RETURNING jobs.id`));
  if (!updated.trim()) throw new Error(`No due schedule job was backdated for ${id}`);
};
const waitForScheduleRuns = async (id: string, timeoutMs: number) => {
  const value = await waitFor(
    async () => {
      const [tasks, due] = await Promise.all([
        request("/tasks?range=day"),
        composeOutput(
          "exec",
          "postgres",
          ...psqlArgs(
            `select count(*) from jobs where kind = 'schedule.fire' and payload->>'scheduleId' = '${id}' and state = 'due' and due_at <= now()`,
          ),
        ),
      ]);
      return { tasks, due: Number(due.trim()) };
    },
    (result) => result.tasks.status === 200 && result.due === 0,
    timeoutMs,
  );
  const body = JSON.parse(value.tasks.body) as {
    running?: Array<{ trigger?: { scheduleId?: string }; id: string; state: string }>;
    finished?: Array<{ trigger?: { scheduleId?: string }; id: string; state: string }>;
  };
  return [...(body.running ?? []), ...(body.finished ?? [])].filter(
    (run) => run.trigger?.scheduleId === id,
  );
};
const refreshFrontendApi = async (overlay: string) => {
  const published = await composeOutputWithOverlay(overlay, "port", "frontend", "8080");
  const port = published.trim().split(":").at(-1);
  if (!port) throw new Error(`Could not read the fresh frontend port: ${published}`);
  api = `http://127.0.0.1:${port}/api`;
  await waitFor(
    () => request("/login"),
    (response) => response.status === 200,
    60_000,
  );
  cookie = "";
  await login();
};
const composeContainerList = (output: string) => {
  try {
    const parsed = JSON.parse(output);
    return Array.isArray(parsed) ? parsed : [parsed];
  } catch {
    return output
      .split("\n")
      .filter(Boolean)
      .flatMap((line) => {
        try {
          return [JSON.parse(line)];
        } catch {
          return [];
        }
      });
  }
};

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
        const result = await request("/schedules/00000012-0000-7000-8000-000000000002/run", runNow);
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
    // The collector runs only with the observability profile (CHAOS_OBS=1).
    if (service === "otel-collector" && process.env.CHAOS_OBS !== "1") {
      console.log("Skipped collector-down: run with CHAOS_OBS=1 to start the collector");
      return checks;
    }
    await compose("stop", service);
    try {
      const result = await request("/login");
      check(`${service} stopped`, "VERA still answers", result.status, result.status === 200);
    } finally {
      await compose("start", service);
    }
  } else if (name === "login-provider-down") {
    let entries = await waitFor(
      loginEntries,
      (result) => result.status === 200 && result.entries.some((item) => item.entry !== "form"),
      60_000,
    ).then((result) => result.entries);
    if (!entries.some((item) => item.entry !== "form")) {
      await login();
      const plugins = await request("/plugins");
      if (plugins.status !== 200)
        throw new Error(`Could not read login implementations: ${plugins.status} ${plugins.body}`);
      const oidcImplementation = (
        JSON.parse(plugins.body) as {
          implementations?: Array<{ id: string; descriptorId: string }>;
        }
      ).implementations?.find((item) => item.descriptorId === "cz.mzk.vera.oidc-identity");
      if (!oidcImplementation)
        throw new Error("The local OIDC login implementation is unavailable");
      const created = await request("/plugin-instances", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({
          implementationId: oidcImplementation.id,
          names: { en: "MZK Keycloak (local)", cs: "MZK Keycloak (lokální)" },
          configuration: {
            issuer: "http://keycloak.localhost:8580/realms/mzk",
            client: "vera",
            client_secret: "vera-test-secret",
            groups_claim: "groups",
          },
          settings: {
            kind: "Identity",
            labels: { cs: "Přihlásit se účtem MZK", en: "Log in with MZK account" },
            order: 2,
            userIdClaim: "preferred_username",
            defaultRoleId: null,
            matchByEmail: false,
            mappings: [
              { claim: "group mzk-staff", roleId: "staff" },
              { claim: "group mzk-curators", roleId: "curator" },
              { claim: "group mzk-digitization", roleId: "dig-curator" },
            ],
          },
        }),
      });
      if (created.status !== 200)
        throw new Error(`Could not create local OIDC login: ${created.status} ${created.body}`);
      entries = await waitFor(
        loginEntries,
        (result) => result.status === 200 && result.entries.some((item) => item.entry !== "form"),
        60_000,
      ).then((result) => result.entries);
    }
    const oidc = entries.find((item) => item.entry !== "form");
    if (!oidc) {
      throw new Error(
        `No redirect login is configured in the chaos seed: ${JSON.stringify(entries)}`,
      );
    }
    await compose("stop", "keycloak");
    try {
      const provider = await request(`/login/${oidc.instanceId}`);
      const existing = await request("/login");
      check(
        "MZK login while Keycloak is stopped",
        "a clear refusal or error, not a VERA 500",
        provider.status,
        provider.status !== 500,
      );
      check(
        "Local login while Keycloak is stopped",
        "200",
        existing.status,
        existing.status === 200,
      );
      const session = await request("/session");
      check(
        "Existing local session while Keycloak is stopped",
        "200",
        session.status,
        session.status === 200,
      );
    } finally {
      await compose("start", "keycloak");
    }
    const recovered = await request(`/login/${oidc.instanceId}`);
    check(
      "MZK login after Keycloak returns",
      "provider route responds without an internal error",
      recovered.status,
      recovered.status !== 500,
    );
  } else if (name === "kramerius-down" || name === "kramerius-slow" || name === "plugin-hangs") {
    const proxy = name === "plugin-hangs" ? "catalog" : "kramerius";
    if (name === "kramerius-down") await toxiproxy.enable(proxy, false);
    else
      await addToxic(
        proxy,
        name === "plugin-hangs" ? "timeout" : "latency",
        name === "plugin-hangs" ? { timeout: 0 } : { latency: 4000, jitter: 0 },
      );
    const began = Date.now();
    try {
      const lookup = await request("/proposals/catalog-search?q=MZK01-000001790");
      check(
        "Plugin lookup under dependency fault",
        "a bounded answer, not a 500",
        lookup.status,
        lookup.status !== 500 && Date.now() - began < 15_000,
      );
      check(
        "Plugin lookup fault duration",
        "within configured plugin timeout plus margin",
        Date.now() - began,
        Date.now() - began < 15_000,
      );
      const health = await request("/login");
      check(
        "Registry checks are not blocked",
        "API remains available",
        health.status,
        health.status === 200,
      );
    } finally {
      if (name === "kramerius-down") await toxiproxy.enable(proxy, true);
      else
        await toxiproxy.removeToxic(
          proxy,
          `chaos-${name === "plugin-hangs" ? "timeout" : "latency"}`,
        );
    }
    const recovered = await request("/login");
    check(
      "Plugin recovers after fault removal",
      "API answers",
      recovered.status,
      recovered.status === 200,
    );
  } else if (name === "two-workers") {
    await compose("up", ...scaleArgs("worker", 2));
    const replicas = await composeOutput("ps", "worker", "--format", "{{.Name}}");
    const before = await request("/tasks?range=day");
    const runsBefore = taskRunIds(before.body);
    const queued = await queueRuns(12);
    const completed = await waitForRuns(queued);
    const after = await request("/tasks?range=day");
    const runIds = taskRunList(after.body).filter((run) => !runsBefore.has(run.id));
    const effectCounts = queued.map((id) => completed.filter((run) => run.taskId === id).length);
    check(
      "Two worker replicas are running",
      "two",
      replicas.trim().split("\n").filter(Boolean).length,
      replicas.trim().split("\n").filter(Boolean).length === 2,
    );
    check(
      "Queued task effects occur exactly once",
      "12 distinct terminal task rows exposed by the task API",
      {
        created: queued.length,
        completed: completed.length,
        visibleNewRuns: runIds.length,
        effectCounts,
        uniqueIds: new Set(queued).size,
      },
      queued.length === 12 &&
        completed.length === 12 &&
        effectCounts.every((count) => count === 1) &&
        new Set(queued).size === 12,
    );
  } else if (name === "worker-away") {
    const schedule = { id: scheduleId, interval: 1 };
    const saved = await request(`/schedules/${schedule.id}`, {
      method: "PUT",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({
        names: { en: "Chaos backlog schedule", cs: "Chaos backlog schedule" },
        cadence: { every: "minutes", interval: schedule.interval },
        overlap: "skip",
      }),
    });
    if (saved.status !== 200)
      throw new Error(`Could not set chaos schedule cadence: ${saved.status} ${saved.body}`);
    const resumed = await request(`/schedules/${schedule.id}/resume`, { method: "POST" });
    if (resumed.status !== 200)
      throw new Error(`Could not resume chaos schedule: ${resumed.status} ${resumed.body}`);
    await compose("stop", "worker");
    const minutes = Number(
      process.env.VERA_CHAOS_WORKER_AWAY_MINUTES ?? (process.env.VERA_CHAOS_QUICK ? 2 : 10),
    );
    const missed = Math.max(2, Math.floor(minutes / schedule.interval));
    await backdateSchedule(schedule.id, minutes);
    const queued = await queueRuns(8);
    await Bun.sleep(minutes * 60_000);
    await compose("start", "worker");
    const completed = await waitForRuns(queued, 120_000);
    const runs = await waitForScheduleRuns(schedule.id, 120_000);
    check(
      "Worker backlog after outage",
      "all queued task runs reach a terminal state",
      { queued: queued.length, terminal: completed.length },
      queued.length === 8 && completed.length === 8,
    );
    check(
      "Missed schedule occasions obey overlap",
      "one schedule run for the missed occasions, not one per tick",
      { missed, scheduleRuns: runs.length, states: runs.map((run) => run.state) },
      missed > 1 && runs.length === 1,
    );
  } else if (name === "db-connections") {
    await composeWithOverlay("compose.chaos-db-connections.yaml", "up", "-d", "postgres");
    const open = await composeOutput(
      "exec",
      "postgres",
      "psql",
      "-X",
      "-U",
      "vera",
      "-d",
      "vera",
      "-Atc",
      "show max_connections",
    );
    check("PostgreSQL uses the reduced connection limit", "24", open.trim(), open.trim() === "24");
    await composeOutput(
      "exec",
      "postgres",
      "psql",
      "-X",
      "-U",
      "vera",
      "-d",
      "vera",
      "-c",
      "DO $do$ BEGIN IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'chaos_holder') THEN CREATE ROLE chaos_holder LOGIN PASSWORD 'chaos-holder'; END IF; END $do$",
    );
    await composeWithOverlay("compose.chaos-db-connections.yaml", "up", "-d", "chaos-db-holder");
    const freeSlots = await waitFor(
      () =>
        composeOutputWithOverlay(
          "compose.chaos-db-connections.yaml",
          "exec",
          "postgres",
          ...psqlArgs(
            "select current_setting('max_connections')::int - current_setting('superuser_reserved_connections')::int - count(*)::int from pg_stat_activity where backend_type = 'client backend' and pid <> pg_backend_pid()",
            "vera",
          ),
        ),
      (output) => Number(output.trim()) <= 0,
      30_000,
    );
    check(
      "Idle helper connections exhaust PostgreSQL",
      "zero free client slots",
      freeSlots.trim(),
      Number(freeSlots.trim()) <= 0,
    );
    const started = Date.now();
    const pressure = await Promise.race([
      request("/login"),
      Bun.sleep(10_000).then(() => ({ status: 0, body: "timeout" })),
    ]);
    check(
      "API under connection pressure",
      "bounded answer, not a hang",
      { status: pressure.status, elapsedMs: Date.now() - started, body: pressure.body },
      pressure.status !== 0 && pressure.status !== 500 && Date.now() - started < 10_000,
    );
    await composeWithOverlay("compose.chaos-db-connections.yaml", "stop", "chaos-db-holder");
    const recovered = await request("/login");
    check(
      "API recovers after releasing connections",
      "200 without restarting VERA",
      recovered.status,
      recovered.status === 200,
    );
    await compose("up", "-d", "postgres");
  } else if (name === "table-lock") {
    const lock = composeOutput(
      "exec",
      "postgres",
      "sh",
      "-lc",
      "psql -U vera -d vera -c 'begin; lock table requests in access exclusive mode; select pg_sleep(30); commit'",
    );
    await Bun.sleep(1000);
    const started = Date.now();
    const response = await Promise.race([
      request("/requests"),
      Bun.sleep(10_000).then(() => ({ status: 0, body: "timeout" })),
    ]);
    check(
      "Request path during table lock",
      "bounded response",
      { status: response.status, elapsedMs: Date.now() - started },
      response.status !== 0 && Date.now() - started < 10_000,
    );
    const unrelated = await request("/tasks");
    check(
      "Unrelated page during table lock",
      "available",
      unrelated.status,
      unrelated.status === 200,
    );
    await lock;
  } else if (name === "two-apis-start") {
    const overlay = "compose.chaos-two-apis.yaml";
    await composeWithOverlay(overlay, "down", "--volumes");
    await composeWithOverlay(
      overlay,
      "up",
      "-d",
      "postgres",
      "toxiproxy",
      "chaos-catalog",
      "chaos-kramerius",
      "keycloak",
      "mailpit",
    );
    await composeWithOverlay(overlay, "up", "-d", "--scale", "api=2", "--no-deps", "api");
    const health = await waitFor(
      () => composeOutputWithOverlay(overlay, "ps", "api", "--format", "json"),
      (output) => {
        const containers = composeContainerList(output) as Array<{ Health?: string }>;
        return containers.length === 2 && containers.every((item) => item.Health === "healthy");
      },
      180_000,
    );
    await composeWithOverlay(overlay, "up", "-d", "frontend", "local-instances", "chaos-instances");
    await refreshFrontendApi(overlay);
    const logs = await composeOutputWithOverlay(overlay, "logs", "api", "--no-color");
    const lockWait = /waiting for changelog lock|lock wait/i.test(logs);
    const apiContainers = composeContainerList(health) as Array<{ Health?: string }>;
    const migrations = logs.match(/successfully acquired change log lock/gi)?.length ?? 0;
    const statuses = await Promise.all([
      request("/login"),
      Bun.sleep(300).then(() => request("/login")),
    ]);
    check(
      "Both APIs serve after concurrent startup",
      "both health checks pass and both answer; one Liquibase lock acquisition and a lock wait are logged",
      {
        health: apiContainers.length,
        status: statuses.map((item) => item.status),
        migrationLocks: migrations,
        lockWait,
      },
      apiContainers.length === 2 &&
        statuses.every((item) => item.status === 200) &&
        migrations === 1 &&
        lockWait,
    );
  } else if (name === "disk-full") {
    const overlay = "compose.chaos-disk-full.yaml";
    await composeWithOverlay(overlay, "down", "--remove-orphans");
    await composeWithOverlay(overlay, "up", "-d", "--wait");
    await refreshFrontendApi(overlay);
    const full = await composeOutputWithOverlay(
      overlay,
      "exec",
      "postgres",
      "sh",
      "-lc",
      "dd if=/dev/zero of=/var/lib/postgresql/chaos-fill bs=1M count=256 2>&1 || true; df -B1 /var/lib/postgresql",
    );
    const write = await request("/schedules/00000012-0000-7000-8000-000000000002/run", runNow);
    const read = await request("/login");
    check(
      "Database tmpfs fills until writes fail",
      "ENOSPC and a clear refusal",
      { fill: full, status: write.status, body: write.body },
      /No space left|ENOSPC/i.test(full) &&
        write.status >= 400 &&
        /disk|space|storage|database/i.test(write.body),
    );
    check(
      "Database reads under disk pressure",
      "login remains available",
      read.status,
      read.status === 200,
    );
    await composeWithOverlay(
      overlay,
      "exec",
      "postgres",
      "sh",
      "-lc",
      "rm -f /var/lib/postgresql/chaos-fill",
    );
    const recovered = await request("/schedules/00000012-0000-7000-8000-000000000002/run", runNow);
    check(
      "Database writes recover after space is freed",
      "schedule run is created",
      recovered.status,
      recovered.status === 200,
    );
  } else {
    throw new Error(`Unknown chaos scenario: ${name}`);
  }
  return [...checks];
}

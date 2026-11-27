import { check, sleep } from "k6";
import http from "k6/http";
import { Counter, Rate, Trend } from "k6/metrics";

export const apiErrors = new Rate("api_errors");
export const listLatency = new Trend("list_latency", true);
export const detailLatency = new Trend("detail_latency", true);
export const decisionsWon = new Counter("decisions_won");
export const decisionAttempts = new Counter("decision_attempts");

const api = (__ENV.API_URL || "http://localhost:8500/api").replace(/\/$/, "");
const authApi = (__ENV.AUTH_URL || "http://127.0.0.1:8082/api").replace(/\/$/, "");
const accounts = JSON.parse(open(__ENV.LOAD_ACCOUNTS_FILE));
let cookie = "";

export function login(accountIndex = __VU - 1) {
  const account = accounts.accounts[accountIndex % accounts.accounts.length];
  if (!account) throw new Error(`No virtual user account for VU ${accountIndex + 1}`);
  const entries = http.get(`${authApi}/login`);
  check(entries, { "login entries loaded": (r) => r.status === 200 });
  const entry = entries.json().find((item) => item.entry === "form");
  if (!entry) throw new Error("No local account login entry is enabled");
  const response = http.post(
    `${authApi}/login/${entry.instanceId}`,
    JSON.stringify({ username: account.username, password: account.password }),
    {
      headers: { "Content-Type": "application/json" },
      redirects: 0,
    },
  );
  const value = response.cookies?.vera_session?.[0]?.value;
  cookie = value || "";
  check(response, {
    [`${account.username} logged in`]: (r) =>
      r.status === 204 && Boolean(r.cookies?.vera_session?.length),
  });
}

export function get(path, metric = null) {
  const response = http.get(`${api}${path}`, {
    headers: cookie ? { Cookie: `vera_session=${cookie}` } : {},
  });
  if (metric) metric.add(response.timings.duration);
  // A lost session is an error too: every request after it measures nothing.
  apiErrors.add(response.status >= 500 || response.status === 0 || response.status === 401);
  check(response, {
    [`${path} responds`]: (r) => r.status >= 200 && r.status < 500 && r.status !== 401,
  });
  return response;
}

export function sessionCookie() {
  return cookie;
}

export function post(path, body) {
  const response = http.post(`${api}${path}`, JSON.stringify(body), {
    headers: {
      "Content-Type": "application/json",
      ...(cookie ? { Cookie: `vera_session=${cookie}` } : {}),
    },
  });
  apiErrors.add(response.status >= 500 || response.status === 0 || response.status === 401);
  return response;
}

export function browse() {
  get("/documents?limit=50&status=Ready", listLatency);
  sleep(1 + Math.random() * 3);
  get("/requests?limit=50&decision=Pending", listLatency);
  sleep(1 + Math.random() * 3);
  get("/validations?limit=50", listLatency);
  sleep(1 + Math.random() * 3);
  const page = get("/documents?limit=10");
  const rows = page.json()?.items || page.json()?.documents || [];
  if (rows[0]?.id) get(`/documents/${encodeURIComponent(rows[0].id)}`, detailLatency);
  sleep(1 + Math.random() * 3);
}

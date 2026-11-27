import { login, post } from "./common.js";
export const options = { vus: 20, iterations: 20, thresholds: { api_errors: ["rate<0.001"] } };
export default function () {
  if (__ITER === 0) login();
  const items = Array.from({ length: 50 }, (_, i) => ({
    catalogId: `LOAD-${__VU}-${i}-${Date.now()}`,
    unit: null,
    reason: null,
    approval: null,
  }));
  post("/proposals", {
    items,
    reason: "Performance test",
    projectId: null,
    batchName: `Load burst ${__VU}`,
    approval: null,
    entrySourceId: null,
  });
}

import { browse, get, login, post } from "./common.js";
export const options = {
  vus: Number(__ENV.VUS || 50),
  duration: __ENV.DURATION || "5m",
  thresholds: {
    list_latency: ["p(95)<500"],
    detail_latency: ["p(95)<300"],
    api_errors: ["rate<0.001"],
  },
};
export default function () {
  if (__ITER === 0) {
    login();
    const plugins = get("/plugin-instances").json() || [];
    for (const plugin of plugins.filter((item) =>
      /mirror|catalog/i.test(`${item.name} ${item.implementationId}`),
    )) {
      post(`/plugin-instances/${encodeURIComponent(plugin.id)}/run`, {});
    }
    const pending = get("/validations?limit=100").json();
    const rows = pending?.items || pending?.rows || [];
    for (const row of rows.slice(0, 50)) {
      const id = row.iterationId || row.id;
      if (id) post(`/iterations/${encodeURIComponent(id)}/recheck`, {});
    }
  }
  get("/tasks?limit=100");
  browse();
}

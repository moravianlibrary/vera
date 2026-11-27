import { browse, login } from "./common.js";
export const options = {
  vus: Number(__ENV.VUS || 50),
  duration: __ENV.DURATION || "2m",
  thresholds: {
    list_latency: ["p(95)<500"],
    detail_latency: ["p(95)<300"],
    api_errors: ["rate<0.001"],
  },
};
export default function () {
  if (__ITER === 0) login();
  browse();
}

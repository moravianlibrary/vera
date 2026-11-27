import { browse, login } from "./common.js";
export const options = {
  stages: [
    { duration: "1m", target: 200 },
    { duration: __ENV.DURATION || "2m", target: 200 },
    { duration: "1m", target: 0 },
  ],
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

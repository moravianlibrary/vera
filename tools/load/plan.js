import { get, login, post } from "./common.js";
export const options = {
  vus: Number(__ENV.VUS || 10),
  duration: __ENV.DURATION || "2m",
  thresholds: { api_errors: ["rate<0.001"] },
};
export default function () {
  if (__ITER === 0) login();
  const generators = get("/digitization-lists/generators").json() || [];
  const categories = get("/categories").json() || [];
  const generatorId = generators[0]?.id;
  if (generatorId) {
    const result = post("/digitization-lists/generate", {
      generatorId,
      pages: Number(__ENV.PLAN_PAGES || 10000),
      categoryIds: categories.slice(0, 8).map((c) => c.id),
      memberIds: [],
      intentionId: null,
      allocation: null,
    });
    if (result.status >= 200 && result.status < 300) {
      const picks = result.json()?.picks || [];
      if (picks.length)
        post("/digitization-lists", {
          name: `Load plan ${__VU}-${__ITER}`,
          startsOn: null,
          endsOn: "2027-12-31",
          targetPages: Number(__ENV.PLAN_PAGES || 10000),
          memberIds: picks.map((p) => p.item.id),
        });
    }
  }
}

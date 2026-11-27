import { login, post } from "./common.js";

const catalogIds = JSON.parse(open(__ENV.LOAD_ACCOUNTS_FILE)).targets ?? [];
// The shipped staff role proposes at most 10 items at once (proposalBatchLimit).
const perProposal = Number(__ENV.PROPOSAL_ITEMS || 10);
export const options = { vus: 20, iterations: 20, thresholds: { api_errors: ["rate<0.001"] } };
export default function () {
  if (__ITER === 0) login();
  // Each user proposes its own slice of the catalog, those not yet asked first.
  const items = Array.from({ length: perProposal }, (_, i) => ({
    type: "catalogId",
    value: catalogIds[((__VU - 1) * perProposal + i) % catalogIds.length],
    unit: null,
    reason: null,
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

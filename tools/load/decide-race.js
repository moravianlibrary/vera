import { check } from "k6";
import http from "k6/http";
import { Counter, Rate } from "k6/metrics";
import { login, sessionCookie } from "./common.js";

const data = JSON.parse(open(__ENV.LOAD_ACCOUNTS_FILE));
const curatorsPerProposal = data.curatorsPerProposal;
const raceWins = new Counter("race_wins");
const raceRefusals = new Counter("race_refusals");
const raceErrors = new Rate("race_errors");
const thresholds = { api_errors: ["rate<0.001"], race_errors: ["rate==0"], checks: ["rate==1"] };
for (const target of data.targets) {
  thresholds[`race_wins{proposal_id:${target.documentId}}`] = ["count==1"];
  thresholds[`race_refusals{proposal_id:${target.documentId}}`] = [
    `count==${curatorsPerProposal - 1}`,
  ];
}

export const options = {
  scenarios: {
    approvals: {
      executor: "per-vu-iterations",
      vus: data.targets.length * curatorsPerProposal,
      iterations: 1,
      maxDuration: "2m",
    },
  },
  thresholds,
};

const api = (__ENV.API_URL || "http://localhost:8500/api").replace(/\/$/, "");

export default function () {
  login(__VU - 1);
  const targetIndex = Math.floor((__VU - 1) / curatorsPerProposal);
  const target = data.targets[targetIndex];
  if (!target) throw new Error(`No race proposal for VU ${__VU}`);
  const response = http.post(
    `${api}/requests/${encodeURIComponent(target.documentId)}/approve`,
    JSON.stringify({ categoryId: target.categoryId, priority: "Normal", rescanNote: null }),
    { headers: { "Content-Type": "application/json", Cookie: `vera_session=${sessionCookie()}` } },
  );
  const body = response.json();
  raceErrors.add(response.status === 500 || response.status >= 500);
  const won = response.status >= 200 && response.status < 300;
  const lost = response.status === 409 && body?.code === "proposal.decided";
  const tags = { proposal_id: target.documentId };
  if (won) raceWins.add(1, tags);
  if (lost) raceRefusals.add(1, tags);
  check(response, {
    [`${target.documentId}: one approval or proposal.decided refusal`]: () => won || lost,
    [`${target.documentId}: no 500`]: (r) => r.status !== 500 && r.status < 500,
  });
}

export function teardown() {
  login(0);
  for (const target of data.targets) {
    const response = http.get(`${api}/documents/${encodeURIComponent(target.documentId)}`, {
      headers: { Cookie: `vera_session=${sessionCookie()}` },
    });
    if (response.status !== 200)
      throw new Error(
        `Could not read proposal ${target.documentId} after the race (${response.status}).`,
      );
    const detail = response.json();
    const requests = detail?.record?.requests || [];
    const iterations = detail?.record?.iterations || [];
    if (!requests.length || requests.some((request) => request.decision !== "Approved")) {
      throw new Error(`Proposal ${target.documentId} did not finish approved for every ask.`);
    }
    if (iterations.length !== target.iterationCountBefore + 1) {
      throw new Error(
        `Proposal ${target.documentId} created ${iterations.length - target.iterationCountBefore} iterations; expected exactly one.`,
      );
    }
  }
}

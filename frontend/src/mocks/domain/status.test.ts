// Status derivations, checked against the fixture iterations that were designed to exercise them.

import type { Iteration } from "@vera/domain/entities";
import { progressAfterGates } from "@vera/domain/iterations";
import {
  iterationStatusOf,
  outstandingDefects,
  statusFootnoteOf,
  validationOf,
} from "@vera/domain/status";
import { describe, expect, it } from "vitest";
import { iterations } from "@/mocks/fixtures/iterations";

function iteration(id: string): Iteration {
  const found = iterations.find((candidate) => candidate.id === id);
  if (found === undefined) {
    throw new Error(`No fixture iteration "${id}"`);
  }

  return found;
}

describe("validationOf", () => {
  it("stays approved when a re-check finds only accepted defects", () => {
    const accepted = iteration("00000018-0000-7000-8000-000000000003");

    const validation = validationOf(accepted);

    expect(validation).toBe("Approved"); // D ⊆ A
  });

  it("needs review again when a re-check finds something new", () => {
    const changedUpstream = iteration("00000018-0000-7000-8000-000000000018");

    const outstanding = outstandingDefects(changedUpstream);

    expect(validationOf(changedUpstream)).toBe("Needed");
    expect(outstanding.map((defect) => defect.key)).toEqual([
      "00000010-0000-7000-8000-000000000009:R07:260$c",
    ]); // only D \ A
  });

  it("needs review again once an acceptance is revoked, the table only appended to", () => {
    const accepted = iteration("00000018-0000-7000-8000-000000000003");
    const revoked: Iteration = {
      ...accepted,
      verdicts: [
        ...accepted.verdicts,
        {
          defectKeys: ["00000010-0000-7000-8000-000000000009:R02:pages"],
          verdict: "Revoked",
          actorId: "00000001-0000-7000-8000-000000000001",
          at: "2026-06-24T09:00:00Z",
          note: "",
          publicText: null,
        },
      ],
    };

    expect(validationOf(revoked)).toBe("Needed");
    expect(progressAfterGates(revoked)).toBe("Enqueued"); // fails a gate after Ready (V14)
  });
});

describe("iterationStatusOf", () => {
  it.each([
    ["00000018-0000-7000-8000-000000000003", "Ready"],
    ["00000018-0000-7000-8000-000000000005", "InProgress"],
    ["00000018-0000-7000-8000-000000000007", "IngestFailed"],
    ["00000018-0000-7000-8000-000000000009", "Cancelled"],
    ["00000018-0000-7000-8000-000000000010", "ReviewNeeded"],
    ["00000018-0000-7000-8000-000000000011", "ValidationDenied"],
    ["00000018-0000-7000-8000-000000000014", "Forbidden"],
    ["00000018-0000-7000-8000-000000000001", "Published"],
  ] as const)("shows %s as %s", (id, expected) => {
    const status = iterationStatusOf(iteration(id));

    expect(status).toBe(expected);
  });

  it("lets a restriction outrank an outstanding defect", () => {
    const forbiddenAndDefective = iteration("00000018-0000-7000-8000-000000000014");

    expect(validationOf(forbiddenAndDefective)).toBe("Needed");
    expect(iterationStatusOf(forbiddenAndDefective)).toBe("Forbidden"); // [STAT-badge]: restriction comes before validation
  });
});

describe("statusFootnoteOf", () => {
  it("carries a new defect beside a published badge instead of replacing it", () => {
    const published = iteration("00000018-0000-7000-8000-000000000001");

    const footnote = statusFootnoteOf(published);

    expect(footnote).toBe("ReviewNeeded"); // "Published · review needed"
  });
});

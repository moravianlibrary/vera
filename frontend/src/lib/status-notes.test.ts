// Status notes and desks, checked against the fixture iterations that were designed to exercise
// them, for both audiences.

import type { DocumentRecord } from "@vera/domain/documents";
import type { Iteration, Request } from "@vera/domain/entities";
import { describe, expect, it } from "vitest";
import { i18n } from "@/i18n";
import { deskOf, iterationNoteOf } from "@/lib/status-notes";
import { documents } from "@/mocks/fixtures/documents";
import { iterations } from "@/mocks/fixtures/iterations";
import { requests } from "@/mocks/fixtures/requests";

function iteration(id: string): Iteration {
  const found = iterations.find((candidate) => candidate.id === id);
  if (found === undefined) {
    throw new Error(`No fixture iteration "${id}"`);
  }

  return found;
}

function originOf(attempt: Iteration): Request | null {
  return requests.find((request) => request.id === attempt.requestId) ?? null;
}

function recordOf(attempt: Iteration): DocumentRecord {
  const document = documents.find((candidate) => candidate.id === attempt.documentId);
  if (document === undefined) {
    throw new Error(`No fixture document "${attempt.documentId}"`);
  }

  return {
    document,
    iterations: iterations
      .filter((candidate) => candidate.documentId === document.id)
      .toSorted((first, second) => first.attempt - second.attempt),
    requests: requests.filter((request) => request.documentId === document.id),
  };
}

describe("iterationNoteOf", () => {
  it("lists the outstanding defects for staff, in the plugin's terms", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000018");

    const note = iterationNoteOf(attempt, originOf(attempt), "staff", (id) =>
      id === "00000010-0000-7000-8000-000000000009" ? "Default ruleset" : id,
    );

    expect(note?.title).toBe("Review needed");
    expect(note?.tone).toBe("amber");
    expect(note?.text).toContain("Default ruleset R07");
  });

  it("tells a requester only that it is being checked, in public words", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000018");

    const note = iterationNoteOf(attempt, null, "public");

    expect(note?.title).toBe("Being checked");
    expect(note?.text).not.toContain("MarcComparator");
  });

  it("keeps a failed ingest from a requester", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000007");

    expect(iterationNoteOf(attempt, originOf(attempt), "staff")?.title).toBe("Could not be added");
    expect(iterationNoteOf(attempt, null, "public")).toBeNull();
  });

  it("lets a restriction outrank an outstanding defect", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000014");

    expect(iterationNoteOf(attempt, originOf(attempt), "staff")?.title).toBe("Forbidden");
  });

  it("tells a requester a restriction in the badge's word and their own language", async () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000006");

    expect(iterationNoteOf(attempt, null, "public")).toMatchObject({
      title: "Not available",
      text: "Not available for digitization (condition).",
    });
    expect(iterationNoteOf(attempt, originOf(attempt), "staff")?.text).toContain(
      "Binding unstable",
    );

    await i18n.changeLanguage("cs");
    try {
      expect(iterationNoteOf(attempt, null, "public")).toMatchObject({
        title: "Nedostupné",
        text: "Nelze digitalizovat kvůli fyzickému stavu.",
      });
    } finally {
      await i18n.changeLanguage("en");
    }
  });

  it("says VERA's own words to a requester where the rule gave none", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000006");
    const restriction = attempt.restriction;
    if (restriction === null) {
      throw new Error("IT6 is restricted");
    }

    const note = iterationNoteOf(
      { ...attempt, restriction: { ...restriction, publicText: null } },
      null,
      "public",
    );

    expect(note?.text).toBe("Not available for digitization.");
  });

  it("names a denial in review as on hold for a requester", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000011");

    expect(iterationNoteOf(attempt, originOf(attempt), "staff")?.title).toBe("Denied in review");
    expect(iterationNoteOf(attempt, null, "public")?.title).toBe("On hold");
  });

  it("warns staff of a copy found after approval", () => {
    const attempt = iteration("00000018-0000-7000-8000-000000000015");

    const note = iterationNoteOf(attempt, originOf(attempt), "staff");

    expect(note?.title).toBe("Copy found after approval");
    expect(iterationNoteOf(attempt, null, "public")).toBeNull();
  });
});

describe("deskOf", () => {
  it.each([
    ["00000018-0000-7000-8000-000000000010", "validations"],
    ["00000018-0000-7000-8000-000000000005", "lists"],
    ["00000018-0000-7000-8000-000000000007", "documents"],
    // Forbidden: it waits in review, where it may be overruled.
    ["00000018-0000-7000-8000-000000000014", "validations"],
    ["00000018-0000-7000-8000-000000000020", null],
    // A defect found after the scan sends it back to review.
    ["00000018-0000-7000-8000-000000000001", "validations"],
  ] as const)("puts %s on %s", (id, expected) => {
    expect(deskOf(recordOf(iteration(id)))).toBe(expected);
  });
});

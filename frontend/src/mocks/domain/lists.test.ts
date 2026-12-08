// A list's state from its dates, and what blocks a member after it was listed.

import type { DigitizationList } from "@vera/domain/entities";
import { isOverdue, listStateOf, memberBlockerOf, progressOnList } from "@vera/domain/lists";
import { describe, expect, it } from "vitest";
import { iterations } from "@/mocks/fixtures/iterations";
import { lists } from "@/mocks/fixtures/lists";

const running = lists.find(
  (list) => list.id === "00000015-0000-7000-8000-000002026014",
) as DigitizationList;

describe("listStateOf", () => {
  it("orders open lists first and each state newest first", () => {
    expect(lists.map(({ id }) => id)).toEqual([
      "00000015-0000-7000-8000-000002026016",
      "00000015-0000-7000-8000-000002026015",
      "00000015-0000-7000-8000-000002026014",
      "00000015-0000-7000-8000-000002026012",
    ]);
  });

  it("is Planned before the start, In progress from that day, Done only once marked", () => {
    expect(listStateOf(running, "2026-06-21")).toBe("Planned");
    expect(listStateOf(running, "2026-06-22")).toBe("InProgress");
    expect(listStateOf(running, "2026-08-01")).toBe("InProgress");
    expect(
      listStateOf(
        {
          ...running,
          done: { actorId: "00000001-0000-7000-8000-000000000002", at: "2026-07-11T09:00:00Z" },
        },
        "2026-06-01",
      ),
    ).toBe("Done");
  });

  it("gives members the progress the start says", () => {
    expect(progressOnList(running, "2026-06-21")).toBe("Planned");
    expect(progressOnList(running, "2026-06-25")).toBe("InProgress");
  });
});

describe("isOverdue", () => {
  it("is past the end and not marked Done", () => {
    expect(isOverdue(running, "2026-07-10")).toBe(false);
    expect(isOverdue(running, "2026-07-11")).toBe(true);
  });
});

describe("memberBlockerOf", () => {
  it("names a gate that fails after listing, never a scan or a clean member", () => {
    const blockerOf = (id: string) => {
      const iteration = iterations.find((candidate) => candidate.id === id);
      return iteration === undefined ? undefined : memberBlockerOf(iteration);
    };
    expect(blockerOf("00000018-0000-7000-8000-000000000025")).toBe("ReviewNeeded");
    expect(blockerOf("00000018-0000-7000-8000-000000000024")).toBeNull();
    expect(blockerOf("00000018-0000-7000-8000-000000000012")).toBeNull();
  });
});

// Who may cancel a run or run it again: whoever started it, or a grant over everyone's.

import { describe, expect, it } from "bun:test";
import type { Permission } from "./permissions";
import type { RunState } from "./tasks";
import { canCancelRun, canRunAgain } from "./tasks";

function holderWith(...permissions: Permission[]) {
  return {
    user: { id: "00000001-0000-7000-8000-000000000008" },
    grants: permissions.map((permission) => ({ permission, scope: null })),
  };
}

const run = (state: RunState, startedBy: string | null, isRerunnable = true) => ({
  state,
  startedBy,
  isRerunnable,
});

describe("canCancelRun", () => {
  it("lets whoever started it cancel it, and task.cancel anyone's", () => {
    expect(
      canCancelRun(
        holderWith("task.read_own"),
        run("Running", "00000001-0000-7000-8000-000000000008"),
      ),
    ).toBe(true);
    expect(canCancelRun(holderWith("task.read_own"), run("Running", null))).toBe(false);
    expect(canCancelRun(holderWith("task.read", "task.cancel"), run("Running", null))).toBe(true);
  });

  it("is only for a run still going", () => {
    expect(
      canCancelRun(holderWith("task.cancel"), run("Done", "00000001-0000-7000-8000-000000000008")),
    ).toBe(false);
  });
});

describe("canRunAgain", () => {
  it("is for a failed or cancelled plugin run", () => {
    const holder = holderWith("plugin.run");

    expect(canRunAgain(holder, run("Failed", "00000001-0000-7000-8000-000000000001"))).toBe(true);
    expect(canRunAgain(holder, run("Cancelled", "00000001-0000-7000-8000-000000000001"))).toBe(
      true,
    );
    expect(canRunAgain(holder, run("Done", "00000001-0000-7000-8000-000000000001"))).toBe(false);
    expect(canRunAgain(holder, run("Failed", null, false))).toBe(false);
  });

  it("needs plugin.run unless it is the person's own", () => {
    expect(
      canRunAgain(
        holderWith("task.read_own"),
        run("Failed", "00000001-0000-7000-8000-000000000008"),
      ),
    ).toBe(true);
    expect(
      canRunAgain(
        holderWith("task.read_own"),
        run("Failed", "00000001-0000-7000-8000-000000000001"),
      ),
    ).toBe(false);
  });
});

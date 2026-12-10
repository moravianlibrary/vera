import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, describe, expect, it } from "vitest";
import type { Run } from "@vera/contract/tasks";
import { RunResult } from "@/features/tasks/run-parts";
import { i18n } from "@/i18n";

const baseRun: Run = {
  id: "00000013-0000-7000-8000-000000000001",
  number: "T-1",
  what: "Catalog sync",
  source: { kind: "core", name: "VERA" },
  trigger: { kind: "manual", from: { label: "Plugins", path: "/plugins" } },
  startedBy: null,
  state: "Done",
  startedAt: "2026-06-25T08:00:00.000Z",
  finishedAt: "2026-06-25T08:01:00.000Z",
  itemCount: 0,
  doneCount: 0,
  errorCount: 0,
  secondsLeft: null,
  changes: [],
  mirror: null,
  failure: null,
  note: null,
  cancelledBy: null,
  rerunOf: null,
  isRerunnable: true,
};

afterEach(() => {
  cleanup();
  void i18n.changeLanguage("cs");
});

describe("catalog sync run result", () => {
  it("renders the mirror counts in Czech with document changes", async () => {
    await i18n.changeLanguage("cs");
    render(
      <MemoryRouter>
        <RunResult
          run={{
            ...baseRun,
            mirror: { stored: 812_000, dropped: 2 },
            changes: [{ label: "4 properties", path: "/documents" }],
          }}
        />
      </MemoryRouter>,
    );
    expect(screen.getByText(/uloženo 812\s000 záznamů do zrcadla, 2 vyřazeno/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "4 properties" })).toBeInTheDocument();
  });

  it("renders the mirror counts in English", async () => {
    await i18n.changeLanguage("en");
    render(<RunResult run={{ ...baseRun, mirror: { stored: 1, dropped: 0 } }} />);
    expect(screen.getByText("stored 1 record in the mirror, 0 dropped")).toBeInTheDocument();
  });

  it("keeps the existing nothing changed result when mirror is null", async () => {
    await i18n.changeLanguage("en");
    render(<RunResult run={baseRun} />);
    expect(screen.getByText("nothing changed")).toBeInTheDocument();
  });
});

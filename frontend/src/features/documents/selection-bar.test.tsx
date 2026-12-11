import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, describe, expect, it, vi } from "vitest";
import { SelectionBar } from "@/features/documents/selection-bar";
import { resolveSession } from "@/mocks/session";

function renderBar(
  actor: "curator" | "no-access",
  pickedIds: ReadonlySet<string> | null = new Set(["doc-1"]),
) {
  const stop = vi.fn();
  const resolved = resolveSession(actor);
  const session =
    actor === "curator"
      ? {
          ...resolved,
          grants: [
            ...resolved.grants,
            { permission: "iteration.recheck" as const, scope: "any" as const },
          ],
        }
      : resolved;
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <SelectionBar
          session={session}
          bulk={{
            canPick: true,
            pickedIds,
            picking: undefined,
            enterable: [],
            enter: vi.fn(),
            start: vi.fn(),
            stop,
            notice: null,
            dialog: null,
            startPicking: vi.fn(),
          }}
          query={{}}
          sort="title"
          total={9}
          canCreateList={false}
        />
      </MemoryRouter>
    </QueryClientProvider>,
  );
  return { stop };
}

describe("Documents selection recheck", () => {
  afterEach(() => vi.restoreAllMocks());

  it("offers recheck for selected rows and explains the count in the confirmation", async () => {
    renderBar("curator");
    fireEvent.pointerDown(screen.getByRole("button", { name: "Actions" }), {
      button: 0,
      pointerType: "mouse",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: "Recheck…" }));
    // Once for screen readers (the description), once in the dialog body.
    expect(await screen.findAllByText(/1 documents.*task/i)).toHaveLength(2);
  });

  it("uses all matching count in its confirmation", async () => {
    renderBar("curator");
    fireEvent.click(screen.getByRole("button", { name: /Pick all 9/ }));
    fireEvent.pointerDown(screen.getByRole("button", { name: "Actions" }), {
      button: 0,
      pointerType: "mouse",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: "Recheck…" }));
    expect(await screen.findAllByText(/9 documents.*task/i)).toHaveLength(2);
  });

  it("hides recheck when the session lacks its permission", () => {
    renderBar("no-access");
    fireEvent.click(screen.getByRole("button", { name: "Actions" }));
    expect(screen.queryByRole("menuitem", { name: "Recheck…" })).not.toBeInTheDocument();
  });
});

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { DropdownMenu, DropdownMenuContent } from "@/components/ui/dropdown-menu";
import { ListIntakeItems } from "@/features/documents/list-intake-actions";
import { createHandlers } from "@/mocks/handlers";
import { queryPool } from "@/mocks/lists";
import { resolveSession } from "@/mocks/session";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

describe("Documents list intake actions", () => {
  it("assesses picked rows and all matching documents, then offers active lists", async () => {
    server.use(...createHandlers("digitization"));
    const firstDocumentId = queryPool({}, undefined, resolveSession("digitization")).items[0]
      ?.document.id;
    if (!firstDocumentId) throw new Error("Expected a takeable fixture document");
    const view = (allMatching: boolean) => (
      <QueryClientProvider client={client}>
        <MemoryRouter>
          <DropdownMenu open>
            <DropdownMenuContent>
              <ListIntakeItems
                pickedIds={new Set([firstDocumentId])}
                allMatching={allMatching}
                query={{}}
              />
            </DropdownMenuContent>
          </DropdownMenu>
        </MemoryRouter>
      </QueryClientProvider>
    );
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const { rerender } = render(view(false));
    const newList = await screen.findByRole("menuitem", { name: /New list from these\s*1 of 1/ });
    expect(newList).not.toHaveAttribute("data-disabled");
    fireEvent.keyDown(screen.getByRole("menuitem", { name: /Add to list/ }), { key: "ArrowRight" });
    expect(
      await screen.findAllByRole("menuitem", { name: /Periodika|Regional weeklies|Manuscripts/ }),
    ).not.toHaveLength(0);
    expect(screen.queryByRole("menuitem", { name: /Moravica/ })).toBeNull();
    rerender(view(true));
    expect(
      await screen.findByRole("menuitem", { name: /New list from these\s*\d+ of \d+/ }),
    ).toBeInTheDocument();
  });
});

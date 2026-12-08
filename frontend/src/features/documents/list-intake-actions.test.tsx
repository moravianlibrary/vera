import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { DropdownMenu, DropdownMenuContent } from "@/components/ui/dropdown-menu";
import { ListIntakeItems } from "@/features/documents/list-intake-actions";
import { lists as listFixtures } from "@/mocks/fixtures/lists";
import { createHandlers } from "@/mocks/handlers";
import { queryPool } from "@/mocks/lists";
import { resolveSession } from "@/mocks/session";

const server = setupServer();
beforeAll(() => {
  server.listen({ onUnhandledRequest: "error" });
  Element.prototype.scrollIntoView = () => {};
  globalThis.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  };
});
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

describe("Documents list intake actions", () => {
  it("assesses picked rows and opens a searchable picker for active lists", async () => {
    server.use(...createHandlers("digitization"));
    const firstDocumentId = queryPool({}, undefined, resolveSession("digitization")).items[0]
      ?.document.id;
    const periodika = listFixtures.find((list) => list.name === "Periodika — summer run");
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
    fireEvent.click(screen.getByRole("menuitem", { name: /Add to list/ }));
    const search = await screen.findByLabelText("Search lists");
    fireEvent.change(search, { target: { value: "Periodika" } });
    expect(await screen.findByText(/Periodika/)).toBeInTheDocument();
    expect(screen.queryByText(/Moravica/)).toBeNull();
    fireEvent.click(screen.getByText(/Periodika — summer run/));
    await waitFor(() => {
      const intakeQueries = client.getQueryCache().findAll({ queryKey: ["lists", "intake"] });
      const assessments = intakeQueries.filter((queryEntry) => queryEntry.queryKey[2] !== null);
      expect(assessments).toHaveLength(2);
      expect(
        assessments.some((queryEntry) =>
          JSON.stringify(queryEntry.queryKey).includes(periodika?.id ?? "missing"),
        ),
      ).toBe(true);
    });
    rerender(view(true));
    expect(await screen.findByText("New list from these")).toBeInTheDocument();
  });
});

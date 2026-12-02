import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { ExportActions } from "@/features/exports/export-actions";
import { database } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";
import { resolveSession } from "@/mocks/session";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => {
  server.resetHandlers();
  for (const role of database.roles) role.exportRowLimit = role.id === "admin" ? null : 1000;
});
afterAll(() => server.close());

describe("Export actions", () => {
  it("offers matching profiles and disables them with the role limit reason", async () => {
    server.use(...createHandlers("admin"));
    for (const role of database.roles) role.exportRowLimit = 5000;
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <ExportActions
          session={resolveSession("admin")}
          source={{ kind: "documents" }}
          count={5001}
        />
      </QueryClientProvider>,
    );
    fireEvent.pointerDown(await screen.findByRole("button", { name: "Export…" }), {
      button: 0,
      ctrlKey: false,
    });
    const overview = await screen.findByRole("menuitem", { name: /Overview/ });
    expect(overview).toHaveAttribute("aria-disabled", "true");
    expect(overview).toHaveAttribute("title", "Over the 5000 row limit (5001 rows)");
    // EXPORT-records: the scanning export is offered only on a digitization list.
    expect(screen.queryByRole("menuitem", { name: /For scanning/ })).toBeNull();
  });

  it("offers the scanning export on a digitization list", async () => {
    server.use(...createHandlers("admin"));
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <ExportActions
          session={resolveSession("admin")}
          source={{ kind: "list", listId: "00000008-0000-7000-8000-000000000001" }}
          count={3}
        />
      </QueryClientProvider>,
    );
    fireEvent.pointerDown(await screen.findByRole("button", { name: "Export…" }), {
      button: 0,
      ctrlKey: false,
    });
    expect(await screen.findByRole("menuitem", { name: /For scanning/ })).not.toHaveAttribute(
      "aria-disabled",
    );
  });
});

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router";
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { AnnouncementPage } from "@/features/announcement/announcement-page";
import { database } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());
beforeEach(() => {
  database.announcement = null;
  server.use(...createHandlers("admin"));
});

function renderPage() {
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>
        <AnnouncementPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("System announcement page", () => {
  it("publishes and removes the current announcement", async () => {
    renderPage();
    fireEvent.change(screen.getByLabelText("Announcement text"), {
      target: { value: "Catalog copying" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Add Czech description" }));
    fireEvent.change(screen.getByLabelText("Description in Czech"), {
      target: { value: "Katalog se kopíruje" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Publish" }));
    expect(await screen.findByText("Catalog copying")).toBeInTheDocument();
    await waitFor(() => expect(database.announcement?.texts.en).toBe("Catalog copying"));
    fireEvent.click(screen.getByRole("button", { name: "Remove" }));
    await waitFor(() => expect(database.announcement).toBeNull());
  });
});

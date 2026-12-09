import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { setupServer } from "msw/node";
import { MemoryRouter } from "react-router";
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { AnnouncementStrip } from "@/features/system/announcement-strip";
import { LoginPage } from "@/features/system/login-page";
import { i18n } from "@/i18n";
import { database } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(async () => {
  server.resetHandlers();
  await i18n.changeLanguage("en");
});
afterAll(() => server.close());
beforeEach(() => {
  database.announcement = {
    texts: { cs: "Katalog se kopíruje." },
    severity: "warning",
    showUntil: "2030-12-12T17:00:00.000Z",
  };
  server.use(...createHandlers("reader"));
});

function renderStrip(page: "strip" | "login" = "strip") {
  const content = page === "login" ? <LoginPage /> : <AnnouncementStrip />;
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter>{content}</MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("System announcement strip", () => {
  it("uses the available language, the severity role and expiry, with no dismiss action", async () => {
    await i18n.changeLanguage("en");
    renderStrip();
    expect(await screen.findByRole("status")).toHaveTextContent("Katalog se kopíruje.");
    expect(screen.getByText(/Until/)).toBeInTheDocument();
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("uses status for information", async () => {
    database.announcement = {
      texts: { en: "Catalog information" },
      severity: "info",
      showUntil: null,
    };
    server.use(...createHandlers("reader"));
    renderStrip();
    expect(await screen.findByRole("status")).toHaveTextContent("Catalog information");
  });

  it("uses alert for outage and appears on login", async () => {
    database.announcement = {
      texts: { en: "Service interruption" },
      severity: "outage",
      showUntil: null,
    };
    server.use(...createHandlers("reader"));
    renderStrip("login");
    expect(await screen.findByRole("alert")).toHaveTextContent("Service interruption");
    expect(screen.queryByRole("button", { name: /close|dismiss/i })).not.toBeInTheDocument();
  });
});

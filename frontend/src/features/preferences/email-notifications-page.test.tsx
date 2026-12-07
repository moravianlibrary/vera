import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { setupServer } from "msw/node";
import { MemoryRouter, Route, Routes } from "react-router";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { EmailNotificationsPage } from "@/features/preferences/email-notifications-page";
import { database } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";
import { issueNotificationToken } from "@/mocks/notification-tokens";
import { resolveSession } from "@/mocks/session";
import { userSettingsOf } from "@/mocks/user-settings";
import { visibleWatchlists } from "@/mocks/watchlists";

const server = setupServer();
beforeAll(() => {
  server.listen({ onUnhandledRequest: "error" });
  window.matchMedia = (query) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => false,
  });
});
afterEach(() => {
  server.resetHandlers();
  window.sessionStorage.clear();
});
afterAll(() => server.close());

function open(profile: "reader" | "admin", token: string) {
  server.use(...createHandlers(profile));
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <MemoryRouter initialEntries={[`/email-notifications/${token}`]}>
        <Routes>
          <Route path="/email-notifications/:token" element={<EmailNotificationsPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const hookId = database.hooks.find((hook) => hook.recipientPreference !== null)?.id as string;
const reader = resolveSession("reader");
const watchlistId = visibleWatchlists(reader, null)[0].id;

describe("Email notification links", () => {
  it("opens hook preferences for the matching signed-in person", async () => {
    open("reader", issueNotificationToken(reader.user.id, hookId));
    expect(await screen.findByRole("link", { name: "Open preferences" })).toHaveAttribute(
      "href",
      `/preferences/notifications?hook=${hookId}`,
    );
  });

  it("opens watchlist preferences for the matching signed-in person", async () => {
    open("reader", issueNotificationToken(reader.user.id, null, watchlistId));
    expect(await screen.findByRole("link", { name: "Open preferences" })).toHaveAttribute(
      "href",
      `/preferences/watchlists?watchlist=${watchlistId}`,
    );
  });

  it("opens general notification preferences for a digest link", async () => {
    open("reader", issueNotificationToken(reader.user.id, null));
    expect(await screen.findByRole("link", { name: "Open preferences" })).toHaveAttribute(
      "href",
      "/preferences/notifications",
    );
  });

  it("tells a different signed-in person whose link it is", async () => {
    open("admin", issueNotificationToken(reader.user.id, hookId));
    expect(await screen.findByText(/This link belongs to another account/)).toBeInTheDocument();
    expect(screen.queryByRole("switch")).not.toBeInTheDocument();
  });

  it("lets a signed-out recipient stop one watchlist and change channel and hook choices", async () => {
    window.sessionStorage.setItem("vera.mock.signed-out.reader", "1");
    const token = issueNotificationToken(reader.user.id, null, watchlistId);
    open("reader", token);
    fireEvent.click(await screen.findByRole("button", { name: /Stop notifications for/ }));
    await waitFor(() =>
      expect(
        database.watchlistViewers.find(
          (viewer) => viewer.userId === reader.user.id && viewer.watchlistId === watchlistId,
        )?.push,
      ).toBe(false),
    );
    expect(await screen.findByRole("status")).toHaveTextContent(/no more notifications/);
    expect(
      screen.getByRole("heading", { name: "Turn off a channel everywhere" }),
    ).toBeInTheDocument();
    const channelSwitch = screen.getByRole("switch", {
      name: "Turn off MZK SMTP for every watchlist",
    });
    fireEvent.click(channelSwitch);
    await waitFor(() =>
      expect(userSettingsOf(reader.user.id).notifications?.channelsOff).toContain(
        "00000010-0000-7000-8000-000000000016",
      ),
    );
    const noHookEmail = screen.getByRole("switch", { name: "No Hook email" });
    fireEvent.click(noHookEmail);
    await waitFor(() =>
      expect(userSettingsOf(reader.user.id).notifications?.noHookEmail).toBe(true),
    );
    expect(screen.getByRole("heading", { name: "Hook emails" })).toBeInTheDocument();
    fireEvent.click(await screen.findByRole("switch", { name: "Request decisions email" }));
    await waitFor(() =>
      expect(
        Object.values(userSettingsOf(reader.user.id).notifications?.hooks ?? {}).some(
          (enabled) => enabled === false,
        ),
      ).toBe(true),
    );
  });

  it("keeps digest links focused on global choices", async () => {
    window.sessionStorage.setItem("vera.mock.signed-out.reader", "1");
    open("reader", issueNotificationToken(reader.user.id, null));
    expect(
      await screen.findByRole("switch", { name: "Do not send notifications" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Hook emails" })).toBeInTheDocument();
  });
});

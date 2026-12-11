import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import type { ProposalSettings } from "@vera/contract/proposals";
import { apiRoutes } from "@vera/contract/routes";
import { HttpResponse, http } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import { ProposeDialog } from "@/features/documents/propose-dialog";
import { mockStore } from "@/mocks/database";
import { createHandlers } from "@/mocks/handlers";
import { mockProposalPlugins, proposalSettingsOf } from "@/mocks/proposals";
import { resolveSession } from "@/mocks/session";

const server = setupServer();
beforeAll(() => {
  server.listen({ onUnhandledRequest: "error" });
  Object.defineProperty(HTMLElement.prototype, "scrollIntoView", {
    value: vi.fn(),
    configurable: true,
  });
});
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function openPropose(
  settingsOverride?: ProposalSettings,
  withAsk = true,
  lookupOverride?: unknown,
  rateLimitOverride?: number,
  actor: Parameters<typeof resolveSession>[0] = "reader",
) {
  server.use(...createHandlers("reader"));
  if (settingsOverride !== undefined) {
    server.use(
      http.get(`*${apiRoutes.proposalSettings}`, () => HttpResponse.json(settingsOverride)),
    );
  }
  if (lookupOverride !== undefined) {
    server.use(http.post(`*${apiRoutes.proposalLookup}`, () => HttpResponse.json(lookupOverride)));
  }
  if (rateLimitOverride !== undefined) {
    server.use(
      http.get(`*${apiRoutes.proposalRateLimit}`, () =>
        HttpResponse.json({ perDay: rateLimitOverride }),
      ),
    );
  }
  vi.stubGlobal("matchMedia", () => ({
    matches: true,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
  }));
  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <ProposeDialog
        isOpen
        onOpenChange={vi.fn()}
        session={resolveSession(actor)}
        viewTitle="Documents"
        ask={
          withAsk
            ? {
                record: "MZK03-000778120",
                identifier: null,
                unit: null,
                reason: null,
                sourceId: "00000010-0000-7000-8000-000000000043",
                returnTo: "https://www.mzk.cz/catalog",
              }
            : undefined
        }
      />
    </QueryClientProvider>,
  );
}

describe("ProposeDialog", () => {
  it("offers per-item approval only when approve now is on and there are multiple new items", async () => {
    openPropose(
      undefined,
      true,
      [
        {
          kind: "new",
          catalogId: "MZK03-000778120",
          unit: null,
          title: "First title",
          isAskedBefore: false,
          preview: { copies: [], restrictions: [] },
        },
      ],
      undefined,
      "admin",
    );
    await screen.findByText("1 item");
    fireEvent.click(await screen.findByRole("tab", { name: "Type it" }));
    fireEvent.change(await screen.findByRole("textbox", { name: "Identifier" }), {
      target: { value: "MZK03-000778121" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    await screen.findByText("2 items");
    const continueButton = screen.getByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    const approve = await screen.findByRole("checkbox", { name: /Approve now/ });
    expect(
      await screen.findByRole("button", { name: "Set for each item separately" }),
    ).toBeInTheDocument();
    fireEvent.click(approve);
    expect(
      screen.queryByRole("button", { name: "Set for each item separately" }),
    ).not.toBeInTheDocument();
    fireEvent.click(approve);
    expect(
      await screen.findByRole("button", { name: "Set for each item separately" }),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Set for each item separately" }));
    fireEvent.click(await screen.findByRole("button", { name: "Same for all" }));
    expect(
      await screen.findByRole("button", { name: "Set for each item separately" }),
    ).toBeInTheDocument();
  });

  it("submits an item approval only for a row whose priority differs from the default", async () => {
    let submitted: { items: Array<{ approval?: unknown }> } | undefined;
    openPropose(
      undefined,
      true,
      [
        {
          kind: "new",
          catalogId: "MZK03-000778120",
          unit: null,
          title: "First title",
          isAskedBefore: false,
          preview: { copies: [], restrictions: [] },
        },
      ],
      undefined,
      "admin",
    );
    server.use(
      http.post(`*${apiRoutes.proposals}`, async ({ request }) => {
        submitted = (await request.json()) as { items: Array<{ approval?: unknown }> };
        return HttpResponse.json({ batch: null, proposed: 2, approved: 0, joined: 0, skipped: [] });
      }),
    );
    await screen.findByText("1 item");
    fireEvent.click(await screen.findByRole("tab", { name: "Type it" }));
    fireEvent.change(await screen.findByRole("textbox", { name: "Identifier" }), {
      target: { value: "MZK03-000778121" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    await screen.findByText("2 items");
    const continueButton = screen.getByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    const categories = await screen.findAllByRole("combobox");
    fireEvent.click(categories[0] as HTMLElement);
    fireEvent.click((await screen.findAllByRole("option"))[0] as HTMLElement);
    fireEvent.click(await screen.findByRole("button", { name: "Set for each item separately" }));
    let priorities = screen
      .getAllByRole("combobox")
      .filter((element) => element.textContent?.trim() === "Normal");
    fireEvent.click(priorities[0] as HTMLElement);
    fireEvent.click(await screen.findByRole("option", { name: "Low" }));
    await waitFor(() => {
      expect(
        screen.getAllByRole("combobox").filter((element) => element.textContent?.trim() === "Low"),
      ).toHaveLength(3);
    });
    priorities = screen
      .getAllByRole("combobox")
      .filter((element) => element.textContent?.trim() === "Low");
    fireEvent.click(priorities[1] as HTMLElement);
    fireEvent.click(await screen.findByRole("option", { name: "Urgent" }));
    fireEvent.click(
      screen
        .getAllByRole("combobox")
        .find((element) => element.textContent?.trim() === "Low") as HTMLElement,
    );
    fireEvent.click(await screen.findByRole("option", { name: "Normal" }));
    await waitFor(() => {
      expect(
        screen
          .getAllByRole("combobox")
          .filter((element) => element.textContent?.trim() === "Normal"),
      ).toHaveLength(2);
    });
    expect(
      screen.getAllByRole("combobox").filter((element) => element.textContent?.trim() === "Urgent"),
    ).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: "Submit" }));
    await waitFor(() => expect(submitted).toBeDefined());
    expect(submitted?.items[0]?.approval).toEqual(expect.objectContaining({ priority: "Urgent" }));
    expect(submitted?.items[1]?.approval).toBeUndefined();
  });

  it("lets a reader name a batch of two items and sends that name", async () => {
    let submitted: { batchName: string | null } | undefined;
    openPropose(undefined, true, [
      {
        kind: "new",
        catalogId: "MZK03-000778120",
        unit: null,
        title: "First title",
        isAskedBefore: false,
        preview: { copies: [], restrictions: [] },
      },
    ]);
    server.use(
      http.post(`*${apiRoutes.proposals}`, async ({ request }) => {
        submitted = (await request.json()) as { batchName: string | null };
        return HttpResponse.json({ batch: null, proposed: 2, approved: 0, joined: 0, skipped: [] });
      }),
    );
    expect(
      resolveSession("reader").grants.some(({ permission }) => permission === "iteration.read"),
    ).toBe(false);

    await screen.findByText("1 item");
    fireEvent.click(await screen.findByRole("tab", { name: "Type it" }));
    fireEvent.change(await screen.findByRole("textbox", { name: "Identifier" }), {
      target: { value: "MZK03-000778121" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    await screen.findByText("2 items");
    const continueButton = screen.getByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    const batchName = await screen.findByRole("textbox", { name: /Batch name/ });
    fireEvent.change(batchName, { target: { value: "Reader batch" } });
    fireEvent.click(screen.getByRole("button", { name: "Submit" }));

    await waitFor(() => expect(submitted?.batchName).toBe("Reader batch"));
  });

  it("does not offer Submit and explains a zero daily limit", async () => {
    openPropose(undefined, true, undefined, 0);
    const pasteTab = await screen.findByRole("tab", { name: "Paste list" });
    fireEvent.focus(pasteTab);
    fireEvent.keyDown(pasteTab, { key: "Enter" });
    await screen.findByText("No more proposals today.");
    const continueButton = screen.getByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    const submitButton = screen.getByRole("button", { name: "Submit" });
    await waitFor(() => expect(submitButton).toBeDisabled());
    expect(submitButton).toHaveAttribute("title", "Today’s proposal limit has been reached.");
  });

  it("words a daily-limit refusal by its code", async () => {
    openPropose();
    server.use(
      http.post(`*${apiRoutes.proposals}`, () =>
        HttpResponse.json(
          { status: 429, code: "proposal.daily_limit", detail: "limit reached" },
          { status: 429 },
        ),
      ),
    );
    const continueButton = await screen.findByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    fireEvent.click(await screen.findByRole("button", { name: "Submit" }));
    expect(await screen.findByText("Today’s proposal limit has been reached.")).toBeInTheDocument();
    expect(
      screen.queryByText("The proposal could not be submitted. Try again."),
    ).not.toBeInTheDocument();
  });

  it("asks which type when two Identifier instances recognise a pasted line", async () => {
    openPropose(
      {
        ...proposalSettingsOf(mockStore(), mockProposalPlugins, resolveSession("reader")),
        canDetectTypes: true,
        identifierTypes: [
          {
            type: "catalogId",
            labels: { en: "Catalog ID", cs: "Systémové číslo" },
            recogniser: { pattern: ".+", normalisation: [], checksum: null },
          },
          {
            type: "shelfMark",
            labels: { en: "Shelf mark", cs: "Signatura" },
            recogniser: { pattern: ".+", normalisation: [], checksum: null },
          },
        ],
      },
      false,
    );
    expect(await screen.findByRole("tab", { name: "Photo capture" })).toBeInTheDocument();
    const pasteTab = await screen.findByRole("tab", { name: "Paste list" });
    fireEvent.focus(pasteTab);
    fireEvent.keyDown(pasteTab, { key: "Enter" });
    const pastedItems = await screen.findByRole("textbox", { name: "Items, one per line" });
    fireEvent.change(pastedItems, { target: { value: "AMBIGUOUS-42" } });
    expect(pastedItems).toHaveValue("AMBIGUOUS-42");
    fireEvent.click(screen.getByRole("button", { name: "Add these" }));

    expect(await screen.findByText("Which type?")).toBeInTheDocument();
    fireEvent.click(screen.getAllByRole("combobox", { name: "Identifier type" })[1] as HTMLElement);
    expect(await screen.findByRole("option", { name: "Catalog ID" })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: "Shelf mark" })).toBeInTheDocument();
    expect(screen.queryByRole("option", { name: "ISBN" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("option", { name: "Shelf mark" }));

    expect(await screen.findByText(/New|In VERA|Not in the catalog/)).toBeInTheDocument();
    expect(screen.queryByText("Which type?")).not.toBeInTheDocument();
  });

  it("switches an earlier added item when one paste contains its value with another type", async () => {
    openPropose(
      {
        ...proposalSettingsOf(mockStore(), mockProposalPlugins, resolveSession("reader")),
        canDetectTypes: true,
        identifierTypes: [
          {
            type: "catalogId",
            labels: { en: "Catalog ID", cs: "Systémové číslo" },
            recogniser: { pattern: "abc", normalisation: [], checksum: null },
          },
          {
            type: "shelfMark",
            labels: { en: "Shelf mark", cs: "Signatura" },
            recogniser: { pattern: "ABC", normalisation: [], checksum: null },
          },
        ],
      },
      false,
    );
    await screen.findByRole("tab", { name: "Photo capture" });
    const pasteTab = await screen.findByRole("tab", { name: "Paste list" });
    fireEvent.focus(pasteTab);
    fireEvent.keyDown(pasteTab, { key: "Enter" });
    fireEvent.change(await screen.findByRole("textbox", { name: "Items, one per line" }), {
      target: { value: "abc\nABC" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Add these" }));

    expect(
      await screen.findByText("ABC: type changed from Catalog ID to Shelf mark"),
    ).toBeVisible();
    expect(screen.getByText("1 item")).toBeInTheDocument();
  });

  it("rechecks an item when its identifier type changes after a miss", async () => {
    const checkedTypes: string[] = [];
    openPropose(
      {
        ...proposalSettingsOf(mockStore(), mockProposalPlugins, resolveSession("reader")),
        identifierTypes: [
          {
            type: "catalogId",
            labels: { en: "Catalog ID", cs: "Katalogové ID" },
            recogniser: null,
          },
          { type: "isbn", labels: { en: "ISBN", cs: "ISBN" }, recogniser: null },
        ],
      },
      false,
    );
    server.use(
      http.post(`*${apiRoutes.proposalLookup}`, async ({ request }) => {
        const body = (await request.json()) as { items: { type: string }[] };
        checkedTypes.push(body.items[0]?.type ?? "");
        return HttpResponse.json({ items: [{ kind: "notInCatalog" }] });
      }),
    );
    await screen.findByRole("tab", { name: "Photo capture" });
    const typeInput = await screen.findByRole("textbox", { name: "Identifier" });
    fireEvent.change(typeInput, { target: { value: "9780306406157" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("1 item")).toBeInTheDocument();
    await waitFor(() => expect(checkedTypes).toEqual(["catalogId"]));

    fireEvent.click(screen.getByRole("combobox", { name: "Identifier type" }));
    fireEvent.click(await screen.findByRole("option", { name: "ISBN" }));
    fireEvent.change(typeInput, { target: { value: "9780306406157" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));

    expect(
      await screen.findByText("9780306406157: type changed from Catalog ID to ISBN"),
    ).toBeVisible();
    await waitFor(() => expect(checkedTypes).toEqual(["catalogId", "isbn"]));
  });

  it("rechecks an item when its identifier type changes after a failed check", async () => {
    const checkedTypes: string[] = [];
    openPropose(
      {
        ...proposalSettingsOf(mockStore(), mockProposalPlugins, resolveSession("reader")),
        identifierTypes: [
          {
            type: "catalogId",
            labels: { en: "Catalog ID", cs: "Katalogové ID" },
            recogniser: null,
          },
          { type: "isbn", labels: { en: "ISBN", cs: "ISBN" }, recogniser: null },
        ],
      },
      false,
    );
    let first = true;
    server.use(
      http.post(`*${apiRoutes.proposalLookup}`, async ({ request }) => {
        const body = (await request.json()) as { items: { type: string }[] };
        checkedTypes.push(body.items[0]?.type ?? "");
        if (first) {
          first = false;
          return new HttpResponse(null, { status: 500 });
        }
        return HttpResponse.json({ items: [{ kind: "notInCatalog" }] });
      }),
    );
    await screen.findByRole("tab", { name: "Photo capture" });
    const typeInput = await screen.findByRole("textbox", { name: "Identifier" });
    fireEvent.change(typeInput, { target: { value: "9780306406157" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("Could not be checked")).toBeInTheDocument();
    await waitFor(() => expect(checkedTypes).toEqual(["catalogId"]));

    fireEvent.click(screen.getByRole("combobox", { name: "Identifier type" }));
    fireEvent.click(await screen.findByRole("option", { name: "ISBN" }));
    fireEvent.change(typeInput, { target: { value: "9780306406157" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));

    expect(
      await screen.findByText("9780306406157: type changed from Catalog ID to ISBN"),
    ).toBeVisible();
    await waitFor(() => expect(checkedTypes).toEqual(["catalogId", "isbn"]));
  });

  it("asks before closing with an item and keeps it when editing continues", async () => {
    openPropose();
    expect(await screen.findByText("1 item")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(await screen.findByRole("alertdialog")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Keep editing" }));

    expect(await screen.findByText("1 item")).toBeInTheDocument();
  });

  it("shows an available copy and staff restriction preview under the item", async () => {
    openPropose(undefined, true, [
      {
        kind: "new",
        catalogId: "MZK03-000778120",
        unit: null,
        title: "Preview title",
        isAskedBefore: false,
        preview: {
          copies: [{ source: "Kramerius", state: "Published", link: "https://example.test/read" }],
          restrictions: [{ forbidden: true, until: "2030-01-01", why: { en: "Rights" } }],
        },
      },
    ]);
    const link = await screen.findByRole("link", { name: "Kramerius" });
    expect(screen.getByText(/Already available/)).toBeInTheDocument();
    expect(link).toHaveAttribute("href", "https://example.test/read");
    expect(screen.getByText("Forbidden until 2030-01-01 · Rights")).toBeInTheDocument();
  });

  it("says checks will run after submitting when a preview timed out", async () => {
    openPropose(undefined, true, [
      {
        kind: "new",
        catalogId: "MZK03-000778120",
        unit: null,
        title: "Preview title",
        isAskedBefore: false,
        preview: { copies: null, restrictions: null },
      },
    ]);
    expect(await screen.findByText("Checked after you submit")).toBeInTheDocument();
  });

  it("returns to the entry portal from the result screen", async () => {
    openPropose();
    const continueButton = await screen.findByRole("button", { name: "Continue" });
    await waitFor(() => expect(continueButton).toBeEnabled());
    fireEvent.click(continueButton);
    fireEvent.click(await screen.findByRole("button", { name: "Submit" }));

    const back = await screen.findByRole("link", { name: "Back to Tlačítko digitalizovat" });
    expect(back).toHaveAttribute("href", "https://www.mzk.cz/catalog");
  });
});

// The instance editor sends the changed language while keeping the other name already loaded, and
// asks a login for its button's text.

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { pluginImplementationSchema } from "@vera/contract/plugins";
import { setupServer } from "msw/node";
import { I18nextProvider } from "react-i18next";
import { afterAll, afterEach, beforeAll, expect, it, vi } from "vitest";
import { InstanceEditorDialog } from "@/features/plugins/instance-editor";
import { i18n } from "@/i18n";
import { database } from "@/mocks/database";
import { pluginImplementations } from "@/mocks/fixtures/plugins";
import { createHandlers } from "@/mocks/handlers";
import { pluginIndex } from "@/mocks/plugins";

const server = setupServer();
beforeAll(() => {
  // Radix measures the role picker and scrolls the active option into view.
  Element.prototype.scrollIntoView = vi.fn();
  vi.stubGlobal(
    "ResizeObserver",
    class {
      observe() {}
      unobserve() {}
      disconnect() {}
    },
  );
  server.listen({ onUnhandledRequest: "error" });
});
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

it("saves an instance named only in the other language", async () => {
  server.use(...createHandlers("admin"));
  const original = structuredClone(database.pluginInstances);
  await i18n.changeLanguage("cs");
  try {
    const instance = pluginIndex().instances.find(
      ({ id }) => id === "00000010-0000-7000-8000-000000000001",
    );
    const implementationSource = pluginImplementations.find(
      ({ id }) => id === "cz.mzk.vera.aleph-catalog-adapter",
    );
    const implementation =
      implementationSource === undefined
        ? undefined
        : pluginImplementationSchema.parse(implementationSource);
    if (instance === undefined || implementation === undefined)
      throw new Error("Missing Aleph instance fixture");
    render(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <I18nextProvider i18n={i18n}>
          <InstanceEditorDialog
            onClose={() => {}}
            implementation={implementation}
            instance={instance}
            kindCount={3}
            onSaved={() => {}}
          />
        </I18nextProvider>
      </QueryClientProvider>,
    );

    await act(async () => {
      fireEvent.change(screen.getByLabelText("Název"), { target: { value: "   " } });
      fireEvent.change(screen.getByLabelText("Název anglicky"), {
        target: { value: "New MZK Aleph" },
      });
      fireEvent.click(screen.getByRole("button", { name: "Uložit" }));
      await waitFor(() => {
        expect(
          database.pluginInstances.find(({ id }) => id === "00000010-0000-7000-8000-000000000001")
            ?.names,
        ).toEqual({
          en: "New MZK Aleph",
        });
      });
    });
  } finally {
    database.pluginInstances.splice(0, database.pluginInstances.length, ...original);
    await i18n.changeLanguage("en");
  }
});

it("asks for the login button's text before creating a login", async () => {
  server.use(...createHandlers("admin"));
  const implementationSource = pluginImplementations.find(
    ({ id }) => id === "cz.mzk.vera.oidc-identity",
  );
  if (implementationSource === undefined) throw new Error("Missing OIDC implementation fixture");
  const implementation = pluginImplementationSchema.parse(implementationSource);
  const before = database.pluginInstances.length;
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={implementation}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );

  fireEvent.change(screen.getByLabelText("Name"), { target: { value: "MZK Keycloak" } });
  fireEvent.click(screen.getByRole("button", { name: "Create instance" }));
  expect(await screen.findByText("Give the login button its text.")).toBeInTheDocument();
  expect(database.pluginInstances).toHaveLength(before);
});

it("shows the custody jq field list and document Try control", async () => {
  await i18n.changeLanguage("en");
  server.use(...createHandlers("admin"));
  const source = pluginImplementations.find(({ id }) => id === "cz.mzk.vera.jq-custody");
  if (source === undefined) throw new Error("Missing jq custody implementation fixture");
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={pluginImplementationSchema.parse(source)}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );
  expect(await screen.findByRole("button", { name: ".request.projectName" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Try" })).toBeDisabled();
  expect(screen.getByLabelText("Document id to try")).toBeInTheDocument();
  const expression = screen.getByLabelText(/Placement expression/);
  fireEvent.click(screen.getByRole("button", { name: ".request.projectName" }));
  expect(expression).toHaveValue(".request.projectName");
  fireEvent.change(expression, { target: { value: "true" } });
  fireEvent.change(screen.getByLabelText("Document id to try"), {
    target: { value: "00000016-0000-7000-8000-000000000001" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Try" }));
  expect(await screen.findByRole("status")).toHaveTextContent("Matches:");
});

it("tries a restriction draft and shows its asker and curator texts", async () => {
  await i18n.changeLanguage("en");
  server.use(...createHandlers("admin"));
  const source = pluginImplementations.find(({ id }) => id === "cz.mzk.vera.jq-restriction");
  if (source === undefined) throw new Error("Missing jq restriction implementation fixture");
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={pluginImplementationSchema.parse(source)}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );
  fireEvent.change(screen.getByLabelText(/Restriction condition/), { target: { value: "true" } });
  fireEvent.change(screen.getByLabelText(/Text for askers \(English\)/), {
    target: { value: "Ask the library" },
  });
  fireEvent.change(screen.getByLabelText(/Text for curators \(English\)/), {
    target: { value: "Rights note" },
  });
  fireEvent.change(screen.getByLabelText("Document id to try"), {
    target: { value: "00000016-0000-7000-8000-000000000001" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Try" }));
  expect(await screen.findByText("Matches this restriction")).toBeInTheDocument();
  expect(screen.getByText("For askers (en): Ask the library")).toBeInTheDocument();
  expect(screen.getByText("For curators (en): Rights note")).toBeInTheDocument();
});

it("offers document type suggestions and marks values not seen in documents", async () => {
  await i18n.changeLanguage("en");
  server.use(...createHandlers("admin"));
  const source = pluginImplementations.find(({ id }) => id === "cz.mzk.vera.material-type");
  if (source === undefined) throw new Error("Missing material type implementation fixture");
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={pluginImplementationSchema.parse(source)}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );
  fireEvent.click(await screen.findByRole("button", { name: "Add row" }));
  fireEvent.change(screen.getByLabelText("Material type"), { target: { value: "UnknownType" } });
  expect(screen.getByText("Not seen in any document yet.")).toBeInTheDocument();
});

it("offers export fields from the catalog", async () => {
  await i18n.changeLanguage("en");
  server.use(...createHandlers("admin"));
  const source = pluginImplementations.find(({ id }) => id === "cz.mzk.vera.csv-export");
  if (source === undefined) throw new Error("Missing CSV export implementation fixture");
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={pluginImplementationSchema.parse(source)}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );
  fireEvent.click(await screen.findByRole("button", { name: "Add row" }));
  fireEvent.click(screen.getByRole("combobox", { name: "Field" }));
  expect(await screen.findByRole("option", { name: "Title" })).toBeInTheDocument();
});

it("renders descriptor choices as selects", async () => {
  await i18n.changeLanguage("en");
  server.use(...createHandlers("admin"));
  const source = pluginImplementations.find(({ id }) => id === "cz.mzk.vera.smtp-mailer");
  if (source === undefined) throw new Error("Missing SMTP implementation fixture");
  render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <I18nextProvider i18n={i18n}>
        <InstanceEditorDialog
          onClose={() => {}}
          implementation={pluginImplementationSchema.parse(source)}
          instance={null}
          kindCount={1}
          onSaved={() => {}}
        />
      </I18nextProvider>
    </QueryClientProvider>,
  );
  fireEvent.click(await screen.findByRole("combobox", { name: "Use TLS" }));
  expect(await screen.findByRole("option", { name: "STARTTLS" })).toBeInTheDocument();
});

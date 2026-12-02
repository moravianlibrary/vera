import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { getExportFields, startExport } from "@/api/exports";
import { getRun, getRunFile } from "@/api/tasks";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

describe("export field catalog", () => {
  it("serves versioned built-in and property fields with their audiences", async () => {
    server.use(...createHandlers("admin"));
    const catalog = await getExportFields();
    expect(catalog.version).toBe(1);
    expect(catalog.fields).toContainEqual({
      name: "document.title",
      label: { en: "Document title", cs: "Název dokumentu" },
      audience: "public",
    });
    expect(catalog.fields.find((field) => field.name === "property.page_count")?.audience).toBe(
      "staff",
    );
  });
});

describe("exports", () => {
  it("starts a run and serves its result file", async () => {
    server.use(...createHandlers("admin"));
    const run = await startExport({
      profileId: "00000010-0000-7000-8000-000000000046",
      source: { kind: "list", listId: "00000015-0000-7000-8000-000002026012" },
    });
    // Answered as started, as the backend does; the run is done by the next read.
    expect(run.state).toBe("Running");
    const detail = await getRun(run.id);
    expect(detail.run.state).toBe("Done");
    expect(detail.files).toHaveLength(1);
    const file = await getRunFile(run.id, detail.files[0].id);
    expect(file.size).toBeGreaterThan(0);
    expect(file.type).toContain("text/csv");
  });

  // EXPORT-records: the scanning export is offered only on a digitization list.
  it("refuses the scanning export on documents", async () => {
    server.use(...createHandlers("admin"));
    await expect(
      startExport({
        profileId: "00000010-0000-7000-8000-000000000046",
        source: { kind: "documents" },
      }),
    ).rejects.toThrow();
  });

  it("starts runs for requests, validations, tasks, and list members", async () => {
    server.use(...createHandlers("admin"));
    for (const source of [
      { kind: "requests" as const },
      { kind: "validations" as const },
      { kind: "tasks" as const },
      { kind: "list" as const, listId: "00000015-0000-7000-8000-000002026012" },
    ]) {
      const run = await startExport({
        profileId: "00000010-0000-7000-8000-000000000047",
        source,
      });
      expect(run.state).toBe("Running");
      expect((await getRun(run.id)).run.state).toBe("Done");
    }
  });
});

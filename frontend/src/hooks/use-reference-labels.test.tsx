import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook, waitFor } from "@testing-library/react";
import { setupServer } from "msw/node";
import type { ReactNode } from "react";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { listPluginInstances } from "@/api/reference";
import { useReferenceValues } from "@/hooks/use-reference-labels";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer(...createHandlers("admin"));
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function renderValues() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  );
  return renderHook(() => useReferenceValues(["defectInstances"]), { wrapper });
}

describe("defect instances", () => {
  it("offers only the instances a defect can name, not logins or mail", async () => {
    const instances = await listPluginInstances();
    const { result } = renderValues();
    await waitFor(() => expect(result.current.defectInstances.length).toBeGreaterThan(0));

    const offered = instances.filter((instance) =>
      result.current.defectInstances.includes(instance.id),
    );
    expect(new Set(offered.map((instance) => instance.kind))).toEqual(
      new Set(["Validation", "CatalogAdapter"]),
    );
    expect(offered.length).toBeLessThan(instances.length);
  });
});

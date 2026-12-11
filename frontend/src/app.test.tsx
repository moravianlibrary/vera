import { render, screen } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { afterEach, describe, expect, it, vi } from "vitest";
import { detailHrefOf, documentListPathOf, router } from "@/app";
import { resolveSession } from "@/mocks/session";

vi.mock("@/features/system/signed-out-page", () => ({
  SignedOutPage: () => {
    throw new Error("signed out render failure");
  },
}));

describe("route crash boundaries", () => {
  afterEach(() => vi.restoreAllMocks());

  it("renders CrashPage when /signed-out throws", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    render(
      <RouterProvider
        router={createMemoryRouter(router.routes, { initialEntries: ["/signed-out"] })}
      />,
    );
    expect(
      await screen.findByRole("heading", { name: "Something went wrong" }),
    ).toBeInTheDocument();
  });
});

describe("record detail links", () => {
  it.each([
    ["documents/:id", "/documents", "a b", "/documents?id=a%20b"],
    ["requests/:id", "/requests", "request-1", "/requests?id=request-1"],
    ["lists/:id", "/lists", "list-1", "/lists?id=list-1"],
    ["tasks/:id", "/tasks", "task-1", "/tasks?id=task-1"],
  ])("maps the %s route to its list selection", (routePath, listPath, id, expected) => {
    const childPaths =
      router.routes.find((route) => route.path === "/")?.children?.map((route) => route.path) ?? [];
    expect(childPaths).toContain(routePath);
    expect(detailHrefOf(listPath, id)).toBe(expected);
  });

  it("sends a reader's document detail link to My documents", () => {
    const reader = resolveSession("reader");
    expect(documentListPathOf(reader)).toBe("/my-documents");
    expect(detailHrefOf(documentListPathOf(reader), "doc-1")).toBe("/my-documents?id=doc-1");
  });
});

// useViewUrlState over the Documents declaration: the URL is the view's state, and each change
// keeps what the view keeps of it.

import { act, renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { MemoryRouter, useLocation } from "react-router";
import { afterEach, describe, expect, it, vi } from "vitest";
import { documentsView } from "@/features/documents/documents-view";
import { useViewUrlState } from "@/hooks/use-view-url-state";

const tier = vi.hoisted(() => ({ value: "large" as "phone" | "large" }));
vi.mock("@/hooks/use-tier", () => ({ useTier: () => tier.value }));

function renderAt(url: string) {
  const wrapper = ({ children }: { children: ReactNode }) => (
    <MemoryRouter initialEntries={[url]}>{children}</MemoryRouter>
  );
  return renderHook(() => ({ state: useViewUrlState(documentsView), location: useLocation() }), {
    wrapper,
  });
}

describe("useViewUrlState", () => {
  afterEach(() => {
    tier.value = "large";
  });

  it("pushes the first phone record, replaces later records, then Back closes them", () => {
    tier.value = "phone";
    const { result } = renderAt("/documents?q=listy");
    const listEntryKey = result.current.location.key;
    act(() => result.current.state.select("00000016-0000-7000-8000-000000000003"));
    expect(result.current.location.search).toBe("?q=listy&id=00000016-0000-7000-8000-000000000003");
    act(() => result.current.state.select("00000016-0000-7000-8000-000000000004"));
    expect(result.current.location.search).toBe("?q=listy&id=00000016-0000-7000-8000-000000000004");
    act(() => result.current.state.select(null));
    expect(result.current.location.search).toBe("?q=listy");
    expect(result.current.location.key).toBe(listEntryKey);
  });

  it("replaces a directly linked phone record when it closes", () => {
    tier.value = "phone";
    const { result } = renderAt("/documents?id=00000016-0000-7000-8000-000000000003");
    act(() => result.current.state.select(null));
    expect(result.current.location.search).toBe("");
  });

  it("keeps replacing the selected record on large", () => {
    tier.value = "large";
    const { result } = renderAt("/documents?q=listy");
    act(() => result.current.state.select("00000016-0000-7000-8000-000000000003"));
    expect(result.current.location.search).toBe("?q=listy&id=00000016-0000-7000-8000-000000000003");
    act(() => result.current.state.select("00000016-0000-7000-8000-000000000004"));
    expect(result.current.location.search).toBe("?q=listy&id=00000016-0000-7000-8000-000000000004");
  });

  it("reads the filter, the open record, the grouping and the tab from the URL", () => {
    const { result } = renderAt(
      "/documents?q=listy&id=00000016-0000-7000-8000-000000000003&group=batch&watchlist=W1",
    );

    const { state } = result.current;

    expect(state.query.search).toBe("listy");
    expect(state.selectedId).toBe("00000016-0000-7000-8000-000000000003");
    expect(state.grouping).toBe("batch");
    expect(state.watchlistId).toBe("W1");
  });

  it("drops a grouping the view does not know", () => {
    const { result } = renderAt("/documents?group=colour");

    expect(result.current.state.grouping).toBeNull(); // a stale link still opens the view
  });

  it("keeps the open record, grouping and tab when the filter changes", () => {
    const { result } = renderAt(
      "/documents?q=listy&id=00000016-0000-7000-8000-000000000003&group=batch&watchlist=W1",
    );

    act(() => result.current.state.setQuery({ decisions: ["Pending"] }));

    const params = new URLSearchParams(result.current.location.search);
    expect(Object.fromEntries(params)).toEqual({
      decision: "Pending",
      id: "00000016-0000-7000-8000-000000000003",
      group: "batch",
      watchlist: "W1",
    });
  });

  it("replaces the filter from a tab and says so to the bar", () => {
    const { result } = renderAt("/documents?q=listy&group=project");
    const watchlist = {
      id: "W2",
      name: "Urgent",
      names: { en: "Urgent" },
      view: "documents",
      audience: { kind: "personal" },
      filter: { priority: "Urgent" },
      createdAt: "2026-06-01T08:00:00Z",
    } as const;

    act(() => result.current.state.openWatchlist(watchlist));

    const { state } = result.current;
    expect(state.query.search).toBeUndefined();
    expect(state.query.priorities).toEqual(["Urgent"]);
    expect(state.watchlistId).toBe("W2");
    expect(state.grouping).toBe("project"); // grouping is presentation, not the filter
    expect(state.filterReplacements).toBe(1);
  });

  it("detaches a tab that is gone and keeps its filter", () => {
    const { result } = renderAt("/documents?priority=Urgent&watchlist=W2");

    act(() => result.current.state.detachWatchlist());

    expect(result.current.state.watchlistId).toBeNull();
    expect(result.current.state.filter).toEqual({ priority: "Urgent" });
  });

  it("counts a view naming only its grouping as bare", () => {
    const grouped = renderAt("/documents?group=batch");
    const filtered = renderAt("/documents?q=listy");

    expect(grouped.result.current.state.isBare).toBe(true);
    expect(filtered.result.current.state.isBare).toBe(false);
  });

  it("writes a non-default sort to the address, keeps filters and excludes sort from a saved filter", () => {
    const { result } = renderAt("/documents?q=listy");
    act(() => result.current.state.setSort("newest"));
    expect(result.current.location.search).toBe("?q=listy&sort=newest");
    expect(result.current.state.filter).toEqual({ q: "listy" });
    act(() => result.current.state.setSort("urgent"));
    expect(result.current.location.search).toBe("?q=listy");
  });

  it("preserves sort when a filter changes", () => {
    const { result } = renderAt("/documents?q=listy&sort=title");
    act(() => result.current.state.setQuery({ decisions: ["Pending"] }));
    expect(new URLSearchParams(result.current.location.search).get("sort")).toBe("title");
    expect(result.current.state.filter).not.toHaveProperty("sort");
  });
});

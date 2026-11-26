import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { I18nextProvider } from "react-i18next";
import { describe, expect, it, vi } from "vitest";
import { i18n } from "@/i18n";
import { type FilterField, QuickFilter } from "./filter-controls";

function field(optionCount: number, selected: string[] = []): FilterField {
  const labels = [
    "Červená",
    "Blue",
    ...Array.from({ length: optionCount - 2 }, (_, i) => `Option ${i}`),
  ];
  return {
    key: "category",
    label: "filter.button",
    options: labels.map((label, index) => ({ value: `${index}`, label, count: index + 2 })),
    selected,
    onChange: vi.fn(),
  };
}

function renderQuickFilter(value: FilterField) {
  i18n.changeLanguage("en");
  render(
    <I18nextProvider i18n={i18n}>
      <QuickFilter field={value} />
    </I18nextProvider>,
  );
  fireEvent.pointerDown(screen.getByRole("button"), { button: 0, ctrlKey: false });
}

describe("filter option search", () => {
  it("shows a search box only when there are more than eight options", () => {
    renderQuickFilter(field(8));
    expect(screen.queryByPlaceholderText("Search…")).not.toBeInTheDocument();
    cleanup();

    renderQuickFilter(field(9));
    expect(screen.getByPlaceholderText("Search…")).toHaveFocus();
  });

  it("matches labels without case or diacritics and keeps selected values visible first", () => {
    renderQuickFilter(field(9, ["1"]));
    const search = screen.getByPlaceholderText("Search…");
    fireEvent.change(search, { target: { value: "CERVENA" } });

    const items = screen.getAllByRole("menuitemcheckbox");
    expect(items).toHaveLength(2);
    expect(items[0]).toHaveTextContent("Blue");
    expect(items[1]).toHaveTextContent("Červená");
    expect(items[0]).toHaveTextContent("3");
  });
});

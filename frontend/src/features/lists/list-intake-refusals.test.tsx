import { render, screen } from "@testing-library/react";
import type { ListIntakeAnswer } from "@vera/contract/lists";
import { I18nextProvider } from "react-i18next";
import { describe, expect, it } from "vitest";
import { ListIntakeRefusals } from "@/features/lists/list-intake-refusals";
import { i18n } from "@/i18n";

describe("list intake refusal panel", () => {
  it("groups refused documents by reason and shows their titles", () => {
    const groups: ListIntakeAnswer["notTaken"] = [
      { reason: "not_ready", count: 2, documentIds: ["doc-a", "doc-b"] },
      { reason: "on_another_list", count: 1, documentIds: ["doc-c"] },
    ];
    render(
      <I18nextProvider i18n={i18n}>
        <ListIntakeRefusals
          groups={groups}
          titleOf={(id) =>
            ({
              "doc-a": "Book A",
              "doc-b": "Book B",
              "doc-c": "Book C",
            })[id]
          }
        />
      </I18nextProvider>,
    );
    expect(screen.getByRole("region", { name: "Could not take" })).toBeInTheDocument();
    expect(screen.getByText("2 not Ready")).toBeInTheDocument();
    expect(screen.getByText("Book A, Book B")).toBeInTheDocument();
    expect(screen.getByText("1 on another list")).toBeInTheDocument();
    expect(screen.getByText("Book C")).toBeInTheDocument();
  });
});

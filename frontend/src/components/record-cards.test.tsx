import { render, screen } from "@testing-library/react";
import type { EventEntry } from "@vera/domain/events";
import { describe, expect, it } from "vitest";
import { CatalogCard, HistoryCard } from "@/components/record-cards";
import { documents } from "@/mocks/fixtures/documents";

describe("CatalogCard", () => {
  it("chooses OPAC and MARC links from the available catalog URLs", () => {
    const document = documents[0];
    if (!document) throw new Error("Expected a document fixture");
    const { rerender } = render(
      <CatalogCard
        document={{
          ...document,
          catalogUrl: "https://catalog.test/record",
          catalogMarcUrl: "https://catalog.test/marc",
        }}
        nameOf={() => "Ada"}
      />,
    );
    expect(screen.getByRole("link", { name: new RegExp(document.catalogId) })).toHaveAttribute(
      "href",
      "https://catalog.test/record",
    );
    expect(screen.getByRole("link", { name: /MARC/ })).toHaveAttribute(
      "href",
      "https://catalog.test/marc",
    );

    rerender(
      <CatalogCard
        document={{ ...document, catalogUrl: "https://catalog.test/record", catalogMarcUrl: null }}
        nameOf={() => "Ada"}
      />,
    );
    expect(screen.getByRole("link", { name: new RegExp(document.catalogId) })).toHaveAttribute(
      "href",
      "https://catalog.test/record",
    );
    expect(screen.queryByRole("link", { name: /MARC/ })).toBeNull();

    rerender(
      <CatalogCard
        document={{ ...document, catalogUrl: null, catalogMarcUrl: "https://catalog.test/marc" }}
        nameOf={() => "Ada"}
      />,
    );
    expect(screen.getByRole("link", { name: new RegExp(document.catalogId) })).toHaveAttribute(
      "href",
      "https://catalog.test/marc",
    );
    expect(screen.queryByRole("link", { name: /MARC/ })).toBeNull();

    rerender(
      <CatalogCard
        document={{ ...document, catalogUrl: null, catalogMarcUrl: null }}
        nameOf={() => "Ada"}
      />,
    );
    expect(screen.queryByRole("link", { name: new RegExp(document.catalogId) })).toBeNull();
    expect(screen.getByText(document.catalogId)).toBeInTheDocument();
  });
});

const event: EventEntry = {
  id: "e1",
  subjectKind: "request",
  subjectId: "r1",
  at: "2026-01-01T00:00:00Z",
  actor: { kind: "user", userId: "00000001-0000-7000-8000-000000000001" },
  correlationId: "00000005-0000-7000-8000-000000000001",
  reason: { public: "We received it", internal: "staff note" },
  code: "request.created",
  data: {
    batch: { id: "b1", name: "January batch", number: "00000014-0000-7000-8000-000000000001" },
    source: null,
  },
};
describe("HistoryCard", () => {
  it("shows a kept classifier suggestion only in staff History", () => {
    const approved: EventEntry = {
      ...event,
      code: "request.approved",
      data: {
        iterationId: "00000018-0000-7000-8000-000000000001",
        isRescan: false,
        batchSize: null,
        suggestion: {
          category: { id: "cat1", name: "Books / History" },
          classifier: { id: "cl1", name: "Classifier" },
          kept: true,
        },
      },
    };
    const { rerender } = render(
      <HistoryCard log={[approved]} nameOf={() => "Ada"} isPublic={false} />,
    );
    expect(screen.getByText("Suggested by Classifier: Books / History")).toBeInTheDocument();
    rerender(<HistoryCard log={[approved]} nameOf={() => "Ada"} isPublic />);
    expect(screen.queryByText("Suggested by Classifier: Books / History")).not.toBeInTheDocument();
  });

  it("shows each logged request once and renders its audience wording", () => {
    const { rerender } = render(
      <HistoryCard log={[event]} nameOf={() => "Ada"} isPublic={false} />,
    );
    expect(screen.getAllByText("Asked for")).toHaveLength(1);
    expect(screen.getByText("January batch")).toBeInTheDocument();
    expect(screen.getByText("staff note")).toBeInTheDocument();
    expect(screen.getByText("Told the asker: We received it")).toBeInTheDocument();

    rerender(<HistoryCard log={[event]} nameOf={() => "Ada"} isPublic />);
    expect(screen.getByText("Asked")).toBeInTheDocument();
    expect(screen.queryByText("January batch")).not.toBeInTheDocument();
    expect(screen.queryByText("staff note")).not.toBeInTheDocument();
    expect(screen.queryByText("We received it")).not.toBeInTheDocument();
  });
});

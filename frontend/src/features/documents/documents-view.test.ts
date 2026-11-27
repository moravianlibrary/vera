import { describe, expect, it } from "vitest";
import { myDocumentsView } from "@/features/documents/documents-view";

describe("My Documents project filter", () => {
  it("keeps the project in the URL query and exposes it as a public filter", () => {
    const id = "00000006-0000-7000-8000-000000000001";
    const params = myDocumentsView.toSearchParams({ projectIds: [id] });

    expect(params.get("project")).toBe(id);
    expect(myDocumentsView.parseSearchParams(params).projectIds).toEqual([id]);
    expect(myDocumentsView.fields).toContainEqual(
      expect.objectContaining({ key: "projectIds", audience: "public" }),
    );
  });
});

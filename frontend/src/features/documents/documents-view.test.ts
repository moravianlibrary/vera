import { describe, expect, it } from "vitest";
import { documentsView, myDocumentsView } from "@/features/documents/documents-view";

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

describe("Documents catalog record filter", () => {
  it("offers the localized staff filter values in the filter menu declaration", () => {
    const filter = documentsView.fields.find(({ key }) => key === "catalogRecord");
    expect(filter).toMatchObject({
      label: "documents:field.catalogRecord",
      audience: "staff",
      field: {
        kind: "vocabulary",
        values: ["present", "gone", "replaced"],
        labels: {
          present: "documents:catalogRecord.present",
          gone: "documents:catalogRecord.gone",
          replaced: "documents:catalogRecord.replaced",
        },
      },
    });
    const params = documentsView.toSearchParams({ catalogRecord: ["gone"] });
    expect(params.get("catalogRecord")).toBe("gone");
    expect(documentsView.parseSearchParams(params).catalogRecord).toEqual(["gone"]);
  });
});

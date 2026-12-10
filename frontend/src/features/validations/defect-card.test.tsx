import { render, screen } from "@testing-library/react";
import type { Defect } from "@vera/domain/entities";
import { I18nextProvider } from "react-i18next";
import { describe, expect, it, vi } from "vitest";
import { DefectRow } from "@/features/validations/defect-card";
import { i18n } from "@/i18n";

vi.mock("@/hooks/use-reference-labels", () => ({
  useReferenceLabels: () => ({ pluginInstances: () => "MARC comparator" }),
}));

const defect: Defect = {
  key: "instance:rule:856$u",
  instanceId: "00000010-0000-7000-8000-000000000001",
  ruleCode: "validator:kramerius-links",
  subject: "856$u",
  publicText: { en: "Catalog check failed", cs: "Kontrola katalogu selhala" },
  internalText: null,
  link: "https://compare.example/?recordId=R-1",
  firstSeenAt: "2026-01-01T00:00:00Z",
};

function renderRow(value: Defect) {
  return render(
    <I18nextProvider i18n={i18n}>
      <DefectRow defect={value} />
    </I18nextProvider>,
  );
}

describe("DefectRow", () => {
  it("opens a linked check in its plugin instance", () => {
    renderRow(defect);
    const link = screen.getByRole("link", { name: "Open in MARC comparator ↗" });
    expect(link).toHaveAttribute("href", defect.link);
    expect(link).toHaveAttribute("target", "_blank");
    expect(link).toHaveAttribute("rel", "noopener noreferrer");
  });

  it("omits the external link when a defect has none", () => {
    renderRow({ ...defect, link: null });
    expect(screen.queryByRole("link")).toBeNull();
  });
});

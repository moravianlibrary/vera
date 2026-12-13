import type { Defect } from "@vera/domain/entities";
import { i18n } from "@/i18n";

export function defectLabelOf(defect: Defect, instanceNameOf: (id: string) => string): string {
  if (defect.ruleCode === "catalog-record-gone") {
    return i18n.t("validations:defect.catalogGoneName");
  }
  if (defect.ruleCode === "catalog-record-replaced") {
    return i18n.t("validations:defect.catalogReplacedName");
  }
  return `${instanceNameOf(defect.instanceId)} ${defect.ruleCode}`;
}

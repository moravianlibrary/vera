// The intake handover explains what the editor could not add, grouped by the pool reason.

import type { ListIntakeAnswer } from "@vera/contract/lists";
import { useTranslation } from "react-i18next";

export function ListIntakeRefusals({
  groups,
  titleOf,
}: {
  groups: ListIntakeAnswer["notTaken"];
  titleOf: (documentId: string) => string | undefined;
}) {
  const { t } = useTranslation("lists");
  if (groups.length === 0) return null;
  return (
    <section className="mx-4 mb-3 rounded-md border p-3" aria-label={t("listEditor.couldNotTake")}>
      <h2 className="text-sm font-semibold">{t("listEditor.couldNotTake")}</h2>
      <ul className="mt-2 space-y-2 text-sm">
        {groups.map((group) => {
          const titles = group.documentIds.flatMap((id) => {
            const title = titleOf(id);
            return title === undefined ? [] : [title];
          });
          return (
            <li key={group.reason}>
              <span>{t(`listEditor.intakeReason.${group.reason}`, { n: group.count })}</span>
              {titles.length > 0 && (
                <span className="ml-1 text-muted-foreground">{titles.slice(0, 3).join(", ")}</span>
              )}
            </li>
          );
        })}
      </ul>
    </section>
  );
}

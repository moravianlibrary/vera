// Entering one property's value on several documents at once, picked on Documents
// (DOC-property-hand): *Select* starts picking rows, and the selection's *Enter a property* offers
// each property the person may enter by hand. The server enters it document by document and says which refused,
// as an attempt already scanned does.

import type { BulkPropertyEntryResult } from "@vera/contract/properties";
import type { Session } from "@vera/domain/entities";
import type { PropertyDefinition } from "@vera/domain/properties";
import type { ReactNode } from "react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import type { RowPicking } from "@/components/lists/record-list";
import { NoticeLine } from "@/components/notice-line";
import { canEnterProperty } from "@/features/properties/properties-card";
import { propertyNameOf } from "@/features/properties/property-names";
import { PropertyValueDialog } from "@/features/properties/property-value-dialog";
import { usePropertiesQuery } from "@/features/properties/use-properties-query";

export interface BulkPropertyEntryState {
  // False when there is nothing to do with picked rows.
  readonly canPick: boolean;
  readonly pickedIds: ReadonlySet<string> | null;
  // Undefined until picking starts.
  readonly picking: RowPicking | undefined;
  // The properties the person may enter by hand.
  readonly enterable: readonly PropertyDefinition[];
  readonly enter: (definition: PropertyDefinition) => void;
  readonly start: () => void;
  readonly stop: () => void;
  readonly notice: ReactNode;
  readonly dialog: ReactNode;
  readonly startPicking: (id: string) => void;
}

export function useBulkPropertyEntry(
  session: Session | undefined,
  isStaff: boolean,
  canPick = false,
): BulkPropertyEntryState {
  const { t } = useTranslation("properties");
  const { data: index } = usePropertiesQuery();
  const [pickedIds, setPickedIds] = useState<ReadonlySet<string> | null>(null);
  const [entering, setEntering] = useState<PropertyDefinition | null>(null);
  const [result, setResult] = useState<{
    definition: PropertyDefinition;
    entered: BulkPropertyEntryResult;
  } | null>(null);
  const enterable =
    isStaff && session !== undefined
      ? (index?.definitions ?? []).filter((definition) => canEnterProperty(session, definition))
      : [];

  if (enterable.length === 0 && !canPick) {
    return {
      canPick: false,
      pickedIds: null,
      picking: undefined,
      enterable,
      enter: () => {},
      start: () => {},
      stop: () => {},
      notice: null,
      dialog: null,
      startPicking: () => {},
    };
  }

  const isPicking = pickedIds !== null;
  const picked = pickedIds ?? new Set<string>();
  const picking: RowPicking | undefined = isPicking
    ? {
        pickedIds: picked,
        onToggle: (id) =>
          setPickedIds((current) => {
            const next = new Set(current ?? []);
            if (next.has(id)) next.delete(id);
            else next.add(id);
            return next;
          }),
      }
    : undefined;

  const notice =
    result === null ? null : (
      <NoticeLine
        tone={result.entered.refusals.length === 0 ? "green" : "amber"}
        title={t("bulkPropertyEntry.entered", {
          name: propertyNameOf(result.definition),
          count: result.entered.enteredCount,
        })}
        onDismiss={() => setResult(null)}
        className="mx-4 mt-3"
      >
        {result.entered.refusals.length === 0
          ? t("bulkPropertyEntry.allEntered")
          : t("bulkPropertyEntry.refused", {
              count: result.entered.refusals.length,
              reasons: result.entered.refusals
                .map((refusal) => refusal.message)
                .filter((message, at, all) => all.indexOf(message) === at)
                .join("; "),
            })}
      </NoticeLine>
    );

  const dialog =
    entering === null ? null : (
      <PropertyValueDialog
        definition={entering}
        documentIds={[...picked]}
        isBulk
        handValue={null}
        onClose={() => setEntering(null)}
        onEntered={(entered) => {
          setEntering(null);
          if ("enteredCount" in entered) {
            setResult({ definition: entering, entered });
          }
          setPickedIds(null);
        }}
      />
    );

  return {
    canPick: true,
    pickedIds,
    picking,
    enterable,
    enter: setEntering,
    start: () => setPickedIds(new Set()),
    stop: () => setPickedIds(null),
    notice,
    dialog,
    startPicking: (id) => setPickedIds(new Set([id])),
  };
}

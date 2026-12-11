// What Documents does with picked rows, kept to one line: *Select* starts picking; while picking,
// the bar holds how many are picked, a way to take every matching document instead, and one
// *Actions* menu with the rest — a new list, adding to a list, entering a property and exporting.
// Reasons something cannot be done sit in the menu, beside what they disable.

import type { DocumentQuery, DocumentSort } from "@vera/contract/documents";
import { toDocumentSearchParams, writeDocumentSort } from "@vera/contract/documents";
import type { Session } from "@vera/domain/entities";
import { hasPermission } from "@vera/domain/permissions";
import { ChevronDown, X } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { startBulkRecheck } from "@/api/documents";
import { DialogShell } from "@/components/dialogs/dialog-shell";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { ListIntakeItems } from "@/features/documents/list-intake-actions";
import { ExportActions, ExportSubmenu } from "@/features/exports/export-actions";
import type { BulkPropertyEntryState } from "@/features/properties/bulk-property-entry";
import { propertyNameOf } from "@/features/properties/property-names";
import { useOpenRunOverlay } from "@/features/tasks/run-overlay-link";
import { taskInvalidations } from "@/features/tasks/use-tasks-query";
import type { Refusal } from "@/hooks/use-action-mutation";
import { useActionMutation } from "@/hooks/use-action-mutation";

export function SelectionBar({
  session,
  bulk,
  query,
  sort,
  total,
  canCreateList,
}: {
  session: Session;
  bulk: BulkPropertyEntryState;
  query: DocumentQuery;
  sort: string;
  total: number;
  canCreateList: boolean;
}) {
  const { t } = useTranslation("documents");
  const [allMatching, setAllMatching] = useState(false);
  const [recheckOpen, setRecheckOpen] = useState(false);
  const [recheckRefusal, setRecheckRefusal] = useState<Refusal | null>(null);
  const { pickedIds } = bulk;
  const filter = toDocumentSearchParams(query).toString();
  const openRun = useOpenRunOverlay();
  const recheck = useActionMutation({
    call: () => startBulkRecheck(allMatching ? [] : [...(pickedIds ?? [])], filter),
    invalidates: taskInvalidations,
    act: "iteration.recheck",
  });
  const exportParams = toDocumentSearchParams(query);
  writeDocumentSort(exportParams, sort as DocumentSort);
  const exportQuery = exportParams.toString();

  if (pickedIds === null) {
    return (
      <div className="flex items-center gap-1.5">
        <ExportActions
          session={session}
          source={{ kind: "documents", query: exportQuery }}
          count={total}
        />
        {bulk.canPick && (
          <Button size="sm" variant="ghost" className="h-7" onClick={bulk.start}>
            {t("selection.select")}
          </Button>
        )}
      </div>
    );
  }

  const count = allMatching ? total : pickedIds.size;
  const isEmpty = count === 0;
  return (
    <div className="flex min-w-0 items-center gap-1">
      <Button
        size="icon"
        variant="ghost"
        className="size-7"
        aria-label={t("selection.stop")}
        title={t("selection.stop")}
        onClick={() => {
          setAllMatching(false);
          bulk.stop();
        }}
      >
        <X />
      </Button>
      <span className="text-xs whitespace-nowrap text-muted-foreground tabular-nums">
        {allMatching
          ? t("selection.allMatching", { count: total })
          : t("selection.picked", { count: pickedIds.size })}
      </span>
      {total > pickedIds.size && (
        <Button
          size="sm"
          variant="link"
          className="h-7 px-1.5 text-xs"
          onClick={() => setAllMatching(!allMatching)}
        >
          {allMatching ? t("selection.onlyPicked") : t("selection.pickAll", { count: total })}
        </Button>
      )}
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button size="sm" variant="outline" className="h-7" disabled={isEmpty}>
            {t("selection.actions")}
            <ChevronDown />
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="min-w-56">
          {canCreateList && (
            <>
              <ListIntakeItems pickedIds={pickedIds} allMatching={allMatching} query={query} />
              <DropdownMenuSeparator />
            </>
          )}
          {bulk.enterable.length > 0 && (
            <DropdownMenuSub>
              {/* DOC-property-hand enters a value document by document, so it takes picked rows. */}
              <DropdownMenuSubTrigger disabled={allMatching}>
                {t("selection.enterProperty")}
              </DropdownMenuSubTrigger>
              <DropdownMenuSubContent>
                {bulk.enterable.map((definition) => (
                  <DropdownMenuItem key={definition.key} onSelect={() => bulk.enter(definition)}>
                    {propertyNameOf(definition)}
                  </DropdownMenuItem>
                ))}
              </DropdownMenuSubContent>
            </DropdownMenuSub>
          )}
          {hasPermission(session, "iteration.recheck") && (
            <DropdownMenuItem onSelect={() => setRecheckOpen(true)}>
              {t("selection.recheck")}
            </DropdownMenuItem>
          )}
          <ExportSubmenu
            session={session}
            source={
              allMatching
                ? { kind: "documents", query: filter }
                : { kind: "documents", ids: [...pickedIds], query: filter }
            }
            count={count}
          />
          {allMatching && bulk.enterable.length > 0 && (
            <DropdownMenuLabel className="max-w-64 text-xs font-normal text-muted-foreground">
              {t("selection.propertyNeedsPicks")}
            </DropdownMenuLabel>
          )}
        </DropdownMenuContent>
      </DropdownMenu>
      <DialogShell
        isOpen={recheckOpen}
        onClose={() => setRecheckOpen(false)}
        title={t("selection.recheckTitle")}
        description={t("selection.recheckDescription", { count })}
        primary={{
          label: t("selection.recheckConfirm"),
          isPending: recheck.isPending,
          isDisabled: recheck.isPending,
          onSelect: () => {
            void recheck.run(undefined).then((result) => {
              if (result.isDone) {
                setRecheckOpen(false);
                setRecheckRefusal(null);
                bulk.stop();
                // The run is the feedback: it opens over the page, showing its progress.
                openRun(result.value.runId);
              } else {
                setRecheckRefusal(result.refusal);
              }
            });
          },
        }}
        refusal={recheckRefusal}
      >
        {/* The description is for screen readers only; this is the text people see. */}
        <p>{t("selection.recheckDescription", { count })}</p>
      </DialogShell>
    </div>
  );
}

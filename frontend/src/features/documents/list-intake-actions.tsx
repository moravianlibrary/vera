// Documents offers a new list or an existing list from the picked rows or current filter, as
// items of its selection's Actions menu.

import { useQueries } from "@tanstack/react-query";
import type { DocumentQuery } from "@vera/contract/documents";
import { toDocumentSearchParams } from "@vera/contract/documents";
import type { ListIntakeRequest } from "@vera/contract/lists";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { assessListIntake } from "@/api/lists";
import {
  DropdownMenuItem,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
} from "@/components/ui/dropdown-menu";
import { useListIntakeQuery, useListsQuery } from "@/features/lists/use-lists-query";
import { saveListHandover } from "@/hooks/list-handover-storage";

export function ListIntakeItems({
  pickedIds,
  allMatching,
  query,
}: {
  pickedIds: ReadonlySet<string>;
  allMatching: boolean;
  query: DocumentQuery;
}) {
  const { t } = useTranslation("documents");
  const navigate = useNavigate();
  const [intakeRequest, setIntakeRequest] = useState<ListIntakeRequest | null>(null);
  const lists = useListsQuery({ states: ["Planned", "InProgress"] });

  useEffect(() => {
    setIntakeRequest(null);
    if (!allMatching && pickedIds.size === 0) {
      return;
    }
    const request: ListIntakeRequest = {
      listId: null,
      selection: allMatching
        ? { kind: "filter", query: toDocumentSearchParams(query).toString() }
        : { kind: "ids", documentIds: [...pickedIds] },
    };
    const timer = setTimeout(() => setIntakeRequest(request), 250);
    return () => clearTimeout(timer);
  }, [pickedIds, allMatching, query]);

  const intake = useListIntakeQuery(intakeRequest);
  const availableLists = (lists.items ?? []).filter((row) => row.state !== "Done");
  const listAnswers = useQueries({
    queries: availableLists.map((row) => ({
      queryKey: ["lists", "intake", intakeRequest, row.list.id],
      queryFn: () =>
        assessListIntake({ ...(intakeRequest as ListIntakeRequest), listId: row.list.id }),
      enabled: intakeRequest !== null,
    })),
  });

  const answer = intake.data;
  const baseDisabled = answer === undefined || answer.takeable === 0 || answer.overLimit;
  const reason = answer?.notTaken[0]?.reason;
  const why = answer?.overLimit
    ? t("page.overListLimit", { count: answer.takeable, limit: answer.limit })
    : answer?.takeable === 0 && reason !== undefined
      ? t(`intakeReason.${reason}`)
      : undefined;
  const handoverTo = (
    takeableIterationIds: string[],
    notTaken: NonNullable<typeof answer>["notTaken"],
    listId: string | null,
  ) => {
    const handover = { takeableIterationIds, notTaken, query };
    saveListHandover(handover);
    navigate(listId === null ? "/lists/new" : `/lists/${listId}/edit`, {
      state: { listHandover: handover },
    });
  };

  return (
    <>
      <DropdownMenuItem
        disabled={baseDisabled}
        onSelect={() => answer && handoverTo(answer.takeableIterationIds, answer.notTaken, null)}
        className="flex-col items-start gap-0"
      >
        <span className="flex w-full items-center gap-3">
          {t("selection.newList")}
          <Takeable count={answer?.takeable} total={answer?.total} />
        </span>
        {why !== undefined && <span className="text-xs text-muted-foreground">{why}</span>}
      </DropdownMenuItem>
      <DropdownMenuSub>
        <DropdownMenuSubTrigger disabled={baseDisabled || availableLists.length === 0}>
          {t("selection.addToList")}
        </DropdownMenuSubTrigger>
        <DropdownMenuSubContent>
          {availableLists.map((row, index) => {
            const targetAnswer = listAnswers[index]?.data;
            const disabled =
              targetAnswer === undefined || targetAnswer.takeable === 0 || targetAnswer.overLimit;
            return (
              <DropdownMenuItem
                key={row.list.id}
                disabled={disabled}
                title={
                  targetAnswer?.takeable === 0 && targetAnswer.notTaken[0]
                    ? t(`intakeReason.${targetAnswer.notTaken[0].reason}`)
                    : undefined
                }
                onSelect={() => {
                  if (targetAnswer && !disabled) {
                    handoverTo(
                      targetAnswer.takeableIterationIds,
                      targetAnswer.notTaken,
                      row.list.id,
                    );
                  }
                }}
              >
                <span className="flex w-full items-center gap-3">
                  {row.list.name}
                  <Takeable count={targetAnswer?.takeable} total={targetAnswer?.total} />
                </span>
              </DropdownMenuItem>
            );
          })}
        </DropdownMenuSubContent>
      </DropdownMenuSub>
    </>
  );
}

// How many of the picked documents the list would take.
function Takeable({ count, total }: { count: number | undefined; total: number | undefined }) {
  const { t } = useTranslation("documents");
  return (
    <span className="ml-auto text-xs text-muted-foreground tabular-nums">
      {t("selection.takeable", { count: count ?? 0, total: total ?? 0 })}
    </span>
  );
}

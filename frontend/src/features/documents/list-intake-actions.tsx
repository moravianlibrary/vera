// Documents offers a new list or an existing list from the picked rows or current filter.

import { useQueries } from "@tanstack/react-query";
import type { DocumentQuery } from "@vera/contract/documents";
import { toDocumentSearchParams } from "@vera/contract/documents";
import type { ListIntakeRequest } from "@vera/contract/lists";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { assessListIntake } from "@/api/lists";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Label } from "@/components/ui/label";
import { Separator } from "@/components/ui/separator";
import { useListIntakeQuery, useListsQuery } from "@/features/lists/use-lists-query";
import { saveListHandover } from "@/hooks/list-handover-storage";

export function ListIntakeActions({
  pickedIds,
  query,
  matchingCount,
}: {
  pickedIds: ReadonlySet<string> | null;
  query: DocumentQuery;
  matchingCount: number;
}) {
  const { t } = useTranslation("documents");
  const navigate = useNavigate();
  const [allMatching, setAllMatching] = useState(false);
  const [intakeRequest, setIntakeRequest] = useState<ListIntakeRequest | null>(null);
  const lists = useListsQuery({ states: ["Planned", "InProgress"] });

  useEffect(() => {
    setIntakeRequest(null);
    if (pickedIds === null || (!allMatching && pickedIds.size === 0)) {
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

  if (pickedIds === null) return null;

  const answer = intake.data;
  const baseDisabled = answer === undefined || answer.takeable === 0 || answer.overLimit;
  const reason = answer?.notTaken[0]?.reason;
  const reasonText = reason === undefined ? undefined : t(`intakeReason.${reason}`);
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
      <Separator orientation="vertical" className="mx-1 h-5" />
      <Label className="flex items-center gap-1 text-xs">
        <Checkbox
          checked={allMatching}
          onCheckedChange={(checked) => setAllMatching(checked === true)}
        />
        {t("page.allMatching", { count: matchingCount })}
      </Label>
      <Button
        size="sm"
        variant="outline"
        className="h-7"
        disabled={baseDisabled}
        title={answer?.takeable === 0 ? reasonText : undefined}
        onClick={() => answer && handoverTo(answer.takeableIterationIds, answer.notTaken, null)}
      >
        {t("page.createListFromSelection", {
          count: answer?.takeable ?? 0,
          total: answer?.total ?? 0,
        })}
      </Button>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button size="sm" variant="outline" className="h-7" disabled={baseDisabled}>
            {t("page.addToList", { count: answer?.takeable ?? 0, total: answer?.total ?? 0 })}
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start">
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
                {row.list.name} ({targetAnswer?.takeable ?? 0} of {targetAnswer?.total ?? 0})
              </DropdownMenuItem>
            );
          })}
        </DropdownMenuContent>
      </DropdownMenu>
      {answer?.overLimit && (
        <span className="text-xs text-muted-foreground">
          {t("page.overListLimit", { count: answer.takeable, limit: answer.limit })}
        </span>
      )}
      {answer?.takeable === 0 && reasonText && (
        <span className="text-xs text-muted-foreground">{reasonText}</span>
      )}
    </>
  );
}

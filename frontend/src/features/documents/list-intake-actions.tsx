// Documents offers a new list or one searched existing list from the picked rows or current filter.

import type { DocumentQuery } from "@vera/contract/documents";
import { toDocumentSearchParams } from "@vera/contract/documents";
import type { ListIntakeRequest } from "@vera/contract/lists";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { DialogShell } from "@/components/dialogs/dialog-shell";
import { QueryError } from "@/components/query-state";
import { ListStateBadge } from "@/components/status-badge";
import {
  Command,
  CommandEmpty,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { DropdownMenuItem } from "@/components/ui/dropdown-menu";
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
  const [isPickerOpen, setIsPickerOpen] = useState(false);
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [listId, setListId] = useState<string | null>(null);
  const lists = useListsQuery({ states: ["Planned", "InProgress"], search: debouncedSearch });

  useEffect(() => {
    setIntakeRequest(null);
    if (!allMatching && pickedIds.size === 0) return;
    const request: ListIntakeRequest = {
      listId: null,
      selection: allMatching
        ? { kind: "filter", query: toDocumentSearchParams(query).toString() }
        : { kind: "ids", documentIds: [...pickedIds] },
    };
    const timer = setTimeout(() => setIntakeRequest(request), 250);
    return () => clearTimeout(timer);
  }, [pickedIds, allMatching, query]);

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedSearch(search), 250);
    return () => clearTimeout(timer);
  }, [search]);

  const newListIntake = useListIntakeQuery(intakeRequest);
  const existingIntake = useListIntakeQuery(
    intakeRequest !== null && listId !== null ? { ...intakeRequest, listId } : null,
  );
  const answer = newListIntake.data;
  const selectedAnswer = existingIntake.data;
  const baseDisabled = answer === undefined || answer.takeable === 0 || answer.overLimit;
  const newListReason = answer?.notTaken[0]?.reason;
  const newListWhy = answer?.overLimit
    ? t("page.overListLimit", { count: answer.takeable, limit: answer.limit })
    : answer?.takeable === 0 && newListReason !== undefined
      ? t(`intakeReason.${newListReason}`)
      : undefined;
  const reason = selectedAnswer?.notTaken[0]?.reason;
  const why = selectedAnswer?.overLimit
    ? t("page.overListLimit", {
        count: selectedAnswer.takeable,
        limit: selectedAnswer.limit,
      })
    : selectedAnswer?.takeable === 0 && reason !== undefined
      ? t(`intakeReason.${reason}`)
      : undefined;

  const handoverTo = (
    takeableIterationIds: string[],
    notTaken: NonNullable<typeof answer>["notTaken"],
    targetListId: string | null,
  ) => {
    const handover = { takeableIterationIds, notTaken, query };
    saveListHandover(handover);
    navigate(targetListId === null ? "/lists/new" : `/lists/${targetListId}/edit`, {
      state: { listHandover: handover },
    });
  };

  const closePicker = () => {
    setIsPickerOpen(false);
    setListId(null);
    setSearch("");
    setDebouncedSearch("");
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
        {newListWhy !== undefined && (
          <span className="text-xs text-muted-foreground">{newListWhy}</span>
        )}
      </DropdownMenuItem>
      <DropdownMenuItem
        disabled={baseDisabled}
        onSelect={() => {
          setListId(null);
          setIsPickerOpen(true);
        }}
      >
        {t("selection.addToList")}
      </DropdownMenuItem>
      <DialogShell
        isOpen={isPickerOpen}
        onClose={closePicker}
        title={t("selection.addToList")}
        description={t("selection.addToListDescription")}
        primary={{
          label: t("selection.add"),
          isDisabled:
            selectedAnswer === undefined ||
            selectedAnswer.takeable === 0 ||
            selectedAnswer.overLimit,
          onSelect: () => {
            if (selectedAnswer && listId) {
              handoverTo(selectedAnswer.takeableIterationIds, selectedAnswer.notTaken, listId);
            }
          },
        }}
      >
        <Command shouldFilter={false}>
          <CommandInput
            value={search}
            onValueChange={(value) => {
              setSearch(value);
              setListId(null);
            }}
            placeholder={t("selection.searchLists")}
            aria-label={t("selection.searchLists")}
          />
          <CommandList
            onScroll={(event) => {
              const target = event.currentTarget;
              if (target.scrollTop + target.clientHeight >= target.scrollHeight - 32) {
                lists.paging.onLoadMore();
              }
            }}
          >
            <CommandEmpty>
              {lists.isError ? (
                <QueryError
                  failure={{
                    text: t("listsPage.loadFailure", { ns: "lists" }),
                    onRetry: lists.refetch,
                  }}
                />
              ) : lists.isLoading ? (
                t("listRows.loading", { ns: "lists" })
              ) : (
                t("selection.noListsMatch")
              )}
            </CommandEmpty>
            {(lists.items ?? []).map((row) => (
              <CommandItem
                key={row.list.id}
                value={row.list.id}
                onSelect={() => setListId(row.list.id)}
                className="items-start py-2"
              >
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-medium">
                    {row.list.number} · {row.list.name}
                  </span>
                  <span className="mt-1 block">
                    <ListStateBadge state={row.state} />
                  </span>
                </span>
              </CommandItem>
            ))}
            {lists.paging.isLoadingMore && (
              <p className="py-2 text-center text-xs text-muted-foreground">
                {t("list.loadingMore")}
              </p>
            )}
          </CommandList>
        </Command>
        {listId !== null && selectedAnswer !== undefined && (
          <div className="mt-3 border-t pt-3 text-sm">
            <p>
              {t("selection.takeable", {
                count: selectedAnswer.takeable,
                total: selectedAnswer.total,
              })}
            </p>
            {why !== undefined && <p className="mt-1 text-xs text-muted-foreground">{why}</p>}
          </div>
        )}
      </DialogShell>
    </>
  );
}

function Takeable({ count, total }: { count: number | undefined; total: number | undefined }) {
  const { t } = useTranslation("documents");
  return (
    <span className="ml-auto text-xs text-muted-foreground tabular-nums">
      {t("selection.takeable", { count: count ?? 0, total: total ?? 0 })}
    </span>
  );
}

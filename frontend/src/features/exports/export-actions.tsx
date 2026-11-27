// Offers export profiles that accept the current view and starts a task run.

import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { ExportRequest } from "@vera/contract/exports";
import type { Session } from "@vera/domain/entities";
import { Download } from "lucide-react";
import { useTranslation } from "react-i18next";
import { startExport } from "@/api/exports";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { taskInvalidations } from "@/features/tasks/use-tasks-query";
import { usePluginInstancesQuery } from "@/hooks/use-reference-query";

export function ExportActions({
  session,
  source,
  count,
}: {
  readonly session: Session;
  readonly source: ExportRequest["source"];
  readonly count: number;
}) {
  const { t } = useTranslation("common");
  const queryClient = useQueryClient();
  const instances = usePluginInstancesQuery();
  const mutation = useMutation({
    mutationFn: (request: ExportRequest) => startExport(request),
    onSuccess: async () => {
      await Promise.all(
        taskInvalidations.map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      );
    },
  });
  const limit = session.exportRowLimit ?? null;
  const kind = source.kind === "list" ? "listMembers" : source.kind;
  const profiles = (instances.data ?? []).filter(
    (instance) =>
      instance.kind === "ExportProfile" &&
      instance.isEnabled &&
      instance.exportRecords?.includes(kind),
  );
  if (profiles.length === 0) return null;
  const overLimit = limit !== null && count > limit;
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button size="sm" variant="outline" disabled={mutation.isPending}>
          <Download />
          {t("exportAction.label")}
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start">
        {profiles.map((profile) => (
          <DropdownMenuItem
            key={profile.id}
            disabled={overLimit}
            title={overLimit ? t("exportAction.overLimit", { count, limit }) : undefined}
            onSelect={() => mutation.mutate({ profileId: profile.id, source })}
          >
            {profile.name}
            {overLimit ? ` — ${t("exportAction.overLimit", { count, limit })}` : ""}
          </DropdownMenuItem>
        ))}
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

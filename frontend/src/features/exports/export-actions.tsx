// Offers export profiles that accept the current view and starts a task run.

import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { ExportRequest } from "@vera/contract/exports";
import type { Session } from "@vera/domain/entities";
import type { PluginInstance } from "@vera/domain/plugins";
import { Download } from "lucide-react";
import { useTranslation } from "react-i18next";
import { startExport } from "@/api/exports";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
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
  const exporting = useExport(session, source, count);
  if (exporting.profiles.length === 0) return null;
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button size="sm" variant="outline" disabled={exporting.isPending}>
          <Download />
          {t("exportAction.label")}
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start">
        <ProfileItems exporting={exporting} />
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

// The same profiles inside another menu, as a selection's Actions menu holds them.
export function ExportSubmenu({
  session,
  source,
  count,
}: {
  readonly session: Session;
  readonly source: ExportRequest["source"];
  readonly count: number;
}) {
  const { t } = useTranslation("common");
  const exporting = useExport(session, source, count);
  if (exporting.profiles.length === 0) return null;
  return (
    <DropdownMenuSub>
      <DropdownMenuSubTrigger disabled={exporting.isPending}>
        <Download />
        {t("exportAction.label")}
      </DropdownMenuSubTrigger>
      <DropdownMenuSubContent>
        <ProfileItems exporting={exporting} />
      </DropdownMenuSubContent>
    </DropdownMenuSub>
  );
}

interface Exporting {
  readonly profiles: readonly PluginInstance[];
  readonly overLimit: { count: number; limit: number } | null;
  readonly isPending: boolean;
  readonly start: (profileId: string) => void;
}

// EXPORT-records: only the profiles offered on this view's records.
function useExport(session: Session, source: ExportRequest["source"], count: number): Exporting {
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
  return {
    profiles: (instances.data ?? []).filter(
      (instance) =>
        instance.kind === "ExportProfile" &&
        instance.isEnabled &&
        instance.exportRecords?.includes(kind),
    ),
    overLimit: limit !== null && count > limit ? { count, limit } : null,
    isPending: mutation.isPending,
    start: (profileId) => mutation.mutate({ profileId, source }),
  };
}

function ProfileItems({ exporting }: { readonly exporting: Exporting }) {
  const { t } = useTranslation("common");
  const { overLimit } = exporting;
  const note = overLimit === null ? undefined : t("exportAction.overLimit", overLimit);
  return exporting.profiles.map((profile) => (
    <DropdownMenuItem
      key={profile.id}
      disabled={overLimit !== null}
      title={note}
      onSelect={() => exporting.start(profile.id)}
    >
      {profile.name}
      {note === undefined ? "" : ` — ${note}`}
    </DropdownMenuItem>
  ));
}

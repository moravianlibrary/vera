// Shape: System, inside the shell; one form edits the single public announcement.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { announcementDraftSchema } from "@vera/contract/announcement";
import type { Names } from "@vera/domain/names";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import { getAnnouncement, removeAnnouncement, setAnnouncement } from "@/api/announcement";
import { NamesField } from "@/components/fields/names-field";
import { PageContent, PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { AnnouncementStrip } from "@/features/system/announcement-strip";

export function AnnouncementPage() {
  const { t } = useTranslation("system");
  const client = useQueryClient();
  const query = useQuery({ queryKey: ["announcement"], queryFn: getAnnouncement });
  const [texts, setTexts] = useState<Names>({});
  const [severity, setSeverity] = useState("info");
  const [showUntil, setShowUntil] = useState("");
  useEffect(() => {
    if (query.data) {
      setTexts(query.data.texts);
      setSeverity(query.data.severity);
      setShowUntil(query.data.showUntil?.slice(0, 16) ?? "");
    }
  }, [query.data]);
  const publish = useMutation({
    mutationFn: setAnnouncement,
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: ["announcement"] });
    },
  });
  const remove = useMutation({
    mutationFn: removeAnnouncement,
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: ["announcement"] });
      setTexts({});
    },
  });
  const publishForm = (event: React.FormEvent) => {
    event.preventDefault();
    const parsed = announcementDraftSchema.safeParse({
      texts,
      severity,
      showUntil: showUntil ? new Date(showUntil).toISOString() : null,
    });
    if (parsed.success) publish.mutate(parsed.data);
  };
  return (
    <>
      <PageHeader title={t("announcement.title")} />
      <PageContent>
        <div className="mx-auto grid max-w-3xl gap-4">
          {query.data ? <AnnouncementStrip /> : <p>{t("announcement.none")}</p>}
          <form className="grid gap-4" onSubmit={publishForm}>
            <NamesField
              id="announcement-text"
              label={t("announcement.text")}
              names={texts}
              onChange={setTexts}
              valueKind="description"
              multiline
            />
            <div className="grid gap-2">
              <Label htmlFor="announcement-severity">{t("announcement.severity")}</Label>
              <Select value={severity} onValueChange={setSeverity}>
                <SelectTrigger id="announcement-severity">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="info">{t("announcement.info")}</SelectItem>
                  <SelectItem value="warning">{t("announcement.warning")}</SelectItem>
                  <SelectItem value="outage">{t("announcement.outage")}</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="grid gap-2">
              <Label htmlFor="announcement-until">{t("announcement.showUntil")}</Label>
              <Input
                id="announcement-until"
                type="datetime-local"
                value={showUntil}
                onChange={(event) => setShowUntil(event.target.value)}
              />
            </div>
            <div className="flex gap-2">
              <Button type="submit" disabled={publish.isPending}>
                {t("announcement.publish")}
              </Button>
              <Button
                type="button"
                variant="outline"
                disabled={remove.isPending || !query.data}
                onClick={() => remove.mutate()}
              >
                {t("announcement.remove")}
              </Button>
            </div>
          </form>
        </div>
      </PageContent>
    </>
  );
}

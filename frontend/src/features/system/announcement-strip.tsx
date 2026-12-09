import { useQuery } from "@tanstack/react-query";
import { nameIn } from "@vera/domain/names";
import { AlertTriangle, Info, Siren } from "lucide-react";
import { useTranslation } from "react-i18next";
import { getAnnouncement } from "@/api/announcement";
import { i18n } from "@/i18n";
import { formatShortDayAndTime } from "@/lib/format-date";

export function AnnouncementStrip() {
  const { t } = useTranslation("system");
  const query = useQuery({
    queryKey: ["announcement"],
    queryFn: getAnnouncement,
    refetchInterval: 180_000,
  });
  const announcement = query.data;
  if (!announcement) return null;
  const language = i18n.resolvedLanguage?.startsWith("en") ? "en" : "cs";
  const copy = nameIn(announcement.texts, language);
  const Icon =
    announcement.severity === "outage"
      ? Siren
      : announcement.severity === "warning"
        ? AlertTriangle
        : Info;
  const tone =
    announcement.severity === "outage"
      ? "border-tone-red bg-tone-red/15 text-tone-red-foreground"
      : announcement.severity === "warning"
        ? "border-tone-amber bg-tone-amber/15 text-tone-amber-foreground"
        : "border-tone-blue bg-tone-blue/15 text-tone-blue-foreground";
  const role = announcement.severity === "outage" ? "alert" : "status";
  const until =
    announcement.showUntil === null ? null : formatShortDayAndTime(announcement.showUntil);
  return (
    <div role={role} className={`flex shrink-0 items-start gap-3 border-b px-4 py-3 ${tone}`}>
      <Icon aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
      <div className="min-w-0 flex-1 text-sm">
        <p>{copy}</p>
        {until !== null && (
          <p className="mt-1 text-xs">{t("announcement.until", { date: until })}</p>
        )}
      </div>
    </div>
  );
}

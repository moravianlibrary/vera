// What Tasks and Schedules say about runs and time ([ENT-run]): a trigger,
// an overlap, how long a run took. A run's state is components/run-state-badge.tsx's, a cadence
// lib/format-cadence.ts's and a moment lib/format-moment.ts's.

import type { Run, RunFrom } from "@vera/contract/tasks";
import type { Overlap } from "@vera/domain/schedules";
import type { TriggerKind } from "@vera/domain/tasks";
import { i18n } from "@/i18n";

export const triggerLabels = {
  schedule: "tasks:taskWords.schedule",
  approval: "tasks:taskWords.approval",
  manual: "tasks:taskWords.manual",
  repeat: "tasks:taskWords.repeat",
} as const satisfies Record<TriggerKind, string>;

export const overlapLabels = {
  skip: "tasks:taskWords.skip",
  wait: "tasks:taskWords.wait",
} as const satisfies Record<Overlap, string>;

// Under a cadence, what an overlapping run does.
export const overlapNotes = {
  skip: "tasks:taskWords.skipsOverlap",
  wait: "tasks:taskWords.waitsPrevious",
} as const satisfies Record<Overlap, string>;

export function runTitleText(what: Run["what"]): string {
  if (typeof what === "string") {
    const manual = what.match(/^(.*) — run by hand$/);
    return manual === null ? what : i18n.t("tasks:runParts.manualTitle", { name: manual[1] });
  }
  const language = i18n.language.split("-")[0] ?? "en";
  const name = what.names[language] ?? Object.values(what.names)[0] ?? "";
  switch (what.kind) {
    case "manual":
      return i18n.t("tasks:runParts.manualTitle", { name });
    case "schedule":
      return i18n.t("tasks:runParts.scheduleTitle", { name });
    case "export":
      return i18n.t("tasks:runParts.exportTitle", { name });
    case "placing":
      return i18n.t("tasks:runParts.placingTitle");
    case "recheck":
      return i18n.t("tasks:runParts.recheckTitle");
    case "other":
      return i18n.t("tasks:runParts.otherTitle", { name });
  }
}

export function runSourceText(name: string): string {
  return name === "recheck" ? i18n.t("tasks:runParts.recheckSource") : name;
}

export function placeName(from: RunFrom): string {
  if ("entry" in from) return i18n.t(`common:navigation.entry.${from.entry}`);
  const root = from.path.split(/[/?]/)[1];
  const entry = root === "review" ? "validations" : root;
  const known = [
    "my-documents",
    "documents",
    "requests",
    "validations",
    "lists",
    "projects",
    "categories",
    "mixes",
    "intentions",
    "tasks",
    "schedules",
    "access",
    "plugins",
    "properties",
    "hooks",
    "watchlists",
    "announcement",
  ];
  return entry !== undefined && known.includes(entry)
    ? i18n.t(`common:navigation.entry.${entry}`)
    : from.label;
}

// "Monthly output — {period}" as one of its occurrences is named.
export function repeatNameOf(pattern: string): string {
  return pattern.replace("{period}", i18n.t("tasks:taskWords.ellipsis"));
}

// "38 s", "4 min 12 s", "1 h 5 min".
export function durationText(milliseconds: number): string {
  const seconds = Math.max(0, Math.round(milliseconds / 1000));
  if (seconds < 60) {
    return i18n.t("tasks:taskWords.seconds", { count: seconds });
  }

  if (seconds < 3600) {
    return i18n.t("tasks:taskWords.minutesSeconds", {
      minutes: Math.floor(seconds / 60),
      seconds: seconds % 60,
    });
  }

  return i18n.t("tasks:taskWords.hoursMinutes", {
    hours: Math.floor(seconds / 3600),
    minutes: Math.floor((seconds % 3600) / 60),
  });
}

// "under a minute left", "about 4 min left", "about 2 h left".
export function timeLeftText(seconds: number): string {
  if (seconds < 60) {
    return i18n.t("tasks:taskWords.underMinuteLeft");
  }

  if (seconds < 3600) {
    return i18n.t("tasks:taskWords.minutesLeft", { count: Math.round(seconds / 60) });
  }

  return i18n.t("tasks:taskWords.hoursLeft", { count: Math.round(seconds / 3600) });
}

// How long a run took, or has been running.
export function tookText(
  run: { startedAt: string; finishedAt: string | null },
  asOf: string,
): string {
  const end = run.finishedAt ?? asOf;
  return durationText(Date.parse(end) - Date.parse(run.startedAt));
}

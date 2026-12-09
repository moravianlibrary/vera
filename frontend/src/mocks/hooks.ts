// The Hooks mock owns subscriptions, batching, retries and exhausted deliveries;
// each channel invocation is a single delivery attempt ([ENT-hook] "Hooks"; [ENT-hook] §4.12).

import type {
  Hook,
  HookAttempt,
  HookChannel,
  HookDelivery,
  HookDraft,
  HookEvent,
  HookIndex,
  HookPreview,
  HookTestResult,
} from "@vera/contract/hooks";
import { hookDraftSchema, hookEventSchema, subjectKindOfEvent } from "@vera/contract/hooks";
import { newId } from "@vera/contract/ids";
import type { Session } from "@vera/domain/entities";
import { retryAtOf, sendAtOf } from "@vera/domain/hooks";
import { primaryLinkOf } from "@vera/domain/iterations";
import { hasPermission, permissionKeys } from "@vera/domain/permissions";
import { database } from "@/mocks/database";
import type { Outcome, Refusal } from "@/mocks/mutations";
import { issueNotificationToken } from "@/mocks/notification-tokens";
import {
  implementationOf,
  kindOf,
  liveInstances,
  offeredExportRecords,
} from "@/mocks/plugin-instances";
import { mockNow } from "@/mocks/today";
import { userSettingsOf } from "@/mocks/user-settings";

import { matchingIdsOf } from "@/mocks/watchlists";

const retentionDays = 30;
const forbidden: Refusal = { status: 403, message: "You may not configure hooks" };
const missing: Refusal = { status: 404, message: "No such hook or delivery" };

export function canReadHooks(session: Session): boolean {
  return hasPermission(session, "hook.read");
}

export function hookChannels(): HookChannel[] {
  return liveInstances().flatMap((instance): HookChannel[] => {
    if (kindOf(instance) !== "DeliveryChannel") {
      return [];
    }

    const version = implementationOf(instance)?.versions.find(
      (entry) => entry.version === instance.version,
    );
    const iface = version?.declares.channelInterface;
    if (iface === null || iface === undefined) {
      return [];
    }

    return [
      {
        id: instance.id,
        name: instance.name,
        interface: iface,
        isEnabled: instance.isEnabled,
        takesFiles: version?.declares.takesFiles ?? false,
      },
    ];
  });
}

function channelRefusal(draft: HookDraft): Refusal | null {
  const channel = hookChannels().find((candidate) => candidate.id === draft.channelId);
  if (channel === undefined || !channel.isEnabled) {
    return {
      status: 422,
      code: "hook.channel_unavailable",
      message: "Choose an enabled delivery channel",
    };
  }

  if (channel.interface === "Webhook" && !/^https:\/\//.test(draft.recipient)) {
    return { status: 422, code: "hook.recipient", message: "A webhook needs an HTTPS URL" };
  }
  if (draft.recipientPreference != null && channel.interface !== "Email") {
    return {
      status: 422,
      code: "hook.recipient_preference",
      message: "User-controlled delivery needs an email channel",
    };
  }

  if (draft.exportProfileId != null && !channel.takesFiles) {
    return {
      status: 422,
      code: "hook.channel_files",
      message: "Choose a delivery channel that takes files",
    };
  }

  const parsed = hookDraftSchema.safeParse(draft);
  if (!parsed.success) {
    const issue = parsed.error.issues[0];
    return {
      status: 422,
      code: issue?.code === "custom" ? issue.params?.code : "invalid",
      message: issue?.message ?? "Use valid hook conditions",
    };
  }

  if (draft.exportProfileId != null) {
    const profile = database.pluginInstances.find(
      (candidate) => candidate.id === draft.exportProfileId,
    );
    const implementation = profile === undefined ? undefined : implementationOf(profile);
    const accepted = profile === undefined ? [] : offeredExportRecords(profile);
    if (profile === undefined || !profile.isEnabled || implementation?.kind !== "ExportProfile") {
      return {
        status: 422,
        code: "hook.export_profile",
        message: "Choose an enabled export profile",
      };
    }
    if (
      draft.events.some((event) => {
        const kind = subjectKindOfEvent(event);
        return (
          (kind !== "documents" && kind !== "lists") ||
          !accepted.includes(kind === "lists" ? "listMembers" : "documents")
        );
      })
    ) {
      return {
        status: 422,
        code: "hook.export_profile_kind",
        message: "The export profile does not take this event's records",
      };
    }
  }

  return null;
}

function replaceDelivery(delivery: HookDelivery): HookDelivery {
  const index = database.hookDeliveries.findIndex((candidate) => candidate.id === delivery.id);
  database.hookDeliveries.splice(index, 1, delivery);
  return delivery;
}

// The mock invokes an enabled channel once. An unreachable demo endpoint fails
// predictably; a disabled channel cannot send. No network call leaves MSW.
function attemptDelivery(delivery: HookDelivery, now: Date): HookDelivery {
  const hook = database.hooks.find((candidate) => candidate.id === delivery.hookId);
  if (hook === undefined) {
    return delivery;
  }

  const channel = hookChannels().find((candidate) => candidate.id === hook.channelId);
  if (channel === undefined || !channel.isEnabled) {
    return delivery;
  }

  let recipientUserId: string | null = null;
  if (hook.recipientPreference != null) {
    const recipient = database.users.find(
      (user) => user.email?.toLowerCase() === delivery.recipient.toLowerCase(),
    );
    if (recipient === undefined) {
      return replaceDelivery({
        ...delivery,
        state: "gave_up",
        sendAt: null,
        lastError: "User-addressed Hook recipient is not a VERA user",
      });
    }
    recipientUserId = recipient.id;
    const settings = userSettingsOf(recipient.id).notifications;
    // WATCH-channel-off: *No hook email* stops every hook, those added later included.
    if (
      settings?.doNotSend ||
      settings?.noHookEmail === true ||
      settings?.hooks[hook.id] === false ||
      (settings?.hooks[hook.id] === undefined && !hook.recipientPreference.defaultEnabled)
    ) {
      return replaceDelivery({ ...delivery, state: "suppressed", sendAt: null, lastError: null });
    }
  }

  const failure = delivery.recipient.includes("ops.internal")
    ? "connect ETIMEDOUT ops.internal:443"
    : null;
  const attemptNumber = delivery.attempts + 1;
  if (hook.exportProfileId != null) {
    const profile = database.pluginInstances.find(
      (candidate) => candidate.id === hook.exportProfileId,
    );
    const implementation = profile === undefined ? undefined : implementationOf(profile);
    const fields = (profile?.configuration.fields ?? "")
      .split(",")
      .map((field) => field.trim())
      .filter(Boolean);
    const headings = (profile?.configuration.headings ?? "")
      .split(",")
      .map((heading) => heading.trim());
    const records = delivery.subjects.flatMap((subject) => {
      const direct = database.documents.find((candidate) => candidate.id === subject);
      if (direct !== undefined) return [direct];
      const iteration = database.iterations.find((candidate) => candidate.id === subject);
      if (iteration !== undefined) {
        const document = database.documents.find(
          (candidate) => candidate.id === iteration.documentId,
        );
        return document === undefined ? [] : [document];
      }
      return database.iterations
        .filter((candidate) => candidate.listId === subject)
        .flatMap((candidate) => {
          const document = database.documents.find((row) => row.id === candidate.documentId);
          return document === undefined ? [] : [document];
        });
    });
    const csv = [
      headings.length ? headings : fields,
      ...records.map((document) =>
        fields.map((field) => {
          if (field === "document.title") return document.title;
          if (field === "document.catalogId") return document.catalogId;
          if (field.startsWith("property."))
            return String(
              document.properties
                .find((property) => property.key === field.slice(9))
                ?.sources.at(-1)?.value ?? "",
            );
          return "";
        }),
      ),
    ]
      .map((row) => row.map((value) => `"${String(value).replaceAll('"', '""')}"`).join(","))
      .join("\r\n");
    database.hookAttachments.push({
      deliveryId: delivery.id,
      name: implementation?.name === "XlsxExport" ? "export.xlsx" : "export.csv",
      type:
        implementation?.name === "XlsxExport"
          ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          : "text/csv; charset=utf-8",
      content: new TextEncoder().encode(`\uFEFF${csv}\r\n`),
    });
  }
  const next = failure === null ? null : retryAtOf(now, attemptNumber, hook.retry);
  const updated: HookDelivery = {
    ...delivery,
    attempts: attemptNumber,
    state: failure === null ? "sent" : next === null ? "gave_up" : "waiting",
    sendAt: next?.toISOString() ?? null,
    lastError: failure,
    manageNotificationsUrl:
      failure === null && recipientUserId !== null
        ? `/email-notifications/${issueNotificationToken(recipientUserId, hook.id)}`
        : (delivery.manageNotificationsUrl ?? null),
  };
  const attempt: HookAttempt = {
    id: newId(),
    deliveryId: delivery.id,
    at: now.toISOString(),
    result: failure === null ? "sent" : "failed",
    detail: failure ?? "Delivered",
    durationMs: failure === null ? 160 : 0,
  };
  database.hookAttempts.push(attempt);
  return replaceDelivery(updated);
}

// Called when Hooks is read or acted on: due deliveries advance against mockNow.
export function settleDueDeliveries(now = mockNow()): void {
  for (const delivery of [...database.hookDeliveries]) {
    const hook = database.hooks.find((candidate) => candidate.id === delivery.hookId);
    if (
      hook?.state !== "active" ||
      !hookChannels().some((channel) => channel.id === hook.channelId && channel.isEnabled)
    ) {
      continue;
    }

    let current = delivery;
    while (
      current.state === "waiting" &&
      current.sendAt !== null &&
      Date.parse(current.sendAt) <= now.getTime()
    ) {
      current = attemptDelivery(current, new Date(current.sendAt));
    }
  }
}

export function hookIndex(): HookIndex {
  const now = mockNow();
  settleDueDeliveries(now);
  const cutoff = now.getTime() - retentionDays * 24 * 60 * 60_000;
  return {
    asOf: now.toISOString(),
    retentionDays,
    hooks: [...database.hooks],
    channels: hookChannels(),
    deliveries: database.hookDeliveries.filter(
      (delivery) =>
        delivery.state === "gave_up" ||
        delivery.state === "waiting" ||
        Date.parse(delivery.lastAt) >= cutoff,
    ),
    attempts: database.hookAttempts.filter((attempt) => Date.parse(attempt.at) >= cutoff),
  };
}

function checkWrite(session: Session): Refusal | null {
  return hasPermission(session, "hook.configure") ? null : forbidden;
}

export function createHook(session: Session, draft: HookDraft): Outcome<Hook> {
  const refusal = checkWrite(session) ?? channelRefusal(draft);
  if (refusal !== null) {
    return { refusal };
  }

  const hook: Hook = {
    ...draft,
    id: newId(),
    state: "active",
    createdBy: session.user.id,
    createdAt: mockNow().toISOString(),
    pause: null,
  };
  database.hooks.push(hook);
  return { value: hook };
}

export function saveHook(session: Session, hookId: string, draft: HookDraft): Outcome<Hook> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const index = database.hooks.findIndex((hook) => hook.id === hookId);
  if (index < 0) {
    return { refusal: missing };
  }

  const channelProblem = channelRefusal(draft);
  if (channelProblem !== null) {
    return { refusal: channelProblem };
  }

  const original = database.hooks[index];
  const updated: Hook = { ...original, ...draft };
  database.hooks.splice(index, 1, updated);
  return { value: updated };
}

export function pauseHook(session: Session, hookId: string, reason: string): Outcome<Hook> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const hook = database.hooks.find((candidate) => candidate.id === hookId);
  if (hook === undefined) {
    return { refusal: missing };
  }

  if (hook.state === "paused") {
    return {
      refusal: { status: 409, code: "hook.already_paused", message: "It is already paused." },
    };
  }

  const updated: Hook = {
    ...hook,
    state: "paused",
    pause: { by: session.user.id, at: mockNow().toISOString(), reason },
  };
  database.hooks.splice(database.hooks.indexOf(hook), 1, updated);
  // Events collected before pause stay; events arriving during pause are ignored.
  return { value: updated };
}

export function resumeHook(session: Session, hookId: string): Outcome<Hook> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const hook = database.hooks.find((candidate) => candidate.id === hookId);
  if (hook === undefined) {
    return { refusal: missing };
  }

  if (hook.state === "active") {
    return { refusal: { status: 409, code: "hook.active", message: "Already active" } };
  }

  const updated: Hook = { ...hook, state: "active", pause: null };
  database.hooks.splice(database.hooks.indexOf(hook), 1, updated);
  return { value: updated };
}

export function deleteHook(session: Session, hookId: string): Outcome<null> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const index = database.hooks.findIndex((hook) => hook.id === hookId);
  if (index < 0) {
    return { refusal: missing };
  }

  database.hooks.splice(index, 1);
  database.hookDeliveries = database.hookDeliveries.filter(
    (delivery) => delivery.hookId !== hookId || delivery.state === "sent",
  );
  return { value: null };
}

export function retryDelivery(session: Session, deliveryId: string): Outcome<HookDelivery> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const delivery = database.hookDeliveries.find((candidate) => candidate.id === deliveryId);
  if (delivery === undefined) {
    return { refusal: missing };
  }

  if (delivery.state !== "gave_up") {
    return {
      refusal: {
        status: 409,
        code: "hook.not_exhausted",
        message: "This delivery has not given up",
      },
    };
  }

  const hook = database.hooks.find((candidate) => candidate.id === delivery.hookId);
  if (
    hook === undefined ||
    !hookChannels().some((channel) => channel.id === hook.channelId && channel.isEnabled)
  ) {
    return {
      refusal: {
        status: 409,
        code: "hook.channel_unavailable",
        message: "Enable this hook's delivery channel before retrying",
      },
    };
  }

  return { value: attemptDelivery({ ...delivery, attempts: 0 }, mockNow()) };
}

export function retryAllDeliveries(session: Session, hookId: string): Outcome<HookDelivery[]> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const hook = database.hooks.find((candidate) => candidate.id === hookId);
  if (hook === undefined) {
    return { refusal: missing };
  }

  if (!hookChannels().some((channel) => channel.id === hook.channelId && channel.isEnabled)) {
    return {
      refusal: {
        status: 409,
        code: "hook.channel_unavailable",
        message: "Enable this hook's delivery channel before retrying",
      },
    };
  }

  return {
    value: database.hookDeliveries
      .filter((delivery) => delivery.hookId === hookId && delivery.state === "gave_up")
      .map((delivery) => attemptDelivery({ ...delivery, attempts: 0 }, mockNow())),
  };
}

export function discardDelivery(session: Session, deliveryId: string): Outcome<HookDelivery> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const delivery = database.hookDeliveries.find((candidate) => candidate.id === deliveryId);
  if (delivery === undefined) {
    return { refusal: missing };
  }

  if (delivery.state !== "gave_up") {
    return {
      refusal: {
        status: 409,
        code: "hook.not_exhausted",
        message: "Only an exhausted delivery may be discarded",
      },
    };
  }

  return { value: replaceDelivery({ ...delivery, state: "discarded" }) };
}

export function sendNow(session: Session, hookId: string): Outcome<HookDelivery[]> {
  const refusal = checkWrite(session);
  if (refusal !== null) {
    return { refusal };
  }

  const hook = database.hooks.find((candidate) => candidate.id === hookId);
  if (hook === undefined) {
    return { refusal: missing };
  }

  if (hook.state !== "active") {
    return {
      refusal: {
        status: 409,
        code: "hook.already_paused",
        message: "It is already paused.",
      },
    };
  }

  if (!hookChannels().some((channel) => channel.id === hook.channelId && channel.isEnabled)) {
    return {
      refusal: {
        status: 409,
        code: "hook.channel_unavailable",
        message: "Enable this hook's delivery channel before sending",
      },
    };
  }

  return {
    value: database.hookDeliveries
      .filter(
        (delivery) =>
          delivery.hookId === hookId && delivery.state === "waiting" && delivery.attempts === 0,
      )
      .map((delivery) => attemptDelivery(delivery, mockNow())),
  };
}

export function previewHook(session: Session, draft: HookDraft): Outcome<HookPreview> {
  // A preview is public wording and does not mutate delivery state. Readers may inspect it;
  // the separate send-test endpoint still requires configuration permission.
  const refusal: Refusal | null = !canReadHooks(session)
    ? { status: 403, message: "You may not read hooks" }
    : channelRefusal(draft);
  if (refusal !== null) {
    return { refusal };
  }

  const channel = hookChannels().find((candidate) => candidate.id === draft.channelId);
  if (channel === undefined) {
    return { refusal: missing };
  }

  // A sample payload has public wording only. It never interpolates status-log
  // internal notes, plugin configuration or channel secrets.
  const event = draft.events[0];
  // The newest subject of the event's kind, as the server picks it: ids are time ordered.
  const sampleSubject = newestId(
    (event.startsWith("run.")
      ? database.runs
      : event.startsWith("list.")
        ? database.lists
        : event.startsWith("request.")
          ? database.requests
          : database.iterations
    ).map((row) => row.id),
  );
  const sampleIteration = database.iterations.find(
    (iteration) => iteration.id === "00000018-0000-7000-8000-000000000007",
  );
  const sampleLink =
    sampleIteration === undefined ? null : (primaryLinkOf(sampleIteration)?.url ?? null);
  const publicText =
    draft.message === ""
      ? sampleSubject === null
        ? "Sample"
        : `${event}: ${sampleSubject}`
      : draft.message.replace(
          /\{(title|decision|public_text|link|task|error|list|pages|starts)\}/g,
          (_match, field: string) =>
            ({
              title: "Sample title",
              decision: "approved",
              public_text: "The request was approved",
              link: sampleLink ?? "https://vera.example/record",
              task: "Sample task",
              error: "A public error summary",
              list: "Sample list",
              pages: "18",
              starts: "1 July",
            })[field] ?? "",
        );
  return {
    value: { channel, recipient: draft.recipient, event, sampleSubject, publicText },
  };
}

export function sendTest(session: Session, draft: HookDraft): Outcome<HookTestResult> {
  const writeRefusal = checkWrite(session);
  if (writeRefusal !== null) {
    return { refusal: writeRefusal };
  }

  const preview = previewHook(session, draft);
  if ("refusal" in preview) {
    return preview;
  }

  // The mock channels answer at once, as the seed's recorded channels do on the server: the time
  // is what the channel measured. The unreachable endpoint stands for a channel that refuses.
  const isUnreachable = draft.recipient.includes("ops.internal");
  return {
    value: {
      sent: !isUnreachable,
      detail: isUnreachable ? "connect ETIMEDOUT ops.internal:443" : "Test delivered",
      durationMs: 0,
    },
  };
}

// Other mock resources call this when they record a public event. A paused hook
// ignores it; batching merges only the same hook and (if configured) recipient.
function matchesCondition(hook: Hook, event: HookEvent, subject: string): boolean {
  const kind = subjectKindOfEvent(event);
  const filter = hook.conditions[kind];
  if (filter === undefined || Object.keys(filter).length === 0) return true;
  const documentId =
    kind === "documents" || kind === "requests"
      ? (database.iterations.find((iteration) => iteration.id === subject)?.documentId ??
        database.requests.find((request) => request.id === subject)?.documentId ??
        subject)
      : subject;
  // HOOK-condition: hooks see every record, independently of the act's caller.
  const session: Session = {
    user: database.users[0],
    roleIds: [],
    groupIds: [],
    custodyCategoryIds: [],
    grants: permissionKeys.map((permission) => ({ permission, scope: "any" })),
  };
  return matchingIdsOf(session, { view: kind, filter }).includes(documentId);
}

export function recordHookEvent(
  event: HookEvent,
  subject: string,
  recipient: string,
  publicText: string,
  at = mockNow(),
): void {
  if (!hookEventSchema.safeParse(event).success) {
    return;
  }

  for (const hook of database.hooks.filter(
    (candidate) =>
      candidate.events.includes(event) &&
      candidate.state === "active" &&
      matchesCondition(candidate, event, subject),
  )) {
    const batch = hook.batch;
    const target = recipient || hook.recipient;
    const pending =
      batch === null
        ? undefined
        : database.hookDeliveries.find(
            (candidate) =>
              candidate.hookId === hook.id &&
              candidate.state === "waiting" &&
              candidate.attempts === 0 &&
              (batch.by === "all" || candidate.recipient === target),
          );
    if (pending !== undefined && batch !== null) {
      const updated: HookDelivery = {
        ...pending,
        subjects: [...pending.subjects, subject],
        events: [...pending.events, event],
        publicText: `${pending.publicText}\n${publicText}`,
        lastAt: at.toISOString(),
        sendAt: sendAtOf(new Date(pending.firstAt), at, batch).toISOString(),
      };
      replaceDelivery(updated);
      continue;
    }

    const delivery: HookDelivery = {
      id: newId(),
      hookId: hook.id,
      recipient: target,
      subjects: [subject],
      events: [event],
      publicText,
      state: "waiting",
      firstAt: at.toISOString(),
      lastAt: at.toISOString(),
      sendAt: batch === null ? at.toISOString() : sendAtOf(at, at, batch).toISOString(),
      attempts: 0,
      lastError: null,
    };
    database.hookDeliveries.push(delivery);
    if (batch === null) {
      attemptDelivery(delivery, at);
    }
  }
}

export function hooksUsingChannel(instanceId: string): Hook[] {
  return database.hooks.filter((hook) => hook.channelId === instanceId);
}

function newestId(ids: readonly string[]): string | null {
  return ids.reduce<string | null>(
    (newest, id) => (newest === null || id > newest ? id : newest),
    null,
  );
}

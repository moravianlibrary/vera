// Hooks over HTTP: reach, channel references, preview versus test, delivery
// transitions and plugin impact ([ENT-hook] "Hooks"; [ENT-hook] §4.12).

import type { HookDraft } from "@vera/contract/hooks";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import {
  createHook,
  deleteHook,
  discardDelivery,
  getHookIndex,
  pauseHook,
  previewHook,
  resumeHook,
  retryDelivery,
  retryHookDeliveries,
  saveHook,
  sendHookNow,
  sendHookTest,
} from "@/api/hooks";
import { ApiError } from "@/api/http";
import {
  getPublicNotificationPreferences,
  updatePublicNotificationPreferences,
} from "@/api/notification-preferences";
import {
  disablePluginInstance,
  enablePluginInstance,
  getPluginImpact,
  getPluginIndex,
} from "@/api/plugins";
import type { MockUserProfile } from "@/config/env";
import { database } from "@/mocks/database";
import { hookDeliveries } from "@/mocks/fixtures/hooks";
import { createHandlers } from "@/mocks/handlers";
import { issueNotificationToken } from "@/mocks/notification-tokens";
import { changeUserSettings, userSettingsOf } from "@/mocks/user-settings";

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());
const signInAs = (profile: MockUserProfile) => server.use(...createHandlers(profile));
const refusalOf = async (request: Promise<unknown>) => {
  try {
    await request;
    return null;
  } catch (error) {
    return error instanceof ApiError ? { status: error.status, code: error.problem?.code } : null;
  }
};

const draft: HookDraft = {
  name: "A new hook",
  events: ["run.failed"],
  conditions: {},
  channelId: "00000010-0000-7000-8000-000000000018",
  recipient: "#digitalizace",
  message: "{task} failed: {error}",
  batch: null,
  retry: { attempts: 3, backoff: "fixed" as const },
};

describe("Hooks", () => {
  it("gates reads and writes by hook permissions", async () => {
    signInAs("reader");
    expect(await refusalOf(getHookIndex())).toMatchObject({ status: 403 });
    expect(await refusalOf(previewHook(draft))).toMatchObject({ status: 403 });
    expect(await refusalOf(sendHookTest(draft))).toMatchObject({ status: 403 });
    expect(await refusalOf(createHook(draft))).toMatchObject({ status: 403 });
  });

  it("lists subscriptions, exhausted and waiting deliveries, and live channel instances", async () => {
    signInAs("admin");
    const index = await getHookIndex();
    expect(
      index.hooks.find((hook) => hook.id === "00000020-0000-7000-8000-aaaaaaaaaa02")?.batch,
    ).toMatchObject({
      waitMinutes: 15,
      maxMinutes: 60,
      by: "recipient",
    });
    expect(
      index.deliveries.filter(
        (delivery) =>
          delivery.hookId === "00000020-0000-7000-8000-aaaaaaaaaa03" &&
          delivery.state === "gave_up",
      ),
    ).toHaveLength(2);
    expect(
      index.channels.find((channel) => channel.id === "00000010-0000-7000-8000-000000000020"),
    ).toMatchObject({
      interface: "Webhook",
      isEnabled: true,
    });
  });

  it("previews public words without a send, and sends only on the test action", async () => {
    signInAs("admin");
    const before = await getHookIndex();
    const preview = await previewHook(draft);
    expect(preview.publicText).toContain("Sample task");
    expect(preview.publicText).not.toContain("xoxb-");
    expect((await getHookIndex()).attempts).toEqual(before.attempts);
    expect(await sendHookTest(draft)).toMatchObject({ sent: true });
    expect((await getHookIndex()).attempts).toEqual(before.attempts);
  });

  it("validates channels, creates, edits, pauses, resumes and removes a hook", async () => {
    signInAs("admin");
    expect(
      await refusalOf(createHook({ ...draft, channelId: "00000010-0000-7000-8000-000000000004" })),
    ).toMatchObject({
      status: 422,
      code: "hook.channel_unavailable",
    });
    const created = await createHook(draft);
    expect(created.state).toBe("active");
    expect((await pauseHook(created.id, "Maintenance")).pause?.reason).toBe("Maintenance");
    expect(await refusalOf(pauseHook(created.id, "Again"))).toMatchObject({ status: 409 });
    expect((await resumeHook(created.id)).state).toBe("active");
    expect((await saveHook(created.id, { ...draft, name: "Renamed" })).name).toBe("Renamed");
    await deleteHook(created.id);
    expect((await getHookIndex()).hooks.some((hook) => hook.id === created.id)).toBe(false);
  });

  it("retries and discards only exhausted deliveries; Send now flushes waiting ones", async () => {
    signInAs("admin");
    expect(await refusalOf(discardDelivery("00000021-0000-7000-8000-000000000021"))).toMatchObject({
      status: 409,
      code: "hook.not_exhausted",
    });
    expect((await retryDelivery("00000023-0000-7000-8000-000000000014")).state).toBe("waiting");
    expect((await discardDelivery("00000023-0000-7000-8000-000000000013")).state).toBe("discarded");
    const sent = await sendHookNow("00000020-0000-7000-8000-aaaaaaaaaa02");
    expect(sent.map((delivery) => delivery.state)).toEqual(["sent", "sent"]);
    expect(
      (await getHookIndex()).attempts.some(
        (attempt) =>
          attempt.deliveryId === "00000021-0000-7000-8000-000000000021" &&
          attempt.result === "sent",
      ),
    ).toBe(true);
  });

  it("retries every exhausted delivery of one hook without touching another hook", async () => {
    signInAs("admin");
    database.hookDeliveries.push({
      ...hookDeliveries[0],
      id: "00000021-0000-7000-8000-000000009999",
      state: "gave_up",
    });
    const retried = await retryHookDeliveries("00000020-0000-7000-8000-aaaaaaaaaa03");
    expect(retried.map((delivery) => delivery.id)).toEqual([
      "00000021-0000-7000-8000-000000009999",
    ]);
    expect(
      (await getHookIndex()).deliveries.find(
        (delivery) => delivery.id === "00000021-0000-7000-8000-000000000021",
      )?.state,
    ).toBe("sent");
    database.hookDeliveries.splice(
      database.hookDeliveries.findIndex(
        (delivery) => delivery.id === "00000021-0000-7000-8000-000000009999",
      ),
      1,
    );
  });

  it("counts dependent hooks in Plugins and stops pending sends while disabled", async () => {
    signInAs("admin");
    expect(
      (await getPluginImpact("00000010-0000-7000-8000-000000000017")).hookCount,
    ).toBeGreaterThan(0);
    expect(
      (await getPluginIndex()).instances.find(
        (instance) => instance.id === "00000010-0000-7000-8000-000000000017",
      )?.hooks,
    ).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ id: "00000020-0000-7000-8000-aaaaaaaaaa02" }),
      ]),
    );
    await disablePluginInstance("00000010-0000-7000-8000-000000000017");
    expect(
      (await getHookIndex()).channels.find(
        (channel) => channel.id === "00000010-0000-7000-8000-000000000017",
      )?.isEnabled,
    ).toBe(false);
    await enablePluginInstance("00000010-0000-7000-8000-000000000017");
  });

  it("lets a recipient disable a Hook from a limited email link and suppresses delivery", async () => {
    signInAs("admin");
    const original = userSettingsOf("00000001-0000-7000-8000-000000000005").notifications;
    const token = issueNotificationToken(
      "00000001-0000-7000-8000-000000000005",
      "00000020-0000-7000-8000-aaaaaaaaaa02",
    );
    const before = await getPublicNotificationPreferences(token);
    expect(before.email).toBe("tomas.marek@muni.cz");
    expect(before.hooks.map((hook) => hook.id)).toContain("00000020-0000-7000-8000-aaaaaaaaaa02");
    const fixture = hookDeliveries.find((row) => row.id === "00000021-0000-7000-8000-000000000022");
    expect(fixture).toBeDefined();
    if (fixture === undefined) return;
    const delivery = {
      ...fixture,
      id: "00000021-0000-7000-8000-000000009998",
      state: "waiting" as const,
    };
    database.hookDeliveries.push(delivery);
    try {
      await updatePublicNotificationPreferences(token, {
        doNotSend: false,
        hooks: { ...before.notifications.hooks, "00000020-0000-7000-8000-aaaaaaaaaa02": false },
      });
      const result = await sendHookNow("00000020-0000-7000-8000-aaaaaaaaaa02");
      expect(result.find((row) => row.id === delivery.id)?.state).toBe("suppressed");
      expect(database.hookAttempts.some((attempt) => attempt.deliveryId === delivery.id)).toBe(
        false,
      );
    } finally {
      database.hookDeliveries.splice(
        database.hookDeliveries.findIndex((row) => row.id === delivery.id),
        1,
      );
      changeUserSettings("00000001-0000-7000-8000-000000000005", {
        notifications: original ?? {
          doNotSend: false,
          hooks: { "00000020-0000-7000-8000-aaaaaaaaaa02": true },
        },
      });
    }
  });

  it("suppresses every hook's email under No hook email (WATCH-channel-off)", async () => {
    signInAs("admin");
    const original = userSettingsOf("00000001-0000-7000-8000-000000000005").notifications;
    const fixture = hookDeliveries.find((row) => row.id === "00000021-0000-7000-8000-000000000022");
    if (fixture === undefined) return;
    const delivery = {
      ...fixture,
      id: "00000021-0000-7000-8000-000000009997",
      state: "waiting" as const,
    };
    database.hookDeliveries.push(delivery);
    try {
      changeUserSettings("00000001-0000-7000-8000-000000000005", {
        notifications: {
          doNotSend: false,
          hooks: { "00000020-0000-7000-8000-aaaaaaaaaa02": true },
          noHookEmail: true,
        },
      });
      const result = await sendHookNow("00000020-0000-7000-8000-aaaaaaaaaa02");
      expect(result.find((row) => row.id === delivery.id)?.state).toBe("suppressed");
    } finally {
      database.hookDeliveries.splice(
        database.hookDeliveries.findIndex((row) => row.id === delivery.id),
        1,
      );
      changeUserSettings("00000001-0000-7000-8000-000000000005", {
        notifications: original ?? {
          doNotSend: false,
          hooks: { "00000020-0000-7000-8000-aaaaaaaaaa02": true },
        },
      });
    }
  });
});

// Incoming public events obey subscription conditions and recipient batching.

import { describe, expect, it } from "vitest";
import { database } from "@/mocks/database";
import { createHook, hookChannels, recordHookEvent } from "@/mocks/hooks";
import { resolveSession } from "@/mocks/session";

describe("hook event collection", () => {
  it("delivers each subscribed code to an unbatched multi-code hook", () => {
    const template = database.hooks[0];
    if (template === undefined) throw new Error("Missing hook fixture");
    const hookId = "test-multi-code-hook";
    database.hooks.push({
      ...template,
      id: hookId,
      events: ["request.held", "iteration.ingested"],
      conditions: {},
      batch: null,
    });

    recordHookEvent("request.held", "R-held", "", "Held");
    recordHookEvent("iteration.ingested", "IT-ingested", "", "Ingested");

    expect(
      database.hookDeliveries
        .filter((delivery) => delivery.hookId === hookId)
        .map((delivery) => delivery.events),
    ).toEqual([["request.held"], ["iteration.ingested"]]);
    database.hooks = database.hooks.filter((hook) => hook.id !== hookId);
    database.hookDeliveries = database.hookDeliveries.filter(
      (delivery) => delivery.hookId !== hookId,
    );
  });

  it("matches a Documents category subtree using the subject, without caller access", () => {
    const template = database.hooks[0];
    const inside = database.iterations.find(
      (iteration) => iteration.categoryId === "00000005-0000-7000-8000-000000000021",
    );
    const outside = database.iterations.find(
      (iteration) => iteration.categoryId === "00000005-0000-7000-8000-000000000011",
    );
    if (!template || !inside || !outside) throw new Error("Missing category fixtures");
    const hook = {
      ...template,
      id: "condition-test",
      events: ["iteration.published" as const],
      conditions: { documents: { category: "00000005-0000-7000-8000-000000000002" } },
      batch: null,
    };
    database.hooks.push(hook);
    try {
      recordHookEvent("iteration.published", inside.id, "", "Inside");
      recordHookEvent("iteration.published", outside.id, "", "Outside");
      expect(
        database.hookDeliveries
          .filter((delivery) => delivery.hookId === hook.id)
          .map((delivery) => delivery.subjects),
      ).toEqual([[inside.id]]);
    } finally {
      database.hooks = database.hooks.filter((candidate) => candidate.id !== hook.id);
      database.hookDeliveries = database.hookDeliveries.filter(
        (delivery) => delivery.hookId !== hook.id,
      );
    }
  });

  it("groups a requester's subscribed events and caps the wait", () => {
    const before = database.hookDeliveries.length;
    const first = new Date("2026-06-25T11:00:00Z");
    recordHookEvent(
      "request.approved",
      "R-new-1",
      "reader@example.org",
      "The request was approved",
      first,
    );
    recordHookEvent(
      "request.declined",
      "R-new-2",
      "reader@example.org",
      "The request was denied",
      new Date("2026-06-25T11:50:00Z"),
    );
    recordHookEvent(
      "request.held",
      "R-new-3",
      "reader@example.org",
      "The request was withdrawn",
      new Date("2026-06-25T11:51:00Z"),
    );

    const added = database.hookDeliveries.slice(before);
    expect(added).toHaveLength(1);
    expect(added[0]).toMatchObject({
      hookId: "00000020-0000-7000-8000-aaaaaaaaaa02",
      subjects: ["R-new-1", "R-new-2"],
      events: ["request.approved", "request.declined"],
      state: "waiting",
      sendAt: "2026-06-25T12:00:00.000Z",
    });
  });

  it("ignores events while a hook is paused", () => {
    const before = database.hookDeliveries.length;
    recordHookEvent("list.created", "L-new", "/incoming", "A new list");
    expect(
      database.hookDeliveries
        .slice(before)
        .some((delivery) => delivery.hookId === "00000020-0000-7000-8000-aaaaaaaaaa04"),
    ).toBe(false);
  });

  it("attaches a generated export file and refuses channels without file support", () => {
    const template = database.hooks[0];
    const mail = hookChannels().find((channel) => channel.takesFiles);
    const noFiles = hookChannels().find((channel) => !channel.takesFiles);
    const profile = database.pluginInstances.find((instance) => instance.name === "For scanning");
    if (!template || !mail || !noFiles || !profile) throw new Error("Missing export hook fixtures");
    const draft = {
      ...template,
      name: "Export on list creation",
      events: ["list.created" as const],
      conditions: {},
      channelId: mail.id,
      recipient: "export@example.test",
      batch: null,
      exportProfileId: profile.id,
    };
    const created = createHook(resolveSession("admin"), draft);
    if (!("value" in created)) throw new Error("The file-capable channel should accept the hook");
    expect(created.value.exportProfileId).toBe(profile.id);
    const refusal = createHook(resolveSession("admin"), { ...draft, channelId: noFiles.id });
    if (!("refusal" in refusal))
      throw new Error("A channel without file support should refuse the hook");
    expect(refusal.refusal.code).toBe("hook.channel_files");
    const iteration = database.iterations.find((candidate) => candidate.listId !== null);
    const listId = iteration?.listId;
    if (!listId) throw new Error("Missing list member fixture");
    recordHookEvent("list.created", listId, "export@example.test", "A list was created");
    const delivery = database.hookDeliveries.find(
      (candidate) => candidate.hookId === created.value.id,
    );
    expect(delivery?.state).toBe("sent");
    expect(database.hookAttachments.find((file) => file.deliveryId === delivery?.id)).toMatchObject(
      {
        name: "export.csv",
        type: "text/csv; charset=utf-8",
      },
    );
    database.hooks = database.hooks.filter((hook) => hook.id !== created.value.id);
    database.hookDeliveries = database.hookDeliveries.filter(
      (item) => item.hookId !== created.value.id,
    );
    database.hookAttachments = database.hookAttachments.filter(
      (file) => file.deliveryId !== delivery?.id,
    );
  });
});

// The Hooks list's URL filters and subject groups remain stable for deep links.

import type { HookIndex } from "@vera/contract/hooks";
import { describe, expect, it } from "vitest";
import { hookGroupOf, hooksView, shownHooksOf } from "@/features/hooks/hooks-view";
import { hookDeliveries, hooks } from "@/mocks/fixtures/hooks";

const index: HookIndex = {
  asOf: "2026-06-25T10:40:00.000Z",
  retentionDays: 30,
  hooks,
  deliveries: hookDeliveries,
  attempts: [],
  channels: [
    {
      id: "00000010-0000-7000-8000-000000000017",
      name: "Mailgun",
      interface: "Email",
      isEnabled: true,
    },
    {
      id: "00000010-0000-7000-8000-000000000018",
      name: "Slack",
      interface: "Chat",
      isEnabled: true,
    },
    {
      id: "00000010-0000-7000-8000-000000000018",
      name: "MZK Slack",
      interface: "Chat",
      isEnabled: true,
    },
    {
      id: "00000010-0000-7000-8000-000000000020",
      name: "Webhook",
      interface: "Webhook",
      isEnabled: true,
    },
    {
      id: "00000010-0000-7000-8000-000000000021",
      name: "SFTP",
      interface: "File",
      isEnabled: true,
    },
  ],
};

describe("Hooks view", () => {
  it("round trips filters while the selected hook stays a separate URL parameter", () => {
    const query = hooksView.parseSearchParams(
      new URLSearchParams("q=ops&kind=Webhook&state=gave_up&h=H-03"),
    );
    expect(query).toEqual({ search: "ops", kinds: ["Webhook"], states: ["gave_up"] });
    expect(hooksView.toSearchParams(query).toString()).toBe("q=ops&kind=Webhook&state=gave_up");
  });

  it("groups by subject and finds hooks with exhausted deliveries", () => {
    expect(hookGroupOf(hooks[0])).toBe("Documents");
    expect(hookGroupOf({ ...hooks[0], events: ["list.created", "document.relinked"] })).toBe(
      "Lists",
    );
    expect(hookGroupOf({ ...hooks[0], events: ["document.relinked", "list.created"] })).toBe(
      "Records",
    );
    expect(shownHooksOf(index, { states: ["gave_up"] }).map((hook) => hook.id)).toEqual([
      "00000020-0000-7000-8000-aaaaaaaaaa03",
    ]);
    expect(shownHooksOf(index, { kinds: ["Email"] }).map((hook) => hook.id)).toEqual([
      "00000020-0000-7000-8000-aaaaaaaaaa02",
    ]);
  });
});

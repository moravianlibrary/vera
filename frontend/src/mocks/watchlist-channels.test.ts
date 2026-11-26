// A watchlist's channels are browser push and every enabled Delivery channel instance that can
// reach the person, named by the instance (WATCH-delivery); one kind can be switched off for every
// watchlist, and No hook email for every hook (WATCH-channel-off).

import { describe, expect, it } from "vitest";
import { database } from "@/mocks/database";
import { changeUserSettings } from "@/mocks/user-settings";
import { isChannelOffForAll, watchlistChannelsOf } from "@/mocks/watchlist-channels";

describe("watchlist channels", () => {
  it("are the person-reaching Delivery channel instances, by name", () => {
    const channels = watchlistChannelsOf("00000001-0000-7000-8000-000000000002");
    expect(channels.map((channel) => channel.name)).toEqual([
      "MZK SMTP",
      "Mailgun — requesters",
      "MZK Slack",
    ]);
    expect(channels.find((channel) => channel.name === "MZK Slack")).toMatchObject({
      reach: { by: "claim", claim: "slack_id" },
      canReach: true,
    });
  });

  it("leave out an instance switched off, and one that reaches no person", () => {
    const instances = database.pluginInstances;
    database.pluginInstances = instances.map((instance) =>
      instance.id === "00000010-0000-7000-8000-000000000018"
        ? { ...instance, isEnabled: false }
        : instance,
    );
    try {
      expect(
        watchlistChannelsOf("00000001-0000-7000-8000-000000000002").map((channel) => channel.id),
      ).not.toContain("00000010-0000-7000-8000-000000000018");
      expect(
        watchlistChannelsOf("00000001-0000-7000-8000-000000000002").map((channel) => channel.id),
      ).not.toContain("00000010-0000-7000-8000-000000000020");
    } finally {
      database.pluginInstances = instances;
    }
  });

  it("can each be switched off for every watchlist, and Do not send stops all", () => {
    changeUserSettings("00000001-0000-7000-8000-000000000002", {
      notifications: {
        doNotSend: false,
        hooks: {},
        channelsOff: ["00000010-0000-7000-8000-000000000018"],
      },
    });
    expect(
      isChannelOffForAll(
        "00000001-0000-7000-8000-000000000002",
        "00000010-0000-7000-8000-000000000018",
      ),
    ).toBe(true);
    expect(
      isChannelOffForAll(
        "00000001-0000-7000-8000-000000000002",
        "00000010-0000-7000-8000-000000000016",
      ),
    ).toBe(false);
    changeUserSettings("00000001-0000-7000-8000-000000000002", {
      notifications: { doNotSend: true, hooks: {} },
    });
    expect(
      isChannelOffForAll(
        "00000001-0000-7000-8000-000000000002",
        "00000010-0000-7000-8000-000000000016",
      ),
    ).toBe(true);
    changeUserSettings("00000001-0000-7000-8000-000000000002", {
      notifications: { doNotSend: false, hooks: {}, channelsOff: [] },
    });
  });
});

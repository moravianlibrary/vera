// Messaging end to end against the mock server over HTTP: the Message instances in their order,
// who each message act reaches (MSG-recipients), whom each instance can reach and where it hands
// off, and that a record the caller cannot see has nobody to message.

import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import { ApiError } from "@/api/http";
import { listMessageChannels, prepareMessage, sendMessage } from "@/api/messages";
import type { MockUserProfile } from "@/config/env";
import { createHandlers } from "@/mocks/handlers";

const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

function signInAs(profile: MockUserProfile): void {
  server.use(...createHandlers(profile));
}

async function statusOf(call: Promise<unknown>): Promise<number | null> {
  try {
    await call;
    return null;
  } catch (error) {
    return error instanceof ApiError ? error.status : null;
  }
}

describe("listMessageChannels", () => {
  it("offers the enabled Message instances in their order", async () => {
    signInAs("curator");

    const channels = await listMessageChannels();

    expect(channels.map((channel) => channel.name)).toEqual([
      "Email",
      "MZK Slack",
      "MZK Slack bot",
    ]);
  });
});

describe("sendMessage", () => {
  it("answers the ids reached by the bot", async () => {
    signInAs("admin");
    await expect(
      sendMessage(
        { kind: "proposal", id: "00000016-0000-7000-8000-000000000020" },
        { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
      ),
    ).resolves.toEqual({ reachedIds: ["00000001-0000-7000-8000-000000000004"] });
  });

  it("refuses a redirect instance", async () => {
    signInAs("admin");
    await expect(
      sendMessage(
        { kind: "proposal", id: "00000016-0000-7000-8000-000000000020" },
        { channelId: "00000010-0000-7000-8000-000000000026", text: "Please help" },
      ),
    ).rejects.toMatchObject({ problem: { code: "message.not_sending" } });
  });

  it("refuses when nobody is reachable", async () => {
    signInAs("admin");
    await expect(
      sendMessage(
        { kind: "proposal", id: "00000016-0000-7000-8000-000000000022" },
        { channelId: "00000010-0000-7000-8000-000000000044", text: "Please help" },
      ),
    ).rejects.toMatchObject({ problem: { code: "message.unreachable" } });
  });

  it("refuses empty text", async () => {
    signInAs("admin");
    expect(
      await statusOf(
        sendMessage(
          { kind: "proposal", id: "00000016-0000-7000-8000-000000000020" },
          { channelId: "00000010-0000-7000-8000-000000000044", text: "" },
        ),
      ),
    ).toBe(422);
  });
});

describe("prepareMessage", () => {
  it("sends a proposal's message to everyone who asked for it", async () => {
    signInAs("admin");

    const handOff = await prepareMessage({
      kind: "proposal",
      id: "00000016-0000-7000-8000-000000000020",
    });

    expect(handOff.recipients.map((recipient) => recipient.userId).toSorted()).toEqual([
      "00000001-0000-7000-8000-000000000004",
      "00000001-0000-7000-8000-000000000005",
      "00000001-0000-7000-8000-000000000006",
      "00000001-0000-7000-8000-000000000007",
    ]);
    expect(handOff.about.path).toBe("/requests?id=00000016-0000-7000-8000-000000000020");
    expect(handOff.context).toContain("4 asks");
  });

  it("says whom each instance reaches, and hands off pre-filled", async () => {
    signInAs("admin");

    const handOff = await prepareMessage({
      kind: "proposal",
      id: "00000016-0000-7000-8000-000000000020",
    });
    const [email, slack] = handOff.handOffs;

    expect(email?.reachableIds).toHaveLength(4);
    expect(email?.href).toMatch(/^mailto:[^?]*eva\.horakova@mzk\.cz[^?]*\?subject=%5BVERA%5D/);
    expect(email?.href).toContain(
      encodeURIComponent("/requests?id=00000016-0000-7000-8000-000000000020"),
    ); // the link back
    expect(slack?.reachableIds).toEqual(["00000001-0000-7000-8000-000000000004"]); // only Eva signs in with MZK Keycloak
  });

  it("leaves out an agent, so a harvester's proposal reaches nobody", async () => {
    signInAs("admin");

    const handOff = await prepareMessage({
      kind: "proposal",
      id: "00000016-0000-7000-8000-000000000022",
    });

    expect(handOff.recipients).toEqual([]);
    expect(handOff.handOffs.every((channel) => channel.href === null)).toBe(true);
  });

  it("finds nothing to message about outside the caller's reach", async () => {
    signInAs("staff");

    expect(
      await statusOf(
        prepareMessage({ kind: "proposal", id: "00000016-0000-7000-8000-000000000031" }),
      ),
    ).toBe(404);
  });

  it("sends a forbidden item's message to those who may overrule it", async () => {
    signInAs("curator");

    const handOff = await prepareMessage({
      kind: "overrule",
      id: "00000018-0000-7000-8000-000000000014",
    });

    expect(handOff.recipients.map((recipient) => recipient.name)).toEqual(["Petr Dvořák"]);
    expect(handOff.context).toMatch(/^Forbidden by Copyright: /);
    expect(handOff.about.path).toContain(
      "/review/documents?id=00000018-0000-7000-8000-000000000014",
    );
  });

  it("has no restriction to message about on an item no rule forbade", async () => {
    signInAs("curator");

    expect(
      await statusOf(
        prepareMessage({ kind: "overrule", id: "00000018-0000-7000-8000-000000000016" }),
      ),
    ).toBe(404);
  });

  it("sends a forbidden item's askers message to who asked (MSG-recipients)", async () => {
    signInAs("admin");

    const handOff = await prepareMessage({
      kind: "forbiddenAskers",
      id: "00000018-0000-7000-8000-000000000006",
    });

    expect(handOff.recipients.map((recipient) => recipient.userId)).toEqual([
      "00000001-0000-7000-8000-000000000001",
    ]);
    expect(handOff.context).toMatch(/^Forbidden by /);
  });

  it("sends a project's message to its manager (MSG-recipients)", async () => {
    signInAs("admin");

    const handOff = await prepareMessage({
      kind: "project",
      id: "00000006-0000-7000-8000-000000000001",
    });

    expect(handOff.recipients.map((recipient) => recipient.name)).toEqual(["Martin Svoboda"]);
    expect(handOff.about).toMatchObject({ label: "NDK Periodika" });
  });

  it("sends a listed item's message to whoever made the list (MSG-recipients)", async () => {
    signInAs("curator");

    const handOff = await prepareMessage({
      kind: "listedItem",
      id: "00000018-0000-7000-8000-000000000001",
    });

    expect(handOff.recipients.map((recipient) => recipient.name)).toEqual(["Martin Svoboda"]);
    expect(handOff.context).toMatch(/^On the list /);
    expect(
      await statusOf(
        prepareMessage({ kind: "listedItem", id: "00000018-0000-7000-8000-000000000009" }),
      ),
    ).toBe(404);
  });
});

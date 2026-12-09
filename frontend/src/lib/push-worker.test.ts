import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { runInNewContext } from "node:vm";
import { expect, it, vi } from "vitest";

type WorkerEvent = {
  action?: string;
  data?: { json: () => Record<string, unknown> };
  notification?: { close: () => void; data?: Record<string, string> };
  waitUntil: (promise: Promise<void>) => void;
};

function worker() {
  const listeners = new Map<string, (event: WorkerEvent) => void>();
  const showNotification = vi.fn(async () => undefined);
  const openWindow = vi.fn(async () => undefined);
  runInNewContext(readFileSync(resolve(process.cwd(), "public/push-worker.js"), "utf8"), {
    self: {
      addEventListener: (name: string, callback: (event: WorkerEvent) => void) =>
        listeners.set(name, callback),
      registration: { showNotification },
      clients: { openWindow },
    },
  });
  return { listeners, showNotification, openWindow };
}

it("shows the push payload and routes download and plain notification clicks", async () => {
  const { listeners, showNotification, openWindow } = worker();
  const payload = {
    title: "VERA",
    body: "Export finished",
    url: "/tasks?run=run-1",
    downloadUrl: "/api/tasks/run-1/files/file-1",
    actions: [{ action: "download", title: "Download" }],
  };
  let pushWait: Promise<void> = Promise.resolve();
  listeners.get("push")?.({
    data: { json: () => payload },
    waitUntil: (promise: Promise<void>) => {
      pushWait = promise;
    },
  });
  await pushWait;
  expect(showNotification).toHaveBeenCalledWith("VERA", {
    body: "Export finished",
    tag: undefined,
    actions: payload.actions,
    data: { url: payload.url, downloadUrl: payload.downloadUrl },
  });

  for (const [action, expected] of [
    ["download", payload.downloadUrl],
    ["", payload.url],
  ]) {
    const close = vi.fn();
    let clickWait: Promise<void> = Promise.resolve();
    listeners.get("notificationclick")?.({
      action,
      notification: { close, data: { url: payload.url, downloadUrl: payload.downloadUrl } },
      waitUntil: (promise: Promise<void>) => {
        clickWait = promise;
      },
    });
    await clickWait;
    expect(close).toHaveBeenCalledOnce();
    expect(openWindow).toHaveBeenLastCalledWith(expected);
  }
});

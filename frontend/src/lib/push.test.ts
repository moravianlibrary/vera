import { afterEach, expect, it, vi } from "vitest";

const { getPushDevices, registerPushDevice } = vi.hoisted(() => ({
  getPushDevices: vi.fn(),
  registerPushDevice: vi.fn(),
}));

vi.mock("@/api/push", () => ({ getPushDevices, registerPushDevice }));
vi.mock("@/config/env", () => ({ env: { VITE_API_MODE: "live" } }));

import { registerThisBrowser } from "@/lib/push";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it("replaces a subscription made with a different application server key", async () => {
  const unsubscribe = vi.fn().mockResolvedValue(true);
  const subscribe = vi.fn().mockResolvedValue({
    toJSON: () => ({ endpoint: "https://push.example/device", keys: { p256dh: "p", auth: "a" } }),
  });
  const registration = {
    pushManager: {
      getSubscription: vi.fn().mockResolvedValue({
        options: { applicationServerKey: Uint8Array.from([9, 8, 7]).buffer },
        unsubscribe,
      }),
      subscribe,
    },
  };
  vi.stubGlobal("Notification", { permission: "granted" });
  vi.stubGlobal("navigator", {
    serviceWorker: { register: vi.fn().mockResolvedValue(registration) },
  });
  Object.defineProperty(window, "PushManager", { value: class {}, configurable: true });
  getPushDevices.mockResolvedValue({ publicKey: "AQID" });
  registerPushDevice.mockResolvedValue(undefined);

  await expect(registerThisBrowser()).resolves.toBe(true);

  expect(unsubscribe).toHaveBeenCalledOnce();
  expect(subscribe).toHaveBeenCalledOnce();
  expect(new Uint8Array(subscribe.mock.calls[0][0].applicationServerKey)).toEqual(
    Uint8Array.from([1, 2, 3]),
  );
});

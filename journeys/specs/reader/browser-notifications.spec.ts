import { test } from "@playwright/test";
import { expect, journey } from "../../src/journey.ts";

// The default headless shell always denies notifications; the full Chromium (new headless) lets the
// journey grant them, so only this journey runs in it.
test.use({ channel: "chromium" });

// VERA's push worker has its own scope (/push/, frontend/src/lib/push.ts), so no page is inside it:
// the journey finds the registration by that scope, never by navigator.serviceWorker.ready.
const pushScope = "/push/";

journey("reader/browser-notifications", ({ step, as }) => {
  step(1, "a push is displayed by the service worker", async () => {
    const page = await as("reader");
    await page.goto("/preferences/watchlists");
    // Headless Chromium keeps notifications denied unless they are granted for the app's origin.
    await page.context().grantPermissions(["notifications"], { origin: new URL(page.url()).origin });
    const session = await page.context().newCDPSession(page);
    await session.send("ServiceWorker.enable");
    let registrationId: string | undefined;
    session.on("ServiceWorker.workerRegistrationUpdated", (event) => {
      registrationId =
        event.registrations.find(
          (registration) =>
            (registration as unknown as { scopeURL: string }).scopeURL ===
            `${new URL(page.url()).origin}${pushScope}`,
        )?.registrationId ?? registrationId;
    });
    // The watchlist preferences register this browser once notifications are allowed.
    await page.reload();
    await expect
      .poll(() =>
        page.evaluate(async (scope) => Boolean(await navigator.serviceWorker.getRegistration(scope)), pushScope),
      )
      .toBe(true);
    await expect.poll(() => registrationId).toBeTruthy();
    const payload = {
      title: "VERA",
      body: "Test notification: if you see this, notifications work.",
      url: "/preferences/notifications",
      tag: "vera-test",
    };
    await session.send("ServiceWorker.deliverPushMessage", {
      origin: new URL(page.url()).origin,
      registrationId: registrationId as string,
      data: JSON.stringify(payload),
    });
    await expect
      .poll(() =>
        page.evaluate(async (scope) => {
          const registration = await navigator.serviceWorker.getRegistration(scope);
          return (await registration?.getNotifications())?.length ?? 0;
        }, pushScope),
      )
      .toBe(1);
    const shown = await page.evaluate(async (scope) => {
      const registration = await navigator.serviceWorker.getRegistration(scope);
      const notification = (await registration!.getNotifications())[0];
      return {
        title: notification.title,
        body: notification.body,
        tag: notification.tag,
        data: notification.data,
      };
    }, pushScope);
    expect(shown).toEqual({
      title: payload.title,
      body: payload.body,
      tag: payload.tag,
      data: { url: payload.url },
    });
    await session.detach();
  });
});

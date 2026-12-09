// WATCH-push: shows a watchlist's push and opens its link when the notification is clicked. The
// server sends { title, body, url, tag } as the push's JSON payload.

self.addEventListener("push", (event) => {
  const push = event.data?.json() ?? {};
  event.waitUntil(
    self.registration.showNotification(push.title ?? "VERA", {
      body: push.body ?? "",
      tag: push.tag,
      actions: push.actions ?? [],
      data: { url: push.url ?? "/", downloadUrl: push.downloadUrl },
    }),
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const data = event.notification.data ?? {};
  const url =
    event.action === "download" && data.downloadUrl ? data.downloadUrl : (data.url ?? "/");
  event.waitUntil(self.clients.openWindow(url));
});

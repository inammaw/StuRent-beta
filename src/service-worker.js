import { immutable, assets as files } from "$app/manifest";
import { version } from "$app/environment";
const cacheName = "cambuzz-" + version;
const assets = new Set(
  [...immutable, ...files].map(
    (file) => new URL(file.path, self.location.origin).pathname,
  ),
);
assets.add("/");
self.addEventListener("install", (event) =>
  event.waitUntil(
    caches.open(cacheName).then((cache) => cache.addAll([...assets])),
  ),
);
self.addEventListener("activate", (event) =>
  event.waitUntil(
    (async () => {
      for (const name of await caches.keys())
        if (
          (name.startsWith("sturent-") || name.startsWith("cambuzz-")) &&
          name !== cacheName
        )
          await caches.delete(name);
      await self.clients.claim();
    })(),
  ),
);
self.addEventListener("fetch", (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (
    request.method !== "GET" ||
    url.origin !== self.location.origin ||
    url.pathname.startsWith("/api/")
  )
    return;
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request).catch(async () =>
        (await caches.open(cacheName)).match("/"),
      ),
    );
  } else if (assets.has(url.pathname)) {
    event.respondWith(
      caches
        .open(cacheName)
        .then(
          async (cache) => (await cache.match(url.pathname)) || fetch(request),
        ),
    );
  }
});

self.addEventListener("push", (event) => {
  event.waitUntil(
    self.registration.showNotification("CamBuzz", {
      body: "You have a new direct message.",
      tag: "cambuzz-messages",
    }),
  );
});
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  event.waitUntil(
    (async () => {
      const url = new URL("/#/Inbox", self.location.origin).href;
      const windows = await self.clients.matchAll({ type: "window" });
      if (windows.length) {
        await windows[0].focus();
        windows[0].postMessage({ type: "open-inbox" });
      } else await self.clients.openWindow(url);
    })(),
  );
});

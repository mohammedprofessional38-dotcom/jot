/* Offline support: the app's files are saved on the device the first time it opens.
   Each launch asks the website for the newest page first (so an installed Jot is always the latest version) and
   uses the saved copy only when there's no connection or the website takes longer than a few seconds.
   Change VERSION whenever the app's files change. */
const VERSION = "jot-21";
const FILES = ["./", "index.html", "manifest.webmanifest", "icons/icon-192.png", "icons/icon-512.png", "icons/icon-maskable-512.png", "icons/apple-touch-icon.png"];

self.addEventListener("install", e => {
  e.waitUntil(caches.open(VERSION).then(c => c.addAll(FILES)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k !== VERSION).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", e => {
  const req = e.request;
  if (req.method !== "GET" || new URL(req.url).origin !== location.origin) return;
  if (req.mode === "navigate") {
    const cache = caches.open(VERSION);
    let saving = null;
    const net = fetch(req, {cache: "no-cache"}).then(res => {          // no-cache: ask the website, never a stale copy
      if (res.ok) saving = cache.then(c => c.put("index.html", res.clone()));
      return res.ok ? res : null;
    }).catch(() => null);
    const slow = new Promise(r => setTimeout(() => r(null), 4000));
    e.respondWith(Promise.race([net, slow]).then(async res => res ||
      (await (await cache).match("index.html")) || (await net) ||
      new Response("You're offline and Jot hasn't been saved yet.", {status: 503})));
    e.waitUntil(net.then(() => saving));               // finish saving the fresh copy for offline use
    return;
  }
  const key = req;
  const work = caches.open(VERSION).then(async cache => {
    const saved = await cache.match(key);
    // icons and other files are fetched once (a new VERSION brings fresh copies)
    const fresh = saved ? Promise.resolve(null) : fetch(req).then(res => { if (res.ok) cache.put(key, res.clone()); return res; }).catch(() => null);
    return {saved, fresh};
  });
  e.respondWith(work.then(async ({saved, fresh}) => saved || (await fresh) || new Response("You're offline and Jot hasn't been saved yet.", {status: 503})));
  e.waitUntil(work.then(({fresh}) => fresh));
});

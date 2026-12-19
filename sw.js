/* Offline support: the app's files are saved on the phone the first time it opens.
   Each launch uses the saved copy straight away and quietly fetches any update for next time.
   Change VERSION whenever the app's files change. */
const VERSION = "jot-19";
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
  const key = req.mode === "navigate" ? "index.html" : req;
  const work = caches.open(VERSION).then(async cache => {
    const saved = await cache.match(key, {ignoreSearch: req.mode === "navigate"});
    // only the page itself is re-checked each launch; icons are fetched once (new VERSION = fresh copies)
    const fresh = saved && req.mode !== "navigate" ? Promise.resolve(null) : fetch(req).then(res => { if (res.ok) cache.put(key, res.clone()); return res; }).catch(() => null);
    return {saved, fresh};
  });
  e.respondWith(work.then(async ({saved, fresh}) => saved || (await fresh) || new Response("You're offline and Jot hasn't been saved yet.", {status: 503})));
  e.waitUntil(work.then(({fresh}) => fresh));
});

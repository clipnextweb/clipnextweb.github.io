/* ClipNest Service Worker — enables PWA install while keeping all live feeds & configs fresh */
const CACHE_NAME = "clipnest-shell-v2";
const SHELL_ASSETS = [
  "./",
  "./manifest.webmanifest",
  "./icon-192.png",
  "./icon-512.png",
  "./icon-maskable-512.png",
  "./apple-touch-icon.png"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(SHELL_ASSETS).catch(() => {})).then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;
  let url;
  try {
    url = new URL(req.url);
  } catch (_) {
    return;
  }
  // Never intercept cross-origin APIs (Firebase, Firestore, YouTube, Ads, Google Auth)
  if (url.origin !== self.location.origin) return;

  const isHtmlNav = req.mode === "navigate" || url.pathname === "/" || url.pathname.endsWith(".html");
  const fetchPromise = isHtmlNav ? fetch(req, { cache: "no-store" }) : fetch(req);

  // Network-first for HTML & same-origin shell assets so PWA updates arrive automatically
  event.respondWith(
    fetchPromise
      .then((res) => {
        if (res && res.status === 200 && res.type === "basic") {
          const copy = res.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, copy)).catch(() => {});
        }
        return res;
      })
      .catch(() => caches.match(req).then((cached) => cached || (isHtmlNav ? caches.match("./") : undefined)))
  );
});

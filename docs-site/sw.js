const CACHE = "scholentra-static-v15";
const CORE = [
  "./",
  "./index.html",
  "./assets/site.css",
  "./assets/study-library.css",
  "./assets/homepage-polish.css?v=1",
  "./assets/site-redesign.css?v=1",
  "./assets/site.js?v=4",
  "./assets/homepage.js?v=7",
  "./assets/guide-images/guide-applications.jpg",
  "./assets/guide-images/guide-admission.jpg",
  "./assets/guide-images/guide-registration.jpg",
  "./assets/guide-images/guide-module-planning.jpg",
  "./assets/guide-images/guide-online-portals.jpg",
  "./assets/guide-images/guide-assignments.jpg",
  "./assets/guide-images/guide-examinations.jpg",
  "./assets/guide-images/guide-rpl.jpg"
];

self.addEventListener("install", event => {
  event.waitUntil(
    caches.open(CACHE)
      .then(cache => cache.addAll(CORE))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", event => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys
        .filter(key => key.startsWith("scholentra-static-") && key !== CACHE)
        .map(key => caches.delete(key))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", event => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;

  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request).then(response => {
        if (response.ok) caches.open(CACHE).then(cache => cache.put(request, response.clone()));
        return response;
      }).catch(() => caches.match(request).then(cached => cached || caches.match("./index.html")))
    );
    return;
  }

  if (url.pathname.includes("/assets/")) {
    event.respondWith(
      caches.open(CACHE).then(cache => cache.match(request).then(cached => {
        if (cached) return cached;
        return fetch(request).then(response => {
          if (response.ok) cache.put(request, response.clone());
          return response;
        });
      }))
    );
  }
});

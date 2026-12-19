const CACHE="scholentra-static-v24";
const CORE=["./","./index.html","./dashboard.html","./modules.html","./catalogue.html","./guide.html","./videos.html","./reviews.html","./assets/site.css","./assets/site-redesign.css?v=14","./assets/portal.css?v=5","./assets/portal.js","./assets/site.js","./assets/global-search.js","./assets/brand-mark.svg","./assets/scholentra-study-hero.webp","./assets/homepage.js?v=8","./assets/student-guide-carousel.css?v=2","./assets/student-guide-carousel.js?v=1","./assets/guide-images/guide-applications.jpg","./assets/guide-images/guide-admission.jpg","./assets/guide-images/guide-registration.jpg","./assets/guide-images/guide-module-planning.jpg","./assets/guide-images/guide-online-portals.jpg","./assets/guide-images/guide-assignments.jpg","./assets/guide-images/guide-examinations.jpg","./assets/guide-images/guide-rpl.jpg"];
self.addEventListener("install",event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(CORE)).then(()=>self.skipWaiting())));
self.addEventListener("activate",event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener("fetch",event=>{
 const request=event.request,url=new URL(request.url);
 if(request.method!=="GET"||url.origin!==self.location.origin)return;
 if(url.pathname.includes("/assets/")){
  event.respondWith(caches.match(request).then(hit=>hit||fetch(request).then(response=>{if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(request,copy));}return response;})));
 }
});

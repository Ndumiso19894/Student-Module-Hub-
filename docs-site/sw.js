const CACHE="scholentra-static-v14";
const CORE=["./","./index.html","./dashboard.html","./modules.html","./catalogue.html","./guide.html","./videos.html","./reviews.html","./assets/site.css","./assets/site-redesign.css?v=9","./assets/portal.css?v=5","./assets/portal.js","./assets/site.js","./assets/brand-mark.svg","./assets/scholentra-study-hero.webp","./assets/homepage.js?v=6"];
self.addEventListener("install",event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(CORE)).then(()=>self.skipWaiting())));
self.addEventListener("activate",event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener("fetch",event=>{
 const request=event.request,url=new URL(request.url);
 if(request.method!=="GET"||url.origin!==self.location.origin)return;
 if(url.pathname.includes("/assets/")){
  event.respondWith(caches.match(request).then(hit=>hit||fetch(request).then(response=>{if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(request,copy));}return response;})));
 }
});

const CACHE="scholentra-static-v74";
const CORE=[
 "./","./index.html","./guide.html","./student-services.html","./unisa-how-to.html",
 "./student-assistant.html","./dashboard.html","./admin.html","./assets/site.css?v=7","./assets/interior-redesign.css?v=1","./assets/study-library.css?v=18","./assets/study-cache.js?v=1","./assets/materials.js?v=34","./assets/modules.js?v=22","./assets/site-redesign.css?v=22","./assets/visual-refresh.css?v=3",
 "./assets/student-tools.css?v=1","./assets/site.js?v=16","./assets/pwa-install.js?v=2","./assets/global-search.js?v=9","./assets/homepage.js?v=17","./assets/homepage-rebuild.css?v=3","./assets/modules.js?v=22","./assets/materials.js?v=34","./assets/portal.js?v=10","./assets/admin-panel.js?v=7","./assets/study-cache.js?v=3","./assets/study-planner.js?v=11","./study-planner.html","./assets/portal.css","./assets/admin-panel.css?v=3","./assets/supabase-client.js","./assets/student-assistant.js?v=1","./assets/study-space.js?v=1","./assets/admin-insights.js?v=2","./assets/unisa-important-dates.css?v=3","./assets/unisa-important-dates.js?v=3","./assets/library-actions.js?v=2","./assets/related-materials.js?v=1","./assets/student-tools.css?v=4",
 "./assets/unisa-important-dates.css?v=1","./assets/unisa-important-dates.js?v=1","./assets/brand-mark.svg","./assets/guide-images/guide-applications.jpg",
 "./assets/guide-images/guide-admission.jpg","./assets/guide-images/guide-registration.jpg",
 "./assets/guide-images/guide-module-planning.jpg","./assets/guide-images/guide-online-portals.jpg",
 "./assets/guide-images/guide-assignments.jpg","./assets/guide-images/guide-examinations.jpg",
 "./assets/guide-images/guide-rpl.jpg"
];
const PUBLIC_PAGES=new Set(["/","/index.html","/dashboard","/dashboard.html","/admin","/admin.html","/guide","/guide.html","/student-services","/student-services.html","/unisa-how-to","/unisa-how-to.html","/student-assistant","/student-assistant.html","/choose-unisa-qualification","/choose-unisa-qualification.html","/unisa-module-codes","/unisa-module-codes.html","/unisa-academic-record","/unisa-academic-record.html","/unisa-registration-guide","/unisa-registration-guide.html","/unisa-rpl-credit-exemptions","/unisa-rpl-credit-exemptions.html"]);
self.addEventListener("install",event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(CORE)).then(()=>self.skipWaiting())));
self.addEventListener("activate",event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener("fetch",event=>{
 const request=event.request,url=new URL(request.url);
 if(request.method!=="GET"||url.origin!==self.location.origin)return;
 if(url.pathname.includes("/assets/")){
  event.respondWith(caches.match(request).then(hit=>hit||fetch(request).then(response=>{if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(request,copy));}return response;})));
  return;
 }
 if(request.mode==="navigate"&&PUBLIC_PAGES.has(url.pathname)){
  event.respondWith(fetch(request).then(response=>{if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(request,copy));}return response;}).catch(()=>caches.match(request).then(hit=>hit||(url.pathname==="/admin"?caches.match("./admin.html"):url.pathname==="/dashboard"?caches.match("./dashboard.html"):caches.match("./index.html")))));
 }
});

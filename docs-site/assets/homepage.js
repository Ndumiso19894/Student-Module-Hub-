function initGuideCarousel(){
 const root=document.querySelector("[data-carousel]");
 if(!root)return;
 const track=root.querySelector(".guide-carousel-slides"),slides=[...root.querySelectorAll("[data-slide]")],dots=[...root.querySelectorAll("[data-slide-to]")],count=root.querySelector("[data-slide-count]");
 const previous=root.querySelector("[data-carousel-prev]"),next=root.querySelector("[data-carousel-next]");
 if(slides.length<2)return;
 // Enforce the carousel layout inline so stale or overridden CSS cannot stack the topics.
 const mobile=window.matchMedia&&window.matchMedia("(max-width: 680px)").matches;
 const panelHeight=mobile?"700px":"640px";
 root.style.cssText+=";position:relative;overflow:hidden;height:"+panelHeight+";min-height:"+panelHeight+";isolation:isolate";
 if(track)track.style.cssText+=";display:flex;position:relative;width:100%;height:"+panelHeight+";min-height:"+panelHeight+";overflow:hidden;transition:transform .85s cubic-bezier(.22,.75,.25,1);will-change:transform";
 slides.forEach(slide=>{
  slide.style.cssText+=";position:relative;inset:auto;display:flex;align-items:center;flex:0 0 100%;width:100%;height:"+panelHeight+";min-height:"+panelHeight+";opacity:1;visibility:visible;pointer-events:auto;background-color:#102338;background-image:linear-gradient(90deg,rgba(8,18,30,.88) 0%,rgba(8,18,30,.72) 48%,rgba(8,18,30,.24) 100%),linear-gradient(0deg,rgba(8,18,30,.28),rgba(8,18,30,.08)),var(--slide-image);background-size:cover;background-position:center 45%;background-repeat:no-repeat";
 });
 let active=0,timer=null;
 const reduced=window.matchMedia&&window.matchMedia("(prefers-reduced-motion: reduce)").matches;
 if(reduced&&track)track.style.transition="none";
 function show(index){
  active=(index+slides.length)%slides.length;
  slides.forEach((slide,i)=>slide.setAttribute("aria-hidden",i===active?"false":"true"));
  if(track)track.style.transform="translate3d(-"+(active*100)+"%,0,0)";
  dots.forEach((dot,i)=>dot.setAttribute("aria-pressed",i===active?"true":"false"));
  if(count)count.textContent=String(active+1).padStart(2,"0")+" / "+String(slides.length).padStart(2,"0");
 }
 function stop(){if(timer){clearInterval(timer);timer=null}}
 function start(){stop();if(!reduced&&!document.hidden)timer=setInterval(()=>show(active+1),6500)}
 previous&&previous.addEventListener("click",()=>{show(active-1);start()});
 next&&next.addEventListener("click",()=>{show(active+1);start()});
 dots.forEach((dot,i)=>dot.addEventListener("click",()=>{show(i);start()}));
 root.addEventListener("mouseenter",stop);
 root.addEventListener("mouseleave",start);
 root.addEventListener("focusin",stop);
 root.addEventListener("focusout",event=>{if(!root.contains(event.relatedTarget))start()});
 document.addEventListener("visibilitychange",()=>document.hidden?stop():start());
 show(0);start();
}
document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,grid=document.getElementById("home-module-grid"),status=document.getElementById("home-library-status");
 const endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 function renderRecent(){let items=[];try{items=JSON.parse(localStorage.getItem("scholentra-recent-modules")||"[]")}catch(_){}if(!Array.isArray(items)||!items.length)return;const section=document.getElementById("recently-viewed"),list=document.getElementById("home-recent-list");list.innerHTML=items.slice(0,6).map(x=>'<a class="home-recent-item" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><strong>'+esc(x.name)+'</strong><span>Open →</span></a>').join("");section.hidden=false}
 initGuideCarousel();
 renderRecent();
 if(!db||!grid)return;
 try{
  const auth=await db.auth.getSession(),session=auth.data&&auth.data.session;
  if(!session){status.textContent="Sign in to see the modules available in your study library.";return}
  status.textContent="Loading your latest module updates…";
  const response=await fetch(endpoint,{method:"POST",headers:{Authorization:"Bearer "+session.access_token,apikey:apiKey,"Content-Type":"application/json"},body:JSON.stringify({action:"modules"})});
  const data=await response.json().catch(()=>({}));
  if(!response.ok)throw new Error(data.error||"Your module list could not be loaded.");
  const folders=(data.folders||[]).filter(x=>x&&x.id&&x.name).sort((a,b)=>String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""))||a.name.localeCompare(b.name)).slice(0,6);
  if(!folders.length){grid.innerHTML='<div class="home-library-empty"><strong>No modules are available yet.</strong><span>Open the full study library or contact support if you think something is missing.</span><a href="modules.html">Open study modules →</a></div>';status.textContent="Your account is connected.";return}
  grid.innerHTML=folders.map(x=>'<a class="home-module-card" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><small>'+(x.modifiedTime?"Updated "+esc(String(x.modifiedTime).slice(0,10)):"Study module")+'</small><strong>'+esc(x.name)+'</strong><span>View materials →</span></a>').join("");
  status.textContent="Showing the latest updated modules in your library.";
 }catch(e){status.textContent="Your module list could not be refreshed. "+e.message;grid.innerHTML='<div class="home-library-empty"><strong>Your study library is still available.</strong><span>Open the full module list to try again.</span><a href="modules.html">Browse all modules →</a></div>'}
});
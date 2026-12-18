function initGuideCarousel(){
 const root=document.querySelector("[data-carousel]");
 if(!root)return;
 const slides=Array.from(root.querySelectorAll("[data-slide]"));
 const dots=Array.from(root.querySelectorAll("[data-slide-to]"));
 const count=root.querySelector("[data-slide-count]");
 const previous=root.querySelector("[data-carousel-prev]");
 const next=root.querySelector("[data-carousel-next]");
 if(slides.length<2||dots.length!==slides.length)return;
 let active=0,timer=null,touchStartX=null;
 const reduced=window.matchMedia&&window.matchMedia("(prefers-reduced-motion: reduce)").matches;
 function show(index){
  active=(index+slides.length)%slides.length;
  slides.forEach(function(slide,i){
   const current=i===active;
   slide.classList.toggle("is-active",current);
   slide.setAttribute("aria-hidden",current?"false":"true");
   slide.inert=!current;
  });
  dots.forEach(function(dot,i){dot.setAttribute("aria-pressed",i===active?"true":"false");});
  if(count)count.textContent=String(active+1).padStart(2,"0")+" / "+String(slides.length).padStart(2,"0");
 }
 function stop(){if(timer){window.clearInterval(timer);timer=null;}}
 function start(){stop();if(!reduced&&!document.hidden)timer=window.setInterval(function(){show(active+1);},6500);}
 if(previous)previous.addEventListener("click",function(){show(active-1);start();});
 if(next)next.addEventListener("click",function(){show(active+1);start();});
 dots.forEach(function(dot,i){dot.addEventListener("click",function(){show(i);start();});});
 root.addEventListener("mouseenter",stop);
 root.addEventListener("mouseleave",start);
 root.addEventListener("focusin",stop);
 root.addEventListener("focusout",function(event){if(!root.contains(event.relatedTarget))start();});
 root.addEventListener("touchstart",function(event){touchStartX=event.changedTouches&&event.changedTouches[0]?event.changedTouches[0].clientX:null;},{passive:true});
 root.addEventListener("touchend",function(event){if(touchStartX===null)return;const delta=event.changedTouches[0].clientX-touchStartX;touchStartX=null;if(Math.abs(delta)>45){show(active+(delta<0?1:-1));start();}},{passive:true});
 document.addEventListener("visibilitychange",function(){if(document.hidden)stop();else start();});
 show(0);start();
}
document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,grid=document.getElementById("home-module-grid"),status=document.getElementById("home-library-status");
 const endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
 function isAdminStorageFolder(folder){const name=String(folder?.name||"").trim().toLowerCase().replace(/[_-]+/g," ").replace(/\s+/g," ");return /^(?:telegram(?: imports?)?|gdrive(?: imports?)?|google drive(?: imports?)?|backup(?:s)?(?: .*)?|\.telegram collector private)$/.test(name)||name.startsWith(".telegram collector private ")||name.startsWith("student module hub");}
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 function renderRecent(){let items=[];try{items=JSON.parse(localStorage.getItem("scholentra-recent-modules")||"[]")}catch(_){}if(!Array.isArray(items)||!items.length)return;const section=document.getElementById("recently-viewed"),list=document.getElementById("home-recent-list");if(!section||!list)return;list.innerHTML=items.slice(0,6).map(x=>'<a class="home-recent-item" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><strong>'+esc(x.name)+'</strong><span>Open →</span></a>').join("");section.hidden=false}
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
  const folders=(data.folders||[]).filter(x=>x&&x.id&&x.name&&!isAdminStorageFolder(x)).sort((a,b)=>String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""))||a.name.localeCompare(b.name)).slice(0,6);
  if(!folders.length){grid.innerHTML='<div class="home-library-empty"><strong>No modules are available yet.</strong><span>Open the full study library or contact support if you think something is missing.</span><a href="modules.html">Open study modules →</a></div>';status.textContent="Your account is connected.";return}
  grid.innerHTML=folders.map((x,i)=>'<a class="home-module-card home-module-card-'+(i%4+1)+'" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><span class="home-module-thumb" aria-hidden="true"><span>STUDY MODULE</span><b>'+esc(String(x.name).split(/[\s-]+/).slice(0,2).join(" ").slice(0,18))+'</b></span><span class="home-module-copy"><small>'+(x.modifiedTime?"Updated "+esc(String(x.modifiedTime).slice(0,10)):"Study module")+'</small><strong>'+esc(x.name)+'</strong><span class="home-module-link">View module →</span></span></a>').join("");
  status.textContent="Showing the latest updated modules in your library.";
 }catch(e){status.textContent="Your module list could not be refreshed. "+e.message;grid.innerHTML='<div class="home-library-empty"><strong>Your study library is still available.</strong><span>Open the full module list to try again.</span><a href="modules.html">Browse all modules →</a></div>'}
});
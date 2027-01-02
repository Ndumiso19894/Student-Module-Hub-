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
 var homeSearch=document.querySelector(".home-search");
 if(homeSearch)homeSearch.addEventListener("submit",function(event){event.preventDefault();var query=document.getElementById("home-module-search").value.trim();if(!query)return;if(window.ScholentraGlobalSearch)window.ScholentraGlobalSearch.openWithQuery(query);});
  const announcementRoot=document.querySelector("[data-scholentra-announcements]");
  const announcementSection=document.getElementById("scholentra-announcements");
  if(announcementRoot&&db?.from){
    try{
      const now=new Date().toISOString();
      const result=await db.from("site_announcements").select("id,title,body,severity,starts_at,ends_at").eq("published",true).lte("starts_at",now).or("ends_at.is.null,ends_at.gt."+now).order("starts_at",{ascending:false}).limit(8);
      if(!result.error&&(result.data||[]).length){
        const type={info:"Information",important:"Important notice",maintenance:"Maintenance"};
        announcementRoot.innerHTML=result.data.map(x=>'<article class="scholentra-announcement scholentra-announcement-'+esc(x.severity)+'"><div><span class="scholentra-announcement-type">'+esc(type[x.severity]||"Announcement")+'</span><h3>'+esc(x.title)+'</h3><p>'+esc(x.body).replace(/\n/g,"<br>")+'</p></div><time datetime="'+esc(x.starts_at)+'">'+new Date(x.starts_at).toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"})+'</time></article>').join("");
        announcementSection.hidden=false;
      }
    }catch(_){}
  }
 initGuideCarousel();
 renderRecent();
 if(!grid)return;
 try{
  status.textContent="Loading study modules…";
  const response=await fetch("https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/mega-materials",{method:"POST",headers:{apikey:apiKey,"Content-Type":"application/json"},body:JSON.stringify({action:"public_modules"})});
  const data=await response.json().catch(()=>({}));
  if(!response.ok)throw new Error(data.error||"Your module list could not be loaded.");
  const folders=(data.folders||[]).filter(x=>x&&x.id&&x.name&&!isAdminStorageFolder(x)).sort((a,b)=>a.name.localeCompare(b.name)).slice(0,6);
  if(!folders.length){grid.innerHTML='<div class="home-library-empty"><strong>No modules are available yet.</strong><span>Open the full study library or contact support if you think something is missing.</span><a href="modules.html">Open study modules →</a></div>';status.textContent="Study modules";return}
  grid.innerHTML=folders.map(x=>'<a class="home-module-card" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><strong>'+esc(x.name)+'</strong></a>').join("");
  status.textContent="Explore available study modules.";
 }catch(e){status.textContent="The module list could not be refreshed. "+e.message;grid.innerHTML='<div class="home-library-empty"><strong>Your study library is still available.</strong><span>Open the full module list to try again.</span><a href="modules.html">Browse all modules →</a></div>'}
});
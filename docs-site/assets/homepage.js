document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,grid=document.getElementById("home-module-grid"),status=document.getElementById("home-library-status");
 const endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 function renderRecent(){let items=[];try{items=JSON.parse(localStorage.getItem("scholentra-recent-modules")||"[]")}catch(_){}if(!Array.isArray(items)||!items.length)return;const section=document.getElementById("recently-viewed"),list=document.getElementById("home-recent-list");list.innerHTML=items.slice(0,6).map(x=>'<a class="home-recent-item" href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name)+'"><strong>'+esc(x.name)+'</strong><span>Open →</span></a>').join("");section.hidden=false}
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
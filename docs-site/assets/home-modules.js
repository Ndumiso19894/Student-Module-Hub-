document.addEventListener("DOMContentLoaded",async function(){
  var target=document.getElementById("home-recent-modules");if(!target)return;
  var endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/mega-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
  function esc(v){return String(v==null?"":v).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
  try{
    async function call(action,payload){var r=await fetch(endpoint,{method:"POST",headers:{"apikey":apiKey,"Content-Type":"application/json"},body:JSON.stringify(Object.assign({action:action},payload||{}))});if(!r.ok)throw new Error("Library request failed");return r.json();}
    var data=await call("public_modules"),recent=(data.folders||[]).slice().sort(function(a,b){return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""));}).slice(0,6);
if(!recent.length){target.innerHTML='<div class="empty-state">No modules with PDF materials are currently available.</div>';return;}
    target.innerHTML=recent.map(function(f){return '<article class="module-card"><div class="module-card-top"><div class="module-card-icon" aria-hidden="true">▤</div><span class="module-card-label">RECENTLY UPDATED</span></div><h3>'+esc(f.name)+'</h3><div class="module-footer"><span>'+esc(f.modifiedTime?String(f.modifiedTime).slice(0,10):"Recently updated")+'</span><a class="button secondary small" href="materials.html?folder='+encodeURIComponent(f.id)+'">Open module</a></div></article>';}).join("");
  }catch(e){target.innerHTML='<div class="empty-state">Recently added modules could not be loaded. Open the study library to browse available materials.</div>';}
});
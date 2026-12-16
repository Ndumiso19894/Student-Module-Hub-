document.addEventListener("DOMContentLoaded",async function(){
  var target=document.getElementById("home-recent-modules");if(!target)return;
  var db=window.scholentraDb,endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
  function esc(v){return String(v==null?"":v).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
  if(!db){target.innerHTML='<div class="empty-state">The study library is temporarily unavailable.</div>';return;}
  try{
    var auth=await db.auth.getSession(),session=auth.data.session;
    if(!session){target.innerHTML='<div class="empty-state">Sign in to see recently added modules that contain study materials.<br><a class="button dark" href="account.html">Student sign in</a></div>';return;}
    async function call(action,payload){var r=await fetch(endpoint,{method:"POST",headers:{"Authorization":"Bearer "+session.access_token,"apikey":apiKey,"Content-Type":"application/json"},body:JSON.stringify(Object.assign({action:action},payload||{}))});if(!r.ok)throw new Error("Library request failed");return r.json();}
    async function hasPdf(id,depth,budget){if(depth>5||budget.left<=0)return false;budget.left--;var data=await call("folder_documents",{folder_id:id});if((data.files||[]).some(function(f){return f.mimeType==="application/pdf"||/\\.pdf$/i.test(f.name||"");}))return true;for(var child of (data.folders||[])){if(await hasPdf(child.id,depth+1,budget))return true;}return false;}
    var data=await call("modules"),folders=(data.folders||[]).slice().sort(function(a,b){return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""));}),available=[],cursor=0;
    async function worker(){while(true){var i=cursor++;if(i>=folders.length)return;var f=folders[i];try{if(await hasPdf(f.id,0,{left:60}))available.push(f);}catch(e){}}}
    await Promise.all(Array.from({length:Math.min(8,folders.length)},worker));
    available.sort(function(a,b){return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""));});
    var recent=available.slice(0,6);if(!recent.length){target.innerHTML='<div class="empty-state">No modules with PDF materials are currently available.</div>';return;}
    target.innerHTML=recent.map(function(f){return '<article class="module-card"><div class="module-card-top"><div class="module-card-icon" aria-hidden="true">▤</div><span class="module-card-label">RECENTLY UPDATED</span></div><h3>'+esc(f.name)+'</h3><div class="module-footer"><span>'+esc(f.modifiedTime?String(f.modifiedTime).slice(0,10):"Recently updated")+'</span><a class="button secondary small" href="materials.html?folder='+encodeURIComponent(f.id)+'">Open module</a></div></article>';}).join("");
  }catch(e){target.innerHTML='<div class="empty-state">Recently added modules could not be loaded. Open the study library to browse available materials.</div>';}
});
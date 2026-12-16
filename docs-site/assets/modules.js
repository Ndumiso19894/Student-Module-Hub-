document.addEventListener("DOMContentLoaded",async function(){
  var db=window.scholentraDb,grid=document.getElementById("module-grid"),status=document.getElementById("catalogue-status"),search=document.getElementById("module-search"),collegeFilter=document.getElementById("college-filter"),qualificationFilter=document.getElementById("qualification-filter"),modules=[],qualifications=[],colleges=[];
  var driveGrid=document.getElementById("drive-module-grid"),driveStatus=document.getElementById("drive-module-status"),driveSearch=document.getElementById("library-module-search"),driveSort=document.getElementById("library-module-sort");
  var endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E",session=null,driveFolders=[];
  function escapeText(value){return String(value==null?"":value).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
  function showStatus(text){status.textContent=text;}
  function favs(){try{return JSON.parse(localStorage.getItem("scholentra-module-favourites")||"[]");}catch(_){return [];}}
  function setFavs(value){try{localStorage.setItem("scholentra-module-favourites",JSON.stringify(value));}catch(_){}}
  async function driveCall(action,payload){var response=await fetch(endpoint,{method:"POST",headers:{"Authorization":"Bearer "+session.access_token,"apikey":apiKey,"Content-Type":"application/json"},body:JSON.stringify(Object.assign({action:action},payload||{}))});if(!response.ok)throw new Error("Study library request failed ("+response.status+").");return response.json();}
  async function folderHasPdf(folderId,depth,budget){if(depth>5||budget.left<=0)return false;budget.left--;var contents=await driveCall("folder_documents",{folder_id:folderId});if((contents.files||[]).length)return true;var children=contents.folders||[];for(var i=0;i<children.length;i++){if(await folderHasPdf(children[i].id,depth+1,budget))return true;}return false;}
  async function loadDriveModules(){
    try{
      driveStatus.textContent="Connecting to your study library…";
      var data=await driveCall("modules");var all=data.folders||[];var available=[];
      var cursor=0,checked=0,failed=0;
      async function worker(){while(true){var i=cursor++;if(i>=all.length)return;var folder=all[i];try{if(await folderHasPdf(folder.id,0,{left:60}))available.push(folder);}catch(e){failed++;}checked++;driveStatus.textContent="Checking available study materials… "+checked+" / "+all.length;}}
      await Promise.all(Array.from({length:Math.min(8,all.length)},worker));
      driveFolders=available.sort(function(a,b){return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""))||a.name.localeCompare(b.name);});
      renderDriveModules();
      driveStatus.textContent=driveFolders.length+" modules with materials available"+(failed?" · "+failed+" folders could not be checked":"");
    }catch(e){driveGrid.innerHTML='<div class="empty-state">'+escapeText(e.message)+'</div>';driveStatus.textContent="Study modules could not be loaded.";}
  }
  function renderDriveModules(){
    var term=driveSearch.value.trim().toLowerCase(),sort=driveSort.value,stars=favs();
    var list=driveFolders.filter(function(f){return !term||String(f.name).toLowerCase().includes(term);});
    list.sort(function(a,b){if(stars.includes(a.id)!==stars.includes(b.id))return stars.includes(b.id)?1:-1;if(sort==="az")return a.name.localeCompare(b.name);if(sort==="za")return b.name.localeCompare(a.name);return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""))||a.name.localeCompare(b.name);});
    if(!list.length){driveGrid.innerHTML='<div class="empty-state">'+(term?"No study modules match your search.":"No modules with available study materials were found.")+'</div>';return;}
    driveGrid.innerHTML=list.map(function(f){var favourite=stars.includes(f.id);var updated=f.modifiedTime?"Updated "+escapeText(String(f.modifiedTime).slice(0,10)):"Learning materials";return '<article class="module-card"><div class="module-card-top"><div class="module-card-icon" aria-hidden="true">▤</div><button class="module-card-fav" type="button" data-favourite="'+escapeText(f.id)+'" aria-label="'+(favourite?"Remove from":"Add to")+' favourites" aria-pressed="'+favourite+'">'+(favourite?"★":"☆")+'</button></div><span class="module-card-label">STUDY MODULE</span><h3>'+escapeText(f.name)+'</h3><div class="module-footer"><span>'+updated+'</span><a class="button secondary small" href="materials.html?folder='+encodeURIComponent(f.id)+'">Open module</a></div></article>';}).join("");
    driveGrid.querySelectorAll("[data-favourite]").forEach(function(b){b.addEventListener("click",function(){var id=b.dataset.favourite,items=favs();items=items.includes(id)?items.filter(function(x){return x!==id;}):items.concat([id]);setFavs(items);renderDriveModules();});});
  }
  if(!db){showStatus("The catalogue service could not load. Refresh and try again.");return;}
  var auth=await db.auth.getSession();session=auth.data.session;if(!session){location.href="account.html?next=modules";return;}
  if(driveGrid){driveSearch.addEventListener("input",renderDriveModules);driveSort.addEventListener("change",renderDriveModules);var librarySearchButton=document.getElementById("library-search-button");if(librarySearchButton)librarySearchButton.addEventListener("click",function(){renderDriveModules();driveGrid.scrollIntoView({behavior:"smooth",block:"start"});});await loadDriveModules();}
  showStatus("Loading the published academic catalogue…");
  var results=await Promise.all([
    db.from("colleges").select("id,name").order("name"),
    db.from("qualifications").select("id,title,qualification_code,qualification_level,college_id").eq("published",true).order("title").limit(1000),
    db.from("modules").select("id,title,code,description,qualification_id,credits,semester,academic_year").eq("published",true).order("code").limit(1000),
    db.from("documents").select("id,module_id").eq("published",true).limit(1000)
  ]);
  var failed=results.find(function(r){return r.error;});if(failed){showStatus("The catalogue could not be loaded: "+failed.error.message);return;}
  colleges=results[0].data||[];qualifications=results[1].data||[];modules=results[2].data||[];var docs=results[3].data||[];
  var collegeById={},qualificationById={},docCount={};colleges.forEach(function(c){collegeById[c.id]=c.name;});qualifications.forEach(function(q){qualificationById[q.id]=q;});docs.forEach(function(d){docCount[d.module_id]=(docCount[d.module_id]||0)+1;});
  colleges.forEach(function(c){var o=document.createElement("option");o.value=c.id;o.textContent=c.name;collegeFilter.appendChild(o);});
  function fillQualifications(){var selected=qualificationFilter.value;qualificationFilter.innerHTML='<option value="">All qualifications</option>';qualifications.filter(function(q){return !collegeFilter.value||q.college_id===collegeFilter.value;}).forEach(function(q){var o=document.createElement("option");o.value=q.id;o.textContent=q.title+" ("+q.qualification_code+")";qualificationFilter.appendChild(o);});if(Array.from(qualificationFilter.options).some(function(o){return o.value===selected;}))qualificationFilter.value=selected;}
  function render(){var term=search.value.trim().toLowerCase();var filtered=modules.filter(function(m){var q=qualificationById[m.qualification_id];if(!q)return false;if(collegeFilter.value&&q.college_id!==collegeFilter.value)return false;if(qualificationFilter.value&&q.id!==qualificationFilter.value)return false;var hay=[m.code,m.title,m.description,q.title,q.qualification_code,collegeById[q.college_id]].join(" ").toLowerCase();return !term||hay.indexOf(term)!==-1;});showStatus(filtered.length+" modules with materials in storage");if(!filtered.length){grid.innerHTML='<div class="empty-state">No modules match those filters. Try another module code or qualification.</div>';return;}grid.innerHTML=filtered.map(function(m){var q=qualificationById[m.qualification_id];return '<article class="module-card"><div class="module-card-top"><div class="module-card-icon" aria-hidden="true">▤</div><span class="module-card-label">ACADEMIC MODULE</span></div><span class="module-code">'+escapeText(m.code||"Module")+'</span><h3>'+escapeText(m.title)+'</h3><p>'+escapeText(q.title)+' · '+escapeText(q.qualification_code)+'</p><p>'+escapeText(collegeById[q.college_id]||"College not listed")+'</p><div class="module-footer"><span>'+(m.credits?escapeText(m.credits)+" credits":"Credits not listed")+'</span><span>'+'Materials available in storage</span></div></article>';}).join("");}
  var storageCodeSet=new Set(driveFolders.map(function(f){var match=String(f.name||"").match(/^([A-Z]{3,5}[0-9]{4})\b/i);return match?match[1].toUpperCase():null;}).filter(Boolean));modules=modules.filter(function(m){return storageCodeSet.has(String(m.code||"").toUpperCase());});fillQualifications();render();search.addEventListener("input",render);var catalogueSearchButton=document.getElementById("catalogue-search-button");if(catalogueSearchButton)catalogueSearchButton.addEventListener("click",function(){render();grid.scrollIntoView({behavior:"smooth",block:"start"});});collegeFilter.addEventListener("change",function(){fillQualifications();render();});qualificationFilter.addEventListener("change",render);
  document.getElementById("catalogue-signout").addEventListener("click",async function(){await db.auth.signOut();location.href="index.html";});
});

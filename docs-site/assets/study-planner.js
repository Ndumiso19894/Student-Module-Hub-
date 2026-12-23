document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,form=document.getElementById("planner-form"),list=document.getElementById("planner-list"),status=document.getElementById("planner-status");
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 if(!db){list.textContent="The secure account service is unavailable.";return;}
 const auth=await db.auth.getSession(),session=auth.data?.session;if(!session){location.href="account.html?next=planner";return;}
 const endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/mega-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
 const cache=window.ScholentraStudyCache,cacheKey=name=>"planner-v2:"+session.user.id+":"+name;
 const loadingMarkup=label=>'<div class="scholentra-loading-state" role="status" aria-live="polite"><span class="scholentra-spinner" aria-hidden="true"></span><strong>'+esc(label)+'</strong><span class="scholentra-loading-subtitle">Please wait while your saved study data is prepared.</span><div class="scholentra-skeleton-lines"><i></i><i></i><i></i></div></div>';
 const cached=async key=>{try{return await cache?.getEntry(key)||null}catch(_){return null}};
 const saveCache=async(key,value)=>{try{await cache?.set(key,value)}catch(_){}};
 const buttonBusy=(button,label)=>{if(!button)return()=>{};const old=button.innerHTML;button.disabled=true;button.classList.add("is-loading");button.setAttribute("aria-busy","true");button.innerHTML='<span class="scholentra-button-spinner" aria-hidden="true"></span>'+esc(label);return()=>{button.disabled=false;button.classList.remove("is-loading");button.removeAttribute("aria-busy");button.innerHTML=old;}};
 async function libraryCall(action,payload){const headers={apikey:apiKey,"Content-Type":"application/json",Authorization:"Bearer "+session.access_token};const response=await fetch(endpoint,{method:"POST",headers,body:JSON.stringify({action,...payload})});const data=await response.json().catch(()=>({}));if(!response.ok){const error=new Error(data.error||"Study Library request failed ("+response.status+").");error.status=response.status;throw error;}return data;}

 function drawSavedLibrary(savedRows,historyRows){
  const savedHost=document.getElementById("saved-module-list"),historyHost=document.getElementById("preview-history-list");
  if(!savedHost||!historyHost)return;
  savedHost.innerHTML=!savedRows?'<p class="assistant-note">Saved modules are unavailable.</p>':!savedRows.length?'<p class="assistant-note">No bookmarked modules yet. Use the star on any module card to save it here.</p>':'<h3>Bookmarked modules</h3><ul>'+savedRows.map(x=>'<li><a href="materials.html?folder='+encodeURIComponent(x.folder_id)+'&name='+encodeURIComponent(x.module_name||x.module_code)+'">'+esc(x.module_name||x.module_code||"Saved module")+'</a></li>').join("")+'</ul>';
  historyHost.innerHTML=!historyRows?'<p class="assistant-note">Preview history is unavailable.</p>':!historyRows.length?'<h3>Recent PDF previews</h3><p class="assistant-note">PDFs you preview will appear here.</p>':'<h3>Recent PDF previews</h3><ul>'+historyRows.map(x=>'<li><a href="materials.html?folder='+encodeURIComponent(x.folder_id)+'&name='+encodeURIComponent(x.module_code)+'&file='+encodeURIComponent(x.external_file_id)+'">'+esc(x.file_name||"PDF document")+'</a><small> · '+esc(x.module_code||"Module")+' · '+esc(new Date(x.viewed_at).toLocaleDateString())+'</small></li>').join("")+'</ul>';
 }
 async function renderSavedLibrary(){
  const savedHost=document.getElementById("saved-module-list"),historyHost=document.getElementById("preview-history-list");
  if(!savedHost||!historyHost)return;
  const [savedCache,historyCache]=await Promise.all([cached(cacheKey("saved-modules")),cached(cacheKey("preview-history"))]);
  if(savedCache||historyCache)drawSavedLibrary(savedCache?.value||[],historyCache?.value||[]);
  else {savedHost.innerHTML=loadingMarkup("Loading saved modules");historyHost.innerHTML=loadingMarkup("Loading preview history");}
  if(savedCache&&historyCache&&savedCache.age<60000&&historyCache.age<60000)return;
  const [saved,history]=await Promise.all([
   db.from("student_saved_modules").select("folder_id,module_code,module_name,created_at").eq("user_id",session.user.id).order("created_at",{ascending:false}).limit(30),
   db.from("student_preview_history").select("external_file_id,file_name,module_code,folder_id,viewed_at").eq("user_id",session.user.id).order("viewed_at",{ascending:false}).limit(12)
  ]);
  if(!saved.error)await saveCache(cacheKey("saved-modules"),saved.data||[]);
  if(!history.error)await saveCache(cacheKey("preview-history"),history.data||[]);
  if(!saved.error&&!history.error)drawSavedLibrary(saved.data||[],history.data||[]);
  else if(!savedCache&&!historyCache)drawSavedLibrary(saved.error?null: saved.data||[],history.error?null:history.data||[]);
 }
 let moduleFolders=null,forceModuleRefresh=false;
 function localDate(){const d=new Date();return new Date(d.getFullYear(),d.getMonth(),d.getDate(),12);}
 function dayDistance(date){if(!date)return null;const p=date.split("-").map(Number);if(p.length!==3||p.some(x=>!x))return null;return Math.round((new Date(p[0],p[1]-1,p[2],12)-localDate())/86400000);}
 function reminderState(task){const days=dayDistance(task.due_date);if(days===null)return null;if(days>5)return {days,label:"Due in "+days+" days",urgent:false,notify:false};if(days===5)return {days,label:"Assignment due in 5 days — start preparing now.",urgent:true,notify:true};if(days>=2)return {days,label:"Assignment due in "+days+" days — make time to finish it.",urgent:true,notify:true};if(days===1)return {days,label:"Assignment due tomorrow.",urgent:true,notify:true};if(days===0)return {days,label:"Assignment is due today.",urgent:true,notify:true};return {days,label:"Assignment is overdue by "+Math.abs(days)+" day(s).",urgent:true,notify:true};}
 function processReminders(tasks){const due=[];for(const task of tasks){if(task.completed)continue;const state=reminderState(task);if(!state)continue;if(state.notify){due.push({task,state});const key="scholentra-planner-reminder:"+task.id+":"+new Date().toLocaleDateString("en-CA");try{if(localStorage.getItem(key)!=="1"){localStorage.setItem(key,"1");if("Notification" in window&&Notification.permission==="granted")new Notification("Scholentra assignment reminder",{body:task.module_code+" · "+task.title+" — "+state.label,tag:key});}}catch(_){}}}const host=document.getElementById("planner-reminders");if(host){host.innerHTML=due.length?'<h3>Deadline reminders</h3>'+due.map(({task,state})=>'<p class="assistant-note '+(state.days<0?"reminder-overdue":"reminder-urgent")+'"><strong>'+esc(task.module_code||"Study task")+'</strong> · '+esc(task.title)+' — '+esc(state.label)+'</p>').join(""):'<p class="assistant-note">No urgent assignment reminders today.</p>';}}
 function normalizeModuleName(value){return String(value||"").toUpperCase().replace(/[^A-Z0-9]/g,"");}
 async function getModuleFolders(forceRefresh=false){
  if(moduleFolders&&!forceRefresh)return moduleFolders;
  const key=cacheKey("module-folders");
  if(!forceRefresh){const entry=await cached(key);if(entry&&Array.isArray(entry.value)){moduleFolders=entry.value;if(!entry.fresh)libraryCall("public_modules",{force_refresh:true}).then(data=>{moduleFolders=(data.folders||[]).filter(f=>f&&f.id&&f.name);return saveCache(key,moduleFolders)}).catch(()=>{});return moduleFolders;}}
  const data=await libraryCall("public_modules",{force_refresh:forceRefresh});
  moduleFolders=(data.folders||[]).filter(f=>f&&f.id&&f.name);await saveCache(key,moduleFolders);return moduleFolders;
 }
 async function findModuleFolder(code,forceRefresh=false){const normalized=normalizeModuleName(code);if(!normalized)return null;const folders=await getModuleFolders(forceRefresh);const matches=folders.filter(f=>normalizeModuleName(f.name).startsWith(normalized));matches.sort((a,b)=>(normalizeModuleName(a.name)===normalized?0:1)-(normalizeModuleName(b.name)===normalized?0:1)||a.name.localeCompare(b.name));return matches[0]||null;}
 async function moduleMaterials(code,forceRefresh=false){
  let folder=await findModuleFolder(code,forceRefresh);if(!folder)return {folder:null,files:[],folders:[]};
  const key=cacheKey("folder:"+folder.id);
  if(!forceRefresh){const entry=await cached(key);if(entry&&entry.value){if(!entry.fresh)libraryCall("folder_contents",{folder_id:folder.id,force_refresh:true}).then(contents=>saveCache(key,{folder,files:contents.files||[],folders:contents.folders||[]})).catch(()=>{});return {...entry.value,fromCache:true};}}
  try{const contents=await libraryCall("folder_contents",{folder_id:folder.id,force_refresh:forceRefresh});const value={folder,files:contents.files||[],folders:contents.folders||[]};await saveCache(key,value);return value;}
  catch(error){if(error.status!==404)throw error;folder=await findModuleFolder(code,true);if(!folder)return {folder:null,files:[],folders:[]};const contents=await libraryCall("folder_contents",{folder_id:folder.id,force_refresh:true});const value={folder,files:contents.files||[],folders:contents.folders||[]};await saveCache(cacheKey("folder:"+folder.id),value);return value;}
 }
 async function renderModuleMaterials(code,host,forceRefresh=false){if(!code||!host)return;host.innerHTML=loadingMarkup("Checking study materials");try{const result=await moduleMaterials(code,forceRefresh);if(result.folder&&(result.files.length||result.folders.length)){host.innerHTML='<strong>Study materials ('+result.files.length+' document'+(result.files.length===1?"":"s")+(result.folders.length?' · '+result.folders.length+' folder'+(result.folders.length===1?"":"s"):"")+')</strong>'+(result.files.length?'<ul>'+result.files.map(file=>'<li><a href="materials.html?folder='+encodeURIComponent(result.folder.id)+'&name='+encodeURIComponent(result.folder.name)+'&file='+encodeURIComponent(file.id)+'">'+esc(file.name)+'</a></li>').join("")+'</ul>':"")+(result.folders.length?'<ul>'+result.folders.map(folder=>'<li><a href="materials.html?folder='+encodeURIComponent(folder.id)+'&name='+encodeURIComponent(folder.name)+'">'+esc(folder.name)+'</a></li>').join("")+'</ul>':"")+'<a href="materials.html?folder='+encodeURIComponent(result.folder.id)+'&name='+encodeURIComponent(result.folder.name)+'">Open module library →</a>';return;}
   const q=await db.from("student_module_collection_requests").select("status,updated_at").eq("user_id",session.user.id).eq("module_code",code).order("updated_at",{ascending:false}).limit(1);
   const labels={queued:"The collector has been queued for this module.",searching:"The collector is searching for this module's group.",downloading:"The collector is downloading available documents.",verifying:"Collected documents are awaiting verification.",available:"Materials are now available.",not_found:"No matching group or material has been found yet.",needs_review:"This module needs catalogue review.",failed:"The last collection attempt failed."};
   if(q.data?.length){host.innerHTML='<strong>Study materials</strong><p>'+esc(labels[q.data[0].status]||"Collection status: "+q.data[0].status)+'</p>'+(q.data[0].updated_at?'<small>Updated '+esc(new Date(q.data[0].updated_at).toLocaleString())+'</small>':"");}
   else{host.innerHTML='<strong>No saved materials found yet.</strong><p>Requesting the module collector…</p>';const queued=await db.rpc("request_student_module_collection",{p_module_code:code});host.innerHTML=queued.error?'<p>Collection could not be queued: '+esc(queued.error.message)+'</p>':'<p>The module collector has been queued. This section will show materials when they are stored.</p>';}
  }catch(error){console.error("[Scholentra planner] Material lookup failed",code,error);host.textContent="Study materials are temporarily unavailable. Please refresh and try again.";}}
 function renderTasks(tasks){
  const rows=Array.isArray(tasks)?tasks:[];processReminders(rows);
  if(!rows.length){list.innerHTML='<p class="tool-empty">You have no study tasks yet. Add a task or import a screenshot above.</p>';}
  else{
   const groups=new Map();for(const task of rows){const key=task.module_code||"__general__";if(!groups.has(key))groups.set(key,[]);groups.get(key).push(task);}
   list.innerHTML=[...groups.entries()].map(([code,items])=>'<section class="planner-module-section"><div class="planner-module-heading"><h3>'+esc(code==="__general__"?"General study tasks":code)+'</h3><span>'+items.length+' task'+(items.length===1?"":"s")+'</span></div><div class="planner-table-wrap"><table class="planner-table"><thead><tr><th>Task</th><th>Due date</th><th>Countdown</th><th>Actions</th></tr></thead><tbody>'+items.map(t=>{const state=reminderState(t);return '<tr class="'+(t.completed?"is-complete":"")+'"><td><label class="planner-task-check"><input type="checkbox" data-complete="'+t.id+'" '+(t.completed?"checked":"")+'> <span>'+esc(t.title)+'</span></label>'+(t.notes?'<small class="planner-task-notes">'+esc(t.notes)+'</small>':"")+'</td><td>'+(t.due_date?esc(t.due_date):"—")+'</td><td>'+(state?'<span class="planner-countdown '+(state.urgent?"is-urgent":"")+'">'+esc(state.label)+'</span>':"—")+'</td><td><button type="button" class="planner-delete" data-delete="'+t.id+'">Delete</button></td></tr>';}).join("")+'</tbody></table></div>'+(code!=="__general__"?'<div class="planner-materials-panel"><h4>Study materials</h4><div class="planner-module-materials" data-module="'+esc(code)+'">'+loadingMarkup("Checking study materials")+'</div></div>':"")+'</section>').join("");
  }
  const refreshMaterials=forceModuleRefresh;list.querySelectorAll("[data-module]").forEach(host=>renderModuleMaterials(host.dataset.module,host,refreshMaterials));forceModuleRefresh=false;
  list.querySelectorAll("[data-complete]").forEach(b=>b.addEventListener("change",async()=>{
   const id=b.dataset.complete,previous=!b.checked,index=rows.findIndex(x=>String(x.id)===String(id));b.disabled=true;b.classList.add("is-loading");
   if(index>=0){rows[index]={...rows[index],completed:b.checked};await saveCache(cacheKey("tasks"),rows);}
   const x=await db.from("study_planner_tasks").update({completed:b.checked,updated_at:new Date().toISOString()}).eq("id",id).eq("user_id",session.user.id);
   if(x.error){if(index>=0){rows[index]={...rows[index],completed:previous};await saveCache(cacheKey("tasks"),rows);}status.textContent=x.error.message;b.checked=previous;}
   else status.textContent="Task updated.";
   renderTasks(rows);
  }));
  list.querySelectorAll("[data-delete]").forEach(b=>b.addEventListener("click",async()=>{
   if(!confirm("Delete this study task?"))return;const id=b.dataset.delete,restore=buttonBusy(b,"Deleting…");
   const x=await db.from("study_planner_tasks").delete().eq("id",id).eq("user_id",session.user.id);
   if(x.error){status.textContent=x.error.message;restore();return;}
   const next=rows.filter(row=>String(row.id)!==String(id));await saveCache(cacheKey("tasks"),next);status.textContent="Task deleted.";renderTasks(next);
  }));
 }
 async function load(forceRefresh=false){
  const entry=await cached(cacheKey("tasks")),hasCached=!!(entry&&Array.isArray(entry.value));
  if(hasCached){renderTasks(entry.value);status.textContent=entry.fresh?"Showing your saved planner.":"Showing your saved planner while checking for updates…";}
  else list.innerHTML=loadingMarkup("Loading your study planner");
  const r=await db.from("study_planner_tasks").select("id,title,module_code,due_date,notes,completed,created_at").eq("user_id",session.user.id).order("completed").order("due_date",{ascending:true,nullsFirst:false}).order("created_at",{ascending:false});
  if(r.error){if(!hasCached)list.innerHTML='<p class="tool-empty">Planner could not load: '+esc(r.error.message)+'</p>';else status.textContent="Showing saved planner data. Update check failed.";return;}
  const tasks=r.data||[];await saveCache(cacheKey("tasks"),tasks);renderTasks(tasks);status.textContent="Planner is up to date.";
 }

 form.addEventListener("submit",async e=>{e.preventDefault();const title=document.getElementById("task-title").value.trim();if(!title)return;const payload={user_id:session.user.id,title,module_code:document.getElementById("task-module").value.trim().toUpperCase().replace(/\s/g,""),due_date:document.getElementById("task-date").value||null,notes:document.getElementById("task-notes").value.trim()};const b=form.querySelector("button[type=submit]"),restore=buttonBusy(b,"Adding task…");const r=await db.from("study_planner_tasks").insert(payload);restore();status.textContent=r.error?"Task could not be saved: "+r.error.message:"Task added. Deadline countdown started.";if(!r.error){form.reset();await load(true);}});
 document.getElementById("planner-refresh").addEventListener("click",e=>{moduleFolders=null;forceModuleRefresh=true;const b=e.currentTarget,restore=buttonBusy(b,"Refreshing…");load(true).finally(restore);});
 renderSavedLibrary();

 const fileInput=document.getElementById("assignment-screenshot"),cameraInput=document.getElementById("assignment-camera"),galleryButton=document.getElementById("choose-gallery"),cameraButton=document.getElementById("capture-camera"),analyse=document.getElementById("analyse-screenshot"),ocrStatus=document.getElementById("ocr-status"),results=document.getElementById("ocr-results");let selectedImage=null;
 function chooseImage(input){input.value="";input.click();}
 galleryButton.addEventListener("click",()=>chooseImage(fileInput));cameraButton.addEventListener("click",()=>chooseImage(cameraInput));
 [fileInput,cameraInput].forEach(input=>input.addEventListener("change",()=>{if(input.files?.[0]){selectedImage=input.files[0];ocrStatus.textContent="Selected "+selectedImage.name+". Ready to read.";}}));
 const modulePattern=/\b[A-Z]{2,5}\s?\d{3,5}\b/g;
 function isoDate(raw){
  const s=raw.trim();let m=s.match(/\b(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})\b/);
  if(m){const d=new Date(Date.UTC(+m[1],+m[2]-1,+m[3]));return d.getUTCFullYear()===+m[1]&&d.getUTCMonth()===+m[2]-1&&d.getUTCDate()===+m[3]?d.toISOString().slice(0,10):"";}
  m=s.match(/\b(\d{1,2})[/. -](\d{1,2})[/. -](20\d{2})\b/);
  if(m){const d=new Date(Date.UTC(+m[3],+m[2]-1,+m[1]));return d.getUTCFullYear()===+m[3]&&d.getUTCMonth()===+m[2]-1&&d.getUTCDate()===+m[1]?d.toISOString().slice(0,10):"";}
  const months={jan:1,feb:2,mar:3,apr:4,may:5,jun:6,jul:7,aug:8,sep:9,oct:10,nov:11,dec:12};
  m=s.match(/\b(\d{1,2})\s+(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+(20\d{2})\b/i);
  if(m){const month=months[m[2].slice(0,3).toLowerCase()];const d=new Date(Date.UTC(+m[3],month-1,+m[1]));return d.getUTCDate()===+m[1]?d.toISOString().slice(0,10):"";}
  return "";
 }
 function extractRows(text){
  const lines=text.split(/\r?\n/).map(x=>x.replace(/\s+/g," ").trim()).filter(Boolean),found=[];let currentModule="";
  for(let i=0;i<lines.length;i++){
   const line=lines[i],codes=line.match(modulePattern);
   if(codes?.length)currentModule=codes[0].replace(/\s/g,"").toUpperCase();
   const date=isoDate(line)||((i+1<lines.length)?isoDate(lines[i+1]):"");
   if(!date)continue;
   const context=(line+" "+(lines[i+1]||"")).trim();
   const relevant=/assign|assessment|submission|due|closing|deadline|task/i.test(context);
   if(!relevant&&!codes?.length)continue;
   const moduleCode=(codes?.[0]||currentModule).replace(/\s/g,"").toUpperCase();
   if(!moduleCode)continue;
   const titleMatch=context.match(/(?:assignment|assessment|task)\s*(?:no\.?|number)?\s*([0-9]{1,2})?/i);
   const title=titleMatch?("Assignment "+(titleMatch[1]||"deadline")):"Assignment deadline (please verify)";
   if(!found.some(x=>x.module_code===moduleCode&&x.due_date===date))found.push({module_code:moduleCode,title,due_date:date,notes:"Imported from a screenshot. Verify this date against the official myUnisa module site."});
  }
  return found;
 }
 function renderRows(rows){
  if(!rows.length){results.innerHTML='<p class="tool-empty">No clear module and assignment dates were detected. You can still add the details manually below.</p>';return;}
  results.innerHTML='<h3>Check the extracted information</h3><p class="assistant-note">OCR can misread characters. Correct the module codes and dates before saving.</p>'+rows.map((r,i)=>'<div class="ocr-row" data-row="'+i+'"><label>Module code<input data-field="module_code" value="'+esc(r.module_code)+'" maxlength="12"></label><label>Assignment<input data-field="title" value="'+esc(r.title)+'" maxlength="180"></label><label>Due date<input data-field="due_date" type="date" value="'+esc(r.due_date)+'"></label><label>Notes<input data-field="notes" value="'+esc(r.notes)+'" maxlength="1500"></label></div>').join("")+'<button class="tool-primary" id="save-ocr-rows" type="button">Confirm and add assignments</button>';
  document.getElementById("save-ocr-rows").addEventListener("click",saveOcrRows);
 }
 async function saveOcrRows(){
  const button=document.getElementById("save-ocr-rows"),rows=[...results.querySelectorAll(".ocr-row")].map(el=>Object.fromEntries([...el.querySelectorAll("[data-field]")].map(input=>[input.dataset.field,input.value.trim()])));
  if(!rows.length)return;
  for(const row of rows){row.module_code=row.module_code.toUpperCase().replace(/\s/g,"");if(!/^[A-Z]{2,5}\d{3,5}$/.test(row.module_code)||!row.title||!row.due_date){ocrStatus.textContent="Please correct every module code, assignment title and due date.";return;}}
  const restore=buttonBusy(button,"Saving assignments…");ocrStatus.textContent="Saving confirmed assignments…";
  const saved=await db.from("study_planner_tasks").insert(rows.map(row=>({...row,user_id:session.user.id})));
  if(saved.error){restore();ocrStatus.textContent="Could not save assignments: "+saved.error.message;return;}
  ocrStatus.textContent="Assignments saved. Materials and collection status are shown inside each module below.";
  results.innerHTML='<p class="tool-empty">Your confirmed assignments have been added to the planner. Refresh to see them below.</p>';
  restore();await load(true);
 }
 analyse.addEventListener("click",async()=>{
  const file=selectedImage||fileInput.files?.[0]||cameraInput.files?.[0];if(!file){ocrStatus.textContent="Choose a screenshot from your gallery or take a photo first.";return;}
  if(!file.type.startsWith("image/")){ocrStatus.textContent="Please choose an image file.";return;}
  if(file.size>12*1024*1024){ocrStatus.textContent="Choose an image smaller than 12 MB.";return;}
  if(!window.Tesseract){ocrStatus.textContent="The free OCR library did not load. Refresh and try again.";return;}
  analyse.disabled=true;ocrStatus.textContent="Reading screenshot on this device…";results.innerHTML="";
  try{const out=await window.Tesseract.recognize(file,"eng",{logger:m=>{if(m.status==="recognizing text")ocrStatus.textContent="Reading screenshot… "+Math.round((m.progress||0)*100)+"%";}});const rows=extractRows(out.data.text||"");renderRows(rows);ocrStatus.textContent=rows.length+" possible assignment deadline(s) detected. Review before saving.";}
  catch(error){ocrStatus.textContent="Could not read this image. Try a clearer screenshot or enter the details manually.";}
  finally{analyse.disabled=false;}
 });
 await load();
});
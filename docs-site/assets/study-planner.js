document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,form=document.getElementById("planner-form"),list=document.getElementById("planner-list"),status=document.getElementById("planner-status");
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 if(!db){list.textContent="The secure account service is unavailable.";return;}
 const auth=await db.auth.getSession(),session=auth.data?.session;if(!session){location.href="account.html?next=planner";return;}
 const cache=window.ScholentraStudyCache,taskCacheKey="study-planner-tasks:"+session.user.id,folderCacheKey="study-planner-folders";
 const readLocal=key=>{try{const x=JSON.parse(localStorage.getItem("scholentra:"+key)||"null");return x&&Date.now()-x.savedAt<30*24*60*60*1000?x.value:null;}catch(_){return null;}};
 const writeLocal=(key,value)=>{try{localStorage.setItem("scholentra:"+key,JSON.stringify({savedAt:Date.now(),value}));}catch(_){}};
 const endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/mega-materials",apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
 async function libraryCall(action,payload){const headers={apikey:apiKey,"Content-Type":"application/json",Authorization:"Bearer "+session.access_token};const response=await fetch(endpoint,{method:"POST",headers,body:JSON.stringify({action,...payload})});const data=await response.json().catch(()=>({}));if(!response.ok){const error=new Error(data.error||"Study Library request failed ("+response.status+").");error.status=response.status;throw error;}return data;}

 async function renderSavedLibrary(){
  const savedHost=document.getElementById("saved-module-list"),historyHost=document.getElementById("preview-history-list");
  if(!savedHost||!historyHost)return;
  const savedKey="planner-saved-modules:"+session.user.id,historyKey="planner-preview-history:"+session.user.id;
  const drawSaved=rows=>{if(!rows?.length)savedHost.innerHTML='<p class="assistant-note">No bookmarked modules yet. Use the star on any module card to save it here.</p>';else savedHost.innerHTML='<h3>Bookmarked modules</h3><ul>'+rows.map(x=>'<li><a href="materials.html?folder='+encodeURIComponent(x.folder_id)+'&name='+encodeURIComponent(x.module_name||x.module_code)+'">'+esc(x.module_name||x.module_code||"Saved module")+'</a></li>').join("")+'</ul>';};
  const drawHistory=rows=>{if(!rows?.length)historyHost.innerHTML='<h3>Recent PDF previews</h3><p class="assistant-note">PDFs you preview will appear here.</p>';else historyHost.innerHTML='<h3>Recent PDF previews</h3><ul>'+rows.map(x=>'<li><a href="materials.html?folder='+encodeURIComponent(x.folder_id)+'&name='+encodeURIComponent(x.module_code)+'&file='+encodeURIComponent(x.external_file_id)+'">'+esc(x.file_name||"PDF document")+'</a><small> · '+esc(x.module_code||"Module")+' · '+esc(new Date(x.viewed_at).toLocaleDateString())+'</small></li>').join("")+'</ul>';};
  const cachedSaved=readLocal(savedKey),cachedHistory=readLocal(historyKey);
  if(cachedSaved)drawSaved(cachedSaved);if(cachedHistory)drawHistory(cachedHistory);
  if(!navigator.onLine){if(!cachedSaved)savedHost.innerHTML='<p class="assistant-note">Connect once to load your bookmarks.</p>';if(!cachedHistory)historyHost.innerHTML='<p class="assistant-note">Connect once to load preview history.</p>';return;}
  const [saved,history]=await Promise.all([
   db.from("student_saved_modules").select("folder_id,module_code,module_name,created_at").eq("user_id",session.user.id).order("created_at",{ascending:false}).limit(30),
   db.from("student_preview_history").select("external_file_id,file_name,module_code,folder_id,viewed_at").eq("user_id",session.user.id).order("viewed_at",{ascending:false}).limit(12)
  ]);
  if(!saved.error){const rows=saved.data||[];writeLocal(savedKey,rows);drawSaved(rows);}else if(!cachedSaved)savedHost.innerHTML='<p class="assistant-note">Saved modules are temporarily unavailable.</p>';
  if(!history.error){const rows=history.data||[];writeLocal(historyKey,rows);drawHistory(rows);}else if(!cachedHistory)historyHost.innerHTML='<p class="assistant-note">Preview history is temporarily unavailable.</p>';
 }
 let moduleFolders=null;
 function localDate(){const d=new Date();return new Date(d.getFullYear(),d.getMonth(),d.getDate(),12);}
 function dayDistance(date){if(!date)return null;const p=date.split("-").map(Number);if(p.length!==3||p.some(x=>!x))return null;return Math.round((new Date(p[0],p[1]-1,p[2],12)-localDate())/86400000);}
 function reminderState(task){const days=dayDistance(task.due_date);if(days===null)return null;if(days>5)return {days,label:"Due in "+days+" days",urgent:false,notify:false};if(days===5)return {days,label:"Assignment due in 5 days — start preparing now.",urgent:true,notify:true};if(days>=2)return {days,label:"Assignment due in "+days+" days — make time to finish it.",urgent:true,notify:true};if(days===1)return {days,label:"Assignment due tomorrow.",urgent:true,notify:true};if(days===0)return {days,label:"Assignment is due today.",urgent:true,notify:true};return {days,label:"Assignment is overdue by "+Math.abs(days)+" day(s).",urgent:true,notify:true};}
 function processReminders(tasks){const due=[];for(const task of tasks){if(task.completed)continue;const state=reminderState(task);if(!state)continue;if(state.notify){due.push({task,state});const key="scholentra-planner-reminder:"+task.id+":"+new Date().toLocaleDateString("en-CA");try{if(localStorage.getItem(key)!=="1"){localStorage.setItem(key,"1");if("Notification" in window&&Notification.permission==="granted")new Notification("Scholentra assignment reminder",{body:task.module_code+" · "+task.title+" — "+state.label,tag:key});}}catch(_){}}}const host=document.getElementById("planner-reminders");if(host){host.innerHTML=due.length?'<h3>Deadline reminders</h3>'+due.map(({task,state})=>'<p class="assistant-note '+(state.days<0?"reminder-overdue":"reminder-urgent")+'"><strong>'+esc(task.module_code||"Study task")+'</strong> · '+esc(task.title)+' — '+esc(state.label)+'</p>').join(""):'<p class="assistant-note">No urgent assignment reminders today.</p>';}}
 function normalizeModuleName(value){return String(value||"").toUpperCase().replace(/[^A-Z0-9]/g,"");}
 async function getModuleFolders(forceRefresh=false){if(moduleFolders&&!forceRefresh)return moduleFolders;if(!forceRefresh){const cached=readLocal(folderCacheKey);if(cached?.length){moduleFolders=cached;return moduleFolders;}}const data=await libraryCall("public_modules",{force_refresh:forceRefresh});moduleFolders=(data.folders||[]).filter(f=>f&&f.id&&f.name);writeLocal(folderCacheKey,moduleFolders);return moduleFolders;}
 async function findModuleFolder(code,forceRefresh=false){const normalized=normalizeModuleName(code);if(!normalized)return null;const folders=await getModuleFolders(forceRefresh);const matches=folders.filter(f=>normalizeModuleName(f.name).startsWith(normalized));matches.sort((a,b)=>(normalizeModuleName(a.name)===normalized?0:1)-(normalizeModuleName(b.name)===normalized?0:1)||a.name.localeCompare(b.name));return matches[0]||null;}
 async function moduleMaterials(code){const folder=await findModuleFolder(code,false);if(!folder)return {folder:null,files:[],folders:[]};const key="study-planner-materials:"+folder.id;const cached=readLocal(key);if(cached)return cached;const contents=await libraryCall("folder_contents",{folder_id:folder.id,force_refresh:false});const result={folder,files:contents.files||[],folders:contents.folders||[]};writeLocal(key,result);return result;}
 async function renderModuleMaterials(code,host){if(!code||!host)return;host.textContent="Checking the Study Library…";try{const result=await moduleMaterials(code);if(result.folder&&(result.files.length||result.folders.length)){host.innerHTML='<strong>Study materials for '+esc(result.folder.name)+'</strong>'+(result.folders.length?'<div class="planner-material-categories"><span class="planner-material-label">Open a category</span>'+result.folders.map(folder=>'<a class="planner-material-category" href="materials.html?folder='+encodeURIComponent(folder.id)+'&name='+encodeURIComponent(folder.name)+'"><span>'+esc(folder.name)+'</span><span aria-hidden="true">Open →</span></a>').join("")+'</div>':"")+(result.files.length?'<div class="planner-material-documents"><span class="planner-material-label">Available documents</span><ul>'+result.files.map(file=>'<li><a href="materials.html?folder='+encodeURIComponent(result.folder.id)+'&name='+encodeURIComponent(result.folder.name)+'&file='+encodeURIComponent(file.id)+'">'+esc(file.name)+'</a></li>').join("")+'</ul></div>':"")+'<a class="planner-view-all" href="materials.html?folder='+encodeURIComponent(result.folder.id)+'&name='+encodeURIComponent(result.folder.name)+'">Open module study library →</a>';return;}
   const q=await db.from("student_module_collection_requests").select("status,updated_at").eq("user_id",session.user.id).eq("module_code",code).order("updated_at",{ascending:false}).limit(1);
   const labels={queued:"The collector has been queued for this module.",searching:"The collector is searching for this module's group.",downloading:"The collector is downloading available documents.",verifying:"Collected documents are awaiting verification.",available:"Materials are now available.",not_found:"No matching group or material has been found yet.",needs_review:"This module needs catalogue review.",failed:"The last collection attempt failed."};
   if(q.data?.length){host.innerHTML='<strong>Study materials</strong><p>'+esc(labels[q.data[0].status]||"Collection status: "+q.data[0].status)+'</p>';}
   else{host.innerHTML='<strong>No saved materials found yet.</strong><p>Requesting the module collector…</p>';const queued=await db.rpc("request_student_module_collection",{p_module_code:code});host.innerHTML=queued.error?'<p>Collection could not be queued: '+esc(queued.error.message)+'</p>':'<p>The module collector has been queued. This section will show materials when they are stored.</p>';}
  }catch(error){console.error("[Scholentra planner] Material lookup failed",code,error);host.textContent="Study materials are temporarily unavailable. Please refresh and try again.";}}
   const q=await db.from("student_module_collection_requests").select("status,updated_at").eq("user_id",session.user.id).eq("module_code",code).order("updated_at",{ascending:false}).limit(1);
   const labels={queued:"The collector has been queued for this module.",searching:"The collector is searching for this module's group.",downloading:"The collector is downloading available documents.",verifying:"Collected documents are awaiting verification.",available:"Materials are now available.",not_found:"No matching group or material has been found yet.",needs_review:"This module needs catalogue review.",failed:"The last collection attempt failed."};
   if(q.data?.length){host.innerHTML='<strong>Study materials</strong><p>'+esc(labels[q.data[0].status]||"Collection status: "+q.data[0].status)+'</p>';}
   else{host.innerHTML='<strong>No saved materials found yet.</strong><p>Requesting the module collector…</p>';const queued=await db.rpc("request_student_module_collection",{p_module_code:code});host.innerHTML=queued.error?'<p>Collection could not be queued: '+esc(queued.error.message)+'</p>':'<p>The module collector has been queued. This section will show materials when they are stored.</p>';}
  }catch(error){console.error("[Scholentra planner] Material lookup failed",code,error);host.textContent="Study materials are temporarily unavailable. Please refresh and try again.";}}
 function renderTasks(tasks){
  processReminders(tasks);
  if(!tasks.length){list.innerHTML='<p class="tool-empty">You have no study tasks yet. Add a task or import a screenshot above.</p>';}else{
   const groups=new Map();for(const task of tasks){const key=task.module_code||"__general__";if(!groups.has(key))groups.set(key,[]);groups.get(key).push(task);}
   list.innerHTML=[...groups.entries()].map(([code,items])=>'<section class="planner-module-section"><div class="planner-module-heading"><h3>'+esc(code==="__general__"?"General study tasks":code)+'</h3><span>'+items.length+' task'+(items.length===1?"":"s")+'</span></div><div class="planner-table-wrap"><table class="planner-table"><thead><tr><th>Task</th><th>Due date</th><th>Countdown</th><th>Actions</th></tr></thead><tbody>'+items.map(t=>{const state=reminderState(t);return '<tr class="'+(t.completed?"is-complete":"")+'"><td><label class="planner-task-check"><input type="checkbox" data-complete="'+t.id+'" '+(t.completed?"checked":"")+'> <span>'+esc(t.title)+'</span></label>'+(t.notes?'<small class="planner-task-notes">'+esc(t.notes)+'</small>':"")+'</td><td>'+(t.due_date?esc(t.due_date):"—")+'</td><td>'+(state?'<span class="planner-countdown '+(state.urgent?"is-urgent":"")+'">'+esc(state.label)+'</span>':"—")+'</td>'+'<td><button type="button" class="planner-delete" data-delete="'+t.id+'">Delete</button></td></tr>';}).join("")+'</tbody></table></div>'+(code!=="__general__"?'<div class="planner-materials-panel"><h4>Study materials</h4><div class="planner-module-materials" data-module="'+esc(code)+'">Checking materials…</div></div>':"")+'</section>').join("");
  }
  list.querySelectorAll("[data-module]").forEach(host=>renderModuleMaterials(host.dataset.module,host));
  list.querySelectorAll("[data-complete]").forEach(b=>b.addEventListener("change",async()=>{b.disabled=true;const x=await db.from("study_planner_tasks").update({completed:b.checked,updated_at:new Date().toISOString()}).eq("id",b.dataset.complete).eq("user_id",session.user.id);if(x.error){b.checked=!b.checked;status.textContent=x.error.message;}await load();}));
  list.querySelectorAll("[data-delete]").forEach(b=>b.addEventListener("click",async()=>{if(!confirm("Delete this study task?"))return;b.disabled=true;const x=await db.from("study_planner_tasks").delete().eq("id",b.dataset.delete).eq("user_id",session.user.id);if(x.error)status.textContent=x.error.message;await load();}));
 }
 async function load(){
  const cached=readLocal(taskCacheKey);
  if(cached){list.dataset.cached="true";renderTasks(cached);}
  else list.textContent="Loading your study tasks…";
  if(!navigator.onLine){if(!cached)list.textContent="Connect to the internet once to load your study planner.";return;}
  const r=await db.from("study_planner_tasks").select("id,title,module_code,due_date,notes,completed,created_at").eq("user_id",session.user.id).order("completed").order("due_date",{ascending:true,nullsFirst:false}).order("created_at",{ascending:false});
  if(r.error){if(!cached)list.textContent="Planner could not load: "+r.error.message;return;}
  const tasks=r.data||[];writeLocal(taskCacheKey,tasks);if(cache)await cache.set(taskCacheKey,tasks);renderTasks(tasks);delete list.dataset.cached;
 }
 form.addEventListener("submit",async e=>{e.preventDefault();const title=document.getElementById("task-title").value.trim();if(!title)return;const payload={user_id:session.user.id,title,module_code:document.getElementById("task-module").value.trim().toUpperCase().replace(/\s/g,""),due_date:document.getElementById("task-date").value||null,notes:document.getElementById("task-notes").value.trim()};const b=form.querySelector("button[type=submit]");b.disabled=true;const r=await db.from("study_planner_tasks").insert(payload);b.disabled=false;status.textContent=r.error?"Task could not be saved: "+r.error.message:"Task added. Deadline countdown started.";if(!r.error){form.reset();await load();}});
 document.getElementById("planner-refresh").addEventListener("click",()=>{moduleFolders=null;localStorage.removeItem("scholentra:"+folderCacheKey);load();});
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
  button.disabled=true;ocrStatus.textContent="Saving confirmed assignments…";
  const saved=await db.from("study_planner_tasks").insert(rows.map(row=>({...row,user_id:session.user.id})));
  if(saved.error){button.disabled=false;ocrStatus.textContent="Could not save assignments: "+saved.error.message;return;}
  ocrStatus.textContent="Assignments saved. Materials and collection status are shown inside each module below.";
  results.innerHTML='<p class="tool-empty">Your confirmed assignments have been added to the planner. Refresh to see them below.</p>';
  await load();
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
document.addEventListener("DOMContentLoaded",async function(){
 const db=window.scholentraDb,form=document.getElementById("planner-form"),list=document.getElementById("planner-list"),status=document.getElementById("planner-status");
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 if(!db){list.textContent="The secure account service is unavailable.";return;}
 const auth=await db.auth.getSession(),session=auth.data?.session;if(!session){location.href="account.html?next=planner";return;}
 async function load(){
  list.textContent="Loading tasks…";
  const r=await db.from("study_planner_tasks").select("id,title,module_code,due_date,notes,completed,created_at").eq("user_id",session.user.id).order("completed").order("due_date",{ascending:true,nullsFirst:false}).order("created_at",{ascending:false});
  if(r.error){list.textContent="Planner could not load: "+r.error.message;return;}
  const tasks=r.data||[];
  list.innerHTML=tasks.length?tasks.map(t=>'<article class="planner-task '+(t.completed?"is-complete":"")+'"><label class="planner-task-check"><input type="checkbox" data-complete="'+t.id+'" '+(t.completed?"checked":"")+'> <span>'+esc(t.title)+'</span></label><div class="planner-task-meta">'+(t.module_code?'<span>'+esc(t.module_code)+'</span>':"")+(t.due_date?'<span>Due '+esc(t.due_date)+'</span>':"")+'</div>'+(t.notes?'<p>'+esc(t.notes)+'</p>':"")+'<button type="button" class="planner-delete" data-delete="'+t.id+'">Delete</button></article>').join(""):'<p class="tool-empty">You have no study tasks yet. Add a task or import a screenshot above.</p>';
  list.querySelectorAll("[data-complete]").forEach(b=>b.addEventListener("change",async()=>{b.disabled=true;const x=await db.from("study_planner_tasks").update({completed:b.checked,updated_at:new Date().toISOString()}).eq("id",b.dataset.complete).eq("user_id",session.user.id);if(x.error){b.checked=!b.checked;status.textContent=x.error.message;}await load();}));
  list.querySelectorAll("[data-delete]").forEach(b=>b.addEventListener("click",async()=>{if(!confirm("Delete this study task?"))return;b.disabled=true;const x=await db.from("study_planner_tasks").delete().eq("id",b.dataset.delete).eq("user_id",session.user.id);if(x.error)status.textContent=x.error.message;await load();}));
 }
 form.addEventListener("submit",async e=>{e.preventDefault();const title=document.getElementById("task-title").value.trim();if(!title)return;const payload={user_id:session.user.id,title,module_code:document.getElementById("task-module").value.trim().toUpperCase(),due_date:document.getElementById("task-date").value||null,notes:document.getElementById("task-notes").value.trim()};const b=form.querySelector("button[type=submit]");b.disabled=true;const r=await db.from("study_planner_tasks").insert(payload);b.disabled=false;status.textContent=r.error?"Task could not be saved: "+r.error.message:"Task added.";if(!r.error){form.reset();await load();}});
 document.getElementById("planner-refresh").addEventListener("click",load);

 const collectionList=document.getElementById("collection-status");
 async function loadCollections(){
  if(!collectionList)return;
  const q=await db.from("student_module_collection_requests").select("id,module_code,status,updated_at").eq("user_id",session.user.id).order("updated_at",{ascending:false}).limit(20);
  if(q.error){collectionList.textContent="Collection status is temporarily unavailable.";return;}
  const labels={queued:"Waiting for the Telegram collector",searching:"Searching Telegram groups",downloading:"Downloading available documents",verifying:"Collection finished; documents are awaiting verification",available:"Materials are available",not_found:"No material found yet",needs_review:"Needs catalogue review",failed:"Collection attempt failed"};
  collectionList.innerHTML=(q.data||[]).length?q.data.map(x=>'<article class="planner-task"><strong>'+esc(x.module_code)+'</strong><div class="planner-task-meta"><span>'+esc(labels[x.status]||x.status)+'</span><span>Updated '+esc(new Date(x.updated_at).toLocaleString())+'</span></div><a href="modules.html?q='+encodeURIComponent(x.module_code)+'">Check study library →</a></article>').join(""):'<p class="tool-empty">No missing-module collection requests yet.</p>';
 }
 document.getElementById("collection-refresh")?.addEventListener("click",loadCollections);
 const fileInput=document.getElementById("assignment-screenshot"),analyse=document.getElementById("analyse-screenshot"),ocrStatus=document.getElementById("ocr-status"),results=document.getElementById("ocr-results");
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
  const unique=[...new Set(rows.map(r=>r.module_code))],collection=[];
  for(const code of unique){
   const existing=await db.from("modules").select("id,code").eq("code",code).eq("published",true).limit(1);
   if(existing.error){collection.push({code,status:"needs_review",message:"Could not check the module catalogue."});continue;}
   let hasMaterials=false;
   if(existing.data?.length){
    const materialCount=await db.from("documents").select("id",{count:"exact",head:true}).eq("module_id",existing.data[0].id).eq("published",true);
    if(materialCount.error){collection.push({code,status:"needs_review",message:"Could not verify the saved study materials."});continue;}
    hasMaterials=(materialCount.count||0)>0;
   }
   if(hasMaterials){collection.push({module_code:code,status:"catalogue_found",message:"Published study materials are already listed for this module."});continue;}
   const queued=await db.rpc("request_student_module_collection",{p_module_code:code});
   collection.push(queued.error?{code,status:"needs_review",message:"Collection request could not be queued: "+queued.error.message}:queued.data);
  }
  ocrStatus.textContent="Assignments saved. "+collection.map(x=>x.module_code+": "+(x.message||x.status)).join(" · ");
  results.innerHTML='<p class="tool-empty">Your confirmed assignments have been added to the planner. Refresh to see them below.</p>';
  await Promise.all([load(),loadCollections()]);
 }
 analyse.addEventListener("click",async()=>{
  const file=fileInput.files?.[0];if(!file){ocrStatus.textContent="Choose a screenshot first.";return;}
  if(!file.type.startsWith("image/")){ocrStatus.textContent="Please choose an image file.";return;}
  if(file.size>12*1024*1024){ocrStatus.textContent="Choose an image smaller than 12 MB.";return;}
  if(!window.Tesseract){ocrStatus.textContent="The free OCR library did not load. Refresh and try again.";return;}
  analyse.disabled=true;ocrStatus.textContent="Reading screenshot on this device…";results.innerHTML="";
  try{const out=await window.Tesseract.recognize(file,"eng",{logger:m=>{if(m.status==="recognizing text")ocrStatus.textContent="Reading screenshot… "+Math.round((m.progress||0)*100)+"%";}});const rows=extractRows(out.data.text||"");renderRows(rows);ocrStatus.textContent=rows.length+" possible assignment deadline(s) detected. Review before saving.";}
  catch(error){ocrStatus.textContent="Could not read this image. Try a clearer screenshot or enter the details manually.";}
  finally{analyse.disabled=false;}
 });
 await Promise.all([load(),loadCollections()]);
});
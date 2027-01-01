document.addEventListener("DOMContentLoaded",async()=>{
 const root=document.getElementById("portal-content");if(!root)return;
 const rawPage=location.pathname.replace(/\/+$/,"").split("/").pop()||"index.html";const page=({dashboard:"dashboard.html",admin:"admin.html"})[rawPage]||rawPage;const db=window.scholentraDb;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const shell=(eyebrow,title,lead,body)=>{root.innerHTML='<div class="portal-head"><span class="kicker">'+eyebrow+'</span><h1>'+title+'</h1><p>'+lead+'</p></div>'+body};
 const card=(title,desc,href,label="Open")=>'<a class="portal-card" href="'+href+'"><span class="portal-card-arrow">↗</span><h3>'+title+'</h3><p>'+desc+'</p><strong>'+label+' →</strong></a>';
 const needAuth=async next=>{if(!db){shell("ACCOUNT","Sign-in unavailable","The secure account service did not load.","<p>Please refresh this page.</p>");return null}const {data,error}=await db.auth.getSession();if(error||!data.session){location.href="account.html?next="+encodeURIComponent(next);return null}return data.session};
 if(page==="guide.html"){
 const tutorials=[
 ["Applications and admission","Before applying, confirm that you meet the admission requirements for your chosen qualification.",[
 "Open the official UNISA application page and check whether applications are currently open.",
 "Browse the undergraduate qualifications and identify the qualification you want to study.",
 "Read the admission requirements, minimum admission points and any subject requirements.",
 "Prepare the documents requested by UNISA, such as certified identity and school records where applicable.",
 "Complete the online application and submit it before the published closing date.",
 "Save your reference number and use the official application status facility to follow the outcome."
 ],"https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission"],
 ["Registration","Registration is completed after you have been admitted or are eligible to continue with your studies.",[
 "Check the registration dates for your qualification and academic year.",
 "Sign in to the UNISA registration system using your student number and myUNISA credentials where required.",
 "Select the correct qualification and choose the modules that form part of your approved curriculum.",
 "Check module prerequisites, semester availability, credit limits and any restrictions before proceeding.",
 "Review the fees and payment arrangements shown by UNISA.",
 "Submit the registration and save the confirmation and proof of registration. Check your myUNISA account for updates."
 ],"https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa"],
 ["Choosing and registering modules","Use your official curriculum rather than choosing modules at random.",[
 "Find your qualification's current curriculum on the official UNISA website.",
 "Compare the modules already passed with the modules still outstanding on your academic record.",
 "Check prerequisites and whether each module is offered in semester 1, semester 2 or year-long.",
 "Plan a manageable combination that complies with UNISA's credit and registration rules.",
 "Enter the correct module codes during registration and check each selection before submitting.",
 "After registration, compare your proof of registration with your planned module list."
 ],"https://www.unisa.ac.za/"],
 ["Accessing myUNISA","myUNISA is the university's online student platform for learning and academic administration.",[
 "Open the official myUNISA website.",
 "Use the login details supplied or recognised by UNISA. Follow the official password-reset process if you cannot sign in.",
 "Once logged in, locate your module sites and check announcements and lecturer communication.",
 "Open the relevant module site to find learning units, tutorial letters, assignments and other resources.",
 "Check your myLife student email regularly because the university may send important notices there.",
 "Always sign out when using a shared or public device."
 ],"https://my.unisa.ac.za/"],
 ["Assignments and submission","Always follow the instructions and deadlines published for the specific module.",[
 "Open the module site on myUNISA and read the latest tutorial letter and assignment instructions.",
 "Confirm the assignment number, due date, format and submission requirements.",
 "Prepare your answers and save a copy of your final work.",
 "Use the submission instructions for that assignment. Some assessments may use a different submission method.",
 "Upload the correct file and wait for the submission confirmation.",
 "Keep the confirmation and check the submission status before the deadline."
 ],"https://my.unisa.ac.za/"],
 ["Examinations and results","Use official UNISA notices for examination arrangements and result dates.",[
 "Check your myUNISA module announcements and official student notices for examination information.",
 "Confirm the examination format, timetable, venue or online arrangements that apply to you.",
 "Check that you meet the assessment requirements for the module.",
 "Follow the instructions for identification, permitted materials and online assessment where applicable.",
 "After the examination period, check the official results channel and your academic record.",
 "If you believe a result is incorrect, follow the formal UNISA query or appeal process and its deadlines."
 ],"https://www.unisa.ac.za/"],
 ["Recognition of Prior Learning (RPL)","RPL may allow relevant prior learning to be assessed for access or credit, subject to UNISA policy and assessment.",[
 "Read the current UNISA RPL policy and identify the RPL route relevant to your circumstances.",
 "Check whether your qualification and the learning you want recognised are eligible for assessment.",
 "Collect evidence that demonstrates your prior learning, experience and achieved competencies.",
 "Follow the application instructions for the relevant RPL process. Do not assume that work experience automatically gives module credits.",
 "Submit the required portfolio and supporting documents through the official channel.",
 "Keep your submission reference and wait for the formal assessment outcome before planning registration."
 ],"https://www.unisa.ac.za/"],
 ["Academic records and proof of registration","Keep copies of your official academic documents for planning and applications.",[
 "Sign in to the official UNISA student system.",
 "Open the relevant academic record, results or registration section.",
 "Select the document or academic year you need, where the service allows it.",
 "Download or print the official document and check that your personal and qualification details are correct.",
 "Store the document securely and use the official UNISA process if information is missing or incorrect."
 ],"https://my.unisa.ac.za/"]
 ];
 const body='<div class="guide-intro"><p>Choose a topic below to follow a practical walkthrough. Steps are general guidance; the exact screens, dates and requirements can change, so always confirm the latest instructions with UNISA.</p></div><div class="guide-list">'+tutorials.map((t,i)=>'<details class="guide-topic"'+(i===0?' open':'')+'><summary><span class="guide-number">'+String(i+1).padStart(2,"0")+'</span><span class="guide-topic-title"><strong>'+t[0]+'</strong><small>'+t[1]+'</small></span><span class="guide-chevron" aria-hidden="true">⌄</span></summary><div class="guide-steps"><ol>'+t[2].map(step=>'<li>'+step+'</li>').join("")+'</ol><a class="guide-official-link" href="'+t[3]+'" target="_blank" rel="noopener">Continue to the official UNISA information ↗</a></div></details>').join("")+'</div><p class="portal-note">Scholentra is an independent student-support platform and is not affiliated with or endorsed by UNISA. This guide is for orientation only. UNISA policies, dates, procedures and systems take precedence. Never share your password or one-time PIN with anyone.</p>';
 shell("STUDENT SUPPORT","UNISA student guide","Learn how to apply, register, manage your modules and navigate important student processes.",body);return;
 }
 if(page==="catalogue.html"){
 const catalogueSession=await needAuth("catalogue");if(!catalogueSession)return;
 if(!db){shell("CATALOGUE","UNISA qualifications and modules","Browse published catalogue records.","<p>Catalogue service unavailable.</p>");return}
 shell("UNISA CATALOGUE","Qualifications and modules","Search published qualifications and their module records.",'<div class="portal-tools"><input id="catalogue-search" type="search" placeholder="Search qualification, code, college or module…"><select id="college-filter"><option value="">All colleges</option></select></div><div id="catalogue-status">Loading catalogue…</div><div id="catalogue-list" class="portal-grid"></div>');
 const [col,qual,mods]=await Promise.all([db.from("colleges").select("id,name").order("name"),db.from("qualifications").select("id,title,description,qualification_code,qualification_level,college_id,official_url").eq("published",true).order("title"),db.from("modules").select("id,qualification_id,title,code,credits,nqf_level,semester,official_url").eq("published",true).order("code")]);
 if(qual.error||mods.error){document.getElementById("catalogue-status").textContent="Catalogue could not be loaded. "+(qual.error||mods.error).message;return}
 const colleges=col.data||[],qs=qual.data||[],ms=mods.data||[];const sel=document.getElementById("college-filter");colleges.forEach(c=>sel.add(new Option(c.name,c.id)));
 const draw=()=>{const term=document.getElementById("catalogue-search").value.toLowerCase(),college=sel.value;const list=qs.filter(q=>(!college||q.college_id===college)&&(!term||[q.title,q.qualification_code,q.description].join(" ").toLowerCase().includes(term)||ms.some(m=>m.qualification_id===q.id&&[m.title,m.code].join(" ").toLowerCase().includes(term))));document.getElementById("catalogue-status").textContent=list.length+" qualifications · "+ms.length+" published modules";document.getElementById("catalogue-list").innerHTML=list.map(q=>{const children=ms.filter(m=>m.qualification_id===q.id);return '<article class="portal-card catalogue-card"><span class="kicker">'+esc(q.qualification_code||"QUALIFICATION")+'</span><h3>'+esc(q.title)+'</h3><p>'+esc(q.description||"")+'</p><small>'+esc(colleges.find(c=>c.id===q.college_id)?.name||"College not specified")+' · '+children.length+' listed modules</small><details><summary>View modules</summary><ul>'+children.map(m=>'<li><strong>'+esc(m.code)+'</strong> — '+esc(m.title)+(m.credits?' · '+m.credits+' credits':'')+'</li>').join("")+'</ul></details>'+(q.official_url?'<a target="_blank" rel="noopener" href="'+esc(q.official_url)+'">Official qualification information ↗</a>':'')+'</article>'}).join("")||"<p>No matching published qualifications.</p>"};
 document.getElementById("catalogue-search").addEventListener("input",draw);sel.addEventListener("change",draw);draw();return;
 }
 if(page==="videos.html"){
 const videoSession=await needAuth("videos");if(!videoSession)return;
 shell("LEARN AND REVISE","Study videos","Video learning resources and featured content.",'<div id="video-feature" class="portal-card">Loading featured video…</div><p>Explore more lessons on the <a href="https://www.youtube.com/@perfectza" target="_blank" rel="noopener">PerfectZA YouTube channel ↗</a>.</p>');
 if(db){const {data,error}=await db.from("youtube_featured_video").select("video_url,updated_at").eq("id",1).maybeSingle();const el=document.getElementById("video-feature");if(error||!data?.video_url){el.innerHTML="<h3>No featured video has been published yet.</h3><p>Check the channel for available study videos.</p>";}else{let id="";try{const u=new URL(data.video_url);id=u.hostname.includes("youtu.be")?u.pathname.slice(1):u.searchParams.get("v")||u.pathname.split("/").pop();}catch(_){}if(/^[A-Za-z0-9_-]{6,20}$/.test(id))el.innerHTML='<h3>Featured study video</h3><div class="video-frame"><iframe src="https://www.youtube-nocookie.com/embed/'+id+'" title="Featured study video" allowfullscreen loading="lazy"></iframe></div><a target="_blank" rel="noopener" href="'+esc(data.video_url)+'">Open on YouTube ↗</a>';else el.textContent="The featured video link needs administrator review.";}}return;
 }
 if(page==="reviews.html"){
 shell("STUDENT VOICES","Student reviews","Read approved feedback and share your experience.",'<div id="reviews-list" class="portal-grid">Loading reviews…</div><section class="portal-form"><h2>Share your experience</h2><p>Sign in to submit a review. Reviews are displayed after moderation.</p><form id="review-form"><label>Rating<select id="review-rating" required><option value="5">5 — Excellent</option><option value="4">4 — Very good</option><option value="3">3 — Good</option><option value="2">2 — Fair</option><option value="1">1 — Poor</option></select></label><label>Your review<textarea id="review-comment" maxlength="1200" required placeholder="Tell other students about your experience"></textarea></label><button class="button dark" type="submit">Submit review</button><p id="review-status" role="status"></p></form></section>');
 const list=document.getElementById("reviews-list");if(db){const {data,error}=await db.from("student_reviews").select("display_name,rating,comment,created_at").eq("approved",true).order("created_at",{ascending:false}).limit(30);list.innerHTML=error?"Reviews are temporarily unavailable.":(data||[]).map(r=>'<article class="portal-card"><div class="review-stars">'+("★".repeat(r.rating))+'</div><h3>'+esc(r.display_name||"Scholentra student")+'</h3><p>'+esc(r.comment)+'</p><small>'+new Date(r.created_at).toLocaleDateString()+'</small></article>').join("")||"<p>No approved reviews yet.</p>";
 document.getElementById("review-form").addEventListener("submit",async e=>{e.preventDefault();const session=await needAuth("reviews");if(!session)return;const profile=await db.from("profiles").select("display_name").eq("id",session.user.id).maybeSingle();const comment=document.getElementById("review-comment").value.trim();const result=await db.from("student_reviews").insert({user_id:session.user.id,display_name:profile.data?.display_name||session.user.email?.split("@")[0]||"Student",rating:Number(document.getElementById("review-rating").value),comment,approved:false});document.getElementById("review-status").textContent=result.error?result.error.message:"Thank you. Your review has been submitted for moderation.";if(!result.error)e.target.reset();});
 }return;
 }
 if(page==="downloads.html"){
 const session=await needAuth("downloads");if(!session)return;
 let items=[];try{items=JSON.parse(localStorage.getItem("scholentra-download-history")||"[]")}catch(_){}
 shell("YOUR STUDY SPACE","My downloads","Download history recorded on this browser.",'<div id="download-list" class="portal-list"></div><p class="portal-note">For privacy and compatibility, this list is stored on this device only. It does not represent a cloud backup of downloaded PDF files.</p>');
 document.getElementById("download-list").innerHTML=items.length?items.map(x=>'<div class="portal-row"><div><strong>'+esc(x.title)+'</strong><small>'+esc(x.module||"Study material")+' · '+esc(x.date||"")+'</small></div><a href="'+esc(x.url||"modules.html")+'">Open module</a></div>').join(""):"<p>No downloads have been recorded by this browser yet. Open a module and download a document to begin building your history.</p>";return;
 }
 if(page==="dashboard.html"){
 const cache=window.ScholentraStudyCache;
 let session=null,userId=localStorage.getItem("scholentra-last-student-id")||"",saved=null;
 const snapshotKey=id=>"scholentra-dashboard-snapshot:"+id;
 if(userId){try{const snapshot=JSON.parse(localStorage.getItem(snapshotKey(userId))||"null");if(snapshot&&Date.now()-snapshot.savedAt<=30*24*60*60*1000)saved=snapshot.value||null;}catch(_){}}
 const saveDashboardSnapshot=value=>{try{localStorage.setItem(snapshotKey(userId),JSON.stringify({savedAt:Date.now(),value}));}catch(_){}};
 const recentHtml=()=>{try{const recent=JSON.parse(localStorage.getItem("scholentra-recent-modules")||"[]");return Array.isArray(recent)&&recent.length?recent.slice(0,5).map(x=>'<div class="portal-row"><div><strong>'+esc(x.name||"Study module")+'</strong><small>Recently opened</small></div><a href="materials.html?folder='+encodeURIComponent(x.id)+'&name='+encodeURIComponent(x.name||"Module")+'">Open →</a></div>').join(""):"<p>No recently opened modules on this device yet.</p>"}catch(_){return "<p>No recently opened modules on this device yet.</p>"}};
 const render=(profile,requests,offline=false)=>{
  const user=session?.user||{},name=profile?.display_name||saved?.profile?.display_name||user.user_metadata?.display_name||user.email?.split("@")[0]||"Student";
  const requestRows=(requests||[]).map(r=>'<div class="portal-row"><div><strong>'+esc(r.module_code)+' — '+esc(r.module_name)+'</strong><small>'+new Date(r.created_at).toLocaleDateString()+'</small></div><span class="status-pill">'+esc(r.status)+'</span></div>').join("")||"<p>You have not submitted any module requests yet.</p>";
  shell("STUDENT PORTAL","Welcome, "+esc(name),offline?"Saved information on this device · reconnect to refresh.":"Your Scholentra study space.",(offline?'<p class="portal-note" role="status">Offline view · showing your last saved dashboard information.</p>':"")+'<div class="portal-grid">'+card("Study library","Browse modules, folders and PDFs.","modules.html")+card("UNISA catalogue","Explore qualifications and module information.","catalogue.html")+card("My downloads","Review downloads recorded on this device.","downloads.html")+card("Module requests","Request materials and follow your submissions.","module-requests.html")+card("My paid orders","Pay for academic support and track your orders.","my-orders.html")+card("Student guide","Find guidance for common study processes.","guide.html")+card("Study videos","Access featured learning videos.","videos.html")+card("Academic progress","Track passed modules, outstanding modules and examination dates.","academic-progress.html")+card("My Study Space","Your timetable, focus sessions, bookmarks and reading history.","study-space.html")+card("Study planner","Track assignment dates, revision goals and study tasks.","study-planner.html")+card("Student community","Ask questions and share study tips with other students.","community.html")+card("UNISA Student Assistant","Find practical guidance and official UNISA links.","student-assistant.html")+card("Student reviews","Read and submit platform feedback.","reviews.html")+card("Account settings","Manage your account and password.","account.html")+'</div><section class="portal-section"><h2>Recently opened modules</h2><div class="portal-list">'+recentHtml()+'</div></section><section class="portal-section"><h2>My profile</h2><form id="profile-form" class="portal-form"><label>Display name<input id="profile-name" maxlength="120" value="'+esc(name)+'" required></label><button class="button dark" type="submit" '+(offline?'disabled':'')+'>Save profile</button><p id="profile-status" role="status"></p></form></section><section class="portal-section"><h2>My module requests</h2><div class="portal-list" id="dashboard-request-list">'+requestRows+'</div></section>');
  const form=document.getElementById("profile-form");
  form.addEventListener("submit",async e=>{e.preventDefault();const display_name=document.getElementById("profile-name").value.trim();const status=document.getElementById("profile-status");if(!navigator.onLine||!db||!userId){status.textContent="Reconnect to the internet to save profile changes.";return;}const savedResult=await db.from("profiles").update({display_name}).eq("id",userId);status.textContent=savedResult.error?savedResult.error.message:"Profile updated.";if(!savedResult.error){saved={...(saved||{}),profile:{...(saved?.profile||{}),display_name},requests:saved?.requests||[],updatedAt:Date.now()};saveDashboardSnapshot(saved);if(cache)await cache.set("student-dashboard:"+userId,saved);}});
 };
 if(saved)render(saved.profile||{},saved.requests||[],!navigator.onLine);
 else if(userId&&cache){cache.get("student-dashboard:"+userId).then(cached=>{if(cached&&!saved){saved=cached;render(saved.profile||{},saved.requests||[],!navigator.onLine);}}).catch(()=>{});}
 try{if(db?.auth){const auth=await db.auth.getSession();session=auth.data?.session||null;}}catch(_){}
 if(session?.user){userId=session.user.id;localStorage.setItem("scholentra-last-student-id",userId);if(!saved)render({},[],false);refreshDashboard();}
 else if(!saved){location.href="account.html?next=dashboard";return;}
 else{render(saved.profile||{},saved.requests||[],true);}
 async function refreshDashboard(){
  if(!db||!userId||!navigator.onLine)return;
  try{
   const [profileResult,requestsResult]=await Promise.all([
    db.from("profiles").select("display_name,role").eq("id",userId).maybeSingle(),
    db.from("module_requests").select("id,module_code,module_name,status,created_at").eq("requester_id",userId).order("created_at",{ascending:false}).limit(10)
   ]);
   if(profileResult.error&&requestsResult.error)throw profileResult.error;
   const profile=profileResult.data||saved?.profile||{};
   const requests=requestsResult.error?(saved?.requests||[]):(requestsResult.data||[]);
   saved={profile,requests,updatedAt:Date.now()};
   saveDashboardSnapshot(saved);
   if(cache)await cache.set("student-dashboard:"+userId,saved);
   render(profile,requests,false);
  }catch(_){if(saved)render(saved.profile||{},saved.requests||[],true);}
 }
 window.addEventListener("online",refreshDashboard);
 window.setInterval(()=>{if(document.visibilityState==="visible")refreshDashboard();},300000);
 document.addEventListener("visibilitychange",()=>{if(document.visibilityState==="visible")refreshDashboard();});
 return;
 }
 if(page==="admin.html"){
 const session=await needAuth("admin");if(!session)return;const p=await db.from("profiles").select("role,display_name").eq("id",session.user.id).maybeSingle();if(p.error||p.data?.role!=="admin"){shell("RESTRICTED AREA","Administrator access required","Your account does not have the administrator role.","<p>Contact the platform administrator if you believe this is incorrect.</p>");return}
 shell("ADMINISTRATION","Website control centre","Read-only operational overview of existing Scholentra records.",'<div id="admin-status">Loading administration data…</div><div id="admin-grid" class="portal-grid"></div><section class="portal-section"><h2>Recent module requests</h2><div id="admin-requests" class="portal-list"></div></section><p class="portal-note">Administrative data is read using your authenticated Supabase account and existing row-level security. Sensitive storage credentials and Telegram sessions are never displayed here.</p>');
 const specs=[["Students","profiles","id,display_name,role,created_at"],["Colleges","colleges","id,name"],["Qualifications","qualifications","id,title,qualification_code,published"],["Modules","modules","id,title,code,published"],["Documents","documents","id,title,category,published"],["Storage accounts","storage_accounts","id,provider,account_label,enabled,connection_status"],["Telegram groups","telegram_groups","telegram_chat_id,title,lifecycle_status,is_active"],["Worker jobs","telegram_worker_jobs","id,job_type,status,created_at"]];
 const vals=await Promise.all(specs.map(async s=>{const q=await db.from(s[1]).select(s[2],{count:"exact"}).limit(5);return {name:s[0],count:q.count,rows:q.data||[],error:q.error}}));
 document.getElementById("admin-status").textContent="Operational overview · "+vals.filter(v=>!v.error).length+" of "+vals.length+" data sources available";
 document.getElementById("admin-grid").innerHTML=vals.map(v=>'<article class="portal-card"><h3>'+v.name+'</h3><div class="admin-count">'+(v.error?"—":v.count??v.rows.length)+'</div><p>'+(v.error?esc(v.error.message):"Records in the existing database")+'</p><small>'+v.rows.slice(0,3).map(x=>esc(x.title||x.name||x.account_label||x.group_title||x.job_type||x.display_name||x.id)).join(" · ")+'</small></article>').join("");
 const rq=await db.from("module_requests").select("module_code,module_name,qualification,status,created_at").order("created_at",{ascending:false}).limit(20);document.getElementById("admin-requests").innerHTML=rq.error?esc(rq.error.message):(rq.data||[]).map(r=>'<div class="portal-row"><div><strong>'+esc(r.module_code)+' — '+esc(r.module_name)+'</strong><small>'+esc(r.qualification||"")+' · '+new Date(r.created_at).toLocaleDateString()+'</small></div><span class="status-pill">'+esc(r.status)+'</span></div>').join("")||"No requests.";return;
 }
});

document.addEventListener("DOMContentLoaded",async function(){
  var db=window.scholentraDb;var grid=document.getElementById("module-grid");var status=document.getElementById("catalogue-status");var search=document.getElementById("module-search");var collegeFilter=document.getElementById("college-filter");var qualificationFilter=document.getElementById("qualification-filter");var modules=[],qualifications=[],colleges=[];
  function escapeText(value){return String(value==null?"":value).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
  function showStatus(text){status.textContent=text;}
  if(!db){showStatus("The catalogue service could not load. Refresh and try again.");return;}
  var session=await db.auth.getSession();if(!session.data.session){location.href="account.html?next=modules";return;}
  showStatus("Loading the published module catalogue…");
  var results=await Promise.all([
    db.from("colleges").select("id,name").order("name"),
    db.from("qualifications").select("id,title,qualification_code,qualification_level,college_id").eq("published",true).order("title").limit(1000),
    db.from("modules").select("id,title,code,description,qualification_id,credits,semester,academic_year").eq("published",true).order("code").limit(1000),
    db.from("documents").select("id,module_id").eq("published",true).limit(1000)
  ]);
  var failed=results.find(function(r){return r.error;});if(failed){showStatus("The catalogue could not be loaded: "+failed.error.message);return;}
  colleges=results[0].data||[];qualifications=results[1].data||[];modules=results[2].data||[];var docs=results[3].data||[];
  var collegeById={};colleges.forEach(function(c){collegeById[c.id]=c.name;});
  var qualificationById={};qualifications.forEach(function(q){qualificationById[q.id]=q;});
  var docCount={};docs.forEach(function(d){docCount[d.module_id]=(docCount[d.module_id]||0)+1;});
  colleges.forEach(function(c){var o=document.createElement("option");o.value=c.id;o.textContent=c.name;collegeFilter.appendChild(o);});
  function fillQualifications(){var selected=qualificationFilter.value;qualificationFilter.innerHTML='<option value="">All qualifications</option>';qualifications.filter(function(q){return !collegeFilter.value||q.college_id===collegeFilter.value;}).forEach(function(q){var o=document.createElement("option");o.value=q.id;o.textContent=q.title+" ("+q.qualification_code+")";qualificationFilter.appendChild(o);});if(Array.from(qualificationFilter.options).some(function(o){return o.value===selected;}))qualificationFilter.value=selected;}
  function render(){var term=search.value.trim().toLowerCase();var filtered=modules.filter(function(m){var q=qualificationById[m.qualification_id];if(!q)return false;if(collegeFilter.value&&q.college_id!==collegeFilter.value)return false;if(qualificationFilter.value&&q.id!==qualificationFilter.value)return false;var hay=[m.code,m.title,m.description,q.title,q.qualification_code,collegeById[q.college_id]].join(" ").toLowerCase();return !term||hay.indexOf(term)!==-1;});showStatus(filtered.length+" published module records");if(!filtered.length){grid.innerHTML='<div class="empty-state">No modules match those filters. Try another module code or qualification.</div>';return;}grid.innerHTML=filtered.map(function(m){var q=qualificationById[m.qualification_id];return '<article class="module-card"><span class="module-code">'+escapeText(m.code||"Module")+'</span><h3>'+escapeText(m.title)+'</h3><p>'+escapeText(q.title)+' · '+escapeText(q.qualification_code)+'</p><p>'+escapeText(collegeById[q.college_id]||"College not listed")+'</p><div class="module-footer"><span>'+(m.credits?escapeText(m.credits)+" credits":"Credits not listed")+'</span><span>'+(docCount[m.id]||0)+' published resources</span></div></article>';}).join("");}
  fillQualifications();render();search.addEventListener("input",render);collegeFilter.addEventListener("change",function(){fillQualifications();render();});qualificationFilter.addEventListener("change",render);
  document.getElementById("catalogue-signout").addEventListener("click",async function(){await db.auth.signOut();location.href="index.html";});
});
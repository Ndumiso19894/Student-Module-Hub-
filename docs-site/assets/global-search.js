document.addEventListener("DOMContentLoaded",function(){
  var endpoint="https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-materials";
  var apiKey="sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E";
  var db=window.scholentraDb,overlay=document.getElementById("global-search-overlay");
  if(!overlay)return;
  var form=document.getElementById("global-search-form"),status=document.getElementById("global-search-status"),results=document.getElementById("global-search-results"),preview=document.getElementById("global-search-preview"),frame=document.getElementById("global-search-frame"),previewTitle=document.getElementById("global-search-preview-title"),previewUrl=null,activeController=null;
  function esc(v){return String(v==null?"":v).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];});}
  function size(v){var n=Number(v||0);if(!n)return "Size unavailable";var u=["B","KB","MB","GB"],i=0;while(n>=1024&&i<3){n/=1024;i++;}return n.toFixed(i?1:0)+" "+u[i];}
  function providerName(p){return p==="google_drive"?"Google Drive":String(p||"storage").toUpperCase();}
  function open(){overlay.classList.add("open");overlay.setAttribute("aria-hidden","false");document.body.style.overflow="hidden";setTimeout(function(){var f=document.getElementById("search-module-code");if(f)f.focus();},80);}
  function close(){overlay.classList.remove("open");overlay.setAttribute("aria-hidden","true");document.body.style.overflow="";if(activeController)activeController.abort();}
  document.querySelectorAll("[data-open-global-search]").forEach(function(b){b.addEventListener("click",open);});
  overlay.querySelectorAll("[data-close-search]").forEach(function(b){b.addEventListener("click",close);});
  document.addEventListener("keydown",function(e){if(e.key==="Escape"){close();closePreview();}if((e.key==="/"||((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==="k"))&&!e.altKey&&!e.shiftKey&&!/^(INPUT|TEXTAREA|SELECT)$/.test(document.activeElement&&document.activeElement.tagName||"")){e.preventDefault();open();}});
  overlay.addEventListener("click",function(e){if(e.target===overlay)close();});
  if(new URLSearchParams(location.search).get("openSearch")==="1")open();
  function closePreview(){preview.classList.remove("open");frame.removeAttribute("src");if(previewUrl)URL.revokeObjectURL(previewUrl);previewUrl=null;}
  document.getElementById("global-search-preview-close").addEventListener("click",closePreview);
  async function sessionOrSignIn(){if(!db){status.textContent="The sign-in service is unavailable. Refresh and try again.";return null;}var s=await db.auth.getSession();var session=s.data&&s.data.session;if(!session){location.href="account.html?next=search";return null;}return session;}
  async function call(action,payload,session,signal){var response=await fetch(endpoint,{method:"POST",signal:signal,headers:{Authorization:"Bearer "+session.access_token,apikey:apiKey,"Content-Type":"application/json"},body:JSON.stringify(Object.assign({action:action},payload||{}))});var data=await response.json().catch(function(){return {};});if(!response.ok)throw new Error(data.error||"The study library could not complete this request (HTTP "+response.status+").");return data;}
  async function previewFile(item,session,button){button.disabled=true;button.textContent="Loading…";try{var url=endpoint+"?action=preview_pdf&file_id="+encodeURIComponent(item.id)+"&folder_id="+encodeURIComponent(item.folder_id);var response=await fetch(url,{headers:{Authorization:"Bearer "+session.access_token,apikey:apiKey}});if(!response.ok){var e=await response.json().catch(function(){return {};});throw new Error(e.error||"Preview unavailable.");}var blob=await response.blob();if(previewUrl)URL.revokeObjectURL(previewUrl);previewUrl=URL.createObjectURL(blob);frame.src=previewUrl;previewTitle.textContent=item.name;preview.classList.add("open");}catch(e){status.textContent=e.message;}finally{button.disabled=false;button.textContent="Preview";}}
  async function downloadFile(item,session,button){button.disabled=true;button.textContent="Preparing…";try{var response=await fetch(endpoint,{method:"POST",headers:{Authorization:"Bearer "+session.access_token,apikey:apiKey,"Content-Type":"application/json"},body:JSON.stringify({action:"download_drive_pdf",file_id:item.id,folder_id:item.folder_id})});if(!response.ok){var e=await response.json().catch(function(){return {};});throw new Error(e.error||"Download unavailable.");}var blob=await response.blob(),url=URL.createObjectURL(blob),a=document.createElement("a");a.href=url;a.download=item.name||"study-material.pdf";document.body.appendChild(a);a.click();a.remove();setTimeout(function(){URL.revokeObjectURL(url);},30000);button.textContent="Started";}catch(e){status.textContent=e.message;button.textContent="Download";button.disabled=false;}}
  function encodeItem(item){return btoa(unescape(encodeURIComponent(JSON.stringify(item))));}
  function decodeItem(value){return JSON.parse(decodeURIComponent(escape(atob(value))));}
  function render(data,session){var html="";(data.modules||[]).forEach(function(m){html+='<article class="search-result module-hit"><div class="search-result-main"><span class="search-result-title">'+esc(m.display_name||m.name)+'</span><span class="search-result-meta">Module folder · '+esc(providerName(m.provider))+' · '+(m.pdf_count||0)+' PDF'+(m.pdf_count===1?'':'s')+'</span></div><div class="search-result-actions"><button type="button" data-module="'+esc(m.name)+'">Search this module</button></div></article>';});
    (data.results||[]).forEach(function(f){var encoded=encodeItem(f);html+='<article class="search-result"><div class="search-result-main"><span class="search-result-title">'+esc(f.name)+'</span><span class="search-result-meta">'+esc(f.module_name)+' · '+esc(f.category||classifyDocument(f.name))+' · '+esc(providerName(f.provider))+' · '+esc(size(f.size))+(f.modifiedTime?' · '+esc(new Date(f.modifiedTime).toLocaleDateString()):'')+'</span></div><div class="search-result-actions"><button type="button" data-preview-item="'+encoded+'">Preview</button><button class="primary" type="button" data-download-item="'+encoded+'">Download</button></div></article>';});
    results.innerHTML=html||'<div class="search-empty">No matching module folders or PDF documents were found. Try a shorter search term or choose another storage source.</div>';
    results.querySelectorAll("[data-module]").forEach(function(b){b.addEventListener("click",function(){document.getElementById("search-module-code").value=b.dataset.module;document.getElementById("search-module-name").value="";document.getElementById("search-document-title").value="";form.requestSubmit();});});
    results.querySelectorAll("[data-preview-item],[data-download-item]").forEach(function(b){b.addEventListener("click",function(){var item=decodeItem(b.dataset.previewItem||b.dataset.downloadItem);if(b.hasAttribute("data-preview-item"))previewFile(item,session,b);else downloadFile(item,session,b);});});
  }
  function norm(value){return String(value||"").trim().toLocaleLowerCase();}
  function classifyDocument(name){var value=String(name||"").toLocaleLowerCase().replace(/[_-]+/g," ");if(/study\s*guide/.test(value))return "Study Guide";if(/tutorial\s*letter/.test(value))return "Tutorial Letter";if(/memorandum|\bmemo\b/.test(value))return "Memorandum";if(/assignment|\bassmt\b/.test(value))return "Assignment";if(/examination|\bexam\b|question\s*paper|past\s*paper|\beqp\b/.test(value))return "Examination";if(/textbook|prescribed\s*book/.test(value))return "Textbook";return "Other";}
  function matchesProvider(folder,selected){return selected==="all"||folder.provider===selected;}
  function folderMatches(folder,query,catalogueCodes){var text=norm(folder.name),direct=(!query.code||text.indexOf(query.code)>=0)&&(!query.name||text.indexOf(query.name)>=0);if(direct)return true;if((query.code||query.name)&&catalogueCodes.length)return catalogueCodes.some(function(code){return code&&text.indexOf(code)>=0;});return false;}
  async function scanModule(root,query,session,signal,budget){
    var queue=[{id:root.id,name:root.name,depth:0}],visited=new Set(),found=[],checks=0;
    while(queue.length&&found.length<200&&budget.left>0){var current=queue.shift();if(!current||visited.has(current.id))continue;visited.add(current.id);budget.left--;checks++;
      var data=await call("folder_documents",{folder_id:current.id},session,signal);
      (data.files||[]).forEach(function(file){if(file.mimeType==="application/pdf"||/\.pdf$/i.test(file.name||"")){var category=classifyDocument(file.name);if((!query.title||norm(file.name).indexOf(query.title)>=0)&&(!query.type||category===query.type)){found.push({id:file.id,name:file.name,category:category,module_name:root.display_name||root.name,module_id:root.id,folder_id:current.id,provider:root.provider,size:file.size,modifiedTime:file.modifiedTime||""});}}});
      if(current.depth<7)(data.folders||[]).forEach(function(child){if(!visited.has(child.id))queue.push({id:child.id,name:child.name,depth:current.depth+1});});
    }
    return {files:found,foldersChecked:checks,limited:queue.length>0&&budget.left<=0};
  }
  var websitePages=["index.html","guide.html","student-services.html","catalogue.html","modules.html","materials.html","downloads.html","videos.html","reviews.html","module-requests.html","student-assistant.html","privacy-policy.html","terms-of-service.html"];
  var websiteIndexPromise=null;
  async function websiteIndex(){
    if(websiteIndexPromise)return websiteIndexPromise;
    websiteIndexPromise=Promise.all(websitePages.map(async function(path){
      try{var response=await fetch(path,{credentials:"same-origin"});if(!response.ok)return null;var html=await response.text(),doc=new DOMParser().parseFromString(html,"text/html"),main=doc.querySelector("main")||doc.body;
        main.querySelectorAll("script,style,noscript,svg,button,input,select,textarea").forEach(function(n){n.remove();});
        var title=(doc.querySelector("h1")||doc.querySelector("title"));title=title?(title.textContent||"").trim():path;
        var description=doc.querySelector('meta[name="description"]');description=description?description.content:"";
        var textContent=(main.innerText||main.textContent||"").replace(/\\s+/g," ").trim();
        return {path:path,title:title,description:description,text:textContent};
      }catch(error){return null;}
    })).then(function(items){return items.filter(Boolean);});
    return websiteIndexPromise;
  }
  function searchWebsite(query){
    var terms=norm(query).split(/\\s+/).filter(function(t){return t.length>1;});
    return websiteIndex().then(function(pages){
      return pages.map(function(page){
        var hay=norm(page.title+" "+page.description+" "+page.text),score=0;
        terms.forEach(function(term){if(norm(page.title).indexOf(term)>=0)score+=8;if(norm(page.description).indexOf(term)>=0)score+=4;if(hay.indexOf(term)>=0)score+=2;});
        if(terms.length>1&&hay.indexOf(norm(query))>=0)score+=10;
        if(!score)return null;
        var at=-1;for(var i=0;i<terms.length;i++){at=norm(page.text).indexOf(terms[i]);if(at>=0)break;}
        var source=page.text,snippet=at>=0?source.slice(Math.max(0,at-100),Math.min(source.length,at+220)):page.description||source.slice(0,220);
        return {page:page,score:score,snippet:snippet};
      }).filter(Boolean).sort(function(a,b){return b.score-a.score||a.page.title.localeCompare(b.page.title);}).slice(0,30);
    });
  }
  function renderWebsiteHits(hits){
    if(!hits.length)return '<section class="website-search-section"><h3>Website pages</h3><div class="search-empty">No matching website pages were found. Try different words.</div></section>';
    return '<section class="website-search-section"><h3>Website pages and student guides <span>('+hits.length+')</span></h3>'+hits.map(function(hit){return '<a class="search-result website-hit" href="'+esc(hit.page.path)+'"><div class="search-result-main"><span class="search-result-title">'+esc(hit.page.title)+'</span><span class="search-result-meta">'+esc(hit.page.path.replace(".html","").replace(/-/g," "))+'</span><span class="website-hit-snippet">'+esc(hit.snippet)+(hit.snippet.length>=220?"…":"")+'</span></div><span class="website-hit-open">Open page →</span></a>';}).join("")+'</section>';
  }
  form.addEventListener("submit",async function(e){e.preventDefault();if(activeController)activeController.abort();
    var query={code:norm(document.getElementById("search-module-code").value),name:norm(document.getElementById("search-module-name").value),title:norm(document.getElementById("search-document-title").value),type:document.getElementById("search-document-type").value,provider:document.getElementById("search-provider").value,sort:document.getElementById("search-sort").value};
    var siteQuery=norm(document.getElementById("search-site-query").value),websiteHtml="";
    if(siteQuery){
      if(siteQuery.length<2){status.textContent="Enter at least two characters to search the website.";return;}
      status.textContent="Searching Scholentra pages and student guides…";
      var websiteHits=await searchWebsite(siteQuery);websiteHtml=renderWebsiteHits(websiteHits);
      if(!query.code&&!query.name&&!query.title){results.innerHTML=websiteHtml;status.textContent=websiteHits.length+" matching website page"+(websiteHits.length===1?"":"s")+" found.";return;}
    }
    if(!query.code&&!query.name&&!query.title){status.textContent="Search Scholentra pages or filter study PDFs by module, title and document type.";return;}
    if((query.code+query.name+query.title).replace(/\\s/g,"").length<2){status.textContent="Enter at least two characters to search.";return;}
    var session=await sessionOrSignIn();if(!session){if(websiteHtml){results.innerHTML=websiteHtml;status.textContent="Website results are available without signing in. Sign in to search connected study materials.";}return;}
    activeController=new AbortController();var signal=activeController.signal;var submit=form.querySelector('button[type="submit"]');submit.disabled=true;submit.textContent="Searching…";results.innerHTML="";
    try{
      status.textContent="Connecting to your signed-in study libraries…";
      var moduleLookup=query.code||query.name?db.from("modules").select("code,title").limit(3000):Promise.resolve({data:[],error:null});
      moduleLookup=Promise.resolve(moduleLookup).catch(function(){return {data:[],error:true};});
      var catalogueResult=await Promise.all([call("modules",{},session,signal),moduleLookup]);
      var catalogue=catalogueResult[0],moduleRows=Array.isArray(catalogueResult[1].data)?catalogueResult[1].data:[];
      var catalogueCodes=moduleRows.filter(function(m){var code=norm(m.code),title=norm(m.title);return code&&(!query.code||code.indexOf(query.code)>=0)&&(!query.name||title.indexOf(query.name)>=0);}).map(function(m){return norm(m.code);});
      var titleForFolder=function(folder){var match=moduleRows.find(function(m){return m.code&&norm(folder.name).indexOf(norm(m.code))>=0;});return match&&match.title?String(match.title):folder.name;};
      var all=(catalogue.folders||[]).filter(function(f){return matchesProvider(f,query.provider)&&folderMatches(f,query,catalogueCodes);});
      if(!all.length){status.textContent="No module folders match those filters in the selected connected storage.";return;}
      var files=[],matchingModules=[],cursor=0,done=0,folderBudget={left:2400},truncated=false,failures=0;
      status.textContent="Searching actual PDF files across "+all.length+" matching module folder"+(all.length===1?"…":"s…");
      async function worker(){while(true){if(signal.aborted)return;var i=cursor++;if(i>=all.length||files.length>=200)return;var root=Object.assign({},all[i],{display_name:titleForFolder(all[i])});try{var scan=await scanModule(root,query,session,signal,folderBudget);done++;files.push.apply(files,scan.files);if(scan.files.length)matchingModules.push({id:root.id,name:root.name,display_name:root.display_name,provider:root.provider,pdf_count:scan.files.length});if(scan.limited)truncated=true;}catch(error){if(error.name==="AbortError")return;failures++;done++;}if(done%3===0||done===all.length)status.textContent="Searching connected storage… checked "+done+" of "+all.length+" module folders; "+files.length+" PDFs match so far.";}}
      await Promise.all(Array.from({length:Math.min(6,all.length)},worker));
      if(signal.aborted)return;
      if(done<all.length||files.length>=200)truncated=true;
      var unique=new Map();files.forEach(function(f){var key=f.provider+":"+f.id;if(!unique.has(key))unique.set(key,f);});files=Array.from(unique.values());
      function score(f){var s=0,t=norm(f.name),m=norm(f.module_name);if(query.code&&m.indexOf(query.code)>=0)s+=12;if(query.name&&m.indexOf(query.name)>=0)s+=8;if(query.title&&t.indexOf(query.title)>=0)s+=10;return s;}
      if(query.sort==="name")files.sort(function(a,b){return a.name.localeCompare(b.name);});else if(query.sort==="newest")files.sort(function(a,b){return String(b.modifiedTime||"").localeCompare(String(a.modifiedTime||""))||a.name.localeCompare(b.name);});else files.sort(function(a,b){return score(b)-score(a)||a.name.localeCompare(b.name);});
      files=files.slice(0,200);matchingModules.sort(function(a,b){return a.name.localeCompare(b.name);});render({modules:matchingModules,results:files},session);if(websiteHtml)results.insertAdjacentHTML("afterbegin",websiteHtml);
      var total=files.length+matchingModules.length;status.textContent=total+" matching result"+(total===1?"":"s")+" found in "+done+" of "+all.length+" module folders"+(truncated?" · search reached its safe scan limit":"")+(failures?" · "+failures+" folder request"+(failures===1?"":"s")+" could not be checked":"")+".";
    }catch(error){if(error.name==="AbortError")return;status.textContent=error.message;results.innerHTML='<div class="search-empty">Search could not be completed. Please try again.</div>';}finally{submit.disabled=false;submit.textContent="Search study materials";activeController=null;}
  });
  document.getElementById("search-clear").addEventListener("click",function(){if(activeController){activeController.abort();activeController=null;}form.reset();results.innerHTML="";status.textContent="Enter a module code, module name or document title, then optionally filter by document type.";});
});

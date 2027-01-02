(function(){
  if(!document.getElementById("global-search-overlay")){
    var searchShell='<div class="search-overlay" id="global-search-overlay" aria-hidden="true"><section class="search-dialog" role="dialog" aria-modal="true" aria-labelledby="global-search-title"><div class="search-dialog-head"><div><span class="kicker">Search your study library</span><h2 id="global-search-title">Find modules and study materials</h2><p>Search module codes, module names and available study documents.</p></div><button class="search-close" type="button" data-close-search aria-label="Close search">×</button></div><form class="search-form" id="global-search-form"><div class="search-fields"><div class="search-field search-field-wide"><label for="search-study-query">Module or study material</label><input id="search-study-query" type="search" placeholder="e.g. FAC1501, Financial Accounting, Study Guide…" autocomplete="off"></div><div class="search-field"><label for="search-document-type">Document type</label><select id="search-document-type"><option value="">All study materials</option><option value="Study Guide">Study Guide</option><option value="Tutorial Letter">Tutorial Letter</option><option value="Assignment">Assignment</option><option value="Examination">Examination paper</option><option value="Memorandum">Memorandum</option><option value="Textbook">Textbook</option><option value="Other">Other PDFs</option></select></div><div class="search-field"><label for="search-sort">Sort results</label><select id="search-sort"><option value="relevance">Most relevant</option><option value="newest">Newest first</option><option value="name">Document name A–Z</option></select></div></div><div class="search-form-actions"><span class="search-hint">Search modules and study PDFs. Sign in only to download full documents.</span><div class="form-actions"><button class="button dark-button" type="submit">Search</button><button class="button secondary small" type="button" id="search-clear">Clear</button></div></div></form><div class="search-results-wrap"><p class="search-status" id="global-search-status" role="status">Search modules and study materials only.</p><div class="search-results" id="global-search-results"></div></div></section></div>';
    document.body.insertAdjacentHTML("beforeend",searchShell);
  }
})();
document.addEventListener("DOMContentLoaded",function(){
  if(!document.querySelector('script[src*="global-search.js"]')){var searchScript=document.createElement("script");searchScript.src="/assets/global-search.js?v=9";searchScript.async=true;document.head.appendChild(searchScript);}
  var mf=document.createElement("link");mf.rel="manifest";mf.href="manifest.webmanifest";document.head.appendChild(mf);
  var pwaScript=document.createElement("script");pwaScript.src="/assets/pwa-install.js?v=2";pwaScript.defer=true;document.head.appendChild(pwaScript);
  if(!document.getElementById("scholentra-pwa-install-style")){var pwaStyle=document.createElement("style");pwaStyle.id="scholentra-pwa-install-style";pwaStyle.textContent="\n/* Scholentra install guidance */\n.sch o l en tra-install-panel{}\n#scholentra-install-help{position:fixed;inset:0;z-index:9999;display:grid;place-items:center;padding:22px}\n.sch o l en tra-install-panel{}\n.sch o l en tra-install-backdrop{}\n.sch o l en tra-install-close{}\n#scholentra-install-help .scholentra-install-backdrop{position:absolute;inset:0;background:rgba(7,18,33,.68);backdrop-filter:blur(4px)}\n#scholentra-install-help .scholentra-install-panel{position:relative;width:min(460px,100%);padding:30px;border-radius:20px;background:#fff;color:#202c3c;box-shadow:0 24px 80px rgba(0,0,0,.25)}\n#scholentra-install-help h2{margin:10px 36px 12px 0;color:#14263d;font:600 1.8rem/1.15 var(--serif,Georgia,serif)}\n#scholentra-install-help p{color:#657184}\n#scholentra-install-help ol{padding-left:22px;line-height:1.8}\n#scholentra-install-help li{padding:3px 0}\n#scholentra-install-help .scholentra-install-close{position:absolute;right:16px;top:12px;border:0;background:transparent;font-size:28px;cursor:pointer}\n#scholentra-install-help .scholentra-install-note{margin:18px 0 0;padding-top:14px;border-top:1px solid #e8ebef;font-size:.88rem}\n";document.head.appendChild(pwaStyle);}
  if("serviceWorker" in navigator){navigator.serviceWorker.register("sw.js").catch(function(error){console.warn("Scholentra offline support could not start.",error);});}
  var page=(location.pathname.split("/").pop()||"index.html").toLowerCase();
  var home=page===""||page==="index.html";
  if(home&&!document.getElementById("scholentra-floating-contact")){
    var contact=document.createElement("div");contact.id="scholentra-floating-contact";contact.className="scholentra-floating-contact";
    contact.innerHTML='<section class="scholentra-contact-panel" id="scholentra-contact-panel" hidden aria-label="Contact Scholentra"><div class="scholentra-contact-panel-head"><strong>Contact Scholentra</strong><button type="button" data-contact-close aria-label="Close contact options">×</button></div><p>Choose how you would like to get in touch.</p><a href="https://wa.me/27738222664" target="_blank" rel="noopener noreferrer"><span class="scholentra-contact-icon">W</span><span><strong>WhatsApp</strong><small>Chat with student support</small></span><b aria-hidden="true">↗</b></a><a href="mailto:info@scholentra.co.za"><span class="scholentra-contact-icon">✉</span><span><strong>Email</strong><small>info@scholentra.co.za</small></span><b aria-hidden="true">↗</b></a><a href="https://t.me/ndumisomsani" target="_blank" rel="noopener noreferrer"><span class="scholentra-contact-icon">➤</span><span><strong>Telegram</strong><small>Message Scholentra support</small></span><b aria-hidden="true">↗</b></a></section><button class="scholentra-contact-trigger" type="button" aria-expanded="false" aria-controls="scholentra-contact-panel"><span aria-hidden="true">✉</span><span>Contact</span></button>';
    document.body.appendChild(contact);
    var trigger=contact.querySelector(".scholentra-contact-trigger"),panel=contact.querySelector(".scholentra-contact-panel");
    trigger.addEventListener("click",function(){var opening=panel.hidden;panel.hidden=!opening;trigger.setAttribute("aria-expanded",opening?"true":"false");});
    contact.querySelector("[data-contact-close]").addEventListener("click",function(){panel.hidden=true;trigger.setAttribute("aria-expanded","false");trigger.focus();});
    document.addEventListener("keydown",function(e){if(e.key==="Escape"&&!panel.hidden){panel.hidden=true;trigger.setAttribute("aria-expanded","false");}});
    document.addEventListener("click",function(e){if(!contact.contains(e.target)&&!panel.hidden){panel.hidden=true;trigger.setAttribute("aria-expanded","false");}});
  }
  // Apply the shared interior design to every page except the intentionally preserved homepage.
  if(!home&&!document.querySelector('link[data-interior-redesign]')){
    var interiorStyle=document.createElement("link");
    interiorStyle.rel="stylesheet";
    interiorStyle.href="assets/interior-redesign.css?v=1";
    interiorStyle.setAttribute("data-interior-redesign","");
    document.head.appendChild(interiorStyle);
  }
  var nav=document.querySelector(".nav-links");
  var toggle=document.querySelector(".menu-toggle");
  if(nav){
    var links=[
      {href:home?"#top":"index.html",label:"Home",active:home},
      {href:"modules.html",label:"Study modules",active:page==="modules.html"||page==="materials.html"},
      {href:"catalogue.html",label:"UNISA catalogue",active:page==="catalogue.html"},
      {href:"guide.html",label:"Student guide",active:page==="guide.html"},
      {href:"student-assistant.html",label:"Student assistant",active:page==="student-assistant.html"},
      {href:"study-planner.html",label:"Study planner",active:page==="study-planner.html"},
      {href:"academic-progress.html",label:"Academic progress",active:page==="academic-progress.html"},
      {href:"revision-centre.html",label:"Revision centre",active:page==="revision-centre.html"},
      {href:"study-space.html",label:"My Study Space",active:page==="study-space.html"},
      {href:"community.html",label:"Community",active:page==="community.html"},
      {href:"student-services.html",label:"Student services",active:page==="student-services.html"},
      {href:"assignment-support.html",label:"Assignment support",active:page==="assignment-support.html"},
      {href:"videos.html",label:"Study videos",active:page==="videos.html"},
      {href:home?"#about":"index.html#about",label:"About",active:false}
    ];
    nav.innerHTML=links.map(function(item){return '<a href="'+item.href+'"'+(item.active?' aria-current="page"':'')+'>'+item.label+'</a>';}).join("");
  }
  if(toggle&&nav){toggle.addEventListener("click",function(){var open=nav.classList.toggle("open");toggle.setAttribute("aria-expanded",open?"true":"false");});}
  document.querySelectorAll("[data-year]").forEach(function(node){node.textContent=new Date().getFullYear();});
  document.querySelectorAll("img").forEach(function(img){img.decoding="async";if(!img.closest(".hero,.hero-section,.home-hero,[data-eager-image]")&&!img.hasAttribute("loading"))img.loading="lazy";});
  if(home&&!document.querySelector("[data-scholentra-structured-data]")){var schema=document.createElement("script");schema.type="application/ld+json";schema.setAttribute("data-scholentra-structured-data","");schema.textContent=JSON.stringify({"@context":"https://schema.org","@type":"WebSite","name":"Scholentra","url":"https://scholentra.co.za/","description":"Independent study materials and practical student guidance platform."});document.head.appendChild(schema);}

  var overlay=document.getElementById("global-search-overlay");
  var headerActions=document.querySelector(".header-actions");
  if(overlay&&headerActions&&!headerActions.querySelector("[data-open-global-search]")){
    var searchButton=document.createElement("button");
    searchButton.type="button";searchButton.className="search-nav";searchButton.setAttribute("data-open-global-search","");
    searchButton.setAttribute("aria-label","Search study materials");searchButton.innerHTML='<span aria-hidden="true">⌕</span> Search';
    headerActions.insertBefore(searchButton,headerActions.firstChild);
  }
  if(overlay&&!home&&!document.querySelector(".global-search-launch")){
    var floating=document.createElement("button");floating.type="button";floating.className="global-search-launch";
    floating.setAttribute("data-open-global-search","");floating.setAttribute("aria-label","Search study materials");
    floating.innerHTML='<span class="search-glyph" aria-hidden="true">⌕</span><span>Search study materials</span><kbd>/</kbd>';
    document.body.appendChild(floating);
  }

  // Shared, session-aware header for all pages using the existing Supabase client.
  var db=window.scholentraDb;
  if(!headerActions)return;
  var oldAccount=headerActions.querySelector(".nav-cta, .button[href*='account.html']");
  if(oldAccount)oldAccount.remove();
  var oldServiceSignout=document.getElementById("services-signout");
  if(oldServiceSignout)oldServiceSignout.remove();
  var authControl=document.createElement("div");
  authControl.className="header-auth-control";
  authControl.innerHTML='<a class="nav-cta header-signin" href="account.html">Sign in</a>';
  headerActions.appendChild(authControl);

  function safeName(user){
    var meta=user&&user.user_metadata||{};
    var name=meta.display_name||meta.full_name||meta.name||"";
    if(name.trim())return name.trim().split(/\s+/)[0];
    var email=user&&user.email||"";
    return email?email.split("@")[0]:"My account";
  }
  function renderAuth(session){
    if(!session||!session.user){
      authControl.innerHTML='<a class="nav-cta header-signin" href="account.html">Sign in</a>';
      return;
    }
    var name=safeName(session.user);
    authControl.innerHTML='<div class="profile-menu"><button class="profile-trigger" type="button" aria-label="Open account menu" aria-expanded="false" aria-haspopup="true"><span class="profile-avatar" aria-hidden="true"></span><span class="profile-name"></span><span class="profile-chevron" aria-hidden="true">⌄</span></button><div class="profile-dropdown" hidden><div class="profile-dropdown-heading"><strong class="profile-full-name"></strong><small></small></div><a href="dashboard.html">Student dashboard</a><a href="account.html">My account</a><button type="button" class="profile-signout">Sign out</button></div></div>';
    var avatarUrl=session.user.user_metadata&&(session.user.user_metadata.avatar_url||session.user.user_metadata.picture||session.user.user_metadata.photo_url);
    if(avatarUrl){var avatarImage=document.createElement("img");avatarImage.src=avatarUrl;avatarImage.alt="";avatarImage.referrerPolicy="no-referrer";authControl.querySelector(".profile-avatar").appendChild(avatarImage);}
    authControl.querySelector(".profile-name").textContent=name;
    authControl.querySelector(".profile-full-name").textContent=session.user.user_metadata&&(session.user.user_metadata.display_name||session.user.user_metadata.full_name)||session.user.email||"Signed in";
    authControl.querySelector(".profile-dropdown-heading small").textContent=session.user.email||"";
    if(db&&db.from){db.from("profiles").select("display_name,role").eq("id",session.user.id).maybeSingle().then(function(result){if(result.data){if(result.data.display_name){authControl.querySelector(".profile-name").textContent=result.data.display_name.trim().split(/\s+/)[0];authControl.querySelector(".profile-full-name").textContent=result.data.display_name;}if(result.data.role==="admin"&&!authControl.querySelector("[data-admin-link]")){var adminLink=document.createElement("a");adminLink.href="admin.html";adminLink.textContent="Administrator portal";adminLink.setAttribute("data-admin-link","");authControl.querySelector(".profile-dropdown").insertBefore(adminLink,authControl.querySelector(".profile-signout"));}}});}
    var trigger=authControl.querySelector(".profile-trigger"),menu=authControl.querySelector(".profile-dropdown");
    trigger.addEventListener("click",function(){
      var open=menu.hidden;menu.hidden=!open;trigger.setAttribute("aria-expanded",open?"true":"false");
    });
    authControl.querySelector(".profile-signout").addEventListener("click",async function(){
      var button=this;button.disabled=true;button.textContent="Signing out…";
      var studentId=localStorage.getItem("scholentra-last-student-id")||"",adminId=localStorage.getItem("scholentra-last-admin-id")||"";
      if(window.ScholentraStudyCache){if(studentId)await window.ScholentraStudyCache.remove("student-dashboard:"+studentId);if(adminId)await window.ScholentraStudyCache.remove("admin-overview:"+adminId);}
      if(studentId)localStorage.removeItem("scholentra-dashboard-snapshot:"+studentId);
      localStorage.removeItem("scholentra-last-student-id");localStorage.removeItem("scholentra-last-admin-id");
      var result=await db.auth.signOut();
      if(result.error){button.disabled=false;button.textContent="Sign out";return;}
      location.assign("index.html");
    });
  }
  if(db&&db.auth){
    db.auth.getSession().then(function(result){renderAuth(result.data&&result.data.session);});
    db.auth.onAuthStateChange(function(event,session){renderAuth(session);});
  }
  document.addEventListener("click",function(event){
    var menu=authControl.querySelector(".profile-menu");
    if(menu&&!menu.contains(event.target)){
      var dropdown=menu.querySelector(".profile-dropdown"),trigger=menu.querySelector(".profile-trigger");
      if(dropdown&&!dropdown.hidden){dropdown.hidden=true;trigger.setAttribute("aria-expanded","false");}
    }
  });
  document.addEventListener("keydown",function(event){
    if(event.key==="Escape"){
      var dropdown=authControl.querySelector(".profile-dropdown"),trigger=authControl.querySelector(".profile-trigger");
      if(dropdown&&!dropdown.hidden){dropdown.hidden=true;trigger.setAttribute("aria-expanded","false");trigger.focus();}
    }
  });
});
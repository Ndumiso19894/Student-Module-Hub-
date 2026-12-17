(function(){
  // Legal pages use the same shared live-search experience as the landing and account pages.
  if(!document.getElementById("global-search-overlay")){
    var searchShell='<div class="search-overlay" id="global-search-overlay" aria-hidden="true"><section class="search-dialog" role="dialog" aria-modal="true" aria-labelledby="global-search-title"><div class="search-dialog-head"><div><span class="kicker">Search your study library</span><h2 id="global-search-title">Advanced study search</h2><p>Find modules and PDFs across connected Google Drive and MEGA libraries.</p></div><button class="search-close" type="button" data-close-search aria-label="Close search">×</button></div><form class="search-form" id="global-search-form"><div class="search-fields"><div class="search-field"><label for="search-module-code">Module code</label><input id="search-module-code" placeholder="e.g. FAC1501" autocomplete="off"></div><div class="search-field"><label for="search-module-name">Module name or keyword</label><input id="search-module-name" placeholder="e.g. Financial Accounting" autocomplete="off"></div><div class="search-field"><label for="search-document-title">Document title or keyword</label><input id="search-document-title" placeholder="e.g. Study Guide or Tutorial Letter" autocomplete="off"></div><div class="search-field"><label for="search-provider">Storage location</label><select id="search-provider"><option value="all">All connected storage</option><option value="google_drive">Google Drive</option><option value="mega">MEGA</option><option value="mega2">MEGA 2</option><option value="mega3">MEGA 3</option><option value="mega4">MEGA 4</option><option value="mega5">MEGA 5</option></select></div><div class="search-field"><label for="search-sort">Sort results</label><select id="search-sort"><option value="relevance">Most relevant</option><option value="newest">Newest first</option><option value="name">Document name A–Z</option></select></div></div><div class="search-form-actions"><span class="search-hint">Sign in with your existing account to search and access matching PDFs.</span><div class="form-actions"><button class="button dark-button" type="submit">Search study materials</button><button class="button secondary small" type="button" id="search-clear">Clear filters</button></div></div></form><div class="search-results-wrap"><p class="search-status" id="global-search-status" role="status">Enter a module code, module name or document title to search.</p><div class="search-results" id="global-search-results"></div></div></section></div><div class="search-preview" id="global-search-preview"><div class="search-preview-panel"><div class="search-preview-bar"><strong id="global-search-preview-title">PDF preview</strong><button type="button" id="global-search-preview-close">Close preview</button></div><iframe id="global-search-frame" title="Study document preview"></iframe></div></div>';
    document.body.insertAdjacentHTML("beforeend",searchShell);
  }
})();
document.addEventListener("DOMContentLoaded",function(){
  var page=(location.pathname.split("/").pop()||"index.html").toLowerCase();
  var home=page===""||page==="index.html";
  var nav=document.querySelector(".nav-links");
  var toggle=document.querySelector(".menu-toggle");
  if(nav){
    var links=[
      {href:home?"#top":"index.html",label:"Home",active:home},
      {href:"modules.html",label:"Study modules",active:page==="modules.html"||page==="materials.html"},
      {href:"student-services.html",label:"Student services",active:page==="student-services.html"},
      {href:home?"#founder":"index.html#founder",label:"About",active:false}
    ];
    nav.innerHTML=links.map(function(item){return '<a href="'+item.href+'"'+(item.active?' aria-current="page"':'')+'>'+item.label+'</a>';}).join("");
  }
  if(toggle&&nav){toggle.addEventListener("click",function(){var open=nav.classList.toggle("open");toggle.setAttribute("aria-expanded",open?"true":"false");});}
  document.querySelectorAll("[data-year]").forEach(function(node){node.textContent=new Date().getFullYear();});

  var overlay=document.getElementById("global-search-overlay");
  if(overlay){
    var headerActions=document.querySelector(".header-actions");
    if(headerActions&&!headerActions.querySelector("[data-open-global-search]")){
      var searchButton=document.createElement("button");
      searchButton.type="button";searchButton.className="search-nav";searchButton.setAttribute("data-open-global-search","");
      searchButton.setAttribute("aria-label","Search study materials");searchButton.innerHTML='<span aria-hidden="true">⌕</span> Search';
      headerActions.insertBefore(searchButton,headerActions.firstChild);
    }
    if(!home&&!document.querySelector(".global-search-launch")){
      var floating=document.createElement("button");floating.type="button";floating.className="global-search-launch";
      floating.setAttribute("data-open-global-search","");floating.setAttribute("aria-label","Search study materials");
      floating.innerHTML='<span class="search-glyph" aria-hidden="true">⌕</span><span>Search study materials</span><kbd>/</kbd>';
      document.body.appendChild(floating);
    }
  }
});

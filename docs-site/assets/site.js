document.addEventListener("DOMContentLoaded",function(){
 var page=(location.pathname.split("/").pop()||"index.html").toLowerCase(),nav=document.querySelector(".nav-links"),toggle=document.querySelector(".menu-toggle");
 if(nav){var links=[{href:"index.html",label:"Home",active:page==="index.html"||page===""},
 {href:"modules.html",label:"Study modules",active:page==="modules.html"||page==="materials.html"},
 {href:"student-services.html",label:"Student services",active:page==="student-services.html"}];
 nav.innerHTML=links.map(function(x){return '<a href="'+x.href+'"'+(x.active?' aria-current="page"':'')+'>'+x.label+'</a>';}).join("");}
 if(toggle&&nav)toggle.addEventListener("click",function(){var open=nav.classList.toggle("open");toggle.setAttribute("aria-expanded",open?"true":"false");});
 document.querySelectorAll("[data-year]").forEach(function(n){n.textContent=new Date().getFullYear()});
 document.querySelectorAll("[data-open-global-search]").forEach(function(n){if(n.tagName==="A"){n.href="modules.html";return;}var a=document.createElement("a");a.className=n.className||"button dark-button";a.href="modules.html";a.innerHTML=n.innerHTML;n.replaceWith(a)});
});
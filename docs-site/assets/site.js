document.addEventListener("DOMContentLoaded",function(){
  var toggle=document.querySelector(".menu-toggle");
  var nav=document.querySelector(".nav-links");
  if(toggle&&nav){toggle.addEventListener("click",function(){var open=nav.classList.toggle("open");toggle.setAttribute("aria-expanded",open?"true":"false");});}
  document.querySelectorAll("[data-year]").forEach(function(node){node.textContent=new Date().getFullYear();});
});
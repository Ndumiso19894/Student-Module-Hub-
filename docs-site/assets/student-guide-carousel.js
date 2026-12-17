(function(){
 "use strict";
 function init(root){
  const track=root.querySelector("[data-sg-track]");
  const slides=Array.from(root.querySelectorAll(".sg-slide"));
  const dots=Array.from(root.querySelectorAll("[data-sg-dots] button"));
  const count=root.querySelector("[data-sg-count]");
  const prev=root.querySelector("[data-sg-prev]");
  const next=root.querySelector("[data-sg-next]");
  if(!track||slides.length!==8||dots.length!==slides.length)return;
  const reduce=window.matchMedia&&window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  let active=0,timer=null,scrollFrame=0;
  function paint(index){
   active=(index+slides.length)%slides.length;
   dots.forEach((dot,i)=>dot.setAttribute("aria-pressed",i===active?"true":"false"));
   if(count)count.textContent=String(active+1).padStart(2,"0")+" / "+String(slides.length).padStart(2,"0");
  }
  function go(index){
   const target=(index+slides.length)%slides.length;
   paint(target);
   track.scrollTo({left:slides[target].offsetLeft,behavior:reduce?"auto":"smooth"});
   restart();
  }
  function sync(){
   scrollFrame=0;
   const center=track.scrollLeft+track.clientWidth/2;
   let nearest=0,distance=Infinity;
   slides.forEach((slide,i)=>{const d=Math.abs(slide.offsetLeft+slide.offsetWidth/2-center);if(d<distance){distance=d;nearest=i;}});
   paint(nearest);
  }
  function onScroll(){if(!scrollFrame)scrollFrame=window.requestAnimationFrame(sync);}
  function stop(){if(timer){window.clearInterval(timer);timer=null;}}
  function start(){stop();if(!reduce&&!document.hidden)timer=window.setInterval(()=>go(active+1),7000);}
  function restart(){start();}
  track.addEventListener("scroll",onScroll,{passive:true});
  dots.forEach((dot,i)=>dot.addEventListener("click",()=>go(i)));
  if(prev)prev.addEventListener("click",()=>go(active-1));
  if(next)next.addEventListener("click",()=>go(active+1));
  root.addEventListener("mouseenter",stop);
  root.addEventListener("mouseleave",start);
  root.addEventListener("focusin",stop);
  root.addEventListener("focusout",event=>{if(!root.contains(event.relatedTarget))start();});
  root.addEventListener("touchstart",stop,{passive:true});
  root.addEventListener("touchend",start,{passive:true});
  document.addEventListener("visibilitychange",()=>document.hidden?stop():start());
  window.addEventListener("resize",()=>{track.scrollTo({left:slides[active].offsetLeft,behavior:"auto"});});
  paint(0);
  start();
 }
 function boot(){document.querySelectorAll("[data-sg-carousel]").forEach(init);}
 if(document.readyState==="loading")document.addEventListener("DOMContentLoaded",boot,{once:true});else boot();
})();
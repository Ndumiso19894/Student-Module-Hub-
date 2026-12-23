document.addEventListener("DOMContentLoaded",function(){
 const wordCount=value=>(String(value||"").match(/[\p{L}\p{N}]+/gu)||[]).length;
 const readTime=value=>Math.max(1,Math.ceil(wordCount(value)/220));
 const guide=document.querySelector(".guide-manuscript"),guideMeta=document.querySelector(".guide-meta");
 if(guide&&guideMeta){const meta=document.createElement("span");meta.textContent="Estimated read time: "+readTime(guide.innerText)+" min";guideMeta.appendChild(meta);const verified=document.createElement("span");verified.textContent="Last verified for cycle: pending official-source confirmation";guideMeta.appendChild(verified);}
 document.querySelectorAll(".seo-card").forEach(card=>{const body=card.innerText,meta=document.createElement("small");meta.className="seo-card-meta";meta.textContent="Estimated read time: "+readTime(body)+" min · Last verified for cycle: pending official-source confirmation";card.appendChild(meta);});
 document.querySelectorAll(".site-footer .footer-bottom").forEach(footer=>{if(footer.querySelector(".independence-footer"))return;const notice=document.createElement("span");notice.className="independence-footer";notice.textContent="Scholentra is independent and is not affiliated with or endorsed by UNISA.";footer.appendChild(notice);});
});
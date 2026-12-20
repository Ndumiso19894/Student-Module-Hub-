document.addEventListener("DOMContentLoaded",async()=>{
 const root=document.querySelector("[data-unisa-important-dates]");
 if(!root)return;
 const db=window.scholentraDb;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const today=()=>{const d=new Date();return new Date(d.getFullYear(),d.getMonth(),d.getDate());};
 const daysUntil=value=>{if(!value)return null;const p=String(value).slice(0,10).split("-").map(Number);if(p.length!==3||p.some(Number.isNaN))return null;return Math.ceil((Date.UTC(p[0],p[1]-1,p[2])-Date.UTC(today().getFullYear(),today().getMonth(),today().getDate()))/86400000);};
 const dateLabel=value=>value?new Date(String(value).slice(0,10)+"T12:00:00").toLocaleDateString("en-ZA",{day:"numeric",month:"long",year:"numeric"}):"Not announced";
 const categoryLabel={applications:"Applications",registration:"Registration",examinations:"Examinations",results:"Results",nsfas:"Student funding",academic_calendar:"Academic calendar",other:"Important date"};
 const statusFor=x=>{const open=daysUntil(x.opens_on),close=daysUntil(x.closes_on),todayOpen=open===null?null:open<=0,todayClose=close===null?null:close<=0;
  if(x.status==="cancelled")return {label:"Cancelled",tone:"muted",count:null,verb:""};
  if(x.status==="closed"||(todayClose&&close<0))return {label:"Closed",tone:"muted",count:null,verb:""};
  if(open===null&&close!==null&&close>=0){if(close<=Number(x.closing_alert_days||14))return {label:close===0?"Closes today":"Closing soon",tone:"warning",count:close,verb:"until closing"};return {label:"Open period",tone:"success",count:null,verb:""};}if(todayOpen&&(!todayClose||close>=0)){if(close!==null&&close<=Number(x.closing_alert_days||14))return {label:close===0?"Closes today":"Closing soon",tone:"warning",count:close,verb:"until closing"};return {label:"Open now",tone:"success",count:null,verb:""};}
  if(open!==null&&open>=0&&open<=Number(x.opening_alert_days||14))return {label:open===0?"Opens today":"Opening soon",tone:"info",count:open,verb:"until opening"};
  return {label:"Upcoming",tone:"muted",count:null,verb:""};
 };
 function render(rows){const active=(rows||[]).filter(x=>x.status==="published").map(x=>({...x,view:statusFor(x)})).filter(x=>x.view.label!=="Closed"&&x.view.label!=="Cancelled").sort((a,b)=>a.display_priority-b.display_priority||((daysUntil(a.opens_on)??99999)-(daysUntil(b.opens_on)??99999)));
  if(!active.length){root.innerHTML='<div class="uid-empty">No new UNISA dates have been officially confirmed. We check official UNISA sources daily.</div>';return;}
  root.innerHTML=active.slice(0,6).map(x=>{const v=x.view;const dates=(x.opens_on?'<span>Opens: <strong>'+esc(dateLabel(x.opens_on))+'</strong></span>':"")+(x.closes_on?'<span>Closes: <strong>'+esc(dateLabel(x.closes_on))+'</strong></span>':"");const countdown=v.count===null?"":'<div class="uid-countdown"><strong>'+v.count+'</strong><span>'+(v.count===0?"days":v.count===1?"day":"days")+' '+esc(v.verb)+'</span></div>';return '<article class="uid-card uid-'+v.tone+'"><div class="uid-card-top"><span class="uid-category">'+esc(categoryLabel[x.category]||"Important date")+' · '+esc(x.academic_year)+'</span><span class="uid-status">'+esc(v.label)+'</span></div><h3>'+esc(x.title)+'</h3>'+(x.description?'<p>'+esc(x.description)+'</p>':"")+(countdown?countdown:"")+'<div class="uid-dates">'+dates+'</div><div class="uid-card-foot"><span>'+esc(x.audience||"All students")+'</span><a href="'+esc(x.source_url)+'" target="_blank" rel="noopener noreferrer">Official UNISA source ↗</a></div></article>';}).join("");
 }
 if(!db?.from){root.innerHTML='<div class="uid-empty">UNISA date notices will appear here once available.</div>';return;}
 const result=await db.from("unisa_important_dates").select("id,title,description,category,academic_year,audience,opens_on,closes_on,source_url,source_label,verified_at,opening_alert_days,closing_alert_days,status,display_priority").eq("status","published").order("display_priority").limit(30);
 if(result.error){root.innerHTML='<div class="uid-empty">UNISA date notices are temporarily unavailable. Please check the official UNISA website for current dates.</div>';return;}
 render(result.data||[]);
});

document.addEventListener("DOMContentLoaded",async()=>{
 const root=document.querySelector("[data-unisa-important-dates]");if(!root)return;
 const db=window.scholentraDb;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const today=()=>{const d=new Date();return new Date(d.getFullYear(),d.getMonth(),d.getDate());};
 const daysUntil=value=>{if(!value)return null;const p=String(value).slice(0,10).split("-").map(Number);if(p.length!==3||p.some(Number.isNaN))return null;const d=today();return Math.ceil((Date.UTC(p[0],p[1]-1,p[2])-Date.UTC(d.getFullYear(),d.getMonth(),d.getDate()))/86400000);};
 const category={applications:"Applications",registration:"Registration",examinations:"Examinations",results:"Results",nsfas:"Student funding",academic_calendar:"Academic calendar",other:"UNISA notice"};
 const state=x=>{const o=daysUntil(x.opens_on),c=daysUntil(x.closes_on);
  if(x.status==="cancelled"||x.status==="closed"||(c!==null&&c<0))return null;
  if(o!==null&&o>0&&o<=Number(x.opening_alert_days??14))return {tone:"info",label:o===1?"Opens tomorrow": "Opens in "+o+" days",count:o,verb:"days to opening"};
  if(o!==null&&o>0)return null;
  if(c!==null&&c>=0&&c<=Number(x.closing_alert_days??14))return {tone:"warning",label:c===0?"Closing today":c===1?"Closes tomorrow":"Closing in "+c+" days",count:c,verb:"days to closing"};
  if(o!==null&&o<=0&&(c===null||c>=0))return {tone:"success",label:"Registration open",count:null,verb:""};
  if(o===null&&c!==null&&c>=0)return {tone:"success",label:"Now open",count:null,verb:""};
  return null;
 };
 if(!db?.from){root.innerHTML='<div class="uid-empty">Important UNISA dates will appear here.</div>';return;}
 const result=await db.from("unisa_important_dates").select("id,title,category,academic_year,opens_on,closes_on,opening_alert_days,closing_alert_days,status,display_priority").eq("status","published").order("display_priority").limit(30);
 if(result.error){root.innerHTML='<div class="uid-empty">UNISA date announcements are temporarily unavailable.</div>';return;}
 const items=(result.data||[]).map(x=>({...x,view:state(x)})).filter(x=>x.view).sort((a,b)=>{const rank={warning:0,info:1,success:2};return rank[a.view.tone]-rank[b.view.tone]||a.display_priority-b.display_priority;}).slice(0,8);
 if(!items.length){root.innerHTML='<div class="uid-empty">No upcoming UNISA deadlines at the moment.</div>';return;}
 let index=0,timer=null,paused=window.matchMedia("(prefers-reduced-motion: reduce)").matches;
 root.innerHTML='<div class="uid-stage" aria-live="polite" aria-atomic="true"></div><div class="uid-controls"><div class="uid-dots" aria-label="Choose announcement"></div><button type="button" class="uid-prev" aria-label="Previous announcement">‹</button><button type="button" class="uid-next" aria-label="Next announcement">›</button></div>';
 const stage=root.querySelector(".uid-stage"),dots=root.querySelector(".uid-dots");
 const paint=()=>{const x=items[index],v=x.view;stage.innerHTML='<article class="uid-card uid-'+v.tone+'"><div class="uid-main"><span class="uid-category">'+esc(category[x.category]||"Important date")+' · '+esc(x.academic_year)+'</span><h3>'+esc(x.title)+'</h3><span class="uid-status">'+esc(v.label)+'</span></div>'+(v.count===null?"":'<div class="uid-countdown"><strong>'+v.count+'</strong><span>'+esc(v.verb)+'</span></div>')+(x.closes_on?'<button type="button" class="uid-add-reminder" data-add-reminder="'+esc(x.id)+'">Add deadline to planner</button>':"")+'</article>';[...dots.children].forEach((b,i)=>b.setAttribute("aria-current",String(i===index)));};
 const stop=()=>{if(timer)clearInterval(timer);timer=null;};
 const start=()=>{stop();if(!paused&&items.length>1)timer=setInterval(()=>{index=(index+1)%items.length;paint();},6000);};
 const go=n=>{index=(n+items.length)%items.length;paint();start();};
 items.forEach((_,i)=>{const b=document.createElement("button");b.type="button";b.setAttribute("aria-label","Show announcement "+(i+1));b.addEventListener("click",()=>go(i));dots.append(b);});
 root.querySelector(".uid-prev").addEventListener("click",()=>go(index-1));root.querySelector(".uid-next").addEventListener("click",()=>go(index+1));
 root.addEventListener("click",async event=>{const button=event.target.closest("[data-add-reminder]");if(!button)return;const item=items.find(x=>String(x.id)===button.dataset.addReminder);if(!item||!db?.auth)return;button.disabled=true;const auth=await db.auth.getSession(),session=auth.data?.session;if(!session){location.href="account.html?next=planner";return;}const title="UNISA deadline: "+item.title;const existing=await db.from("study_planner_tasks").select("id").eq("user_id",session.user.id).eq("title",title).eq("due_date",item.closes_on).limit(1);if(existing.data?.length){button.textContent="Already in planner";return;}const saved=await db.from("study_planner_tasks").insert({user_id:session.user.id,title,module_code:"",due_date:item.closes_on,notes:"Added from Scholentra UNISA announcements. Confirm the deadline on the official UNISA website."});if(saved.error){button.disabled=false;button.textContent="Could not add — retry";button.title=saved.error.message;return;}button.textContent="Added to planner";button.setAttribute("aria-label","Deadline added to study planner");});


 let touchStartX=null;root.addEventListener("touchstart",event=>{touchStartX=event.changedTouches?.[0]?.clientX??null;stop();},{passive:true});root.addEventListener("touchend",event=>{if(touchStartX===null)return;const delta=event.changedTouches?.[0]?.clientX-touchStartX;touchStartX=null;if(Math.abs(delta)>45)go(index+(delta<0?1:-1));else start();},{passive:true});
 root.addEventListener("mouseenter",()=>{stop();});root.addEventListener("mouseleave",start);root.addEventListener("focusin",stop);root.addEventListener("focusout",e=>{if(!root.contains(e.relatedTarget))start();});
 document.addEventListener("visibilitychange",()=>document.hidden?stop():start());
 paint();start();
});
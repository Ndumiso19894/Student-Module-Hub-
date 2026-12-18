document.addEventListener("DOMContentLoaded",async()=>{
 const db=window.scholentraDb, list=document.getElementById("paid-service-list"), form=document.getElementById("paid-order-form");
 if(!db||!list||!form)return;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const money=cents=>new Intl.NumberFormat("en-ZA",{style:"currency",currency:"ZAR"}).format(Number(cents)/100);
 const auth=await db.auth.getSession(),session=auth.data?.session;
 const notice=document.getElementById("paid-auth-notice");
 const result=await db.from("scholentra_services").select("id,slug,title,description,price_cents,active,requires_module").eq("active",true).order("display_order").order("title");
 if(result.error){list.textContent="Services are temporarily unavailable. Please try again later.";return;}
 const services=result.data||[],select=document.getElementById("paid-service"),total=document.getElementById("paid-total");
 if(!services.length){list.textContent="No services are currently available for online ordering. Please check again later.";return;}
 list.innerHTML=services.map(s=>'<article class="portal-card paid-service-card"><h3>'+esc(s.title)+'</h3><p>'+esc(s.description)+'</p><strong>'+(s.price_cents==null?"Price coming soon":money(s.price_cents))+'</strong><button class="button dark paid-service-choose" type="button" data-service-id="'+esc(s.id)+'" '+(s.price_cents==null?"disabled":"")+' >'+(s.price_cents==null?"Not yet available":"Select this service")+'</button></article>').join("");
 list.querySelectorAll(".paid-service-choose").forEach(button=>button.addEventListener("click",()=>{
  const chosen=services.find(s=>s.id===button.dataset.serviceId);if(!chosen)return;
  if(chosen.price_cents==null){notice.textContent="This service is not available for online ordering yet.";return;}
  select.value=chosen.id;select.dispatchEvent(new Event("change",{bubbles:true}));
  if(!session){notice.innerHTML='Please <a href="account.html?next=paid-services.html">sign in</a> or create an account to continue with this service.';notice.scrollIntoView({behavior:"smooth",block:"center"});return;}
  form.scrollIntoView({behavior:"smooth",block:"start"});
  document.getElementById("paid-module").focus({preventScroll:true});
 }));
 services.forEach(s=>{const o=new Option(s.title+(s.price_cents==null?" — price coming soon":" — "+money(s.price_cents)),s.id);o.disabled=s.price_cents==null;select.add(o);});
 if(!session){notice.innerHTML='Please <a href="account.html?next=paid-services.html">sign in</a> or create an account before placing an order.';return;}
 notice.textContent="Signed in as "+(session.user.email||"your Scholentra account")+".";
 form.hidden=false;
 const update=()=>{const s=services.find(x=>x.id===select.value);total.textContent=s&&s.price_cents!=null?"Full payment due now: "+money(s.price_cents):"Select a service with a published price to see the full amount.";document.getElementById("paid-module").required=!!s?.requires_module;};
 select.addEventListener("change",update);
 form.addEventListener("submit",async e=>{
  e.preventDefault();const s=services.find(x=>x.id===select.value);
  if(!s||s.price_cents==null){total.textContent="Please select a service with a published price.";return;}
  const button=document.getElementById("paid-submit"),status=document.getElementById("paid-status");
  button.disabled=true;button.textContent="Preparing secure checkout…";status.textContent="";
  try{
   const {data,error}=await db.functions.invoke("create-payfast-checkout",{body:{serviceId:s.id,moduleCode:document.getElementById("paid-module").value,deadline:document.getElementById("paid-deadline").value,instructions:document.getElementById("paid-instructions").value}});
   if(error||!data?.action||!data?.fields)throw new Error(data?.error||error?.message||"Unable to start checkout.");
   const checkout=document.createElement("form");checkout.method="POST";checkout.action=data.action;
   Object.entries(data.fields).forEach(([name,value])=>{const input=document.createElement("input");input.type="hidden";input.name=name;input.value=String(value);checkout.appendChild(input);});
   document.body.appendChild(checkout);checkout.submit();
  }catch(err){status.textContent=err.message||"Checkout could not be started.";button.disabled=false;button.textContent="Continue to secure payment";}
 });
});
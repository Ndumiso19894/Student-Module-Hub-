document.addEventListener("DOMContentLoaded",async()=>{
 const db=window.scholentraDb,root=document.getElementById("portal-content");
 if(!db||!root||!location.pathname.endsWith("admin.html"))return;
 const session=(await db.auth.getSession()).data?.session;if(!session)return;
 const profile=await db.from("profiles").select("role").eq("id",session.user.id).maybeSingle();
 if(profile.error||profile.data?.role!=="admin")return;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const money=c=>new Intl.NumberFormat("en-ZA",{style:"currency",currency:"ZAR"}).format(Number(c)/100);
 const section=document.createElement("section");section.className="portal-section";
 section.innerHTML='<h2>Paid academic-support orders</h2><p>Manage the public service catalogue, set prices and monitor paid orders. An order only becomes paid after the PayFast notification is verified.</p><div class="portal-card"><h3>Add a service</h3><form id="paid-add-service" class="portal-form"><label>Service name<input name="title" maxlength="160" required></label><label>Short description<textarea name="description" maxlength="1000"></textarea></label><label>Price in rand<input name="price" type="number" min="5" step="0.01" placeholder="Leave blank until priced"></label><label><input name="requires_module" type="checkbox"> Requires module code</label><label><input name="active" type="checkbox"> Publish for student checkout</label><button class="button dark" type="submit">Add service</button><p id="paid-add-status" role="status"></p></form></div><h3>Service catalogue and prices</h3><div id="paid-admin-services" class="portal-list">Loading services…</div><h3 style="margin-top:30px">Verified paid orders</h3><div id="paid-admin-orders" class="portal-list">Loading orders…</div><h3 style="margin-top:30px">Unpaid or failed checkout attempts</h3><div id="paid-admin-pending" class="portal-list">Loading payment attempts…</div>';
 root.appendChild(section);
 const serviceRoot=section.querySelector("#paid-admin-services"),orderRoot=section.querySelector("#paid-admin-orders"),pendingRoot=section.querySelector("#paid-admin-pending");
 async function loadServices(){
  const q=await db.from("scholentra_services").select("*").order("display_order").order("title");
  if(q.error){serviceRoot.textContent=q.error.message;return;}
  serviceRoot.innerHTML=(q.data||[]).map(s=>'<form class="portal-row paid-service-edit" data-id="'+s.id+'"><div style="flex:1;min-width:0"><label>Title<input name="title" value="'+esc(s.title)+'" maxlength="160" required></label><label>Description<textarea name="description" maxlength="1000">'+esc(s.description)+'</textarea></label><label>Price (R)<input name="price" type="number" min="5" step="0.01" value="'+(s.price_cents==null?"":(s.price_cents/100).toFixed(2))+'" placeholder="Not priced"></label><label><input name="active" type="checkbox" '+(s.active?"checked":"")+'> Published</label><label><input name="requires_module" type="checkbox" '+(s.requires_module?"checked":"")+'> Module code required</label></div><button class="button secondary small" type="submit">Save</button></form>').join("")||"No services configured.";
  serviceRoot.querySelectorAll("form").forEach(f=>f.addEventListener("submit",async e=>{
   e.preventDefault();const d=new FormData(f),price=String(d.get("price")||"").trim();
   const cents=price===""?null:Math.round(Number(price)*100);
   if(cents!==null&&(!Number.isSafeInteger(cents)||cents<500)){alert("Enter a valid price of at least R5.00.");return;}
   const b=f.querySelector("button");b.disabled=true;
   const r=await db.from("scholentra_services").update({title:String(d.get("title")).trim(),description:String(d.get("description")||"").trim(),price_cents:cents,active:d.has("active")&&cents!==null,requires_module:d.has("requires_module"),updated_at:new Date().toISOString()}).eq("id",f.dataset.id);
   b.disabled=false;b.textContent=r.error?"Retry":"Saved";if(r.error)alert(r.error.message);
  }));
 }
 async function loadPending(){
  const q=await db.from("scholentra_orders").select("payment_reference,customer_email,customer_name,amount_cents,payment_status,created_at").in("payment_status",["pending","failed"]).order("created_at",{ascending:false}).limit(100);
  if(q.error){pendingRoot.textContent=q.error.message;return;}
  pendingRoot.innerHTML=(q.data||[]).map(o=>'<div class="portal-row"><div><strong>'+esc(o.payment_reference)+' · '+esc(o.payment_status)+'</strong><small>'+esc(o.customer_name||"Student")+' · '+esc(o.customer_email)+' · '+money(o.amount_cents)+' · '+new Date(o.created_at).toLocaleString()+'</small></div></div>').join("")||"No unpaid or failed attempts.";
 }
 async function loadOrders(){
  const q=await db.from("scholentra_orders").select("id,payment_reference,customer_id,customer_email,customer_name,service_title_snapshot,amount_cents,payment_status,order_status,module_code,instructions,deadline,created_at").eq("payment_status","complete").order("created_at",{ascending:false}).limit(100);
  if(q.error){orderRoot.textContent=q.error.message;return;}
  const rows=q.data||[];
  orderRoot.innerHTML=rows.map(o=>'<article class="portal-card" data-order="'+o.id+'"><small>'+esc(o.payment_reference)+' · '+new Date(o.created_at).toLocaleString()+'</small><h3>'+esc(o.service_title_snapshot)+'</h3><p>Customer: '+esc(o.customer_name||"Student")+' · '+esc(o.customer_email)+'</p><p><strong>'+money(o.amount_cents)+'</strong> · Payment: '+esc(o.payment_status)+'</p><p>Module: '+esc(o.module_code||"Not specified")+(o.deadline?" · Deadline: "+esc(o.deadline):"")+'</p><p>'+esc(o.instructions)+'</p><label>Order status<select data-status><option value="paid">Paid — awaiting work</option><option value="in_progress">In progress</option><option value="awaiting_student">Awaiting student</option><option value="completed">Completed</option><option value="cancelled">Cancelled</option></select></label><label>Progress update<textarea data-message maxlength="2000" placeholder="Optional update visible to the student"></textarea></label><label><input type="checkbox" data-visible checked> Show update to student</label><button class="button secondary small" data-save>Save order update</button><p role="status"></p></article>').join("")||"No paid orders yet.";
  rows.forEach(o=>{const card=orderRoot.querySelector('[data-order="'+o.id+'"]');card.querySelector("[data-status]").value=o.order_status;});
  orderRoot.querySelectorAll("[data-save]").forEach(b=>b.addEventListener("click",async()=>{
   const card=b.closest("[data-order]"),id=card.dataset.order,status=card.querySelector("[data-status]").value,message=card.querySelector("[data-message]").value.trim(),visible=card.querySelector("[data-visible]").checked;
   b.disabled=true;const patch=await db.from("scholentra_orders").update({order_status:status,updated_at:new Date().toISOString()}).eq("id",id);
   let updateError=null;if(!patch.error&&message){const u=await db.from("scholentra_order_updates").insert({order_id:id,created_by:session.user.id,message,visible_to_customer:visible});updateError=u.error;}
   b.disabled=false;card.querySelector("[role=status]").textContent=patch.error?patch.error.message:updateError?updateError.message:"Order updated.";if(!patch.error&&!updateError)card.querySelector("[data-message]").value="";
  }));
 }
 section.querySelector("#paid-add-service").addEventListener("submit",async e=>{
  e.preventDefault();const f=e.target,d=new FormData(f),price=String(d.get("price")||"").trim(),cents=price===""?null:Math.round(Number(price)*100);
  if(cents!==null&&(!Number.isSafeInteger(cents)||cents<500)){document.getElementById("paid-add-status").textContent="Enter a valid price of at least R5.00.";return;}
  const title=String(d.get("title")).trim(),slug=title.toLowerCase().normalize("NFKD").replace(/[^a-z0-9]+/g,"-").replace(/^-|-$/g,"").slice(0,80);
  const r=await db.from("scholentra_services").insert({slug,title,description:String(d.get("description")||"").trim(),price_cents:cents,active:d.has("active")&&cents!==null,requires_module:d.has("requires_module")});
  document.getElementById("paid-add-status").textContent=r.error?r.error.message:"Service added.";if(!r.error){f.reset();await loadServices();}
 });
 await Promise.all([loadServices(),loadOrders(),loadPending()]);
});
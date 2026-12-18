document.addEventListener("DOMContentLoaded",async()=>{
 const db=window.scholentraDb,root=document.getElementById("my-order-list"),status=document.getElementById("orders-status");if(!db||!root)return;
 const esc=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
 const session=(await db.auth.getSession()).data?.session;if(!session){status.innerHTML='Please <a href="account.html?next=my-orders.html">sign in</a> to view your orders.';return;}
 const q=await db.from("scholentra_orders").select("id,payment_reference,service_title_snapshot,amount_cents,currency,order_status,payment_status,created_at").order("created_at",{ascending:false});
 if(q.error){status.textContent="Unable to load orders: "+q.error.message;return;}
 const orders=q.data||[];status.textContent=orders.length?"Your orders and latest progress:":"You have not placed any orders yet.";
 for(const order of orders){
  const updates=await db.from("scholentra_order_updates").select("message,created_at").eq("order_id",order.id).eq("visible_to_customer",true).order("created_at",{ascending:false}).limit(10);
  const article=document.createElement("article");article.className="portal-card";
  article.innerHTML='<small>'+esc(order.payment_reference)+'</small><h3>'+esc(order.service_title_snapshot)+'</h3><p><strong>Amount:</strong> '+new Intl.NumberFormat("en-ZA",{style:"currency",currency:order.currency}).format(order.amount_cents/100)+'</p><p><strong>Payment:</strong> '+esc(order.payment_status)+' · <strong>Order:</strong> '+esc(order.order_status)+'</p><small>Placed '+new Date(order.created_at).toLocaleString()+'</small><h4>Progress updates</h4>'+(updates.error?"Updates are temporarily unavailable.":(updates.data||[]).map(u=>'<p>'+esc(u.message)+'<br><small>'+new Date(u.created_at).toLocaleString()+'</small></p>').join("")||"<p>No progress updates yet.</p>");
  root.appendChild(article);
 }
});
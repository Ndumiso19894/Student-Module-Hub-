document.addEventListener("DOMContentLoaded",async function(){
  var db=window.scholentraDb,form=document.getElementById("module-request-form"),message=document.getElementById("request-message"),button=form.querySelector("button[type=submit]");
  function say(text,type){message.textContent=text;message.className="message "+(type||"");message.classList.remove("hidden");}
  if(!db){say("The secure student service could not load. Refresh the page and try again.","error");return;}
  var result=await db.auth.getSession();var session=result.data.session;if(!session){location.href="account.html?next=services";return;}var signout=document.getElementById("services-signout");if(signout){signout.addEventListener("click",async function(){await db.auth.signOut();location.href="index.html";});}
  form.addEventListener("submit",async function(e){e.preventDefault();var code=document.getElementById("request-code").value.trim().toUpperCase();var name=document.getElementById("request-name").value.trim();var qualification=document.getElementById("request-qualification").value.trim();var notes=document.getElementById("request-notes").value.trim();if(!code||!name){say("Enter the module code and module name.","error");return;}button.disabled=true;button.textContent="Submitting request…";
    var saved=await db.from("module_requests").insert({requester_id:session.user.id,module_code:code,module_name:name,qualification:qualification,notes:notes});
    button.disabled=false;button.textContent="Submit module request";if(saved.error){say("Your request could not be saved: "+saved.error.message,"error");return;}
    form.reset();say("Your request has been submitted successfully. It is now recorded for administrator review. Thank you.","success");
  });
});
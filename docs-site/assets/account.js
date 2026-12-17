document.addEventListener("DOMContentLoaded",async function(){
  var db=window.scholentraDb;
  var status=document.getElementById("account-message");
  var tabs=document.querySelectorAll("[data-mode]");
  var loginForm=document.getElementById("login-form");
  var registerForm=document.getElementById("register-form");
  var resetForm=document.getElementById("reset-form");
  var signed=document.getElementById("signed-in");
  var forms=document.getElementById("auth-forms");
  var mode="login";
  function message(text,type){status.textContent=text;status.className="message "+(type||"");status.classList.remove("hidden");}
  function afterSignIn(){var next=new URLSearchParams(location.search).get("next");var target=next==="services"?"student-services.html":next==="materials"?"materials.html?folder="+encodeURIComponent(params.get("folder")||"")+"&name="+encodeURIComponent(params.get("name")||""):next==="modules"?"modules.html":"modules.html";location.href=target;}
  function showMode(next){mode=next;tabs.forEach(function(t){t.classList.toggle("active",t.dataset.mode===next);});loginForm.classList.toggle("hidden",next!=="login");registerForm.classList.toggle("hidden",next!=="register");resetForm.classList.toggle("hidden",next!=="reset");}
  if(!db){message("The secure sign-in service could not load. Refresh the page and try again.","error");return;}
  tabs.forEach(function(t){t.addEventListener("click",function(){showMode(t.dataset.mode);status.classList.add("hidden");});});
  var params=new URLSearchParams(location.search);
  if(location.hash.indexOf("type=recovery")!==-1||params.get("mode")==="reset"){showMode("reset");message("Choose a new password for your Scholentra account.");}
  var current=await db.auth.getSession();
  if(current.data.session){forms.classList.add("hidden");signed.classList.remove("hidden");document.getElementById("signed-email").textContent=current.data.session.user.email||"Signed in";}else{forms.classList.remove("hidden");}
  loginForm.addEventListener("submit",async function(e){e.preventDefault();var b=loginForm.querySelector("button[type=submit]");b.disabled=true;b.textContent="Signing in…";var result=await db.auth.signInWithPassword({email:document.getElementById("login-email").value.trim(),password:document.getElementById("login-password").value});b.disabled=false;b.textContent="Sign in";if(result.error){message(result.error.message,"error");return;}afterSignIn();});
  registerForm.addEventListener("submit",async function(e){e.preventDefault();var b=registerForm.querySelector("button[type=submit]");b.disabled=true;b.textContent="Creating account…";var name=document.getElementById("register-name").value.trim();var email=document.getElementById("register-email").value.trim();var password=document.getElementById("register-password").value;var result=await db.auth.signUp({email:email,password:password,options:{data:{display_name:name},emailRedirectTo:location.origin+"/account.html"}});b.disabled=false;b.textContent="Create account";if(result.error){message(result.error.message,"error");return;}if(result.data.session){message("Your account is ready. Welcome to Scholentra…","success");afterSignIn();}else{message("Account created. Check your email to confirm the address, then return here to sign in. If the confirmation link does not return to Scholentra, the Supabase Auth redirect allow-list needs the Scholentra domain.","success");}});
  document.getElementById("reset-form").addEventListener("submit",async function(e){e.preventDefault();var pass=document.getElementById("new-password").value;var confirm=document.getElementById("confirm-password").value;if(pass.length<8||pass!==confirm){message("Use at least 8 characters and make sure both passwords match.","error");return;}var result=await db.auth.updateUser({password:pass});if(result.error){message(result.error.message,"error");return;}message("Password updated. You can now sign in with your new password.","success");showMode("login");});
  document.getElementById("send-reset").addEventListener("click",async function(){var email=document.getElementById("login-email").value.trim();if(!email){message("Enter your email address in the sign-in tab first, then choose Forgot password.","error");return;}var result=await db.auth.resetPasswordForEmail(email,{redirectTo:location.origin+"/account.html?mode=reset"});if(result.error){message(result.error.message,"error");return;}message("If an account exists for that address, a password-reset email has been sent.","success");});
  document.getElementById("signout-button").addEventListener("click",async function(){await db.auth.signOut();location.reload();});
  db.auth.onAuthStateChange(function(event,session){if(event==="PASSWORD_RECOVERY"){forms.classList.remove("hidden");signed.classList.add("hidden");showMode("reset");message("Choose a new password for your account.");}if(session&&event==="SIGNED_IN"){document.getElementById("signed-email").textContent=session.user.email||"Signed in";}});
});
(function(){
  "use strict";
  var deferredPrompt=null;
  var isIOS=/iphone|ipad|ipod/i.test(navigator.userAgent)&&!window.MSStream;
  var isStandalone=window.matchMedia("(display-mode: standalone)").matches||window.navigator.standalone===true;
  function showInstructions(platform){
    var existing=document.getElementById("scholentra-install-help");
    if(existing){existing.hidden=false;return;}
    var shell=document.createElement("div");
    shell.id="scholentra-install-help";
    shell.setAttribute("role","dialog");
    shell.setAttribute("aria-modal","true");
    shell.setAttribute("aria-labelledby","scholentra-install-title");
    shell.innerHTML='<div class="scholentra-install-backdrop" data-install-close></div><section class="scholentra-install-panel"><button type="button" class="scholentra-install-close" data-install-close aria-label="Close">×</button><span class="kicker">INSTALL SCHOLENTRA</span><h2 id="scholentra-install-title">Add Scholentra to your home screen</h2><p class="scholentra-install-device"></p><ol class="scholentra-install-steps"></ol><p class="scholentra-install-note">After adding it, open Scholentra from the new home-screen icon.</p></section>';
    document.body.appendChild(shell);
    var device=shell.querySelector(".scholentra-install-device"),steps=shell.querySelector(".scholentra-install-steps");
    if(platform==="iphone"||(!platform&&isIOS)){
      device.textContent="On your iPhone or iPad:";
      steps.innerHTML="<li>Open this page in <strong>Safari</strong>.</li><li>Tap the <strong>Share</strong> button.</li><li>Choose <strong>Add to Home Screen</strong>, then tap <strong>Add</strong>.</li>";
    }else{
      device.textContent="On your Huawei phone:";
      steps.innerHTML="<li>Open Scholentra in <strong>Huawei Browser</strong> or Chrome.</li><li>Open the browser menu (⋮ or the menu icon).</li><li>Choose <strong>Add to Home screen</strong> or <strong>Install app</strong>, then confirm.</li>";
    }
    shell.addEventListener("click",function(e){if(e.target.closest("[data-install-close]"))shell.remove();});
  }
  window.addEventListener("beforeinstallprompt",function(e){e.preventDefault();deferredPrompt=e;});
  window.addEventListener("appinstalled",function(){deferredPrompt=null;document.querySelectorAll("[data-install-scholentra]").forEach(function(b){b.textContent="Scholentra installed";b.disabled=true;});});
  document.addEventListener("click",async function(e){
    var button=e.target.closest("[data-install-scholentra]");
    if(!button)return;
    var platform=button.getAttribute("data-install-scholentra");
    if(isStandalone){button.textContent="Already installed";button.disabled=true;return;}
    if(platform==="iphone"||platform==="huawei"){showInstructions(platform);return;}
    if(deferredPrompt){
      deferredPrompt.prompt();
      await deferredPrompt.userChoice;
      deferredPrompt=null;
      return;
    }
    showInstructions(platform);
  });
})();
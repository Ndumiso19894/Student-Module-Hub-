/* Scholentra uses the existing Student Module Hub Supabase project. This is a public publishable key; never place service-role keys in browser code. */
(function(){
  if(!window.supabase || !window.supabase.createClient){console.error("Supabase JS did not load.");return;}
  window.scholentraDb=window.supabase.createClient(
    "https://kcejjvrbuuynwxobafzg.supabase.co",
    "sb_publishable_TdjOedpSvAJMas-yNuateA_SdqpIf7E",
    {auth:{persistSession:true,autoRefreshToken:true,detectSessionInUrl:true}}
  );
})();
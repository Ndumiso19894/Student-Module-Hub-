import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
};
const json = (value: unknown, status = 200) =>
  new Response(JSON.stringify(value), { status, headers: { ...cors, "Content-Type": "application/json", "Cache-Control": "no-store" } });
const html = (title: string, message: string, status = 200) =>
  new Response(`<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>${title}</title></head><body style="font:16px system-ui;max-width:620px;margin:12vh auto;padding:24px;line-height:1.5"><h2>${title}</h2><p>${message}</p><p>You can close this browser tab and return to Student Module Hub.</p></body></html>`, {
    status, headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" },
  });

const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const googleClientId = Deno.env.get("GOOGLE_DRIVE_OAUTH_CLIENT_ID") ?? "";
const googleClientSecret = Deno.env.get("GOOGLE_DRIVE_OAUTH_CLIENT_SECRET") ?? "";
const redirectUri = Deno.env.get("GOOGLE_DRIVE_OAUTH_REDIRECT_URI") ?? "";
const admin = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });

function hex(bytes: Uint8Array): string {
  return [...bytes].map((value) => value.toString(16).padStart(2, "0")).join("");
}
async function hash(value: string): Promise<string> {
  return hex(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))));
}
function randomState(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return btoa(String.fromCharCode(...bytes)).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function requireOAuthConfiguration() {
  if (!googleClientId || !googleClientSecret || !redirectUri) {
    throw new Error("Google Drive OAuth is not configured on the server yet.");
  }
}
async function requireAdmin(req: Request) {
  const authorization = req.headers.get("Authorization") ?? "";
  if (!authorization.startsWith("Bearer ")) throw new Error("Administrator sign-in is required.");
  const token = authorization.slice(7);
  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authorization } },
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data, error } = await userClient.auth.getUser(token);
  if (error || !data.user) throw new Error("Your session is invalid or has expired.");
  const { data: profile, error: profileError } = await admin.from("profiles")
    .select("role").eq("id", data.user.id).maybeSingle();
  if (profileError || profile?.role !== "admin") throw new Error("Administrator access is required.");
  return data.user;
}
function validFolderId(value: string): boolean {
  return /^[A-Za-z0-9_-]{10,200}$/.test(value);
}
async function beginConnection(req: Request, body: Record<string, unknown>) {
  const user = await requireAdmin(req);
  requireOAuthConfiguration();
  const folderId = String(body.folder_id ?? "").trim();
  const label = String(body.account_label ?? "").trim();
  const remoteName = String(body.rclone_remote_name ?? "").trim();
  const priority = Number(body.priority);
  const reserveBytes = Number(body.reserve_bytes ?? 1073741824);
  if (!validFolderId(folderId)) throw new Error("Enter a valid Google Drive folder link or folder ID.");
  if (!label || label.length > 100) throw new Error("Enter an account label between 1 and 100 characters.");
  if (!/^gdrive[2-3]:$/.test(remoteName)) throw new Error("The secondary Drive remote must be gdrive2: or gdrive3:.");
  if (![2, 3].includes(priority)) throw new Error("Secondary account priority must be 2 or 3.");
  if (!Number.isSafeInteger(reserveBytes) || reserveBytes < 0 || reserveBytes > 100 * 1024 ** 3) {
    throw new Error("The reserved storage amount is outside the allowed range.");
  }

  const { data: existing, error: lookupError } = await admin.from("storage_accounts")
    .select("id,credential_secret_name,created_by,enabled,connection_status,google_subject,google_email")
    .eq("folder_id", folderId).maybeSingle();
  if (lookupError) throw new Error("Could not check whether this Drive folder is already registered.");
  if (existing && existing.created_by !== user.id) throw new Error("This folder is already registered by another administrator.");

  const accountId = existing?.id ?? crypto.randomUUID();
  const secretName = existing?.credential_secret_name ?? `smh_drive_${accountId.replaceAll("-", "")}`;
  const accountPayload = {
    id: accountId,
    provider: "google_drive",
    account_label: label,
    folder_id: folderId,
    rclone_remote_name: remoteName,
    priority,
    reserve_bytes: reserveBytes,
    enabled: existing?.enabled ?? false,
    is_primary: false,
    connection_status: existing?.connection_status ?? "pending",
    google_subject: existing?.google_subject ?? null,
    google_email: existing?.google_email ?? null,
    credential_secret_name: secretName,
    created_by: user.id,
    last_error: "",
    updated_at: new Date().toISOString(),
  };
  const { error: saveError } = await admin.from("storage_accounts").upsert(accountPayload, { onConflict: "id" });
  if (saveError) throw new Error("Could not save the pending Google Drive account. Check the storage migration.");

  const state = randomState();
  const stateHash = await hash(state);
  await admin.from("storage_oauth_states").delete().lt("expires_at", new Date().toISOString());
  const { error: stateError } = await admin.from("storage_oauth_states").insert({
    state_hash: stateHash,
    storage_account_id: accountId,
    created_by: user.id,
    expires_at: new Date(Date.now() + 10 * 60 * 1000).toISOString(),
  });
  if (stateError) throw new Error("Could not create a secure Google authorisation session.");

  const authorizationUrl = new URL("https://accounts.google.com/o/oauth2/v2/auth");
  authorizationUrl.search = new URLSearchParams({
    client_id: googleClientId,
    redirect_uri: redirectUri,
    response_type: "code",
    scope: "https://www.googleapis.com/auth/drive",
    access_type: "offline",
    prompt: "consent",
    include_granted_scopes: "true",
    state,
  }).toString();
  return { authorization_url: authorizationUrl.toString(), account_id: accountId };
}

async function completeCallback(url: URL) {
  const errorCode = url.searchParams.get("error");
  if (errorCode) return html("Google Drive connection cancelled", "No account was connected. Return to the app and try again.", 400);
  const code = url.searchParams.get("code") ?? "";
  const state = url.searchParams.get("state") ?? "";
  if (!code || !state || state.length > 200) return html("Connection could not be verified", "The Google response was incomplete. Return to the app and restart the connection.", 400);

  requireOAuthConfiguration();
  const stateHash = await hash(state);
  const { data: stateRow, error: stateError } = await admin.from("storage_oauth_states")
    .delete().eq("state_hash", stateHash).gt("expires_at", new Date().toISOString())
    .select("storage_account_id,created_by").maybeSingle();
  if (stateError || !stateRow) return html("Connection expired", "The authorisation link has expired or has already been used. Return to the app and try again.", 400);

  const { data: account, error: accountError } = await admin.from("storage_accounts")
    .select("id,folder_id,credential_secret_name,account_label")
    .eq("id", stateRow.storage_account_id).eq("created_by", stateRow.created_by).maybeSingle();
  if (accountError || !account) return html("Account not found", "The pending Drive account could not be found. Return to the app and register it again.", 404);

  const tokenResponse = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      code,
      client_id: googleClientId,
      client_secret: googleClientSecret,
      redirect_uri: redirectUri,
      grant_type: "authorization_code",
    }),
  });
  const tokenData = await tokenResponse.json().catch(() => ({}));
  if (!tokenResponse.ok || !tokenData.access_token) {
    console.error("Google token exchange failed", tokenResponse.status, tokenData.error);
    return html("Google authorisation failed", "Google did not complete the account authorisation. Return to the app and try again.", 400);
  }

  const profileResponse = await fetch("https://www.googleapis.com/oauth2/v3/userinfo", {
    headers: { Authorization: `Bearer ${tokenData.access_token}` },
  });
  const googleProfile = await profileResponse.json().catch(() => ({}));
  if (!profileResponse.ok || !googleProfile.sub || !googleProfile.email || googleProfile.email_verified !== true) {
    return html("Google account could not be verified", "The account identity could not be confirmed. Return to the app and try again.", 400);
  }

  const folderResponse = await fetch(
    "https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(account.folder_id) +
      "?fields=id,name,mimeType,trashed,capabilities(canAddChildren)",
    { headers: { Authorization: `Bearer ${tokenData.access_token}` } },
  );
  const folder = await folderResponse.json().catch(() => ({}));
  if (!folderResponse.ok || folder.id !== account.folder_id || folder.mimeType !== "application/vnd.google-apps.folder" ||
      folder.trashed || folder.capabilities?.canAddChildren !== true) {
    return html("Drive folder access not confirmed", "This Google account cannot add files to the selected folder. Check that the folder belongs to this account or is shared with it as an editor, then connect again.", 403);
  }

  if (tokenData.refresh_token) {
    const { error: vaultError } = await admin.rpc("store_drive_refresh_token", {
      p_secret_name: account.credential_secret_name,
      p_refresh_token: tokenData.refresh_token,
      p_description: `Student Module Hub Google Drive account: ${googleProfile.email}`,
    });
    if (vaultError) {
      console.error("Could not store Google refresh token in Vault", vaultError.message);
      return html("Secure token storage failed", "The Drive account was authorised, but its background access could not be stored securely. Contact the app administrator before retrying.", 500);
    }
  } else {
    const { data: previousToken } = await admin.rpc("read_drive_refresh_tokens");
    const stillStored = (previousToken ?? []).some((item: any) => item.secret_name === account.credential_secret_name);
    if (!stillStored) return html("Google did not issue background access", "Google did not return a refresh token. Revoke this app in your Google Account permissions, then connect again.", 400);
  }

  const { error: updateError } = await admin.from("storage_accounts").update({
    google_subject: googleProfile.sub,
    google_email: googleProfile.email,
    enabled: true,
    connection_status: "connected",
    last_verified_at: new Date().toISOString(),
    last_error: "",
    updated_at: new Date().toISOString(),
  }).eq("id", account.id);
  if (updateError) {
    console.error("Could not activate Drive account", updateError.message);
    return html("Account could not be saved", "Google authorised the account, but Student Module Hub could not update its storage settings.", 500);
  }
  return html("Google Drive connected", `${account.account_label} (${googleProfile.email}) is connected. Return to Student Module Hub and refresh Storage Management.`);
}

async function workerConfig(req: Request) {
  const authorization = req.headers.get("Authorization") ?? "";
  if (!serviceKey || authorization !== `Bearer ${serviceKey}`) {
    return json({ error: "Worker authorisation failed." }, 401);
  }
  requireOAuthConfiguration();
  const { data: accounts, error: accountError } = await admin.from("storage_accounts")
    .select("account_label,folder_id,rclone_remote_name,credential_secret_name")
    .eq("enabled", true).eq("connection_status", "connected").eq("is_primary", false)
    .order("priority", { ascending: true });
  if (accountError) return json({ error: "Could not load connected Drive accounts." }, 500);
  const { data: secrets, error: secretError } = await admin.rpc("read_drive_refresh_tokens");
  if (secretError) return json({ error: "Could not retrieve Drive credentials from secure storage." }, 500);
  const secretMap = new Map((secrets ?? []).map((item: any) => [item.secret_name, item.refresh_token]));
  const sections: string[] = [];
  for (const account of accounts ?? []) {
    const remoteName = String(account.rclone_remote_name ?? "");
    const section = remoteName.replace(/:$/, "");
    const refreshToken = secretMap.get(account.credential_secret_name);
    if (!/^gdrive[2-3]$/.test(section) || !refreshToken || !account.folder_id) continue;
    const token = {
      access_token: "",
      token_type: "Bearer",
      refresh_token: refreshToken,
      expiry: "0001-01-01T00:00:00Z",
    };
    sections.push([
      `[${section}]`,
      "type = drive",
      `client_id = ${googleClientId}`,
      `client_secret = ${googleClientSecret}`,
      "scope = drive",
      `token = ${JSON.stringify(token)}`,
      `root_folder_id = ${account.folder_id}`,
      "",
    ].join("\n"));
  }
  const config = sections.join("\n");
  const configB64 = btoa(config);
  return json({ config_b64: configB64, remote_count: sections.length });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const url = new URL(req.url);
  if (req.method === "GET" && url.pathname.endsWith("/callback")) {
    try {
      return await completeCallback(url);
    } catch (error) {
      console.error("Drive OAuth callback failed", error);
      return html("Google Drive connection failed", error instanceof Error ? error.message : "The connection could not be completed.", 500);
    }
  }
  if (req.method !== "POST") return json({ error: "Method not allowed." }, 405);
  const body = await req.json().catch(() => ({}));
  const action = String(body?.action ?? "");
  if (action === "worker_config") return await workerConfig(req);
  if (action !== "begin") return json({ error: "Unknown action." }, 400);
  try {
    const result = await beginConnection(req, body);
    return json(result);
  } catch (error) {
    return json({ error: error instanceof Error ? error.message : "Could not start Google Drive connection." }, 400);
  }
});

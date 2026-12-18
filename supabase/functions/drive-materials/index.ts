// Supabase Edge Function: private Google Drive materials gateway.
// Required secrets: SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY,
// GOOGLE_SERVICE_ACCOUNT_EMAIL, GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY, GOOGLE_DRIVE_FOLDER_ID.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import { Storage } from "megajs";
import { createValidatedPdfStream } from "./mega_pdf_stream.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info, range",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Expose-Headers": "Accept-Ranges, Content-Length, Content-Range",
};
const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { ...cors, "Content-Type": "application/json" } });

function b64url(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function textB64url(value: string): string {
  return b64url(new TextEncoder().encode(value));
}
async function googleAccessToken(): Promise<string> {
  const email = Deno.env.get("GOOGLE_SERVICE_ACCOUNT_EMAIL");
  const pem = Deno.env.get("GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY");
  if (!email || !pem) throw new Error("Google Drive service account is not configured.");
  const now = Math.floor(Date.now() / 1000);
  const header = textB64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = textB64url(JSON.stringify({
    iss: email,
    scope: "https://www.googleapis.com/auth/drive",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const unsigned = header + "." + claim;
  const cleanPem = pem.replace(/\\n/g, "\n").replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const der = Uint8Array.from(atob(cleanPem), c => c.charCodeAt(0));
  const key = await crypto.subtle.importKey(
    "pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"],
  );
  const signature = new Uint8Array(await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned),
  ));
  const assertion = unsigned + "." + b64url(signature);
  const tokenResponse = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!tokenResponse.ok) throw new Error("Google authorization failed.");
  const token = await tokenResponse.json();
  return token.access_token as string;
}

async function listDriveAll(query: string, token: string, fields: string, pageSize = 1000): Promise<any[]> {
  const results: any[] = [];
  let pageToken = "";
  for (let page = 0; page < 100; page++) {
    const params = new URLSearchParams({
      q: query,
      pageSize: String(pageSize),
      orderBy: "name",
      fields: "nextPageToken,files(" + fields + ")",
      supportsAllDrives: "true",
      includeItemsFromAllDrives: "true",
    });
    if (pageToken) params.set("pageToken", pageToken);
    const response = await fetch("https://www.googleapis.com/drive/v3/files?" + params, {
      headers: { Authorization: "Bearer " + token },
    });
    if (!response.ok) throw new Error("Google Drive folder listing failed (HTTP " + response.status + ").");
    const data = await response.json();
    results.push(...(data.files ?? []));
    pageToken = String(data.nextPageToken ?? "");
    if (!pageToken) return results;
  }
  throw new Error("Google Drive returned too many pages. Narrow the study folder or contact support.");
}

async function getOrCreateThumbnailFolder(rootId: string, token: string): Promise<string> {
  const q = "'" + rootId + "' in parents and name = 'Student Module Hub Thumbnails' and mimeType = 'application/vnd.google-apps.folder' and trashed = false";
  const found = await listDriveAll(q, token, "id,name,mimeType", 10);
  if (found[0]?.id) return String(found[0].id);
  const r = await fetch("https://www.googleapis.com/drive/v3/files?fields=id", {
    method: "POST", headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
    body: JSON.stringify({ name: "Student Module Hub Thumbnails", mimeType: "application/vnd.google-apps.folder", parents: [rootId] }),
  });
  if (!r.ok) throw new Error("Cannot create thumbnail folder. Give the Google service account Editor access to the configured Drive root.");
  const data = await r.json();
  if (!data.id) throw new Error("Google Drive did not return the thumbnail folder ID.");
  return String(data.id);
}

async function saveDriveThumbnail(fileId: string, folderId: string, imageBase64: string, token: string, rootId: string): Promise<void> {
  await getMegaDocumentForThumbnail(fileId, folderId);
  if (imageBase64.length < 100 || imageBase64.length > 14000 || !/^[A-Za-z0-9+/]+={0,2}$/.test(imageBase64)) throw new Error("Invalid thumbnail image.");
  const bytes = Uint8Array.from(atob(imageBase64), c => c.charCodeAt(0));
  if (bytes.length < 50 || bytes.length > 10000 || bytes[0] !== 255 || bytes[1] !== 216 || bytes[2] !== 255) throw new Error("Thumbnail must be a JPEG no larger than 10 KB.");
  const parent = await getOrCreateThumbnailFolder(rootId, token);
  const name = fileId + ".jpg";
  const matches = await listDriveAll("'" + parent + "' in parents and name = '" + name + "' and trashed = false", token, "id,mimeType,size", 10);
  const existing = matches.find((x: any) => x.mimeType === "image/jpeg");
  const thumbnailFiles = await listDriveAll("'" + parent + "' in parents and trashed = false", token, "id,size", 1000);
  const usedBytes = thumbnailFiles.reduce((total: number, item: any) => total + (String(item.id) === String(existing?.id) ? 0 : Number(item.size ?? 0)), 0);
  const storageLimitBytes = 6 * 1024 * 1024 * 1024;
  if (usedBytes + bytes.length > storageLimitBytes) throw new Error("Thumbnail storage limit reached (6 GB). Remove old thumbnails before generating more.");
  const metadata = existing ? {} : { name, mimeType: "image/jpeg", parents: [parent] };
  const boundary = "smh_thumbnail_boundary";
  const prefix = new TextEncoder().encode("--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + JSON.stringify(metadata) + "\r\n--" + boundary + "\r\nContent-Type: image/jpeg\r\n\r\n");
  const suffix = new TextEncoder().encode("\r\n--" + boundary + "--");
  const multipart = new Uint8Array(prefix.length + bytes.length + suffix.length);
  multipart.set(prefix); multipart.set(bytes, prefix.length); multipart.set(suffix, prefix.length + bytes.length);
  const url = existing ? "https://www.googleapis.com/upload/drive/v3/files/" + encodeURIComponent(String(existing.id)) + "?uploadType=multipart&supportsAllDrives=true" : "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&supportsAllDrives=true";
  const upload = await fetch(url, { method: existing ? "PATCH" : "POST", headers: { Authorization: "Bearer " + token, "Content-Type": "multipart/related; boundary=" + boundary }, body: multipart });
  if (!upload.ok) throw new Error("Google Drive thumbnail upload failed (HTTP " + upload.status + ").");
}

async function moduleRootForFolder(folderId: string, token: string, rootId: string): Promise<string | null> {
  let currentId = folderId;
  for (let depth = 0; depth < 20; depth++) {
    const response = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(currentId) + "?fields=id,mimeType,parents&supportsAllDrives=true", {
      headers: { Authorization: "Bearer " + token },
    });
    if (!response.ok) return null;
    const folder = await response.json();
    if (folder.mimeType !== "application/vnd.google-apps.folder") return null;
    const parents: string[] = folder.parents ?? [];
    if (parents.includes(rootId)) return folder.id as string;
    if (parents.length === 0) return null;
    currentId = parents[0];
  }
  return null;
}


const MEGA_LIBRARY_ROOT = (Deno.env.get("MEGA_LIBRARY_ROOT") || "student-module-hub").replace(/^\/+|\/+$/g, "");
const megaStoragePromises = new Map<string, Promise<any>>();
type MegaAccountKey = "mega" | "mega2" | "mega3" | "mega4" | "mega5";

function megaAccountPrefix(account: MegaAccountKey): string {
  return account === "mega" ? "MEGA" : account.toUpperCase();
}

function megaAccountFromName(value: string | null): MegaAccountKey {
  return value === "mega2" || value === "mega3" || value === "mega4" || value === "mega5" ? value : "mega";
}

function megaIsConfigured(account: MegaAccountKey = "mega"): boolean {
  const prefix = megaAccountPrefix(account);
  return Boolean(Deno.env.get(prefix + "_EMAIL") && Deno.env.get(prefix + "_PASSWORD"));
}

async function getMegaStorage(account: MegaAccountKey = "mega"): Promise<any> {
  if (!megaIsConfigured(account)) throw new Error(megaAccountPrefix(account) + " materials storage is not configured.");
  let pending = megaStoragePromises.get(account);
  if (!pending) {
    const prefix = megaAccountPrefix(account);
    pending = (async () => {
      const storage = new Storage({
        email: Deno.env.get(prefix + "_EMAIL")!,
        password: Deno.env.get(prefix + "_PASSWORD")!,
        userAgent: "StudentModuleHub/1.0",
      });
      return await storage.ready;
    })().catch((error) => {
      megaStoragePromises.delete(account);
      throw error;
    });
    megaStoragePromises.set(account, pending);
  }
  return await pending;
}

function megaPathId(nodeId: string, account: MegaAccountKey = "mega"): string {
  return (account === "mega" ? "mega_" : account + "_") + nodeId;
}

function decodeMegaPathId(value: string): { nodeId: string; account: MegaAccountKey } | null {
  const match = /^(mega(?:2|3|4|5)?)_([A-Za-z0-9_-]{8,30})$/.exec(value);
  if (!match) return null;
  return { nodeId: match[2], account: match[1] as MegaAccountKey };
}

function decodeMegaPathRef(value: string): { nodeId?: string; path?: string; account: MegaAccountKey } | null {
  const node = decodeMegaPathId(value);
  if (node) return node;
  const match = /^(mega(?:2|3|4|5)?)_path_([A-Za-z0-9_-]{8,240})$/.exec(value);
  if (!match) return null;
  try {
    const encoded = match[2].replace(/-/g, "+").replace(/_/g, "/");
    const padded = encoded + "=".repeat((4 - encoded.length % 4) % 4);
    const binary = atob(padded);
    const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0));
    const path = new TextDecoder().decode(bytes);
    const parts = path.split("/");
    if (!path || path.startsWith("/") || parts.some((part) => !part || part === "." || part === "..")) return null;
    return { path, account: match[1] as MegaAccountKey };
  } catch {
    return null;
  }
}

async function getMegaLibraryRoot(account: MegaAccountKey = "mega"): Promise<any> {
  const storage = await getMegaStorage(account);
  const root = storage.navigate(MEGA_LIBRARY_ROOT);
  if (!root || !root.directory || !Array.isArray(root.children)) {
    throw new Error("The MEGA study-material folder is unavailable.");
  }
  return { storage, root };
}

function findMegaNode(root: any, nodeId: string): any | null {
  const stack = [root];
  let visited = 0;
  while (stack.length && visited < 50000) {
    const current = stack.pop();
    visited++;
    if (String(current?.nodeId || "") === nodeId) return current;
    if (current?.directory && Array.isArray(current.children)) {
      for (const child of current.children) stack.push(child);
    }
  }
  return null;
}

function decodeVirtualMegaFolderId(value: string): { moduleName: string; relativePath: string } | null {
  const match = /^(module|dir)_([A-Za-z0-9_-]{4,240})$/.exec(value);
  if (!match) return null;
  try {
    const encoded = match[2].replace(/-/g, "+").replace(/_/g, "/");
    const binary = atob(encoded + "=".repeat((4 - encoded.length % 4) % 4));
    const decoded = new TextDecoder().decode(Uint8Array.from(binary, (char) => char.charCodeAt(0)));
    const separator = decoded.indexOf("\n");
    if (separator < 1) return null;
    const moduleName = decoded.slice(0, separator);
    const relativePath = decoded.slice(separator + 1);
    const parts = relativePath ? relativePath.split("/") : [];
    if (!moduleName || parts.some((part) => !part || part === "." || part === "..")) return null;
    if ((match[1] === "module" && relativePath) || (match[1] === "dir" && !relativePath)) return null;
    return { moduleName, relativePath };
  } catch {
    return null;
  }
}

async function getMegaDocumentForThumbnail(fileId: string, folderId: string): Promise<any> {
  const reference = decodeMegaPathRef(fileId);
  if (!reference?.nodeId) throw new Error("Invalid MEGA document reference.");
  const { root } = await getMegaLibraryRoot(reference.account);
  const file = findMegaNode(root, reference.nodeId);
  if (!file || file.directory) throw new Error("Document not found in the selected MEGA account.");

  const virtual = decodeVirtualMegaFolderId(folderId);
  if (virtual) {
    let folder = root.children.find((item: any) =>
      item.directory && String(item.name) === virtual.moduleName
    );
    for (const segment of virtual.relativePath ? virtual.relativePath.split("/") : []) {
      folder = folder?.children?.find((item: any) => item.directory && String(item.name) === segment);
    }
    if (!folder?.directory || !Array.isArray(folder.children) ||
        !folder.children.some((child: any) => String(child.nodeId) === String(file.nodeId))) {
      throw new Error("This document does not belong to the selected module folder.");
    }
  } else {
    const folderRef = decodeMegaPathId(folderId);
    const folder = folderRef && folderRef.account === reference.account
      ? findMegaNode(root, folderRef.nodeId) : null;
    if (!folder?.directory || !Array.isArray(folder.children) ||
        !folder.children.some((child: any) => String(child.nodeId) === String(file.nodeId))) {
      throw new Error("This document does not belong to the selected folder.");
    }
  }
  return file;
}

async function getMegaFile(fileId: string, folderId?: string): Promise<any> {
  const reference = decodeMegaPathRef(fileId);
  if (!reference) throw new Error("Invalid MEGA file reference.");
  const { storage, root } = await getMegaLibraryRoot(reference.account);
  const file = reference.nodeId
    ? findMegaNode(root, reference.nodeId)
    : storage.navigate(MEGA_LIBRARY_ROOT + "/" + reference.path);
  if (!file || file.directory || !/\.pdf$/i.test(String(file.name || ""))) {
    throw new Error("PDF not found in the selected MEGA account.");
  }
  if (folderId) {
    const folderRef = decodeMegaPathId(folderId);
    const folder = folderRef && folderRef.account === reference.account
      ? findMegaNode(root, folderRef.nodeId) : null;
    if (!folder || !folder.directory || !folder.children?.some((child: any) => child.nodeId === file.nodeId)) {
      throw new Error("This PDF does not belong to the selected module folder.");
    }
  }
  return file;
}

async function megaPdfResponse(file: any, attachment: boolean): Promise<Response> {
  const safeName = String(file.name || "study-material.pdf").replace(/[\\/:*?"<>|\r\n]/g, "_").slice(0, 180);
  const headers = new Headers(cors);
  headers.set("Content-Type", "application/pdf");
  headers.set("Cache-Control", "private, no-store");
  if (attachment) {
    const asciiFallback = safeName.replace(/[^\x20-\x7E]/g, "_").replace(/["\\]/g, "_");
    const utf8Name = encodeURIComponent(safeName).replace(/['()*]/g, (char) =>
      "%" + char.charCodeAt(0).toString(16).toUpperCase()
    );
    headers.set("Content-Disposition", "attachment; filename=\"" + asciiFallback + "\"; filename*=UTF-8''" + utf8Name);
  }
  // MEGA's node size is metadata, not a trustworthy HTTP framing length for
  // every file. Do not send it as Content-Length or reject a complete stream
  // when the streamed byte count differs from that metadata. Let the HTTP
  // runtime frame the stream until MEGA signals its actual end.
  const source = file.download() as AsyncIterable<Uint8Array> & { destroy?: () => void };
  const pdfStream = await createValidatedPdfStream(source, 0);
  return new Response(pdfStream, { status: 200, headers });
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });

  try {
    // Safe connectivity diagnostic can be invoked with GET ?action=diagnostic
    // or POST {"action":"diagnostic"} without a user session.
    const diagnosticRequested =
      req.method === "GET" && new URL(req.url).searchParams.get("action") === "diagnostic";
    const incoming = req.method === "POST"
      ? await req.clone().json().catch(() => null)
      : null;
    const megaDiagnosticRequested =
      req.method === "GET" && new URL(req.url).searchParams.get("action") === "mega_diagnostic";
    const megaCatalogueDiagnosticRequested =
      req.method === "GET" && new URL(req.url).searchParams.get("action") === "mega_catalogue_diagnostic";

    if (megaCatalogueDiagnosticRequested) {
      const diagnosticAccount: MegaAccountKey = megaAccountFromName(new URL(req.url).searchParams.get("account"));
      if (!megaIsConfigured(diagnosticAccount)) return json({ connected: false, provider: diagnosticAccount, stage: "configuration" }, 503);
      try {
        const targets = [
          "CIC2601/CIC2601 Study Guide – CIC2601 – Study Guide.pdf",
          "CIC2601/CIC Textbook 7th Edition – CIC2601 – Textbook.pdf",
        ];
        const checks: boolean[] = [];
        for (const path of targets) {
          const { storage } = await getMegaLibraryRoot(diagnosticAccount);
          const file = storage.navigate(MEGA_LIBRARY_ROOT + "/" + path);
          if (!file || file.directory || !/\.pdf$/i.test(String(file.name || ""))) {
            checks.push(false);
            continue;
          }
          const source = file.download() as AsyncIterable<Uint8Array> & { destroy?: () => void };
          const reader = (await createValidatedPdfStream(source, Number(file.size || 0))).getReader();
          const first = await reader.read();
          await reader.cancel().catch(() => undefined);
          const bytes = first.done ? new Uint8Array() : new Uint8Array(first.value);
          checks.push(bytes.length >= 5 && new TextDecoder().decode(bytes.slice(0, 5)) === "%PDF-");
        }
        return json({ connected: true, provider: diagnosticAccount, catalogue_pdf_checks: checks, all_passed: checks.every(Boolean) });
      } catch (_error) {
        return json({ connected: false, stage: "mega_pdf_retrieval" }, 502);
      }
    }

    if (megaDiagnosticRequested) {
      const diagnosticAccount: MegaAccountKey = megaAccountFromName(new URL(req.url).searchParams.get("account"));
      if (!megaIsConfigured(diagnosticAccount)) {
        return json({ connected: false, provider: diagnosticAccount, stage: "configuration", error: "MEGA credentials are not configured." }, 503);
      }
      try {
        // Authenticate independently from the library folder: a newly added account
        // is valid even before the collector creates its student-module-hub root.
        const storage = await getMegaStorage(diagnosticAccount);
        const root = storage.navigate(MEGA_LIBRARY_ROOT);
        if (!root || !root.directory || !Array.isArray(root.children)) {
          return json({
            connected: true,
            provider: diagnosticAccount,
            authentication: "ok",
            library_root: "missing",
            module_folders: 0,
            root_files: 0,
          });
        }
        const children = root.children;
        return json({
          connected: true,
          provider: diagnosticAccount,
          authentication: "ok",
          library_root: "ok",
          module_folders: children.filter((item: any) => item.directory).length,
          root_files: children.filter((item: any) => !item.directory).length,
        });
      } catch (_error) {
        return json({ connected: false, stage: "mega_authentication", error: "MEGA authentication failed." }, 502);
      }
    }

    if (diagnosticRequested || incoming?.action === "diagnostic") {
        const folderId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
        if (!folderId) return json({ connected: false, stage: "configuration", error: "Drive folder is not configured." }, 503);
        const token = await googleAccessToken();
        const check = await fetch(
          "https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(folderId) + "?fields=id,mimeType",
          { headers: { Authorization: "Bearer " + token } },
        );
        if (!check.ok) {
          return json({ connected: false, stage: "drive_access", error: "Google authenticated, but the folder could not be accessed." }, 502);
        }
        const folder = await check.json();
        if (folder.mimeType !== "application/vnd.google-apps.folder") {
          return json({ connected: false, stage: "drive_folder", error: "Configured Drive ID is not a folder." }, 400);
        }
        return json({ connected: true, google_authentication: "ok", drive_folder_access: "ok" });
    }

    const requestUrl = new URL(req.url);
    const previewRequested = req.method === "GET" && requestUrl.searchParams.get("action") === "preview_pdf";
    if (req.method !== "POST" && !previewRequested) return json({ error: "Method not allowed." }, 405);

    const authHeader = req.headers.get("Authorization") ?? "";
    if (!authHeader.startsWith("Bearer ")) return json({ error: "Sign-in required." }, 401);

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } = await userClient.auth.getUser();
    if (userError || !userData.user) return json({ error: "Invalid or expired session." }, 401);

    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: profile, error: profileError } = await admin
      .from("profiles").select("role").eq("id", userData.user.id).maybeSingle();
    if (profileError || !profile) return json({ error: "Account profile unavailable." }, 403);

    const body = req.method === "POST" ? await req.json() : Object.fromEntries(requestUrl.searchParams.entries());
    const action = previewRequested ? "preview_pdf" : body?.action;
    const isAdmin = profile.role === "admin";

    if (action === "modules") {
      const folders: any[] = [];
      const latestUploadByFolder = new Map<string, string>();
      const { data: recentUploadRows, error: recentUploadError } = await admin.rpc("get_module_recent_uploads");
      if (recentUploadError) {
        console.error("Could not load MEGA module upload timestamps", recentUploadError);
      } else if (Array.isArray(recentUploadRows)) {
        for (const row of recentUploadRows) {
          const folderName = String(row.module_folder || "");
          const latestUpload = row.latest_upload ? new Date(row.latest_upload).toISOString() : "";
          if (folderName && latestUpload) latestUploadByFolder.set(folderName, latestUpload);
        }
      }
      for (const account of ["mega", "mega2", "mega3", "mega4", "mega5"] as MegaAccountKey[]) {
        if (!megaIsConfigured(account)) continue;
        try {
          const { root } = await getMegaLibraryRoot(account);
          folders.push(...root.children.filter((item: any) => item.directory).map((item: any) => ({
            id: megaPathId(String(item.nodeId || ""), account),
            name: String(item.name || ""),
            mimeType: "application/vnd.google-apps.folder",
            modifiedTime: latestUploadByFolder.get(String(item.name || "")) || "",
            provider: account,
          })));
        } catch (error) {
          console.error("MEGA module listing failed for " + account, error);
        }
      }
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (rootId) {
        try {
          const token = await googleAccessToken();
          const query = "'" + rootId.replace(/\\/g, "\\\\").replace(/'/g, "\\'") + "' in parents and trashed = false and mimeType = 'application/vnd.google-apps.folder'";
          const items = await listDriveAll(query, token, "id,name,mimeType,modifiedTime");
          folders.push(...items.map((item: any) => ({ ...item, provider: "google_drive" })));
        } catch (error) {
          console.error("Google Drive module listing failed", error);
        }
      }
      if (folders.length === 0) return json({ error: "No connected storage provider could list module folders." }, 503);
      folders.sort((a: any, b: any) => a.name.localeCompare(b.name) || String(a.provider).localeCompare(String(b.provider)));
      return json({ folders, nextPageToken: null, providers: [...new Set(folders.map((item: any) => item.provider))] });
    }

    if (action === "folder_documents") {
      const folderId = String(body?.folder_id ?? "");
      if (!/^[a-zA-Z0-9_-]{10,200}$/.test(folderId)) return json({ error: "Invalid module folder." }, 400);
      if (/^mega(?:2|3|4|5)?_/.test(folderId)) {
        const folderRef = decodeMegaPathId(folderId);
        if (!folderRef) return json({ error: "Invalid MEGA module folder." }, 400);
        const { root } = await getMegaLibraryRoot(folderRef.account);
        const folder = findMegaNode(root, folderRef.nodeId);
        if (!folder || !folder.directory || !Array.isArray(folder.children)) return json({ error: "MEGA module folder not found." }, 404);
        const entries = folder.children;
        return json({
          folder: { id: folderId, name: folder.name },
          folders: entries.filter((item: any) => item.directory).map((item: any) => ({
            id: megaPathId(String(item.nodeId || ""), folderRef.account), name: item.name,
            mimeType: "application/vnd.google-apps.folder", modifiedTime: "",
          })),
          files: entries.filter((item: any) => !item.directory && /\.pdf$/i.test(String(item.name || ""))).map((item: any) => ({
            id: megaPathId(String(item.nodeId || ""), folderRef.account), name: item.name,
            mimeType: "application/pdf", size: String(item.size || 0), modifiedTime: "",
          })),
          nextPageToken: null, provider: folderRef.account,
        });
      }
      const token = await googleAccessToken();
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!rootId) return json({ error: "Drive folder is not configured." }, 503);
      const folderResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(folderId) + "?fields=id,name,mimeType,parents&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!folderResponse.ok) return json({ error: "Module folder not found." }, 404);
      const folder = await folderResponse.json();
      const moduleRootId = await moduleRootForFolder(folderId, token, rootId);
      if (!moduleRootId || folder.mimeType !== "application/vnd.google-apps.folder") {
        return json({ error: "This folder is not inside the configured study library." }, 403);
      }
      const escapedFolder = folderId.replace(/\\/g, "\\\\").replace(/'/g, "\\'");
      let entries: any[];
      try {
        entries = await listDriveAll(
          "'" + escapedFolder + "' in parents and trashed = false and (mimeType = 'application/pdf' or mimeType = 'application/vnd.google-apps.folder')",
          token,
          "id,name,mimeType,size,modifiedTime",
        );
      } catch (error) {
        console.error("Google Drive folder contents listing failed", error);
        return json({ error: "Could not list all files in this module folder." }, 502);
      }
      return json({
        folder: { id: folder.id, name: folder.name },
        folders: entries.filter((item: any) => item.mimeType === "application/vnd.google-apps.folder"),
        files: entries.filter((item: any) => item.mimeType === "application/pdf"),
        nextPageToken: null
      });
    }

    if (action === "preview_pdf") {
      const fileId = String(body?.file_id ?? "");
      const folderId = String(body?.folder_id ?? "");
      if (!/^[a-zA-Z0-9_-]{10,200}$/.test(fileId) || !/^[a-zA-Z0-9_-]{10,200}$/.test(folderId)) {
        return json({ error: "Invalid PDF or module folder." }, 400);
      }
      if (/^mega(?:2|3|4|5)?_/.test(fileId)) {
        const file = await getMegaFile(fileId, folderId);
        return await megaPdfResponse(file, false);
      }
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!rootId) return json({ error: "Drive folder is not configured." }, 503);
      const token = await googleAccessToken();
      const folderResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(folderId) + "?fields=id,mimeType,parents&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!folderResponse.ok) return json({ error: "Module folder not found." }, 404);
      const folder = await folderResponse.json();
      if (folder.mimeType !== "application/vnd.google-apps.folder" || !(await moduleRootForFolder(folderId, token, rootId))) {
        return json({ error: "Invalid module folder." }, 403);
      }
      const fileResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) + "?fields=id,mimeType,parents&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!fileResponse.ok) return json({ error: "PDF not found." }, 404);
      const file = await fileResponse.json();
      if (file.mimeType !== "application/pdf" || !(file.parents ?? []).includes(folderId)) {
        return json({ error: "This PDF does not belong to the selected module folder." }, 403);
      }
      const range = req.headers.get("Range");
      const upstreamHeaders = new Headers({ Authorization: "Bearer " + token });
      if (range) upstreamHeaders.set("Range", range);
      const pdfResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) + "?alt=media", {
        headers: upstreamHeaders,
      });
      if (![200, 206].includes(pdfResponse.status) || !pdfResponse.body) {
        return json({ error: "Google Drive could not provide the PDF preview." }, 502);
      }
      const headers = new Headers(cors);
      headers.set("Content-Type", "application/pdf");
      headers.set("Accept-Ranges", "bytes");
      headers.set("Cache-Control", "private, no-store");
      const contentLength = pdfResponse.headers.get("Content-Length");
      const contentRange = pdfResponse.headers.get("Content-Range");
      if (contentLength) headers.set("Content-Length", contentLength);
      if (contentRange) headers.set("Content-Range", contentRange);
      return new Response(pdfResponse.body, { status: pdfResponse.status, headers });
    }

    if (action === "save_thumbnail") {
      const fileId = String(body?.file_id ?? "");
      const folderId = String(body?.folder_id ?? "");
      const imageBase64 = String(body?.image_base64 ?? "");
      if (!/^mega(?:2|3|4|5)?_[A-Za-z0-9_-]{8,30}$/.test(fileId) || (!decodeVirtualMegaFolderId(folderId) && !decodeMegaPathId(folderId))) return json({ error: "Invalid MEGA document or module folder." }, 400);
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!rootId) return json({ error: "Drive folder is not configured." }, 503);
      const token = await googleAccessToken();
      await saveDriveThumbnail(fileId, folderId, imageBase64, token, rootId);
      return json({ saved: true });
    }

    if (action === "thumbnail") {
      const fileId = String(body?.file_id ?? "");
      const folderId = String(body?.folder_id ?? "");
      if (!/^[a-zA-Z0-9_-]{10,200}$/.test(fileId) || !/^[a-zA-Z0-9_-]{10,200}$/.test(folderId)) {
        return json({ error: "Invalid PDF or module folder." }, 400);
      }
      const token = await googleAccessToken();
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!rootId) return json({ error: "Drive folder is not configured." }, 503);

      if (/^mega(?:2|3|4|5)?_[A-Za-z0-9_-]{8,30}$/.test(fileId)) {
        await getMegaDocumentForThumbnail(fileId, folderId);
        const thumbnailFolderId = await getOrCreateThumbnailFolder(rootId, token);
        const thumbnailName = fileId + ".jpg";
        const matches = await listDriveAll(
          "'" + thumbnailFolderId + "' in parents and name = '" + thumbnailName + "' and trashed = false",
          token,
          "id,name,mimeType",
          10,
        );
        const thumbnail = matches.find((item: any) => item.mimeType === "image/jpeg");
        if (!thumbnail?.id) return json({ error: "A thumbnail has not been generated for this document yet." }, 404);
        const imageResponse = await fetch(
          "https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(String(thumbnail.id)) + "?alt=media",
          { headers: { Authorization: "Bearer " + token } },
        );
        if (!imageResponse.ok || !imageResponse.body) return json({ error: "Google Drive could not provide this thumbnail." }, 502);
        const headers = new Headers(cors);
        headers.set("Content-Type", "image/jpeg");
        headers.set("Cache-Control", "private, max-age=86400");
        return new Response(imageResponse.body, { status: 200, headers });
      }
      const folderResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(folderId) + "?fields=id,mimeType,parents&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!folderResponse.ok) return json({ error: "Module folder not found." }, 404);
      const folder = await folderResponse.json();
      if (folder.mimeType !== "application/vnd.google-apps.folder" || !(await moduleRootForFolder(folderId, token, rootId))) {
        return json({ error: "Invalid module folder." }, 403);
      }
      const fileResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) + "?fields=id,mimeType,parents,thumbnailLink&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!fileResponse.ok) return json({ error: "PDF not found." }, 404);
      const file = await fileResponse.json();
      if (file.mimeType !== "application/pdf" || !(file.parents ?? []).includes(folderId)) {
        return json({ error: "This PDF does not belong to the selected module folder." }, 403);
      }
      if (!file.thumbnailLink) return json({ error: "A preview is not available for this PDF." }, 404);
      const imageResponse = await fetch(file.thumbnailLink, { headers: { Authorization: "Bearer " + token } });
      if (!imageResponse.ok || !imageResponse.body) return json({ error: "Google Drive could not provide the PDF preview." }, 502);
      const contentType = imageResponse.headers.get("Content-Type") ?? "image/jpeg";
      if (!contentType.startsWith("image/")) return json({ error: "Google Drive returned an invalid preview." }, 502);
      const headers = new Headers(cors);
      headers.set("Content-Type", contentType);
      headers.set("Cache-Control", "private, max-age=86400");
      return new Response(imageResponse.body, { status: 200, headers });
    }

    if (action === "download_drive_pdf") {
      const fileId = String(body?.file_id ?? "");
      const folderId = String(body?.folder_id ?? "");
      if (!/^[a-zA-Z0-9_-]{10,200}$/.test(fileId) || !/^[a-zA-Z0-9_-]{10,200}$/.test(folderId)) {
        return json({ error: "Invalid PDF or module folder." }, 400);
      }
      if (/^mega(?:2|3|4|5)?_/.test(fileId)) {
        const file = await getMegaFile(fileId, folderId);
        return await megaPdfResponse(file, true);
      }
      const token = await googleAccessToken();
      const rootId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!rootId) return json({ error: "Drive folder is not configured." }, 503);
      const folderResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(folderId) + "?fields=id,mimeType,parents&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!folderResponse.ok) return json({ error: "Module folder not found." }, 404);
      const folder = await folderResponse.json();
      if (folder.mimeType !== "application/vnd.google-apps.folder" || !(await moduleRootForFolder(folderId, token, rootId))) {
        return json({ error: "Invalid module folder." }, 403);
      }
      const fileResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) + "?fields=id,name,mimeType,parents,size&supportsAllDrives=true", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!fileResponse.ok) return json({ error: "PDF not found." }, 404);
      const file = await fileResponse.json();
      if (file.mimeType !== "application/pdf" || !(file.parents ?? []).includes(folderId)) {
        return json({ error: "This PDF does not belong to the selected module folder." }, 403);
      }
      const pdfResponse = await fetch("https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) + "?alt=media", {
        headers: { Authorization: "Bearer " + token },
      });
      if (!pdfResponse.ok || !pdfResponse.body) return json({ error: "Google Drive could not provide this PDF." }, 502);
      const safeName = String(file.name || "study-material.pdf").replace(/[\\/:*?"<>|\\r\\n]/g, "_").slice(0, 180);
      const headers = new Headers(cors);
      headers.set("Content-Type", "application/pdf");
      headers.set("Content-Disposition", 'attachment; filename="' + safeName.replace(/"/g, "") + '"');
      headers.set("Cache-Control", "private, no-store");
      const length = pdfResponse.headers.get("Content-Length") || (file.size ? String(file.size) : null);
      if (length) headers.set("Content-Length", length);
      return new Response(pdfResponse.body, { status: 200, headers });
    }

    if (action === "list") {
      if (!isAdmin) return json({ error: "Administrator access required." }, 403);
      const folderId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!folderId) return json({ error: "Drive folder is not configured." }, 503);
      const token = await googleAccessToken();
      const q = "'" + folderId.replace(/\\/g, "\\\\").replace(/'/g, "\\'") +
        "' in parents and trashed = false and mimeType = 'application/pdf'";
      try {
        const files = await listDriveAll(q, token, "id,name,mimeType,size,modifiedTime");
        return json({ files, nextPageToken: null });
      } catch (error) {
        console.error("Google Drive PDF listing failed", error);
        return json({ error: "Could not list all Drive PDFs." }, 502);
      }
    }

    if (action === "link") {
      if (!isAdmin) return json({ error: "Administrator access required." }, 403);
      const documentId = String(body?.document_id ?? "");
      const fileId = String(body?.file_id ?? "");
      if (!/^[0-9a-f-]{36}$/i.test(documentId) || !/^[a-zA-Z0-9_-]{10,200}$/.test(fileId)) {
        return json({ error: "Invalid document or Drive file ID." }, 400);
      }
      const { data: document } = await admin.from("documents").select("id").eq("id", documentId).maybeSingle();
      if (!document) return json({ error: "Document record not found." }, 404);
      const folderId = Deno.env.get("GOOGLE_DRIVE_FOLDER_ID");
      if (!folderId) return json({ error: "Drive folder is not configured." }, 503);
      const token = await googleAccessToken();
      const fileResponse = await fetch(
        "https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(fileId) +
          "?fields=id,name,mimeType,size,modifiedTime,parents&supportsAllDrives=true",
        { headers: { Authorization: "Bearer " + token } },
      );
      if (!fileResponse.ok) return json({ error: "Drive file not found or not accessible." }, 404);
      const file = await fileResponse.json();
      if (file.mimeType !== "application/pdf" || !(file.parents ?? []).includes(folderId)) {
        return json({ error: "Only PDF files inside the configured study folder can be linked." }, 400);
      }
      const { error: saveError } = await admin.from("document_sources").upsert({
        document_id: documentId,
        provider: "google_drive",
        external_file_id: file.id,
        mime_type: file.mimeType,
        size_bytes: file.size ? Number(file.size) : null,
        drive_modified_at: file.modifiedTime ?? null,
        updated_at: new Date().toISOString(),
      }, { onConflict: "document_id" });
      if (saveError) return json({ error: "Could not save the Drive link." }, 500);
      return json({ linked: true, document_id: documentId, file_name: file.name });
    }

    if (action === "download") {
      const documentId = String(body?.document_id ?? "");
      if (!/^[0-9a-f-]{36}$/i.test(documentId)) return json({ error: "Invalid document." }, 400);
      const { data: document, error: docError } = await admin
        .from("documents").select("id,title,published,module_id").eq("id", documentId).maybeSingle();
      if (docError || !document || (!isAdmin && !document.published)) return json({ error: "Material not found." }, 404);
      const { data: module } = await admin
        .from("modules").select("id,published,qualification_id").eq("id", document.module_id).maybeSingle();
      if (!module || (!isAdmin && !module.published)) return json({ error: "Material not available." }, 404);
      const { data: qualification } = await admin
        .from("qualifications").select("published").eq("id", module.qualification_id).maybeSingle();
      if (!qualification || (!isAdmin && !qualification.published)) return json({ error: "Material not available." }, 404);
      const { data: source, error: sourceError } = await admin
         .from("document_sources").select("provider,external_file_id,mime_type,storage_path,size_bytes").eq("document_id", documentId).maybeSingle();
      if (sourceError || !source || source.mime_type !== "application/pdf") {
        return json({ error: "PDF has not been linked to this material yet." }, 404);
      }
      const safeName = (document.title || "study-material").replace(/[\\/:*?"<>|\r\n]/g, "_").slice(0, 120) + ".pdf";
      const headers = new Headers(cors);
      headers.set("Content-Type", "application/pdf");
      headers.set("Content-Disposition", 'attachment; filename="' + safeName.replace(/"/g, "") + '"');
      headers.set("Cache-Control", "private, no-store");
      if (source.storage_path) {
        const { data: storedPdf, error: storageError } = await admin.storage.from("study-materials").download(source.storage_path);
        if (storageError || !storedPdf) return json({ error: "Stored PDF could not be retrieved." }, 502);
        headers.set("Content-Length", String(storedPdf.size));
        return new Response(storedPdf.stream(), { status: 200, headers });
      }
      if (source.provider === "mega" || source.provider === "mega2" || source.provider === "mega3" || source.provider === "mega4" || source.provider === "mega5" || /^mega(?:2|3|4|5)?_/.test(String(source.external_file_id || ""))) {
        const megaFile = await getMegaFile(String(source.external_file_id || ""));
        return await megaPdfResponse(megaFile, true);
      }
      const token = await googleAccessToken();
      const driveResponse = await fetch(
        "https://www.googleapis.com/drive/v3/files/" + encodeURIComponent(source.external_file_id) + "?alt=media",
        { headers: { Authorization: "Bearer " + token } },
      );
      if (!driveResponse.ok || !driveResponse.body) return json({ error: "Drive could not provide this PDF." }, 502);
      const length = driveResponse.headers.get("Content-Length") || (source.size_bytes ? String(source.size_bytes) : null);
      if (length) headers.set("Content-Length", length);
      return new Response(driveResponse.body, { status: 200, headers });
    }

    return json({ error: "Unknown action." }, 400);
  } catch (error) {
    console.error("drive-materials:", error);
    return json({ error: "The materials service could not complete the request." }, 500);
  }
});

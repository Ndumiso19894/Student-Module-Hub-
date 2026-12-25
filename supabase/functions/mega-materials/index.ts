// MEGA-only study document gateway.
// Google Drive is intentionally not used by this function.
// Required secrets: SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY,
// MEGA_EMAIL, MEGA_PASSWORD, MEGA2_EMAIL, MEGA2_PASSWORD, MEGA3_EMAIL, MEGA3_PASSWORD, MEGA4_EMAIL, MEGA4_PASSWORD, MEGA5_EMAIL, MEGA5_PASSWORD, MEGA6_EMAIL, MEGA6_PASSWORD, MEGA7_EMAIL, MEGA7_PASSWORD, MEGA8_EMAIL, MEGA8_PASSWORD, MEGA9_EMAIL, MEGA9_PASSWORD.
// Each configured account is independently checked before it is used.
import { createClient } from "@supabase/supabase-js";
import { Storage } from "megajs";
import { PDFDocument } from "npm:pdf-lib@1.17.1";
import { createExactRangeStream } from "./range_stream.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info, range",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Expose-Headers": "Accept-Ranges, Content-Length, Content-Range, Content-Disposition, X-File-Size",
};
const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { ...cors, "Content-Type": "application/json" } });

const MEGA_LIBRARY_ROOT = (Deno.env.get("MEGA_LIBRARY_ROOT") || "student-module-hub").replace(/^\/+|\/+$/g, "");
const ACCOUNTS = ["mega", "mega2", "mega3", "mega4", "mega5", "mega6", "mega7", "mega8", "mega9"] as const;
type MegaAccount = typeof ACCOUNTS[number];
const MAX_RANGE_BYTES = 1024 * 1024;

function accountPrefix(account: MegaAccount): string {
  return account === "mega" ? "MEGA" : account.toUpperCase();
}
function accountConfigured(account: MegaAccount): boolean {
  const prefix = accountPrefix(account);
  return Boolean(Deno.env.get(prefix + "_EMAIL") && Deno.env.get(prefix + "_PASSWORD"));
}
async function getStorage(account: MegaAccount): Promise<any> {
  if (!accountConfigured(account)) throw new Error(accountPrefix(account) + " is not configured.");
  const prefix = accountPrefix(account);
  const storage = new Storage({
    email: Deno.env.get(prefix + "_EMAIL")!,
    password: Deno.env.get(prefix + "_PASSWORD")!,
    userAgent: "StudentModuleHub/2.0",
  });
  return await storage.ready;
}
function megaId(nodeId: string, account: MegaAccount): string {
  return (account === "mega" ? "mega_" : account + "_") + nodeId;
}
function decodeMegaId(value: string): { nodeId: string; account: MegaAccount } | null {
  const match = /^(mega(?:[2-9])?)_([A-Za-z0-9_-]{8,30})$/.exec(value);
  if (!match) return null;
  return { nodeId: match[2], account: match[1] as MegaAccount };
}
function decodeMegaFilePath(value: string): { path: string; account: MegaAccount } | null {
  const match = /^(mega(?:[2-9])?)_path_([A-Za-z0-9_-]{8,240})$/.exec(value);
  if (!match) return null;
  try {
    const encoded = match[2].replace(/-/g, "+").replace(/_/g, "/");
    const binary = atob(encoded + "=".repeat((4 - encoded.length % 4) % 4));
    const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0));
    const path = new TextDecoder().decode(bytes);
    const parts = path.split("/");
    if (!path || path.startsWith("/") || parts.some((part) => !part || part === "." || part === "..")) return null;
    return { path, account: match[1] as MegaAccount };
  } catch {
    return null;
  }
}
function encodeVirtualFolderId(moduleName: string, relativePath: string): string {
  const raw = moduleName + "\n" + relativePath;
  const bytes = new TextEncoder().encode(raw);
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  const prefix = relativePath ? "dir_" : "module_";
  return prefix + btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function decodeVirtualFolderId(value: string): { moduleName: string; relativePath: string } | null {
  const match = /^(module|dir)_([A-Za-z0-9_-]{4,2048})$/.exec(value);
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
function encodeModuleId(name: string): string {
  return encodeVirtualFolderId(name, "");
}
function sameDirectoryName(actual: unknown, expected: unknown): boolean {
  const normalize = (value: unknown) => String(value || "").trim().normalize("NFKC").toLocaleUpperCase();
  return normalize(actual) === normalize(expected);
}
async function getLibraryRoot(account: MegaAccount): Promise<any> {
  const storage = await getStorage(account);
  const root = storage.navigate(MEGA_LIBRARY_ROOT);
  if (!root || !root.directory || !Array.isArray(root.children)) {
    throw new Error("The MEGA study library folder is unavailable.");
  }
  return { storage, root };
}
function findNode(root: any, nodeId: string): any | null {
  const stack = [root];
  let visited = 0;
  while (stack.length && visited < 30000) {
    const current = stack.pop();
    visited++;
    if (String(current?.nodeId || "") === nodeId) return current;
    if (current?.directory && Array.isArray(current.children)) {
      for (const child of current.children) stack.push(child);
    }
  }
  return null;
}
function safeDocumentName(value: string): string {
  return String(value || "study-material").replace(/[\\/:*?"<>|\r\n]/g, "_").slice(0, 180);
}
function documentHeaders(name: string, mimeType: string, totalSize: number, start: number, end: number): Headers {
  const safeName = safeDocumentName(name);
  const asciiName = safeName.replace(/[^\x20-\x7E]/g, "_").replace(/["\\]/g, "_");
  const utf8Name = encodeURIComponent(safeName).replace(/['()*]/g, (char) =>
    "%" + char.charCodeAt(0).toString(16).toUpperCase()
  );
  const safeMime = /^[A-Za-z0-9!#$&^_.+-]+\/[A-Za-z0-9!#$&^_.+-]+$/.test(mimeType)
    ? mimeType
    : "application/octet-stream";
  const headers = new Headers(cors);
  headers.set("Content-Type", safeMime);
  headers.set("Content-Disposition", "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + utf8Name);
  headers.set("Cache-Control", "private, no-store, no-transform");
  headers.set("Accept-Ranges", "bytes");
  headers.set("Content-Length", String(end - start + 1));
  headers.set("Content-Range", "bytes " + start + "-" + end + "/" + totalSize);
  headers.set("X-File-Size", String(totalSize));
  return headers;
}
function validateRange(startValue: unknown, endValue: unknown, totalSize: number): { start: number; end: number; length: number } {
  const start = Number(startValue);
  const end = Number(endValue);
  if (!Number.isSafeInteger(totalSize) || totalSize < 1 ||
      !Number.isSafeInteger(start) || !Number.isSafeInteger(end) ||
      start < 0 || end < start || end >= totalSize) {
    throw new Error("Invalid document byte range.");
  }
  const length = end - start + 1;
  if (length > MAX_RANGE_BYTES) throw new Error("Requested download block is too large.");
  return { start, end, length };
}
async function getMegaFile(fileId: string, folderId?: string): Promise<{ file: any; account: MegaAccount }> {
  const nodeRef = decodeMegaId(fileId);
  const pathRef = decodeMegaFilePath(fileId);
  const reference = nodeRef || pathRef;
  if (!reference) throw new Error("Invalid MEGA document reference.");
  const { root } = await getLibraryRoot(reference.account);
  const file = "nodeId" in reference
    ? findNode(root, reference.nodeId)
    : root && (await getStorage(reference.account)).navigate(MEGA_LIBRARY_ROOT + "/" + reference.path);
  if (!file || file.directory) {
    throw new Error("File not found in the selected MEGA library.");
  }
  if (folderId) {
    const virtualFolder = decodeVirtualFolderId(folderId);
    if (virtualFolder) {
      let folder = root.children.find((item: any) =>
        item.directory && sameDirectoryName(item.name, virtualFolder.moduleName)
      );
      for (const segment of virtualFolder.relativePath ? virtualFolder.relativePath.split("/") : []) {
        folder = folder?.children?.find((item: any) => item.directory && sameDirectoryName(item.name, segment));
      }
      if (!folder || !folder.directory ||
          !Array.isArray(folder.children) ||
          !folder.children.some((child: any) => String(child.nodeId) === String(file.nodeId))) {
        throw new Error("This file does not belong to the selected MEGA folder.");
      }
    } else {
      const folderRef = decodeMegaId(folderId);
      if (!folderRef || folderRef.account !== reference.account) throw new Error("Invalid MEGA folder reference.");
      const folder = findNode(root, folderRef.nodeId);
      if (!folder || !folder.directory ||
          !Array.isArray(folder.children) ||
          !folder.children.some((child: any) => String(child.nodeId) === String(file.nodeId))) {
        throw new Error("This file does not belong to the selected folder.");
      }
    }
  }
  return { file, account: reference.account };
}
async function buildRecentModuleList(admin: any): Promise<Response> {
  // Homepage recents are sourced from the collector's indexed upload metadata.
  // Do not perform live MEGA logins here: nine-account scans exceed the Edge
  // Function CPU budget and prevent the homepage from receiving its feed.
  const { data, error } = await admin.rpc("get_module_recent_uploads");
  if (error) {
    console.error("MEGA recent-upload lookup failed", error);
    return json({ error: "Recent module updates are temporarily unavailable." }, 503);
  }
  const folders = (Array.isArray(data) ? data : [])
    .map((row: any) => {
      const name = String(row.module_folder || "").trim();
      const modifiedTime = row.latest_upload ? new Date(row.latest_upload).toISOString() : "";
      return name ? {
        id: encodeModuleId(name),
        name,
        mimeType: "application/vnd.google-apps.folder",
        modifiedTime,
        provider: "mega",
      } : null;
    })
    .filter(Boolean)
    .sort((a: any, b: any) => String(b.modifiedTime).localeCompare(String(a.modifiedTime)));
  return json({ folders, nextPageToken: null, providers: ["mega"], source: "collector_upload_index" });
}

async function buildModuleList(admin: any): Promise<Response> {
  // Read the recent-upload index independently; MEGA scans are deliberately
  // sequential so only one account's MEGAJS filesystem snapshot is live at a time.
  const recentResultPromise = admin.rpc("get_module_recent_uploads");
  const merged = new Map<string, Set<MegaAccount>>();
  const accountScan: Array<{ account: MegaAccount; status: string; folderCount: number; error?: string }> = [];

  for (const account of ACCOUNTS) {
    if (!accountConfigured(account)) {
      accountScan.push({ account, status: "not_configured", folderCount: 0 });
      console.warn("MEGA module diagnostic", { account, configured: false });
      continue;
    }
    console.info("MEGA module diagnostic", { account, configured: true, stage: "connecting" });
    try {
      // Keep the large MEGAJS tree inside this scope. Return only folder names,
      // never the storage object or its full node tree.
      const folders = await (async () => {
        const storage = await getStorage(account);
        console.info("MEGA module diagnostic", { account, stage: "authenticated" });
        await storage.reload();
        console.info("MEGA module diagnostic", { account, stage: "reloaded" });
        const root = storage.navigate(MEGA_LIBRARY_ROOT);
        if (!root || !root.directory || !Array.isArray(root.children)) {
          throw new Error("The MEGA study library folder is unavailable.");
        }
        return root.children
          .filter((entry: any) => entry.directory)
          .map((item: any) => String(item.name || "").trim())
          .filter(Boolean);
      })();
      for (const name of folders) {
        if (!merged.has(name)) merged.set(name, new Set<MegaAccount>());
        merged.get(name)!.add(account);
      }
      accountScan.push({ account, status: "scanned", folderCount: folders.length });
      console.info("MEGA module diagnostic", { account, stage: "complete", immediateFolderCount: folders.length });
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      accountScan.push({ account, status: "failed", folderCount: 0, error: message.slice(0, 240) });
      console.error("MEGA module diagnostic failed", { account, stage: "login_reload_or_root", error: message.slice(0, 240) });
    }
  }

  const recentResult = await recentResultPromise;
  const latestByName = new Map<string, string>();
  if (recentResult.error) console.error("MEGA recent-upload lookup failed", recentResult.error);
  else if (Array.isArray(recentResult.data)) {
    for (const row of recentResult.data) {
      const name = String(row.module_folder || "");
      const stamp = row.latest_upload ? new Date(row.latest_upload).toISOString() : "";
      if (name && stamp) latestByName.set(name, stamp);
    }
  }

  if (merged.size === 0) return json({ error: "No connected MEGA account could list the study library.", account_scan: accountScan }, 503);
  const folders = [...merged.entries()].map(([name, accounts]) => ({
    id: encodeModuleId(name),
    name,
    mimeType: "application/vnd.google-apps.folder",
    modifiedTime: latestByName.get(name) || "",
    provider: "mega",
    accounts: [...accounts],
  })).sort((a, b) =>
    String(b.modifiedTime).localeCompare(String(a.modifiedTime)) || a.name.localeCompare(b.name)
  );
  return json({ folders, nextPageToken: null, providers: ["mega"], account_scan: accountScan });
}
const METADATA_CACHE_MS = 60 * 1000;
async function readMetadataCache(admin: any, key: string): Promise<any | null> {
  try {
    const { data, error } = await admin.from("mega_materials_metadata_cache")
      .select("payload,expires_at").eq("cache_key", key).maybeSingle();
    if (error) {
      console.error("MEGA metadata cache read failed", error);
      return null;
    }
    if (!data || !data.expires_at || new Date(data.expires_at).getTime() <= Date.now()) return null;
    return data.payload ?? null;
  } catch (error) {
    console.error("MEGA metadata cache read failed", error);
    return null;
  }
}
async function writeMetadataCache(admin: any, key: string, payload: any): Promise<void> {
  try {
    const now = new Date();
    const { error } = await admin.from("mega_materials_metadata_cache").upsert({
      cache_key: key,
      payload,
      expires_at: new Date(now.getTime() + METADATA_CACHE_MS).toISOString(),
      updated_at: now.toISOString(),
    }, { onConflict: "cache_key" });
    if (error) console.error("MEGA metadata cache write failed", error);
  } catch (error) {
    console.error("MEGA metadata cache write failed", error);
  }
}

let moduleListCache: { expiresAt: number; payload: any } | null = null;
let moduleListPending: Promise<Response> | null = null;
async function listModules(admin: any, forceRefresh = false): Promise<Response> {
  if (!forceRefresh && moduleListCache && moduleListCache.expiresAt > Date.now()) {
    return json(moduleListCache.payload);
  }
  if (!forceRefresh) {
    const persistent = await readMetadataCache(admin, "modules:v1");
    if (persistent) {
      moduleListCache = { payload: persistent, expiresAt: Date.now() + METADATA_CACHE_MS };
      return json(persistent);
    }
    if (moduleListPending) return (await moduleListPending).clone();
  }
  moduleListPending = buildModuleList(admin);
  try {
    const response = await moduleListPending;
    if (response.ok) {
      const payload = await response.clone().json();
      moduleListCache = { payload, expiresAt: Date.now() + METADATA_CACHE_MS };
      await writeMetadataCache(admin, "modules:v1", payload);
    }
    return response;
  } finally {
    moduleListPending = null;
  }
}

async function buildFolderContents(folderId: string, admin: any): Promise<Response> {
  const virtualFolder = decodeVirtualFolderId(folderId);
  const sources: Array<{ account: MegaAccount; folder: any; moduleName: string; relativePath: string }> = [];

  if (virtualFolder) {
    // Scan one account at a time and retain only the selected folder's shallow
    // child metadata. Do not keep nine complete MEGAJS trees alive together.
    for (const account of ACCOUNTS) {
      if (!accountConfigured(account)) continue;
      try {
        const snapshot = await (async () => {
          const { root } = await getLibraryRoot(account);
          let folder = root.children.find((item: any) =>
            item.directory && sameDirectoryName(item.name, virtualFolder.moduleName)
          );
          for (const segment of virtualFolder.relativePath ? virtualFolder.relativePath.split("/") : []) {
            folder = folder?.children?.find((item: any) => item.directory && sameDirectoryName(item.name, segment));
          }
          if (!folder?.directory || !Array.isArray(folder.children)) return null;
          return {
            name: String(folder.name || ""),
            children: folder.children.map((item: any) => ({
              nodeId: String(item.nodeId || ""), name: String(item.name || ""),
              directory: Boolean(item.directory), size: Number(item.size || 0),
              timestamp: item.timestamp, mime: item.mime, type: item.type,
            })),
          };
        })();
        if (snapshot) sources.push({
          account, folder: snapshot, moduleName: virtualFolder.moduleName,
          relativePath: virtualFolder.relativePath,
        });
      } catch (error) {
        console.error("MEGA folder read failed", { account, error: error instanceof Error ? error.message : String(error) });
      }
    }
  } else {
    const ref = decodeMegaId(folderId);
    if (!ref) return json({ error: "Invalid MEGA folder reference." }, 400);
    const { root } = await getLibraryRoot(ref.account);
    const folder = findNode(root, ref.nodeId);
    if (!folder || !folder.directory || !Array.isArray(folder.children)) {
      return json({ error: "MEGA folder not found." }, 404);
    }
    sources.push({
      account: ref.account,
      folder: {
        name: String(folder.name || ""),
        children: folder.children.map((item: any) => ({
          nodeId: String(item.nodeId || ""), name: String(item.name || ""),
          directory: Boolean(item.directory), size: Number(item.size || 0),
          timestamp: item.timestamp, mime: item.mime, type: item.type,
        })),
      },
      moduleName: "", relativePath: "",
    });
  }
  if (sources.length === 0) return json({ error: "MEGA folder not found." }, 404);

  const folderMap = new Map<string, any>();
  const fileCandidates: Array<{ account: MegaAccount; item: any }> = [];
  for (const source of sources) {
    for (const item of source.folder.children || []) {
      if (item.directory) {
        const key = String(item.name || "").toLocaleLowerCase();
        if (!folderMap.has(key)) {
          const childPath = [source.relativePath, String(item.name || "")].filter(Boolean).join("/");
          folderMap.set(key, source.moduleName
            ? {
                id: encodeVirtualFolderId(source.moduleName, childPath),
                name: String(item.name || ""),
                mimeType: "application/vnd.google-apps.folder",
                modifiedTime: "",
                provider: "mega",
              }
            : {
                id: megaId(String(item.nodeId || ""), source.account),
                name: String(item.name || ""),
                mimeType: "application/vnd.google-apps.folder",
                modifiedTime: "",
                provider: "mega",
              });
        }
      } else if (!item.directory) {
        fileCandidates.push({ account: source.account, item });
      }
    }
  }

  const files: any[] = [];
  if (virtualFolder) {
    const prefix = virtualFolder.moduleName +
      (virtualFolder.relativePath ? "/" + virtualFolder.relativePath : "") + "/";
    const { data: uploadRows, error: uploadIndexError } = await admin.rpc(
      "get_mega_folder_upload_index",
      { p_relative_prefix: prefix },
    );
    if (uploadIndexError) console.error("MEGA folder upload index unavailable", uploadIndexError);

    const latestByFile = new Map<string, { account: MegaAccount; latestUpload: string }>();
    if (Array.isArray(uploadRows)) {
      for (const row of uploadRows) {
        const relativePath = String(row.relative_path || "");
        if (!relativePath.startsWith(prefix)) continue;
        const name = relativePath.slice(prefix.length);
        if (!name || name.includes("/")) continue;
        const size = Number(row.file_size_bytes || 0);
        const key = name.toLocaleLowerCase() + "|" + size;
        const remotePath = String(row.remote_path || "");
        const account: MegaAccount = (remotePath.match(/^mega(?:[2-9])?:/)?.[0].slice(0, -1) || "mega") as MegaAccount;
        const latestUpload = row.latest_upload ? new Date(row.latest_upload).toISOString() : "";
        const previous = latestByFile.get(key);
        if (!previous || latestUpload > previous.latestUpload) {
          latestByFile.set(key, { account, latestUpload });
        }
      }
    }

    const candidatesByKey = new Map<string, Array<{ account: MegaAccount; item: any }>>();
    for (const candidate of fileCandidates) {
      const key = String(candidate.item.name || "").toLocaleLowerCase() + "|" + Number(candidate.item.size || 0);
      if (!candidatesByKey.has(key)) candidatesByKey.set(key, []);
      candidatesByKey.get(key)!.push(candidate);
    }
    for (const [key, candidates] of candidatesByKey) {
      const indexed = latestByFile.get(key);
      const chosen = (indexed && candidates.find((candidate) => candidate.account === indexed.account)) ||
        candidates.find((candidate) => candidate.account === "mega2") ||
        candidates.find((candidate) => candidate.account === "mega3") ||
        candidates.find((candidate) => candidate.account === "mega4") ||
        candidates.find((candidate) => candidate.account === "mega5") ||
        candidates.find((candidate) => candidate.account === "mega6") ||
        candidates.find((candidate) => candidate.account === "mega7") ||
        candidates.find((candidate) => candidate.account === "mega8") ||
        candidates.find((candidate) => candidate.account === "mega9") ||
        candidates[0];
      files.push({
        id: megaId(String(chosen.item.nodeId || ""), chosen.account),
        name: String(chosen.item.name || ""),
        mimeType: String((chosen.item as any).mime || "application/octet-stream"),
        size: String(chosen.item.size || 0),
        modifiedTime: indexed?.latestUpload ||
          (chosen.item.timestamp ? new Date(Number(chosen.item.timestamp) * 1000).toISOString() : ""),
        provider: "mega",
      });
    }
  } else {
    for (const candidate of fileCandidates) {
      files.push({
        id: megaId(String(candidate.item.nodeId || ""), candidate.account),
        name: String(candidate.item.name || ""),
        mimeType: String((candidate.item as any).mime || "application/octet-stream"),
        size: String(candidate.item.size || 0),
        modifiedTime: candidate.item.timestamp ? new Date(Number(candidate.item.timestamp) * 1000).toISOString() : "",
        provider: "mega",
      });
    }
  }

  const folders = [...folderMap.values()].sort((a, b) => a.name.localeCompare(b.name));
  files.sort((a, b) => a.name.localeCompare(b.name));
  const currentName = virtualFolder
    ? (virtualFolder.relativePath.split("/").pop() || virtualFolder.moduleName)
    : String(sources[0].folder.name || "");
  return json({
    folder: { id: folderId, name: currentName },
    folders,
    files,
    nextPageToken: null,
    provider: "mega",
  });
}
// Folder metadata is cached in the database across Edge Function cold starts,
// and in memory for requests handled by the same warm instance.
const folderListCache = new Map<string, { expiresAt: number; payload: any }>();
const folderListPending = new Map<string, Promise<Response>>();
async function folderContents(folderId: string, admin: any, forceRefresh = false): Promise<Response> {
  const cacheKey = "folder:v1:" + folderId;
  if (!forceRefresh) {
    const cached = folderListCache.get(folderId);
    if (cached && cached.expiresAt > Date.now()) return json(cached.payload);
    const persistent = await readMetadataCache(admin, cacheKey);
    if (persistent) {
      folderListCache.set(folderId, { payload: persistent, expiresAt: Date.now() + METADATA_CACHE_MS });
      return json(persistent);
    }
    const pending = folderListPending.get(folderId);
    if (pending) return (await pending).clone();
  }
  const request = buildFolderContents(folderId, admin);
  folderListPending.set(folderId, request);
  try {
    const response = await request;
    if (response.ok) {
      const payload = await response.clone().json();
      folderListCache.set(folderId, { payload, expiresAt: Date.now() + METADATA_CACHE_MS });
      await writeMetadataCache(admin, cacheKey, payload);
    }
    return response;
  } finally {
    folderListPending.delete(folderId);
  }
}

async function documentAccess(admin: any, documentId: string, isAdmin: boolean): Promise<{ document: any; source: any } | Response> {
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
    .from("document_sources").select("provider,external_file_id,mime_type,storage_path,size_bytes")
    .eq("document_id", documentId).maybeSingle();
  if (sourceError || !source || typeof source.mime_type !== "string" || !source.mime_type.trim()) {
    return json({ error: "This document has not been linked to a downloadable file." }, 404);
  }
  return { document, source };
}
async function documentInfo(admin: any, documentId: string, isAdmin: boolean): Promise<Response> {
  const resolved = await documentAccess(admin, documentId, isAdmin);
  if (resolved instanceof Response) return resolved;
  const { document, source } = resolved;
  if (source.provider === "mega") {
    const { file } = await getMegaFile(String(source.external_file_id || ""));
    return json({ document_id: document.id, title: document.title, name: String(file.name || document.title), mime_type: source.mime_type, size: Number(file.size || 0), provider: "mega" });
  }
  if (source.storage_path) {
    const name = String(source.storage_path).split("/").pop() || document.title;
    return json({ document_id: document.id, title: document.title, name, mime_type: source.mime_type, size: Number(source.size_bytes || 0), provider: "legacy_archive" });
  }
  return json({ error: "This older Google Drive document has not been migrated to MEGA." }, 410);
}
async function streamDocumentChunk(admin: any, documentId: string, isAdmin: boolean, startValue: unknown, endValue: unknown): Promise<Response> {
  const resolved = await documentAccess(admin, documentId, isAdmin);
  if (resolved instanceof Response) return resolved;
  const { document, source } = resolved;
  if (source.provider === "mega") {
    const { file } = await getMegaFile(String(source.external_file_id || ""));
    const size = Number(file.size || 0);
    const range = validateRange(startValue, endValue, size);
    const body = await createExactRangeStream(
      file.download({ start: range.start, end: range.end }),
      range.length,
      range.start === 0,
    );
    return new Response(body, { status: 206, headers: documentHeaders(String(file.name || document.title), source.mime_type, size, range.start, range.end) });
  }
  if (source.storage_path) {
    const { data: blob, error } = await admin.storage.from("study-materials").download(source.storage_path);
    if (error || !blob) return json({ error: "The archived PDF could not be retrieved." }, 502);
    const size = blob.size;
    const range = validateRange(startValue, endValue, size);
    return new Response(blob.slice(range.start, range.end + 1).stream(), {
      status: 206,
      headers: documentHeaders(String(source.storage_path).split("/").pop() || document.title, source.mime_type, size, range.start, range.end),
    });
  }
  return json({ error: "This older Google Drive document has not been migrated to MEGA." }, 410);
}
async function streamMegaFileChunk(fileId: string, folderId: string, startValue: unknown, endValue: unknown): Promise<Response> {
  const { file } = await getMegaFile(fileId, folderId);
  const size = Number(file.size || 0);
  const range = validateRange(startValue, endValue, size);
  const body = await createExactRangeStream(
    file.download({ start: range.start, end: range.end }),
    range.length,
    range.start === 0,
  );
  return new Response(body, { status: 206, headers: documentHeaders(file.name, String((file as any).mime || (file as any).type || "application/octet-stream"), size, range.start, range.end) });
}


async function publicPdfPreview(fileId: string, folderId: string): Promise<Response> {
  const { file } = await getMegaFile(fileId, folderId);
  const mime = String((file as any).mime || (file as any).type || "").toLowerCase();
  const name = String(file.name || "study-material.pdf");
  if (mime !== "application/pdf" && !/\.pdf$/i.test(name)) {
    return json({ error: "Preview is available for PDF documents only." }, 415);
  }
  const size = Number(file.size || 0);
  const maxPreviewSourceBytes = 60 * 1024 * 1024;
  if (!Number.isSafeInteger(size) || size < 1) return json({ error: "The PDF size is unavailable." }, 422);
  if (size > maxPreviewSourceBytes) return json({ error: "This PDF is too large to prepare a safe five-page preview. Please contact support." }, 413);
  const chunks: Uint8Array[] = [];
  let received = 0;
  for await (const value of file.download({ start: 0, end: size - 1 })) {
    const chunk = new Uint8Array(value);
    received += chunk.length;
    if (received > size) throw new Error("MEGA returned more data than the PDF file size.");
    chunks.push(chunk);
  }
  if (received !== size) throw new Error("The PDF download was incomplete while preparing its preview.");
  const sourceBytes = new Uint8Array(received);
  let offset = 0;
  for (const chunk of chunks) { sourceBytes.set(chunk, offset); offset += chunk.length; }
  if (new TextDecoder().decode(sourceBytes.subarray(0, 5)) !== "%PDF-") {
    return json({ error: "The selected file is not a valid PDF." }, 415);
  }
  const sourcePdf = await PDFDocument.load(sourceBytes, { ignoreEncryption: true, updateMetadata: false });
  const pageCount = sourcePdf.getPageCount();
  if (pageCount < 1) return json({ error: "This PDF does not contain any pages." }, 422);
  const previewPdf = await PDFDocument.create();
  const pageIndexes = Array.from({ length: Math.min(5, pageCount) }, (_, index) => index);
  const pages = await previewPdf.copyPages(sourcePdf, pageIndexes);
  for (const page of pages) previewPdf.addPage(page);
  const previewBytes = await previewPdf.save({ useObjectStreams: true });
  const headers = new Headers(cors);
  headers.set("Content-Type", "application/pdf");
  headers.set("Content-Disposition", "inline; filename=\"" + safeDocumentName(name) + "\"");
  headers.set("Cache-Control", "public, max-age=300");
  headers.set("Content-Length", String(previewBytes.length));
  const previewBody = new Uint8Array(previewBytes.byteLength);
  previewBody.set(previewBytes);
  return new Response(previewBody.buffer, { status: 200, headers });
}


Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "Method not allowed." }, 405);

  try {
    const body = await req.json().catch(() => null);
    if (!body || typeof body !== "object") return json({ error: "Invalid request." }, 400);
    const action = String(body.action || "");
    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // These three read-only actions expose only module metadata, folder listings,
    // or a server-trimmed PDF containing at most the first five pages.
    if (action === "public_modules") {
      return await buildRecentModuleList(admin);
    }
    if (action === "public_folder_contents" || action === "public_pdf_preview") {
      const folderId = String(body.folder_id || "");
      const virtualFolder = decodeVirtualFolderId(folderId);
      if (!virtualFolder) return json({ error: "Public access is limited to recently updated modules." }, 403);
      // Public previews are restricted to modules present in the collector's
      // stored-upload index. Do not invoke a full nine-account MEGA scan here.
      const { data: recentModules, error: recentError } = await admin.rpc("get_module_recent_uploads");
      if (recentError) return json({ error: "Recent module access could not be verified." }, 503);
      const allowed = (Array.isArray(recentModules) ? recentModules : [])
        .some((row: any) => String(row.module_folder || "") === virtualFolder.moduleName);
      if (!allowed) return json({ error: "This module requires a student account. Sign in to browse the full module library." }, 403);
      if (action === "public_folder_contents") {
        return await folderContents(folderId, admin, body.force_refresh === true);
      }
      const fileId = String(body.file_id || "");
      if (!/^(mega(?:[2-9])?_[A-Za-z0-9_-]{8,30})$/.test(fileId)) {
        return json({ error: "Invalid PDF preview reference." }, 400);
      }
      return await publicPdfPreview(fileId, folderId);
    }

    const authHeader = req.headers.get("Authorization") || "";
    if (!authHeader.startsWith("Bearer ")) return json({ error: "Sign-in required." }, 401);
    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } = await userClient.auth.getUser();
    if (userError || !userData.user) return json({ error: "Invalid or expired session." }, 401);

    const { data: profile, error: profileError } = await admin
      .from("profiles").select("role").eq("id", userData.user.id).maybeSingle();
    if (profileError || !profile) return json({ error: "Account profile unavailable." }, 403);
    const isAdmin = profile.role === "admin";

    // The Android client sends only { action: "modules" }. Always bypass both
    // the in-isolate and persistent metadata caches for authenticated module
    // list requests, otherwise newly added MEGA folders remain invisible.
    if (action === "modules") return await listModules(admin, true);
    if (action === "folder_contents") {
      const folderId = String(body.folder_id || "");
      if (!/^(module_[A-Za-z0-9_-]{4,240}|dir_[A-Za-z0-9_-]{4,240}|mega(?:[2-9])?_[A-Za-z0-9_-]{8,30})$/.test(folderId)) {
        return json({ error: "Invalid MEGA folder reference." }, 400);
      }
      return await folderContents(folderId, admin, body.force_refresh === true);
    }
    if (action === "file_info") {
      const fileId = String(body.file_id || "");
      const folderId = String(body.folder_id || "");
      const { file } = await getMegaFile(fileId, folderId);
      return json({ file_id: fileId, name: String(file.name || "study-material"), mime_type: String((file as any).mime || (file as any).type || "application/octet-stream"), size: Number(file.size || 0) });
    }
    if (action === "download_chunk") {
      return await streamMegaFileChunk(
        String(body.file_id || ""),
        String(body.folder_id || ""),
        body.start,
        body.end,
      );
    }
    if (action === "document_info") {
      return await documentInfo(admin, String(body.document_id || ""), isAdmin);
    }
    if (action === "document_chunk") {
      return await streamDocumentChunk(
        admin,
        String(body.document_id || ""),
        isAdmin,
        body.start,
        body.end,
      );
    }
    return json({ error: "Unknown MEGA materials action." }, 400);
  } catch (error) {
    console.error("mega-materials request failed", error);
    const message = error instanceof Error ? error.message : "The MEGA materials request failed.";
    return json({ error: message }, 502);
  }
});

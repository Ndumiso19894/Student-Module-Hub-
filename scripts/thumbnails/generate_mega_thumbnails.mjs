import { Storage } from "megajs";
import { createWriteStream } from "node:fs";
import { mkdir, mkdtemp, readFile, writeFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import path from "node:path";
import { pipeline } from "node:stream/promises";
import { spawn } from "node:child_process";

const ROOT = (process.env.MEGA_LIBRARY_ROOT || "student-module-hub").replace(/^\/+|\/+$/g, "");
const OUTPUT = process.env.THUMBNAIL_OUTPUT_DIR || "thumbnail-output";
const EXISTING_FILE_LIST = process.env.THUMBNAIL_EXISTING_FILES || "thumbnail-existing-files.txt";
const MANIFEST_PATH = path.join(OUTPUT, "thumbnail-manifest.json");
const DRIVE_ROOT_ID = process.env.DRIVE_ROOT_ID || "";
const THUMBNAIL_REMOTE = process.env.THUMBNAIL_REMOTE || "gdrive_imports:Student Module Hub Thumbnails";
const EXTENSIONS = new Set([
  ".pdf", ".doc", ".docx", ".ppt", ".pptx", ".xls", ".xlsx", ".csv", ".txt",
  ".rtf", ".odt", ".ods", ".odp", ".epub", ".jpg", ".jpeg", ".png", ".webp", ".gif",
]);
const SENSITIVE_FILE = /vpn|credential|secret|token|session|password|private.?key/i;
const SENSITIVE_FOLDER = /(^|\/)(vpn|config|configs|credential|credentials|secret|secrets|token|tokens|session|sessions|auth)(\/|$)/i;
const ACCOUNTS = [
  ["mega", process.env.MEGA_EMAIL, process.env.MEGA_PASSWORD],
  ["mega2", process.env.MEGA2_EMAIL, process.env.MEGA2_PASSWORD],
  ["mega3", process.env.MEGA3_EMAIL, process.env.MEGA3_PASSWORD],
  ["mega4", process.env.MEGA4_EMAIL, process.env.MEGA4_PASSWORD],
  ["mega5", process.env.MEGA5_EMAIL, process.env.MEGA5_PASSWORD],
  ["mega6", process.env.MEGA6_EMAIL, process.env.MEGA6_PASSWORD],
  ["mega7", process.env.MEGA7_EMAIL, process.env.MEGA7_PASSWORD],
];

function withTimeout(promise, timeoutMs, label) {
  let timer;
  return Promise.race([
    promise,
    new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error(label + " timed out after " + Math.round(timeoutMs / 1000) + " seconds")), timeoutMs);
    }),
  ]).finally(() => clearTimeout(timer));
}

function run(command, args, timeoutMs = 120000) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { stdio: "inherit" });
    const timer = setTimeout(() => {
      child.kill("SIGKILL");
      reject(new Error(command + " timed out after " + Math.round(timeoutMs / 1000) + " seconds"));
    }, timeoutMs);
    child.once("error", error => { clearTimeout(timer); reject(error); });
    child.once("exit", code => {
      clearTimeout(timer);
      code === 0 ? resolve() : reject(new Error(command + " exited with code " + code));
    });
  });
}

async function collectFiles(folder, account, prefix = "") {
  const found = [];
  const children = folder.children || [];
  console.log("SCAN " + account + ": " + (prefix || ROOT) + " — " + children.length + " entries");
  for (const child of children) {
    const name = String(child.name || "");
    const relative = prefix ? prefix + "/" + name : name;
    if (child.directory) {
      if (!SENSITIVE_FOLDER.test("/" + relative + "/") && !SENSITIVE_FILE.test(name)) {
        found.push(...await collectFiles(child, account, relative));
      }
      continue;
    }
    const ext = path.extname(name).toLowerCase();
    if (!EXTENSIONS.has(ext) || SENSITIVE_FILE.test(name) ||
        SENSITIVE_FOLDER.test("/" + prefix + "/") || !child.nodeId) continue;
    found.push({ file: child, account, relative });
  }
  return found;
}

async function main() {
  await mkdir(OUTPUT, { recursive: true });
  let manifest = { version: 1, files: {} };
  try { manifest = JSON.parse(await readFile(MANIFEST_PATH, "utf8")); } catch { /* first run */ }
  if (!manifest.files || typeof manifest.files !== "object") manifest.files = {};
  const existing = new Set((await readFile(EXISTING_FILE_LIST, "utf8").catch(() => ""))
    .split(/\r?\n/).map(x => x.trim()).filter(Boolean));

  const missingCredentials = ACCOUNTS.filter(([, email, password]) => !email || !password).map(([account]) => account);
  if (missingCredentials.length) throw new Error("Thumbnail run blocked: credentials are missing for " + missingCredentials.join(", ") + ". Configure all seven MEGA accounts before generating a complete library.");
  const totals = { scanned: 0, generated: 0, unchanged: 0, failed: 0, accountsUnavailable: [], accounts: {} };

  for (const [account, email, password] of ACCOUNTS) {
    const accountTotals = { status: "connecting", scanned: 0, generated: 0, unchanged: 0, failed: 0, error: null };
    totals.accounts[account] = accountTotals;
    console.log("ACCOUNT START " + account + ": connecting to MEGA");
    let storage;
    try {
      storage = await withTimeout(new Storage({ email, password, userAgent: "StudentModuleHubThumbnailWorker/1.0" }).ready, 120000, account + " MEGA login");
      console.log("ACCOUNT CONNECTED " + account + ": opening library " + ROOT);
      const root = storage.navigate(ROOT);
      if (!root?.directory || !Array.isArray(root.children)) {
        try { await storage.close(); } catch { /* close best-effort */ }
        throw new Error(account + " is missing the configured MEGA library folder: " + ROOT + ". Refusing to report a partial thumbnail run as complete.");
      }
      accountTotals.status = "processing";
      console.log("SCAN START " + account + ": recursive library scan");
      const files = await collectFiles(root, account);
      console.log("SCAN COMPLETE " + account + ": " + files.length + " supported files discovered");
      accountTotals.scanned = files.length;
      totals.scanned += files.length;
      console.log(account + ": " + files.length + " supported documents/images found.");
      for (let offset = 0; offset < files.length; offset += 20) {
        const batch = files.slice(offset, offset + 20);
        console.log("BATCH START " + account + ": files " + (offset + 1) + "-" + (offset + batch.length) + " of " + files.length);
        const pendingNames = [];
        let cursor = 0;
        const worker = async () => {
          while (true) {
            const index = cursor++;
            if (index >= batch.length) return;
            const item = batch[index];
            const id = account + "_" + String(item.file.nodeId);
            const outputName = id + ".jpg";
            const size = Number(item.file.size || 0);
            const timestamp = Number(item.file.timestamp || 0);
            const previous = manifest.files[id];
            if (previous && Number(previous.size) === size &&
                Number(previous.timestamp) === timestamp && existing.has(outputName)) {
              totals.unchanged++;
              accountTotals.unchanged++;
              continue;
            }
            console.log("FILE START " + account + " " + (offset + index + 1) + "/" + files.length + ": " + item.relative);
            const workDir = await mkdtemp(path.join(tmpdir(), "smh-thumb-"));
            const sourcePath = path.join(workDir, "source" + path.extname(item.file.name || ""));
            const outputPath = path.resolve(OUTPUT, outputName);
            try {
              const downloadStream = item.file.download();
              const abort = new AbortController();
              const downloadTimer = setTimeout(() => abort.abort(new Error("MEGA download timed out after 180 seconds")), 180000);
              try {
                await pipeline(downloadStream, createWriteStream(sourcePath), { signal: abort.signal });
              } finally {
                clearTimeout(downloadTimer);
              }
              console.log("DOWNLOAD COMPLETE " + account + ": " + item.relative);
              await run("python3", [
                "scripts/thumbnails/render_thumbnail.py",
                sourcePath,
                outputPath,
                String(item.file.name || "Study document"),
              ], 120000);
              manifest.files[id] = {
                file_name: String(item.file.name || ""),
                relative_path: item.relative,
                size,
                timestamp,
                generated_at: new Date().toISOString(),
              };
              pendingNames.push(outputName);
              totals.generated++;
              accountTotals.generated++;
              console.log("FILE COMPLETE " + account + ": " + item.relative + " (generated " + accountTotals.generated + ")");
            } catch (error) {
              totals.failed++;
              accountTotals.failed++;
              console.error("FILE FAILED " + account + ": " + item.relative + " — " + String(error));
            } finally {
              await rm(workDir, { recursive: true, force: true });
            }
          }
        };
        await Promise.all(Array.from({ length: 3 }, () => worker()));
        if (pendingNames.length > 0) {
          await writeFile(MANIFEST_PATH, JSON.stringify(manifest, null, 2));
          console.log("CHECKPOINT START " + account + ": " + pendingNames.length + " thumbnails; " + (offset + batch.length) + "/" + files.length + " scanned");
          if (!DRIVE_ROOT_ID) throw new Error("DRIVE_ROOT_ID is missing; cannot checkpoint thumbnails to Google Drive.");
          await run("rclone", [
            "--drive-root-folder-id", DRIVE_ROOT_ID,
            "copy", OUTPUT, THUMBNAIL_REMOTE,
            "--include", "*.jpg",
            "--transfers", "4", "--checkers", "8",
            "--retries", "3", "--low-level-retries", "10",
            "--log-level", "INFO",
          ]);
          await run("rclone", [
            "--drive-root-folder-id", DRIVE_ROOT_ID,
            "copyto", MANIFEST_PATH, THUMBNAIL_REMOTE + "/thumbnail-manifest.json",
          ]);
          for (const name of pendingNames) {
            existing.add(name);
            await rm(path.join(OUTPUT, name), { force: true });
          }
        }
        console.log("CHECKPOINT COMPLETE " + account + ": " + (offset + batch.length) + "/" + files.length + " scanned; generated=" + accountTotals.generated + ", unchanged=" + accountTotals.unchanged + ", failed=" + accountTotals.failed);
      }
      accountTotals.status = "complete";
      try { await storage.close(); } catch { /* close best-effort */ }
    } catch (error) {
      accountTotals.status = accountTotals.status === "connecting" ? "unavailable" : "incomplete";
      accountTotals.error = String(error);
      totals.accountsUnavailable.push(account + ": " + String(error));
      console.error("Could not process " + account + ": " + String(error));
    }
  }

  await writeFile(MANIFEST_PATH, JSON.stringify(manifest, null, 2));
  for (const [account, result] of Object.entries(totals.accounts)) {
    console.log("ACCOUNT SUMMARY " + account + ": " + JSON.stringify(result));
  }
  await writeFile(path.join(OUTPUT, "thumbnail-run-summary.json"), JSON.stringify(totals, null, 2));
  if (totals.accountsUnavailable.length) throw new Error("Incomplete thumbnail coverage: " + totals.accountsUnavailable.join("; "));
  console.log(JSON.stringify(totals, null, 2));
  if (totals.generated === 0 && totals.unchanged === 0) {
    throw new Error("No thumbnails were generated or verified. Check account access and library paths.");
  }
  if (totals.failed > 0) {
    console.warn("Some thumbnails failed; successful previews and the manifest are still ready for upload.");
  }
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
});

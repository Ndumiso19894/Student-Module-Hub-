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
const EXTENSIONS = new Set([
  ".pdf", ".doc", ".docx", ".ppt", ".pptx", ".xls", ".xlsx", ".csv", ".txt",
  ".rtf", ".odt", ".ods", ".odp", ".epub", ".jpg", ".jpeg", ".png", ".webp", ".gif",
]);
const SENSITIVE = /vpn|credential|secret|token|session|auth|config|password|private.?key/i;
const ACCOUNTS = [
  ["mega", process.env.MEGA_EMAIL, process.env.MEGA_PASSWORD],
  ["mega2", process.env.MEGA2_EMAIL, process.env.MEGA2_PASSWORD],
  ["mega3", process.env.MEGA3_EMAIL, process.env.MEGA3_PASSWORD],
  ["mega4", process.env.MEGA4_EMAIL, process.env.MEGA4_PASSWORD],
  ["mega5", process.env.MEGA5_EMAIL, process.env.MEGA5_PASSWORD],
];

function run(command, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { stdio: "inherit" });
    child.once("error", reject);
    child.once("exit", code => code === 0 ? resolve() : reject(new Error(command + " exited with code " + code)));
  });
}

async function collectFiles(folder, account, prefix = "") {
  const found = [];
  for (const child of folder.children || []) {
    const name = String(child.name || "");
    const relative = prefix ? prefix + "/" + name : name;
    if (child.directory) {
      if (!SENSITIVE.test(relative)) found.push(...await collectFiles(child, account, relative));
      continue;
    }
    const ext = path.extname(name).toLowerCase();
    if (!EXTENSIONS.has(ext) || SENSITIVE.test(relative) || !child.nodeId) continue;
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

  const configured = ACCOUNTS.filter(([, email, password]) => email && password);
  if (!configured.length) throw new Error("No MEGA account credentials are configured.");
  const totals = { scanned: 0, generated: 0, unchanged: 0, failed: 0, accountsUnavailable: [] };
  for (const [account, email, password] of ACCOUNTS) {
    if (!email || !password) totals.accountsUnavailable.push(account + ": credentials missing");
  }

  for (const [account, email, password] of configured) {
    console.log("Connecting to " + account + "…");
    let storage;
    try {
      storage = await new Storage({ email, password, userAgent: "StudentModuleHubThumbnailWorker/1.0" }).ready;
      const root = storage.navigate(ROOT);
      if (!root?.directory || !Array.isArray(root.children)) {
        totals.accountsUnavailable.push(account + ": library folder missing");
        try { await storage.close(); } catch { /* close best-effort */ }
        continue;
      }
      const files = await collectFiles(root, account);
      totals.scanned += files.length;
      console.log(account + ": " + files.length + " supported documents/images found.");
      let cursor = 0;
      const worker = async () => {
        while (true) {
          const index = cursor++;
          if (index >= files.length) return;
          const item = files[index];
          const id = account + "_" + String(item.file.nodeId);
          const outputName = id + ".jpg";
          const size = Number(item.file.size || 0);
          const timestamp = Number(item.file.timestamp || 0);
          const previous = manifest.files[id];
          if (previous && Number(previous.size) === size &&
              Number(previous.timestamp) === timestamp && existing.has(outputName)) {
            totals.unchanged++;
            continue;
          }
          const workDir = await mkdtemp(path.join(tmpdir(), "smh-thumb-"));
          const sourcePath = path.join(workDir, "source" + path.extname(item.file.name || ""));
          const outputPath = path.resolve(OUTPUT, outputName);
          try {
            await pipeline(item.file.download(), createWriteStream(sourcePath));
            await run("python3", [
              "scripts/thumbnails/render_thumbnail.py",
              sourcePath,
              outputPath,
              String(item.file.name || "Study document"),
            ]);
            manifest.files[id] = {
              file_name: String(item.file.name || ""),
              relative_path: item.relative,
              size,
              timestamp,
              generated_at: new Date().toISOString(),
            };
            totals.generated++;
            if (totals.generated % 100 === 0) {
              await writeFile(MANIFEST_PATH, JSON.stringify(manifest));
              console.log("Generated " + totals.generated + " thumbnails in this run.");
            }
          } catch (error) {
            totals.failed++;
            console.error("Thumbnail failed for " + id + " (" + item.relative + "): " + String(error));
          } finally {
            await rm(workDir, { recursive: true, force: true });
          }
        }
      };
      await Promise.all(Array.from({ length: 3 }, () => worker()));
      try { await storage.close(); } catch { /* close best-effort */ }
    } catch (error) {
      totals.accountsUnavailable.push(account + ": " + String(error));
      console.error("Could not process " + account + ": " + String(error));
    }
  }

  await writeFile(MANIFEST_PATH, JSON.stringify(manifest, null, 2));
  await writeFile(path.join(OUTPUT, "thumbnail-run-summary.json"), JSON.stringify(totals, null, 2));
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

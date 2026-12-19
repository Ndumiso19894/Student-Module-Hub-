#!/usr/bin/env node
import { Storage } from "megajs";
import { writeFile } from "node:fs/promises";

const [operation, remotePath, arg] = process.argv.slice(2);
if (!["download", "rename"].includes(operation) || !remotePath) {
  throw new Error("Usage: mega_pdf_file.mjs download|rename mega:path [localPath|newName]");
}
const match = /^(mega(?:2|3|4|5)?):([\\s\\S]*)$/.exec(remotePath);
if (!match) throw new Error("Unsupported MEGA remote path.");
const account = match[1];
const prefix = account === "mega" ? "MEGA" : account.toUpperCase();
const email = process.env[prefix + "_EMAIL"];
const password = process.env[prefix + "_PASSWORD"];
if (!email || !password) throw new Error(account + " credentials are not configured.");
const relative = match[2].replace(/^\/+/, "");
const parts = relative.split("/");
if (parts.length < 2 || parts.some(p => !p || p === "." || p === "..")) {
  throw new Error("Unsafe MEGA path.");
}
const storage = await new Storage({ email, password, userAgent: "StudentModuleHub/2.0" }).ready;
try {
  const file = storage.navigate(relative);
  if (!file || file.directory) throw new Error("MEGA file not found: " + relative);
  const originalNodeId = String(file.nodeId);
  if (operation === "download") {
    if (!arg) throw new Error("Local destination is required.");
    const buffer = await file.downloadBuffer();
    await writeFile(arg, buffer);
    console.log(JSON.stringify({ nodeId: originalNodeId, size: buffer.length }));
  } else {
    if (!arg || arg.includes("/") || arg.includes("\\\\")) throw new Error("Invalid target filename.");
    const parentPath = parts.slice(0, -1).join("/");
    const parent = storage.navigate(parentPath);
    if (!parent || !parent.directory || !Array.isArray(parent.children)) throw new Error("MEGA parent folder not found.");
    if (parent.children.some(child => child.name === arg && String(child.nodeId) !== originalNodeId)) {
      throw new Error("Target filename already exists in the MEGA folder; refusing to overwrite.");
    }
    await file.rename(arg);
    const renamed = parent.children.find(child => String(child.nodeId) === originalNodeId);
    if (!renamed || renamed.name !== arg) throw new Error("Rename could not be verified by MEGA node ID.");
    console.log(JSON.stringify({ nodeId: originalNodeId, name: renamed.name }));
  }
} finally {
  storage.close();
}

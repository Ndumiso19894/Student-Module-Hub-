import { Storage } from "megajs";

const email = Deno.env.get("MEGA_EMAIL")!;
const password = Deno.env.get("MEGA_PASSWORD")!;
if (!email || !password) throw new Error("MEGA repository secrets are not configured.");

const storage = await new Storage({
  email,
  password,
  userAgent: "StudentModuleHub/1.0 read-only audit",
}).ready;

const root = storage.navigate("student-module-hub");
if (!root || !root.directory || !Array.isArray(root.children)) {
  throw new Error("student-module-hub folder not found in MEGA.");
}

const results: Array<Record<string, unknown>> = [];
function walk(folder: any, prefix: string, depth = 0) {
  if (depth > 20) return;
  for (const item of folder.children ?? []) {
    const path = prefix ? prefix + "/" + item.name : String(item.name || "");
    if (item.directory) {
      walk(item, path, depth + 1);
      continue;
    }
    if (!/\.pdf$/i.test(String(item.name || ""))) continue;
    const size = Number(item.size || 0);
    const norm = String(item.name || "").toLowerCase();
    const reasons: string[] = [];
    if (path.toLowerCase().startsWith("cic2601/")) reasons.push("CIC2601 folder");
    if (norm.includes("cic study guide")) reasons.push("CIC Study Guide title");
    if (norm.includes("cic textbook 7th edition")) reasons.push("CIC Textbook title");
    if (norm.includes("study guide") && size >= 3700000 && size <= 3800000) reasons.push("Study Guide around recorded source size");
    if (reasons.length) {
      results.push({
        path,
        name: item.name,
        size_bytes: size,
        mega_node_id: String(item.nodeId || ""),
        reasons,
      });
    }
  }
}
walk(root, "");
results.sort((a, b) => String(a.path).localeCompare(String(b.path)));
Deno.mkdir("audit", { recursive: true });
await Deno.writeTextFile("audit/mega-node-candidates.json", JSON.stringify(results, null, 2) + "\n");
console.log("MEGAJS node-ID audit complete.");
console.log("Candidate files: " + results.length);
for (const item of results) {
  console.log(JSON.stringify(item));
}

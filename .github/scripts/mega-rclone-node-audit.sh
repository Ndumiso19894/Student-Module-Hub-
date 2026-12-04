set -euo pipefail
mkdir -p audit
rclone lsjson --original --recursive --files-only mega:student-module-hub > audit/all-files.json
python - <<'PY'
import json
from pathlib import Path
rows=json.loads(Path("audit/all-files.json").read_text())
wanted=[]
for row in rows:
    name=str(row.get("Name") or "")
    path=str(row.get("Path") or name)
    norm=name.lower()
    if path.lower().startswith("cic2601/") or "cic study guide" in norm or "cic textbook 7th edition" in norm or ("study guide" in norm and int(row.get("Size") or 0) in range(3700000,3800001)):
        wanted.append({
          "path":path,
          "name":name,
          "size_bytes":row.get("Size"),
          "id":row.get("ID"),
          "original_id":row.get("OrigID"),
          "is_dir":row.get("IsDir")
        })
wanted.sort(key=lambda x:x["path"].lower())
Path("audit/mega-rclone-node-candidates.json").write_text(json.dumps(wanted,indent=2)+"\n")
print("Candidates:",len(wanted))
for row in wanted: print(json.dumps(row))
PY

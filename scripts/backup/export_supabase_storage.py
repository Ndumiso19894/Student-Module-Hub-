#!/usr/bin/env python3
"""Export every Supabase Storage bucket and object to a local backup directory."""
import json
import os
import pathlib
import sys
import time
from urllib.parse import quote

import requests

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "backup/supabase/storage")
BASE = os.environ["SUPABASE_URL"].rstrip("/")
KEY = os.environ["SUPABASE_SERVICE_ROLE_KEY"]
SESSION = requests.Session()
SESSION.headers.update({"apikey": KEY, "Authorization": f"Bearer {KEY}"})
OUT.mkdir(parents=True, exist_ok=True)
manifest = {"buckets": [], "files": []}


def request(method, url, **kwargs):
    for attempt in range(5):
        response = SESSION.request(method, url, timeout=(30, 180), **kwargs)
        if response.status_code in (429, 500, 502, 503, 504) and attempt < 4:
            time.sleep(2 ** attempt)
            continue
        response.raise_for_status()
        return response
    raise RuntimeError(f"Request failed: {url}")


def safe_name(name):
    return pathlib.Path(name).name.replace("/", "_").replace("\\", "_")


def export_folder(bucket, prefix, destination):
    destination.mkdir(parents=True, exist_ok=True)
    offset = 0
    while True:
        body = {"prefix": prefix, "limit": 1000, "offset": offset,
                "sortBy": {"column": "name", "order": "asc"}}
        endpoint = f"{BASE}/storage/v1/object/list/{quote(bucket, safe='')}"
        items = request("POST", endpoint, json=body).json()
        if not isinstance(items, list):
            raise RuntimeError(f"Unexpected Storage listing for bucket {bucket}")
        for item in items:
            name = item.get("name")
            if not name:
                continue
            key = f"{prefix}{name}" if prefix else name
            if item.get("id") is None:
                export_folder(bucket, key.rstrip("/") + "/", destination / safe_name(name))
            else:
                url = f"{BASE}/storage/v1/object/{quote(bucket, safe='')}/{quote(key, safe='/')}"
                response = request("GET", url, stream=True)
                path = destination / safe_name(name)
                with path.open("wb") as stream:
                    for chunk in response.iter_content(1024 * 1024):
                        if chunk:
                            stream.write(chunk)
                manifest["files"].append({
                    "bucket": bucket, "key": key,
                    "path": str(path.relative_to(OUT)),
                    "bytes": path.stat().st_size,
                    "content_type": (item.get("metadata") or {}).get("mimetype")
                })
        if len(items) < 1000:
            break
        offset += len(items)


def main():
    buckets = request("GET", f"{BASE}/storage/v1/bucket").json()
    for bucket in buckets:
        name = bucket["name"]
        manifest["buckets"].append({"name": name, "public": bucket.get("public", False)})
        print(f"Backing up Storage bucket: {name}", flush=True)
        export_folder(name, "", OUT / safe_name(name))
    manifest["file_count"] = len(manifest["files"])
    manifest["total_bytes"] = sum(row["bytes"] for row in manifest["files"])
    (OUT / "storage-manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Exported {manifest['file_count']} files ({manifest['total_bytes']} bytes).", flush=True)


if __name__ == "__main__":
    main()

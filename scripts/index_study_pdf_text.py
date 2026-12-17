import io
import json
import os
from urllib.parse import quote, urlencode
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

from pypdf import PdfReader

BASE = os.environ["SUPABASE_URL"].rstrip("/")
KEY = os.environ["SUPABASE_SERVICE_ROLE_KEY"]
FORCE = os.environ.get("FORCE_REINDEX", "").lower() == "true"
MAX_FILE_BYTES = 40 * 1024 * 1024
MAX_PAGES = 1000
MAX_CHARS = 2_000_000
HEADERS = {"apikey": KEY, "Authorization": f"Bearer {KEY}", "Content-Type": "application/json"}


def http_request(url, method="GET", payload=None, headers=None, timeout=120):
    merged = dict(HEADERS)
    if headers:
        merged.update(headers)
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    request = Request(url, data=data, headers=merged, method=method)
    try:
        with urlopen(request, timeout=timeout) as response:
            return response.read()
    except HTTPError as exc:
        detail = exc.read().decode("utf-8", "replace")[:1000]
        raise RuntimeError(f"Supabase request failed (HTTP {exc.code}): {detail}") from exc
    except URLError as exc:
        raise RuntimeError(f"Supabase connection failed: {exc.reason}") from exc


def get_rows(path, params=None):
    query = "?" + urlencode(params) if params else ""
    return json.loads(http_request(f"{BASE}/rest/v1/{path}{query}"))


def upsert_index(row):
    http_request(
        f"{BASE}/rest/v1/study_document_text_index?on_conflict=source_kind,source_id",
        method="POST",
        payload=row,
        headers={"Prefer": "resolution=merge-duplicates,return=minimal"},
        timeout=180,
    )


def download_pdf(storage_path):
    encoded_path = quote(storage_path, safe="/")
    content = http_request(
        f"{BASE}/storage/v1/object/authenticated/study-materials/{encoded_path}",
        timeout=240,
    )
    if len(content) < 8 or len(content) > MAX_FILE_BYTES:
        raise ValueError("PDF is empty or exceeds the 40 MB indexing limit.")
    if content[:5] != b"%PDF-":
        raise ValueError("Stored file does not have a valid PDF header.")
    return content


def extract_text(pdf_bytes):
    reader = PdfReader(io.BytesIO(pdf_bytes), strict=False)
    if reader.is_encrypted:
        try:
            reader.decrypt("")
        except Exception as exc:
            raise ValueError("Encrypted PDF cannot be indexed.") from exc
    total_pages = len(reader.pages)
    pages_to_read = min(total_pages, MAX_PAGES)
    pieces = []
    char_count = 0
    for page_number in range(pages_to_read):
        page_text = reader.pages[page_number].extract_text() or ""
        if page_text.strip():
            pieces.append(page_text)
            char_count += len(page_text)
        if char_count >= MAX_CHARS:
            break
    text = "\n".join(pieces)[:MAX_CHARS].strip()
    partial = total_pages > pages_to_read or char_count > MAX_CHARS
    return total_pages, text, partial


def main():
    documents = get_rows("documents", {
        "select": "id,title,module_id,published",
        "published": "eq.true",
        "limit": "500",
    })
    if not documents:
        print(json.dumps({"message": "No published documents found.", "indexed": 0}))
        return

    ids = [row["id"] for row in documents]
    in_filter = "(" + ",".join(ids) + ")"
    sources = get_rows("document_sources", {
        "select": "document_id,provider,external_file_id,storage_path,mime_type,size_bytes,drive_modified_at",
        "document_id": f"in.{in_filter}",
    })
    indexed_rows = get_rows("study_document_text_index", {
        "select": "document_id,source_size_bytes,source_modified_at,index_status",
        "document_id": f"in.{in_filter}",
    })
    source_by_id = {row["document_id"]: row for row in sources}
    old_by_id = {row["document_id"]: row for row in indexed_rows}
    eligible = []
    for document in documents:
        source = source_by_id.get(document["id"])
        if source and source.get("mime_type") == "application/pdf" and source.get("storage_path"):
            eligible.append((document, source))

    indexed = scanned_no_text = failed = skipped = 0
    for document, source in eligible:
        old = old_by_id.get(document["id"])
        if not FORCE and old:
            same_size = int(old.get("source_size_bytes") or 0) == int(source.get("size_bytes") or 0)
            same_modified = (old.get("source_modified_at") or "") == (source.get("drive_modified_at") or "")
            if same_size and same_modified and old.get("index_status") in ("indexed", "scanned_no_text"):
                skipped += 1
                continue

        status, extracted, page_count, error_message, partial = "failed", "", 0, None, False
        try:
            pdf_bytes = download_pdf(source["storage_path"])
            page_count, extracted, partial = extract_text(pdf_bytes)
            status = "indexed" if len(extracted) >= 40 else "scanned_no_text"
            if partial:
                error_message = f"Partial text index: limited to {MAX_PAGES} pages or {MAX_CHARS:,} characters."
        except Exception as exc:
            error_message = str(exc)[:500]

        upsert_index({
            "source_kind": "document",
            "source_id": document["id"],
            "document_id": document["id"],
            "module_id": document["module_id"],
            "file_name": source["storage_path"].split("/")[-1] or document.get("title", "study-material.pdf"),
            "content_text": extracted,
            "page_count": page_count,
            "extracted_characters": len(extracted),
            "source_size_bytes": source.get("size_bytes"),
            "source_modified_at": source.get("drive_modified_at"),
            "index_status": status,
            "extraction_error": error_message,
        })
        if status == "indexed":
            indexed += 1
        elif status == "scanned_no_text":
            scanned_no_text += 1
        else:
            failed += 1
        print(json.dumps({
            "title": document.get("title"),
            "pages": page_count,
            "characters": len(extracted),
            "status": status,
            "partial": partial,
            "error": error_message,
        }, ensure_ascii=False))

    print(json.dumps({
        "eligible": len(eligible),
        "indexed": indexed,
        "scanned_no_text": scanned_no_text,
        "failed": failed,
        "skipped_unchanged": skipped,
        "total_index_rows": indexed + scanned_no_text + failed + skipped,
    }))


if __name__ == "__main__":
    main()

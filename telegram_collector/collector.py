import asyncio
import hashlib
import json
import os
import re
import shutil
import subprocess
import tempfile
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
import time
from pathlib import Path

from telethon import TelegramClient
from telethon.errors import FloodWaitError, RpcCallFailError, ServerError, TimedOutError
from telethon.tl.types import InputMessagesFilterDocument
from storage_router import StorageRouter

DRIVE_ROOT = os.getenv("DRIVE_ROOT_REMOTE", "gdrive:student-module-hub").rstrip("/")
PRIVATE_REMOTE = f"{DRIVE_ROOT}/.telegram_collector_private"
IMPORTS_REMOTE = os.getenv("IMPORTS_REMOTE", DRIVE_ROOT).rstrip("/")
STATE_NAME = "download_state_github_actions.json"
MAX_FILE_SIZE = int(os.getenv("MAX_FILE_SIZE_MB", "500")) * 1024 * 1024
DOWNLOAD_CONCURRENCY = max(1, min(4, int(os.getenv("DOWNLOAD_CONCURRENCY", "3"))))
UPLOAD_CONCURRENCY = max(1, min(3, int(os.getenv("UPLOAD_CONCURRENCY", "2"))))
DOCUMENT_BATCH_SIZE = max(1, min(6, int(os.getenv("DOCUMENT_BATCH_SIZE", "3"))))
MAX_RUN_MINUTES = max(30, min(330, int(os.getenv("COLLECTOR_MAX_RUN_MINUTES", "330"))))

RCLONE_COMMAND_TIMEOUT_SECONDS = max(30, min(600, int(os.getenv("RCLONE_COMMAND_TIMEOUT_SECONDS", "180"))))
COLLECTOR_MODE = os.getenv("COLLECTOR_MODE", "download").lower()
CANDIDATE_MODE = COLLECTOR_MODE in {"download_candidates", "auto_pipeline"}
COLLECTOR_GROUP_ID = os.getenv("COLLECTOR_GROUP_ID", "").strip()
COLLECTOR_BOT_CHAT_TEXT = os.getenv("COLLECTOR_BOT_CHAT_TEXT", "")
COLLECTOR_BOT_CHAT_MESSAGE_ID = os.getenv("COLLECTOR_BOT_CHAT_MESSAGE_ID", "0")
COLLECTOR_BOT_CHAT_BUTTON_ROW = os.getenv("COLLECTOR_BOT_CHAT_BUTTON_ROW", "-1")
COLLECTOR_BOT_CHAT_BUTTON_COL = os.getenv("COLLECTOR_BOT_CHAT_BUTTON_COL", "-1")
SUPABASE_URL = os.getenv("SUPABASE_URL", "").rstrip("/")
SUPABASE_SERVICE_ROLE_KEY = os.getenv("SUPABASE_SERVICE_ROLE_KEY", "")
ACTIVE_GROUPS = set()


def supabase_request(method, table, payload=None, params=None, prefer=None):
    if not SUPABASE_URL or not SUPABASE_SERVICE_ROLE_KEY:
        raise RuntimeError("Missing SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY GitHub Actions secret.")
    query = urllib.parse.urlencode(params or {})
    url = f"{SUPABASE_URL}/rest/v1/{table}" + (f"?{query}" if query else "")
    headers = {
        "apikey": SUPABASE_SERVICE_ROLE_KEY,
        "Authorization": f"Bearer {SUPABASE_SERVICE_ROLE_KEY}",
        "Content-Type": "application/json",
    }
    if prefer:
        headers["Prefer"] = prefer
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            raw = response.read().decode("utf-8")
            return json.loads(raw) if raw.strip() else []
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")[-1200:]
        raise RuntimeError(f"Supabase {method} {table} failed (HTTP {error.code}): {detail}") from error


def telegram_dialog_is_member(dialog):
    """Return only Telegram dialogs whose entity is not marked left/kicked."""
    entity = getattr(dialog, "entity", None)
    if entity is None:
        return False
    if any(bool(getattr(entity, flag, False)) for flag in ("left", "kicked", "deactivated")):
        return False
    return bool(getattr(dialog, "is_group", False))


def sync_telegram_groups(dialogs):
    now = datetime.now(timezone.utc).isoformat()
    supabase_request("PATCH", "telegram_groups", {"is_active": False}, {"is_active": "eq.true"})
    member_dialogs = [dialog for dialog in dialogs if telegram_dialog_is_member(dialog)]
    rows = [{
        "telegram_chat_id": str(dialog.id),
        "title": dialog.name,
        "is_active": True,
        "last_seen_at": now,
    } for dialog in member_dialogs]
    if rows:
        # Only Telegram entities still marked as joined are allowed back into the
        # active list. Historical rows remain available in the history screen.
        supabase_request("POST", "telegram_groups", rows,
            {"on_conflict": "telegram_chat_id"}, "resolution=merge-duplicates,return=minimal")
    active_ids = {row["telegram_chat_id"] for row in rows}
    previously_member = supabase_request(
        "GET", "telegram_group_candidates",
        params={"select": "id,telegram_chat_id", "membership_status": "eq.member"},
    )
    stale_candidate_ids = [
        str(candidate["id"])
        for candidate in previously_member
        if str(candidate.get("telegram_chat_id") or "") not in active_ids
    ]
    if stale_candidate_ids:
        # One bulk PATCH replaces one network round-trip per stale candidate.
        supabase_request("PATCH", "telegram_group_candidates", {
            "membership_status": "left",
            "is_selected": False,
            "left_at": now,
            "last_error": "",
        }, {"id": "in.(" + ",".join(stale_candidate_ids) + ")"})
    stale_before = (datetime.now(timezone.utc) - timedelta(minutes=30)).isoformat()
    supabase_request(
        "PATCH", "telegram_groups",
        {
            "last_scan_status": "paused",
            "last_error": "Previous collector run ended before this group's scan status was finalized.",
        },
        {"last_scan_status": "eq.scanning", "last_scan_at": f"lt.{stale_before}"},
    )
    supabase_request("PATCH", "telegram_collection_control",
        {"last_group_sync_at": now, "updated_at": now}, {"id": "eq.1"})
    controls = supabase_request("GET", "telegram_collection_control", params={"id": "eq.1", "select": "*"})
    if not controls:
        raise RuntimeError("Telegram collection control row is missing.")
    selected = supabase_request("GET", "telegram_groups",
        params={"is_active": "eq.true", "is_selected": "eq.true", "select": "telegram_chat_id"})
    return controls[0], {str(row["telegram_chat_id"]) for row in selected}


def update_telegram_group(chat_id, status, downloaded, error_text=""):
    now = datetime.now(timezone.utc).isoformat()
    payload = {
        "last_scan_at": now, "last_scan_status": status,
        "documents_downloaded": downloaded, "last_error": error_text[:1000],
    }
    if downloaded > 0:
        payload["has_downloaded_documents"] = True
    supabase_request("PATCH", "telegram_groups", payload, {"telegram_chat_id": f"eq.{chat_id}"})


def reset_group_cancel_request(chat_id):
    now = datetime.now(timezone.utc).isoformat()
    supabase_request("POST", "telegram_group_cancel_requests",
        {"telegram_chat_id": str(chat_id), "cancel_requested": False, "requested_at": None, "updated_at": now},
        {"on_conflict": "telegram_chat_id"}, "resolution=merge-duplicates,return=minimal")


def group_cancel_requested(chat_id):
    rows = supabase_request("GET", "telegram_group_cancel_requests",
        params={"telegram_chat_id": f"eq.{chat_id}", "select": "cancel_requested"})
    return bool(rows and rows[0].get("cancel_requested"))


def group_pause_requested(chat_id):
    rows = supabase_request("GET", "telegram_groups",
        params={"telegram_chat_id": f"eq.{chat_id}", "select": "pause_requested"})
    return bool(rows and rows[0].get("pause_requested"))


def clear_group_cancel_request(chat_id):
    now = datetime.now(timezone.utc).isoformat()
    supabase_request("PATCH", "telegram_group_cancel_requests",
        {"cancel_requested": False, "requested_at": None, "updated_at": now},
        {"telegram_chat_id": f"eq.{chat_id}"})


def update_collection_control(**fields):
    fields["updated_at"] = datetime.now(timezone.utc).isoformat()
    supabase_request("PATCH", "telegram_collection_control", fields, {"id": "eq.1"})


def collection_enabled():
    rows = supabase_request("GET", "telegram_collection_control",
        params={"id": "eq.1", "select": "enabled"})
    return bool(rows and rows[0].get("enabled", False))


def collection_stop_requested():
    rows = supabase_request("GET", "telegram_collection_control",
        params={"id": "eq.1", "select": "stop_requested"})
    return bool(rows and rows[0].get("stop_requested", False))


def publish_progress(totals, phase, groups_total=0, groups_processed=0, current_group="", current_file="", auto_continue=False):
    progress = {
        "phase": phase,
        "groups_total": totals.get("groups_total_planned") or groups_total,
        "groups_processed": max(groups_processed, totals.get("groups_completed", 0) + totals.get("groups_join_failed", 0)),
        "current_group": current_group,
        "active_groups": sorted(ACTIVE_GROUPS),
        "current_file": current_file,
        "documents_found": totals["documents_found"],
        "downloaded": totals["downloaded"],
        "saved_to_others": totals["saved_to_others"],
        "review_queued": totals["review_queued"],
        "skipped": totals["duplicate_content_skipped"] + totals["irrelevant_skipped"] + totals["unsupported"] + totals["too_large"],
        "groups_left": totals.get("groups_left", 0),
        "modules_total": totals.get("modules_total_planned", 0),
        "modules_processed": totals.get("modules_processed", 0),
        "modules_remaining": max(0, totals.get("modules_total_planned", 0) - totals.get("modules_processed", 0)),
        "current_module": totals.get("current_module", ""),
        "chats_deleted": totals.get("chats_deleted", 0),
        "failed": totals["failed"],
        "auto_continue": bool(auto_continue),
        "updated_at": datetime.now(timezone.utc).isoformat(),
    }
    update_collection_control(progress=progress)


ALLOWED_EXTENSIONS = {
    # Study documents only. Images, archives, video and audio are deliberately excluded.
    ".pdf", ".doc", ".docx", ".docm", ".ppt", ".pptx", ".pptm", ".xls", ".xlsx", ".xlsm",
    ".odt", ".ods", ".odp", ".rtf", ".txt", ".csv", ".epub",
}
MIME_EXTENSIONS = {
    "application/pdf": ".pdf",
    "application/msword": ".doc",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document": ".docx",
    "application/vnd.ms-powerpoint": ".ppt",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation": ".pptx",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation": ".pptx",
    "application/vnd.ms-excel": ".xls",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": ".xlsx",
    "application/vnd.oasis.opendocument.text": ".odt",
    "application/vnd.oasis.opendocument.spreadsheet": ".ods",
    "application/vnd.oasis.opendocument.presentation": ".odp",
    "application/rtf": ".rtf",
    "text/rtf": ".rtf",
    "text/plain": ".txt",
    "text/csv": ".csv",
    "application/epub+zip": ".epub",
}


def run_rclone(*args, check=True):
    try:
        result = subprocess.run(
            ["rclone", *map(str, args)],
            text=True,
            capture_output=True,
            timeout=RCLONE_COMMAND_TIMEOUT_SECONDS,
        )
    except subprocess.TimeoutExpired as error:
        command = " ".join(map(str, args[:3]))
        detail = f"Timed out after {RCLONE_COMMAND_TIMEOUT_SECONDS}s: {command}"
        if check:
            raise RuntimeError(f"rclone {detail}") from error
        stdout = error.stdout.decode("utf-8", errors="replace") if isinstance(error.stdout, bytes) else (error.stdout or "")
        return subprocess.CompletedProcess(
            ["rclone", *map(str, args)], 124, stdout, detail
        )
    if check and result.returncode:
        raise RuntimeError(f"rclone failed: {result.stderr[-2000:]}")
    return result


def drive_download(remote, local, required=True):
    if str(remote).startswith("gdriveid:"):
        file_id = str(remote).split(":", 1)[1].strip()
        result = run_rclone("backend", "copyid", "gdrive:", file_id, str(local), check=False)
    else:
        result = run_rclone("copyto", remote, str(local), check=False)
    if result.returncode:
        if required:
            raise RuntimeError(f"Could not download {remote}: {result.stderr[-1500:]}")
        return False
    return True


def drive_upload(local, remote):
    run_rclone("copyto", str(local), remote)


STORAGE_ROUTER = StorageRouter(
    supabase_request,
    run_rclone,
    IMPORTS_REMOTE,
    reserve_bytes=int(os.getenv("DRIVE_STORAGE_RESERVE_BYTES", str(1024 * 1024 * 1024))),
)


def load_state(path):
    if not path.exists():
        data = {}
    else:
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except Exception as exc:
            raise RuntimeError(f"Collector state file is unreadable: {exc}")
    data.setdefault("last_document_message_id", {})
    data.setdefault("known_md5", [])
    data.setdefault("known_sha256", [])
    data.setdefault("drive_index_initialized", bool(data.get("known_md5")))
    # Older message-cursor and processed-ID fields are deliberately retained
    # for safe migration, but the new document-only cursor starts independently.
    return data


def save_state(path, state, upload=True):
    """Atomically write local state; upload only at safe batch/group checkpoints."""
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(state, ensure_ascii=False, indent=2), encoding="utf-8")
    temp.replace(path)
    if upload:
        drive_upload(path, f"{PRIVATE_REMOTE}/{STATE_NAME}")


async def iter_documents_with_retry(client, entity, min_id, group_title):
    """Fetch only Telegram document messages and resume after transient errors."""
    cursor = int(min_id)
    max_attempts = 6
    for attempt in range(max_attempts):
        try:
            async for message in client.iter_messages(
                entity,
                reverse=True,
                min_id=cursor,
                filter=InputMessagesFilterDocument(),
            ):
                cursor = max(cursor, int(message.id))
                yield message
            return
        except (RpcCallFailError, ServerError, TimedOutError) as error:
            if attempt == max_attempts - 1:
                print(f"Telegram document search retries exhausted for {group_title}: {error}")
                raise
            delay = min(60, 5 * (2 ** attempt))
            print(
                f"Temporary Telegram document-search error for {group_title} "
                f"(attempt {attempt + 1}/{max_attempts}): {error}. "
                f"Retrying after message ID {cursor} in {delay} seconds."
            )
            await asyncio.sleep(delay)


def is_permanent_group_access_error(error):
    """Identify Telegram access failures that cannot be fixed by retrying this scan."""
    error_name = type(error).__name__
    permanent_types = {
        "ChannelPrivateError", "ChannelInvalidError", "ChatAdminRequiredError",
        "UserBannedInChannelError", "ChannelPublicGroupNaError",
    }
    detail = str(error).lower()
    permanent_messages = (
        "the channel specified is private and you lack permission to access it",
        "you were banned from it",
        "channel is private",
        "user is banned from this channel",
    )
    return error_name in permanent_types or any(term in detail for term in permanent_messages)


def should_exit_app_joined_group(module_paused, module_cancelled, scan_interrupted, access_denied):
    """Exit only after a finished scan or a permanent access denial, never on pause/cancel."""
    return not module_paused and not module_cancelled and (
        not scan_interrupted or access_denied
    )


def should_count_group_interruption_failure(module_paused, access_denied):
    """Avoid counting one permanent access denial twice in the run summary."""
    return not module_paused and not access_denied


def group_folder_name(name):
    # Remove bot confidence suffixes from the folder name; use a stable module/group title.
    name = re.sub(r"\s*\[\s*\d+(?:\.\d+)?%\s*match\s*\]\s*$", "", name, flags=re.IGNORECASE)
    cleaned = re.sub(r"[\\/]", "_", name).strip()
    if not cleaned or cleaned in {".", ".."}:
        raise ValueError(f"Unsafe Telegram group title: {name!r}")
    return cleaned


def document_name(message):
    doc = message.document
    if not doc:
        return None, None
    original = None
    for attr in doc.attributes or []:
        candidate = getattr(attr, "file_name", None)
        if candidate:
            original = candidate
            break
    mime_ext = MIME_EXTENSIONS.get((doc.mime_type or "").lower())
    if original:
        ext = Path(original).suffix.lower()
        if ext in ALLOWED_EXTENSIONS:
            return Path(original).name, ext
        if mime_ext:
            return f"{Path(original).stem or 'document_' + str(message.id)}{mime_ext}", mime_ext
        return None, None
    if mime_ext:
        return f"document_{message.id}{mime_ext}", mime_ext
    return None, None


def file_hashes(path):
    sha256 = hashlib.sha256()
    md5 = hashlib.md5()
    with path.open("rb") as stream:
        while True:
            chunk = stream.read(1024 * 1024)
            if not chunk:
                break
            sha256.update(chunk)
            md5.update(chunk)
    return md5.hexdigest(), sha256.hexdigest()

def classify_study_document(filename, caption="", group_title=""):
    """Classify known study materials; retain other supported documents in Others."""
    text = " ".join((filename or "", caption or "")).lower()
    patterns = [
        ("Study Guides", r"\bstudy[ _-]*guides?\b|\bsg[ _-]?0*\d+\b|\blearning[ _-]*guides?\b"),
        ("Textbooks", r"\btextbooks?\b|\bprescribed[ _-]*(book|text)\b|\bcourse[ _-]*reader\b|\b[e-]?book\b"),
        ("Previous Question Papers", r"\b(previous|past|old)[ _-]*(exam(ination)?[ _-]*)?(question[ _-]*)?papers?\b|\bquestion[ _-]*papers?\b|\bexam(ination)?[ _-]*papers?\b|\bqp[ _-]?20\d{2}\b"),
        ("Memorandums", r"\bmemorandums?\b|\bmemoranda\b|\bmemos?\b|\banswer[ _-]*guides?\b|\bmarking[ _-]*guidelines?\b|\bsolutions?\b"),
        ("Tutorial Letters", r"\btutorial[ _-]*letters?\b|\btut[ _-]*letters?\b|\btl[ _-]?0*\d+\b"),
        ("Assignments", r"\bassignments?\b|\bassessment[ _-]*tasks?\b|\b[a][ _-]?0*\d+\b"),
    ]
    for category, pattern in patterns:
        if re.search(pattern, text):
            return category
    review_pattern = r"\b(notes?|summaries|summary|lecture|handout|worksheet|chapter|module|study[ _-]*material|course[ _-]*material)\b"
    if re.search(review_pattern, text):
        return "Needs Review"
    return "Others"


def load_existing_drive_index(remote_root):
    """Read Google Drive MD5 metadata once to detect duplicates already stored."""
    result = None
    for attempt in range(3):
        result = run_rclone("lsjson", remote_root, "--recursive", "--hash", "--files-only", check=False)
        if result.returncode == 0:
            break
        print(f"Drive duplicate-index listing attempt {attempt + 1}/3 failed: {result.stderr[-500:]}")
        if attempt < 2:
            import time
            time.sleep(2 ** (attempt + 1))
    if result is None or result.returncode:
        print("WARNING: Drive duplicate index unavailable after three attempts; persisted fingerprints and per-folder checks will be used.")
        return None
    try:
        entries = json.loads(result.stdout or "[]")
    except json.JSONDecodeError as exc:
        print(f"WARNING: Drive duplicate index could not be parsed: {exc}. Persisted fingerprints will be used.")
        return None

    md5_index = set()
    for entry in entries:
        hashes = entry.get("Hashes") or {}
        value = hashes.get("MD5") or hashes.get("md5")
        if value:
            md5_index.add(value.lower())
    print(f"Existing Drive files indexed for content-duplicate checks: {len(entries)}")
    print(f"Existing files with usable MD5 fingerprints: {len(md5_index)}")
    return md5_index


def list_folder_files(remote_folder):
    """Return {filename: md5}; retry safely and never abort a whole group on listing failure."""
    for attempt in range(3):
        result = run_rclone("lsjson", remote_folder, "--hash", "--files-only", check=False)
        if result.returncode == 0:
            try:
                entries = json.loads(result.stdout or "[]")
                return {
                    str(entry.get("Name")): str(
                        (entry.get("Hashes") or {}).get("MD5")
                        or (entry.get("Hashes") or {}).get("md5")
                        or ""
                    ).lower()
                    for entry in entries if entry.get("Name")
                }
            except (json.JSONDecodeError, TypeError) as error:
                print(f"Drive folder listing parse attempt {attempt + 1}/3 failed for {remote_folder}: {error}")
        else:
            print(f"Drive folder listing attempt {attempt + 1}/3 failed for {remote_folder}: {result.stderr[-500:]}")
        if attempt < 2:
            import time
            time.sleep(2 ** (attempt + 1))
    print(f"WARNING: Could not list {remote_folder}; new files will use Telegram message-ID names to avoid overwriting.")
    return None


async def download_document_with_retry(message, local_file, semaphore, attempts=3):
    """Download one Telegram document with bounded concurrency and retries."""
    last_error = None
    for attempt in range(attempts):
        try:
            async with semaphore:
                downloaded = await message.download_media(file=str(local_file))
            if not downloaded or not local_file.is_file():
                raise RuntimeError("Telegram returned no downloaded file.")
            if local_file.suffix.lower() not in ALLOWED_EXTENSIONS:
                raise RuntimeError("Downloaded file extension is not supported.")
            return local_file, None
        except FloodWaitError as error:
            last_error = error
            if attempt + 1 < attempts:
                wait_seconds = int(error.seconds) + 2
                print(f"Telegram rate limit for document {message.id}: waiting {wait_seconds}s (attempt {attempt + 1}/{attempts}).")
                await asyncio.sleep(wait_seconds)
        except Exception as error:
            last_error = error
            if attempt + 1 < attempts:
                delay = min(30, 2 ** (attempt + 1))
                print(f"Document {message.id} download attempt {attempt + 1}/{attempts} failed: {error}; retrying in {delay}s.")
                await asyncio.sleep(delay)
    return None, last_error


async def upload_document_with_retry(local_file, remote, semaphore, attempts=3, upload_callable=None):
    """Upload with bounded concurrency; an optional router callback chooses the Drive."""
    last_error = None
    for attempt in range(attempts):
        try:
            async with semaphore:
                if upload_callable is None:
                    return await asyncio.to_thread(drive_upload, local_file, remote)
                return await asyncio.to_thread(upload_callable)
        except Exception as error:
            last_error = error
            if attempt + 1 < attempts:
                delay = min(30, 2 ** (attempt + 1))
                print(f"Drive upload attempt {attempt + 1}/{attempts} failed for {remote}: {error}; retrying in {delay}s.")
                await asyncio.sleep(delay)
    return last_error


async def main():
    work = Path(tempfile.mkdtemp(prefix="student-module-hub-telegram-"))
    credentials_file = work / "telegram_credentials.json"
    session_file = work / "telegram_account.session"
    state_file = work / STATE_NAME
    session_base = str(work / "telegram_account")

    drive_download(f"{PRIVATE_REMOTE}/telegram_credentials.json", credentials_file)
    drive_download(f"{PRIVATE_REMOTE}/telegram_account.session", session_file)
    drive_download(f"{PRIVATE_REMOTE}/{STATE_NAME}", state_file, required=False)

    credentials = json.loads(credentials_file.read_text(encoding="utf-8"))
    state = load_state(state_file)
    client = TelegramClient(
        session_base,
        int(credentials["api_id"]),
        credentials["api_hash"],
        auto_reconnect=True,
        connection_retries=5,
        retry_delay=5,
        request_retries=10,
    )

    totals = {
        "groups_discovered": 0,
        "groups_scanned": 0,
        "groups_completed": 0,
        "groups_join_failed": 0,
        "groups_total_planned": 0,
        "modules_total_planned": 0,
        "modules_processed": 0,
        "modules_remaining": 0,
        "current_module": "",
        "module_group_map": {},
        "module_completed_group_ids": set(),
        "groups_left": 0,
        "chats_deleted": 0,
        "documents_found": 0,
        "downloaded": 0,
        "duplicate_content_skipped": 0,
        "irrelevant_skipped": 0,
        "saved_to_others": 0,
        "review_queued": 0,
        "unsupported": 0,
        "too_large": 0,
        "failed": 0,
    }
    authorised = False
    cleanup_finalized = False

    try:
        await client.connect()
        if not await client.is_user_authorized():
            worker_id = os.getenv("TELEGRAM_WORKER_ID", "").strip()
            worker_job_id = os.getenv("TELEGRAM_WORKER_JOB_ID", "").strip()
            if worker_id:
                try:
                    supabase_request(
                        "POST",
                        "rpc/telegram_worker_heartbeat",
                        {
                            "p_worker_id": worker_id,
                            "p_job_id": worker_job_id or None,
                            "p_lease_seconds": 120,
                            "p_session_status": "reauth_required",
                        },
                    )
                except Exception as worker_status_error:
                    print(f"WARNING: Could not publish Telegram re-authentication status: {worker_status_error}")
            raise RuntimeError("Saved Telegram session is not authorised; no login code will be requested.")
        me = await client.get_me()
        authorised = True
        worker_id = os.getenv("TELEGRAM_WORKER_ID", "").strip()
        worker_job_id = os.getenv("TELEGRAM_WORKER_JOB_ID", "").strip()
        if worker_id:
            try:
                supabase_request(
                    "POST",
                    "rpc/telegram_worker_heartbeat",
                    {
                        "p_worker_id": worker_id,
                        "p_job_id": worker_job_id or None,
                        "p_lease_seconds": 120,
                        "p_session_status": "authorised",
                    },
                )
            except Exception as worker_status_error:
                print(f"WARNING: Could not publish Telegram session status to Supabase: {worker_status_error}")
        print(f"Connected to Telegram as {me.first_name}.")

        active_groups = []
        async for dialog in client.iter_dialogs():
            if telegram_dialog_is_member(dialog):
                active_groups.append(dialog)

        totals["groups_discovered"] = len(active_groups)
        control, selected_ids = sync_telegram_groups(active_groups)
        publish_progress(totals, "groups_refreshed", len(active_groups), 0)

        auto_pipeline_attempted = set()
        pipeline_continue = False

        async def fill_auto_pipeline_queue():
            """Search the next catalogue page and queue only exact 100% module matches."""
            nonlocal pipeline_continue
            from group_manager import run_group_manager
            params = {
                "select": "id,module_code,group_title,membership_status,user_confirmed_join_at,link_status,last_error",
                "link_status": "eq.found",
                "membership_status": "in.(not_checked,error,not_member)",
                # PostgREST applies a server-side row cap (often 1,000). Filter
                # exact-match titles before that cap so older unrelated candidates
                # cannot hide valid 100% matches beyond the first page.
                "group_title": "ilike.*100% match*",
                "order": "discovered_at.asc",
                "limit": "5000",
            }
            # Candidate processing must cover the entire active MEGA-deduplicated
            # catalogue, not only modules currently flagged for manual search.
            # Restricting this query to selected_for_search can hide exact matches
            # just discovered by the automatic search batch and stall downloads.
            candidate_params = params
            selected_pending = supabase_request(
                "GET", "telegram_group_candidates",
                params={**candidate_params, "membership_status": "in.(not_checked,not_member)", "is_selected": "eq.true", "user_confirmed_join_at": "not.is.null"},
            )
            if selected_pending:
                return {
                    "queued": len(selected_pending),
                    "discovery": {"total": 0, "processed": 0, "errors": 0},
                    "exhausted": False,
                    "continue_pipeline": False,
                }
            rows = supabase_request("GET", "telegram_group_candidates", params=candidate_params)
            invalid_invites = [
                row for row in rows
                if row.get("membership_status") == "error"
                and re.search(r"expired|invalid", str(row.get("last_error") or ""), re.IGNORECASE)
            ]
            if invalid_invites:
                invalid_ids = [str(row["id"]) for row in invalid_invites]
                invalid_codes = sorted({str(row.get("module_code") or "").upper() for row in invalid_invites if row.get("module_code")})
                supabase_request(
                    "PATCH", "telegram_group_candidates",
                    {"link_status": "invalid", "is_selected": False},
                    {"id": "in.(" + ",".join(invalid_ids) + ")"},
                )
                for invalid_code in invalid_codes:
                    supabase_request(
                        "PATCH", "telegram_module_catalogue",
                        {"search_status": "pending", "selected_for_search": False, "last_error": "Previous Telegram invite expired or was invalid; queued for fresh discovery.", "updated_at": datetime.now(timezone.utc).isoformat()},
                        {"module_code": f"eq.{invalid_code}"},
                    )
                print(f"Invalidated {len(invalid_invites)} expired/invalid invite candidate(s); module codes returned to discovery.")
            eligible = [
                row for row in rows
                if str(row.get("id")) not in auto_pipeline_attempted
                and row.get("link_status") == "found"
                and row.get("membership_status") in {"not_checked", "not_member"}
                and re.search(r"\[\s*100(?:\.0+)?\s*%\s*match\s*\]", str(row.get("group_title") or ""), re.IGNORECASE)
            ]
            discovery = {"total": 0, "processed": 0, "errors": 0}
            if not eligible:
                discovery = await run_group_manager(
                    client, "discover_all", supabase_request, drive_download, DRIVE_ROOT, "all"
                )
                rows = supabase_request("GET", "telegram_group_candidates", params=candidate_params)
                eligible = [
                    row for row in rows
                    if str(row.get("id")) not in auto_pipeline_attempted
                    and row.get("link_status") == "found"
                    and row.get("membership_status") in {"not_checked", "not_member"}
                    and re.search(r"\[\s*100(?:\.0+)?\s*%\s*match\s*\]", str(row.get("group_title") or ""), re.IGNORECASE)
                ]
            if not eligible:
                # A non-empty search page means there may be more catalogue pages.
                # Continue in a fresh Actions run rather than monopolising this runner.
                pipeline_continue = int(discovery.get("processed", 0) or 0) > 0
                return {
                    "queued": 0,
                    "discovery": discovery,
                    "exhausted": not pipeline_continue,
                    "continue_pipeline": pipeline_continue,
                }

            confirmed_at = datetime.now(timezone.utc).isoformat()
            for row in eligible:
                candidate_id = str(row["id"])
                auto_pipeline_attempted.add(candidate_id)
                payload = {"is_selected": True}
                if not row.get("user_confirmed_join_at"):
                    payload["user_confirmed_join_at"] = confirmed_at
                supabase_request(
                    "PATCH", "telegram_group_candidates", payload,
                    {"id": f"eq.{candidate_id}"},
                )
            print(
                f"Automatic pipeline queued {len(eligible)} exact 100% matches "
                f"from the catalogue; lower-confidence suggestions remain untouched."
            )
            return {
                "queued": len(eligible),
                "discovery": discovery,
                "exhausted": False,
                "continue_pipeline": False,
            }

        async def prepare_candidate_batch():
            from group_manager import run_group_manager
            if COLLECTOR_MODE == "auto_pipeline":
                resume_rows = supabase_request(
                    "GET", "telegram_groups",
                    params={
                        "select": "telegram_chat_id",
                        "is_selected": "eq.true",
                        "last_scan_status": "in.(scanning,paused)",
                    },
                )
                resume_ids = {str(row.get("telegram_chat_id")) for row in resume_rows}
                resume_groups = [dialog for dialog in active_groups if str(dialog.id) in resume_ids]
                if resume_groups:
                    print(f"Resuming {len(resume_groups)} unfinished app-joined Telegram group scan(s) before discovering new modules.")
                    return resume_groups, {"selected": len(resume_groups), "resumed": True}, active_groups, control, selected_ids
            while True:
                if COLLECTOR_MODE == "auto_pipeline":
                    queue_state = await fill_auto_pipeline_queue()
                    if not queue_state.get("queued"):
                        return [], queue_state, active_groups, control, selected_ids
                configured_batch_size = 2 if os.getenv("TELEGRAM_MODULE_BATCH_SIZE", "1").strip() == "2" else 1
                result = await run_group_manager(
                    client, "prepare_download", supabase_request, drive_download, DRIVE_ROOT,
                    ("double" if configured_batch_size == 2 else "single")
                    if COLLECTOR_MODE == "auto_pipeline"
                    else os.getenv("COLLECTOR_SCOPE", "selected").strip().lower(),
                )
                join_errors = int(result.get("errors", 0) or 0)
                totals["groups_join_failed"] += join_errors
                totals["failed"] += join_errors
                if result.get("paused"):
                    return [], result, active_groups, control, selected_ids
                candidate_rows = supabase_request(
                    "GET", "telegram_group_candidates",
                    params={
                        "select": "telegram_chat_id",
                        "is_selected": "eq.true",
                        "membership_status": "eq.member",
                    },
                )
                candidate_chat_ids = {
                    str(row["telegram_chat_id"]) for row in candidate_rows
                    if row.get("telegram_chat_id")
                }
                supabase_request("PATCH", "telegram_groups", {"is_selected": False}, {"is_selected": "eq.true"})
                for candidate_chat_id in candidate_chat_ids:
                    supabase_request("PATCH", "telegram_groups", {"is_selected": True},
                        {"telegram_chat_id": f"eq.{candidate_chat_id}"})

                refreshed_groups = []
                async for dialog in client.iter_dialogs():
                    if telegram_dialog_is_member(dialog):
                        refreshed_groups.append(dialog)
                refreshed_control, refreshed_ids = sync_telegram_groups(refreshed_groups)
                batch_groups = [dialog for dialog in refreshed_groups if str(dialog.id) in refreshed_ids]
                if batch_groups:
                    return batch_groups, result, refreshed_groups, refreshed_control, refreshed_ids

                if candidate_chat_ids:
                    detail = "Telegram did not expose the joined group in the active dialog list; skipped this candidate batch."
                    supabase_request("PATCH", "telegram_group_candidates", {
                        "membership_status": "error", "is_selected": False, "last_error": detail,
                    }, {"telegram_chat_id": "in.(" + ",".join(candidate_chat_ids) + ")"})
                if int(result.get("selected", 0) or 0) == 0:
                    if COLLECTOR_MODE == "auto_pipeline":
                        continue
                    return [], result, refreshed_groups, refreshed_control, refreshed_ids
                print("This batch produced no active group dialogs; continuing to the next selected batch.")

        async def refresh_module_progress_for_batch(batch_groups):
            """Publish unique module counts for the currently selected Telegram batch."""
            batch_chat_ids = {str(dialog.id) for dialog in batch_groups}
            rows = supabase_request(
                "GET", "telegram_group_candidates",
                params={
                    "select": "module_code,telegram_chat_id,group_title",
                    "is_selected": "eq.true",
                    "link_status": "eq.found",
                    "user_confirmed_join_at": "not.is.null",
                },
            )
            module_group_map = {}
            for row in rows:
                code = str(row.get("module_code") or "").strip().upper()
                chat_id = str(row.get("telegram_chat_id") or "").strip()
                exact_match = re.search(
                    r"\\[\\s*100(?:\\.0+)?\\s*%\\s*match\\s*\\]",
                    str(row.get("group_title") or ""), re.IGNORECASE,
                )
                if code and chat_id in batch_chat_ids and exact_match:
                    module_group_map.setdefault(code, set()).add(chat_id)
            totals["module_group_map"] = module_group_map
            totals["modules_total_planned"] = len(module_group_map)
            completed_ids = totals.setdefault("module_completed_group_ids", set())
            totals["modules_processed"] = sum(
                1 for ids in module_group_map.values() if ids and ids.issubset(completed_ids)
            )
            totals["modules_remaining"] = max(
                0, totals["modules_total_planned"] - totals["modules_processed"]
            )

        if CANDIDATE_MODE:
            selected_candidates = supabase_request(
                "GET", "telegram_group_candidates",
                params={
                    "select": "module_code,telegram_chat_id,group_title",
                    "is_selected": "eq.true",
                    "link_status": "eq.found",
                    "user_confirmed_join_at": "not.is.null",
                },
            )
            exact_selected = [
                row for row in selected_candidates
                if re.search(r"\[\s*100(?:\.0+)?\s*%\s*match\s*\]", str(row.get("group_title") or ""), re.IGNORECASE)
            ]
            totals["groups_total_planned"] = len(exact_selected)
            module_group_map = {}
            for row in exact_selected:
                code = str(row.get("module_code") or "").strip().upper()
                chat_id = str(row.get("telegram_chat_id") or "").strip()
                if code and chat_id:
                    module_group_map.setdefault(code, set()).add(chat_id)
            totals["module_group_map"] = module_group_map
            totals["modules_total_planned"] = len(module_group_map)
            totals["modules_processed"] = 0
            totals["modules_remaining"] = len(module_group_map)
            if not control.get("enabled", True):
                update_collection_control(
                    run_requested=False,
                    last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                    last_run_status="paused",
                    last_run_summary="Collection is paused. No module groups were joined.",
                )
                return
            selected_groups, prepare_result, active_groups, control, selected_ids = await prepare_candidate_batch()
            await refresh_module_progress_for_batch(selected_groups)
            print("Selected module groups prepared for temporary document access: " + str(prepare_result))
            if not selected_groups:
                if prepare_result.get("paused"):
                    update_collection_control(
                        run_requested=False,
                        last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                        last_run_status="paused",
                        last_run_summary="Collection was paused while preparing the next Telegram group batch.",
                    )
                    return
                if COLLECTOR_MODE == "auto_pipeline":
                    continue_pipeline = bool(prepare_result.get("continue_pipeline"))
                    publish_progress(
                        totals, "pipeline_search_checkpoint" if continue_pipeline else "pipeline_exhausted",
                        auto_continue=continue_pipeline,
                    )
                    update_collection_control(
                        run_requested=False,
                        last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                        last_run_status="completed",
                        last_run_summary=(
                            "Searched the next catalogue batch; continuing automatically."
                            if continue_pipeline else
                            "Automatic Telegram module pipeline completed; no pending catalogue modules or exact matches remain."
                        ),
                    )
                    return
                raise RuntimeError("No selected module groups could be joined for document downloads.")

        if COLLECTOR_MODE in {"catalogue", "discover_all", "discover_selected", "join", "leave", "leave_app_joined", "bot_chat_send", "bot_chat_click"}:
            from group_manager import run_group_manager
            update_collection_control(
                last_run_started_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="running",
                last_run_summary=f"Telegram group-management operation started: {COLLECTOR_MODE}.",
            )
            result = await run_group_manager(
                client, COLLECTOR_MODE, supabase_request, drive_download,
                DRIVE_ROOT, os.getenv("COLLECTOR_SCOPE", "all").strip().lower(),
            )
            summary = ", ".join(f"{key}={value}" for key, value in result.items())
            operation_errors = int(result.get("errors", 0) or 0)
            operation_progress = {"phase": f"{COLLECTOR_MODE}_completed", **result, "updated_at": datetime.now(timezone.utc).isoformat()}
            if "total" in result:
                operation_progress["modules_total"] = result.get("total", 0)
                operation_progress["modules_processed"] = result.get("processed", 0)
            if "selected" in result:
                operation_progress["groups_total"] = result.get("selected", 0)
                operation_progress["groups_processed"] = result.get("joined_or_existing", result.get("left", 0)) + operation_errors
            was_cancelled = bool(result.get("cancelled", False))
            update_collection_control(
                run_requested=False,
                stop_requested=False,
                last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="cancelled" if was_cancelled else ("completed_with_errors" if operation_errors else "completed"),
                last_run_summary=f"{COLLECTOR_MODE} {'stopped' if was_cancelled else 'completed'}. {summary}",
                progress=operation_progress,
            )
            print(f"Telegram group-management operation completed: {summary}")
            return

        print(f"Telegram groups discovered: {len(active_groups)}")
        print(f"Groups selected by administrator: {len(selected_ids)}")

        if COLLECTOR_MODE == "refresh":
            update_collection_control(
                run_requested=False,
                last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="completed",
                last_run_summary=f"Group refresh completed. Found {len(active_groups)} active Telegram groups.",
            )
            publish_progress(totals, "groups_refreshed", len(active_groups), len(active_groups))
            print("Refresh-only mode: group list updated; no document history was scanned.")
            return

        if not control.get("enabled", True):
            print("Collection is paused by the administrator. Group list was refreshed; no documents were downloaded.")
            update_collection_control(
                run_requested=False,
                last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="paused",
                last_run_summary="Paused by administrator. Telegram group list refreshed.",
            )
            return

        if COLLECTOR_GROUP_ID:
            selected_groups = [dialog for dialog in active_groups if str(dialog.id) == COLLECTOR_GROUP_ID]
            if not selected_groups:
                raise RuntimeError("The requested Telegram group is no longer active.")
        else:
            selected_groups = [dialog for dialog in active_groups if str(dialog.id) in selected_ids]

        if COLLECTOR_MODE in {"download", "backfill"} and not CANDIDATE_MODE and not selected_groups:
            raise RuntimeError(
                "No joined Telegram groups are selected for scanning. "
                "Use Start Automatic Module Pipeline to search the module CSV, "
                "process confirmed exact matches, and manage temporary group membership."
            )

        if COLLECTOR_MODE == "backfill":
            # Revisit the complete document history without deleting hashes or Drive files.
            for dialog in selected_groups:
                state["last_document_message_id"][str(dialog.id)] = 0
            save_state(state_file, state)
            print("Backfill mode: reset only selected-group message cursors; duplicate fingerprints and Drive files are preserved.")
        totals["groups_scanned"] = 0
        selected_counts = {}
        for dialog in selected_groups:
            selected_counts[dialog.name] = selected_counts.get(dialog.name, 0) + 1
        duplicates = [name for name, count in selected_counts.items() if count > 1]
        if duplicates:
            raise RuntimeError("Selected Telegram groups have duplicate titles: " + ", ".join(repr(x) for x in duplicates))

        # Resume after the last group checkpointed in the previous run. Each group
        # keeps its own message cursor, so rotating the start prevents large histories
        # from starving the remaining selected modules.
        last_group_id = str(state.get("last_processed_group_id") or "")
        if last_group_id and selected_groups:
            last_index = next(
                (index for index, dialog in enumerate(selected_groups)
                 if str(dialog.id) == last_group_id),
                None,
            )
            if last_index is not None:
                selected_groups = selected_groups[last_index + 1:] + selected_groups[:last_index + 1]

        publish_progress(totals, "starting", len(selected_groups), 0)
        update_collection_control(
            run_requested=False,
            last_run_started_at=datetime.now(timezone.utc).isoformat(),
            last_run_status="running",
            last_run_summary=f"Processing {len(selected_groups)} selected groups.",
        )
        print("Only selected groups will be scanned. Unselected groups will not have their history searched.")
        print("Searching document attachments only; ordinary messages are not iterated.")

        run_deadline = time.monotonic() + MAX_RUN_MINUTES * 60
        run_rclone("mkdir", IMPORTS_REMOTE)
        STORAGE_ROUTER.activate()
        known_md5 = set(str(x).lower() for x in state.get("known_md5", []))
        known_sha256 = set(str(x).lower() for x in state.get("known_sha256", []))
        # Build the full Drive hash index once. Every group/category listing is
        # refreshed on demand and includes MD5, so a crash before a batch checkpoint
        # is reconciled locally without rescanning the entire Drive tree every run.
        if selected_groups and not state.get("drive_index_initialized", False):
            drive_md5_index = await asyncio.to_thread(load_existing_drive_index, IMPORTS_REMOTE)
            if drive_md5_index is not None:
                known_md5.update(drive_md5_index)
                state["drive_index_initialized"] = True
            else:
                state["drive_index_initialized"] = False

        if STORAGE_ROUTER.enabled:
            account_signature = sorted(
                f"{account.get('id') or 'primary'}:{account['root']}"
                for account in STORAGE_ROUTER._accounts()
            )
            if state.get("storage_account_signature") != account_signature:
                secondary_hashes = await asyncio.to_thread(STORAGE_ROUTER.existing_md5_hashes)
                known_md5.update(secondary_hashes)
                if STORAGE_ROUTER.index_complete:
                    state["storage_account_signature"] = account_signature
                else:
                    print("One or more secondary Drive indexes were unavailable; they will be retried on the next run.")

        download_semaphore = asyncio.Semaphore(DOWNLOAD_CONCURRENCY)
        upload_semaphore = asyncio.Semaphore(UPLOAD_CONCURRENCY)
        run_paused = False
        run_cancelled = False
        run_budget_reached = False

        state_lock = asyncio.Lock()

        async def checkpoint_group_state(group_id: str, cursor: int):
            # Serialize shared state updates and durable checkpoints across module tasks.
            async with state_lock:
                state["last_document_message_id"][group_id] = cursor
                state["last_processed_group_id"] = group_id
                state["known_md5"] = sorted(known_md5)
                state["known_sha256"] = sorted(known_sha256)
                await asyncio.to_thread(save_state, state_file, state)

        async def process_dialog(dialog):
            title = dialog.name
            folder = group_folder_name(title)
            remote_folder = f"{IMPORTS_REMOTE}/{folder}"
            group_id = str(dialog.id)
            ACTIVE_GROUPS.add(title)
            cursor = int(state["last_document_message_id"].get(group_id, 0))
            totals["groups_scanned"] += 1

            print(f"\nScanning group: {title}")
            if cursor == 0:
                print("Initial document scan: searching all available document history.")
            else:
                print(f"Resuming document scan after Telegram message ID {cursor}.")

            if not STORAGE_ROUTER.enabled:
                run_rclone("mkdir", remote_folder)
            reset_group_cancel_request(group_id)
            category_file_index = {}
            scan_interrupted = False
            module_cancelled = False
            module_paused = False
            group_error = ""
            group_access_denied = False
            group_downloaded_count = 0
            update_telegram_group(group_id, "scanning", 0)
            totals["current_module"] = next(
                (code for code, ids in totals.get("module_group_map", {}).items() if group_id in ids), ""
            )
            publish_progress(totals, "scanning_group", len(selected_groups), totals["groups_completed"], title)

            state_checkpointed = False

            async def poll_group_controls():
                nonlocal module_paused, module_cancelled, run_cancelled, run_paused, run_budget_reached
                if await asyncio.to_thread(collection_stop_requested):
                    module_cancelled = True
                    run_cancelled = True
                    print(f"Cancellation requested for {title}; finishing the current safe batch and stopping the workflow.")
                    return False
                if run_deadline is not None and time.monotonic() >= run_deadline:
                    module_paused = True
                    run_paused = True
                    run_budget_reached = True
                    print(
                        f"Collector reached its {MAX_RUN_MINUTES}-minute safety window; "
                        "saving this checkpoint and automatically queueing the next run."
                    )
                    return False
                if not await asyncio.to_thread(collection_enabled):
                    module_paused = True
                    run_paused = True
                    print("Global collection pause requested; finishing the current safe batch and stopping the run.")
                    return False
                if await asyncio.to_thread(group_cancel_requested, group_id):
                    module_cancelled = True
                    print(f"Cancellation requested for {title}; stopping after the current safe batch.")
                    return False
                if await asyncio.to_thread(group_pause_requested, group_id):
                    module_paused = True
                    print(f"Pause requested for {title}; stopping after the current safe batch.")
                    return False
                return True

            async def process_document_batch(batch):
                nonlocal cursor, group_error, state_checkpointed, group_downloaded_count
                state_checkpointed = False
                download_jobs = {}
                plans = {}
                outcomes = {}
                upload_jobs = {}

                for message in batch:
                    message_id = int(message.id)
                    totals["documents_found"] += 1
                    filename, extension = document_name(message)
                    if not extension or extension not in ALLOWED_EXTENSIONS:
                        outcomes[message_id] = ("unsupported", None)
                        continue
                    if message.document.size and message.document.size > MAX_FILE_SIZE:
                        outcomes[message_id] = ("too_large", None)
                        continue

                    filename = re.sub(r'[\\/:*?"<>|]', "_", filename).strip()
                    if not filename:
                        filename = f"document_{message_id}{extension}"
                    category = classify_study_document(filename, message.message or "", title)
                    if category == "Others":
                        print(f"  Retaining unclassified document in Others: {title}/{filename}")
                    local_file = work / f"{group_id}_{message_id}_{filename}"
                    plans[message_id] = {
                        "filename": filename,
                        "category": category,
                        "local_file": local_file,
                        "category_folder": f"{remote_folder}/{category}",
                    }
                    download_jobs[message_id] = asyncio.create_task(
                        download_document_with_retry(message, local_file, download_semaphore)
                    )

                if download_jobs:
                    downloaded_results = await asyncio.gather(*download_jobs.values())
                    for message_id, result in zip(download_jobs.keys(), downloaded_results):
                        local_file, error = result
                        plans[message_id]["download_error"] = error
                        plans[message_id]["local_file"] = local_file or plans[message_id]["local_file"]

                for message in batch:
                    message_id = int(message.id)
                    if message_id in outcomes:
                        continue
                    plan = plans[message_id]
                    download_error = plan.get("download_error")
                    local_file = plan["local_file"]
                    if download_error:
                        outcomes[message_id] = ("failed", f"Download failed after three attempts: {str(download_error)[:500]}")
                        continue

                    try:
                        md5_value, sha256_value = await asyncio.to_thread(file_hashes, local_file)
                        async with state_lock:
                            already_known = md5_value in known_md5 or sha256_value in known_sha256
                        if already_known:
                            outcomes[message_id] = ("duplicate", None)
                            continue
                            outcomes[message_id] = ("duplicate", None)
                            continue

                        category = plan["category"]
                        category_folder = plan["category_folder"]
                        if category not in category_file_index:
                            if STORAGE_ROUTER.enabled:
                                category_file_index[category] = {}
                            else:
                                await asyncio.to_thread(run_rclone, "mkdir", category_folder)
                                category_file_index[category] = await asyncio.to_thread(list_folder_files, category_folder)
                        existing_files = category_file_index[category]
                        filename = plan["filename"]
                        stem, suffix = Path(filename).stem, Path(filename).suffix
                        target_name = filename

                        if existing_files is None:
                            # If listing is unavailable, deterministic message IDs prevent overwrites.
                            target_name = f"{stem}_message_{message_id}{suffix}"
                        elif target_name in existing_files:
                            existing_md5 = existing_files.get(target_name, "")
                            if existing_md5 and existing_md5 == md5_value:
                                outcomes[message_id] = ("duplicate", None)
                                continue
                            target_name = f"{stem}_message_{message_id}{suffix}"
                            counter = 2
                            while target_name in existing_files:
                                if existing_files.get(target_name) == md5_value and existing_files.get(target_name):
                                    outcomes[message_id] = ("duplicate", None)
                                    break
                                target_name = f"{stem}_message_{message_id}_{counter}{suffix}"
                                counter += 1
                            if message_id in outcomes:
                                continue

                        if existing_files is not None:
                            # Reserve names before starting uploads so same-batch files cannot collide.
                            existing_files[target_name] = md5_value
                        remote_file = f"{category_folder}/{target_name}"
                        upload_callable = None
                        if STORAGE_ROUTER.enabled:
                            relative_path = f"{folder}/{category}/{target_name}"
                            def upload_via_router(
                                source=local_file,
                                relative=relative_path,
                                name=target_name,
                                size=local_file.stat().st_size,
                                md5=md5_value,
                                sha=sha256_value,
                                chat=group_id,
                                telegram_message=message_id,
                            ):
                                return STORAGE_ROUTER.upload(
                                    source, relative, name, size, md5, sha,
                                    telegram_chat_id=chat,
                                    telegram_message_id=telegram_message,
                                )
                            upload_callable = upload_via_router
                        upload_jobs[message_id] = {
                            "task": asyncio.create_task(
                                upload_document_with_retry(
                                    local_file, remote_file, upload_semaphore,
                                    upload_callable=upload_callable,
                                )
                            ),
                            "md5": md5_value,
                            "sha256": sha256_value,
                            "category": category,
                            "target_name": target_name,
                        }
                    except Exception as error:
                        outcomes[message_id] = ("failed", f"Document preparation failed: {str(error)[:500]}")

                if upload_jobs:
                    upload_results = await asyncio.gather(
                        *(item["task"] for item in upload_jobs.values())
                    )
                    for message_id, result in zip(upload_jobs.keys(), upload_results):
                        if isinstance(result, Exception):
                            outcomes[message_id] = ("failed", f"Drive upload failed after three attempts: {str(result)[:500]}")
                        else:
                            item = upload_jobs[message_id]
                            if isinstance(result, dict):
                                item["storage_result"] = result
                                remote_path = str(result.get("remote_path") or "")
                                if remote_path:
                                    item["target_name"] = Path(remote_path).name
                                if result.get("duplicate"):
                                    outcomes[message_id] = ("duplicate", item)
                                    continue
                            outcomes[message_id] = ("uploaded", item)

                # Advance the durable cursor in message order only after every file in
                # this batch has either saved, been identified as duplicate, or failed
                # its bounded retries. One atomic state upload checkpoints the batch.
                for message in batch:
                    message_id = int(message.id)
                    status, detail = outcomes.get(message_id, ("failed", "Document batch returned no result."))
                    if status == "unsupported":
                        totals["unsupported"] += 1
                    elif status == "too_large":
                        totals["too_large"] += 1
                    elif status == "duplicate":
                        if isinstance(detail, dict):
                            async with state_lock:
                                known_md5.add(detail["md5"])
                                known_sha256.add(detail["sha256"])
                        totals["duplicate_content_skipped"] += 1
                        print(f"  Duplicate content skipped: {title}/Telegram message {message_id}")
                    elif status == "uploaded":
                        item = detail
                        async with state_lock:
                            known_md5.add(item["md5"])
                            known_sha256.add(item["sha256"])
                        group_downloaded_count += 1
                        if item["category"] == "Others":
                            totals["saved_to_others"] += 1
                        if item["category"] == "Needs Review":
                            totals["review_queued"] += 1
                        totals["downloaded"] += 1
                        print(f"  Saved: {title}/{item['target_name']}")
                    else:
                        totals["failed"] += 1
                        group_error = str(detail)
                        async with state_lock:
                            failed_items = state.setdefault("failed_document_messages", {}).setdefault(group_id, [])
                            if not any(int(entry.get("message_id", -1)) == message_id for entry in failed_items):
                                failed_items.append({"message_id": message_id, "error": str(detail)})
                        print(f"  Skipped after retries: {title}/Telegram message {message_id}: {detail}")
                    cursor = message_id

                await checkpoint_group_state(group_id, cursor)
                state_checkpointed = True
                publish_progress(
                    totals, "batch_checkpointed", len(selected_groups),
                    totals["groups_scanned"] - 1, title,
                    f"Through Telegram message {cursor}",
                )
                for plan in plans.values():
                    plan["local_file"].unlink(missing_ok=True)

            try:
                batch = []
                stop_scan = False
                async for message in iter_documents_with_retry(client, dialog.entity, cursor, title):
                    batch.append(message)
                    if len(batch) >= DOCUMENT_BATCH_SIZE:
                        if not await poll_group_controls():
                            stop_scan = True
                            break
                        await process_document_batch(batch)
                        batch = []
                if batch and not stop_scan and await poll_group_controls():
                    await process_document_batch(batch)
                elif batch:
                    # These messages were only prefetched from Telegram; the durable
                    # cursor has not advanced, so the next run safely fetches them again.
                    pass

            except FloodWaitError as error:
                print(f"Group rate limit: waiting {error.seconds} seconds.")
                await asyncio.sleep(error.seconds + 2)
                totals["failed"] += 1
                scan_interrupted = True
                group_error = f"Telegram rate limit: {error.seconds} seconds."
            except Exception as error:
                print(f"Group document-search error ({title}): {error}")
                totals["failed"] += 1
                scan_interrupted = True
                group_error = str(error)
                group_access_denied = is_permanent_group_access_error(error)
                if group_access_denied:
                    print(f"Permanent Telegram access failure for {title}; the app will exit this app-joined group instead of retaining an unusable membership.")

            # The cursor is saved after each completed document, so an interrupted
            # group resumes at the first document that was not completed.
            if not state_checkpointed:
                await checkpoint_group_state(group_id, cursor)
            if scan_interrupted:
                print(f"Scan paused safely for {title}; the next run will resume.")
                if should_count_group_interruption_failure(module_paused, group_access_denied):
                    totals["failed"] += 1
                if not group_error:
                    group_error = "Collection paused after a document or Telegram error."
            else:
                print(f"Document scan completed for {title}.")

            group_status = "cancelled" if module_cancelled else ("paused" if module_paused or scan_interrupted else ("completed_with_errors" if group_error else "completed"))
            group_downloaded = group_downloaded_count
            update_telegram_group(group_id, group_status, group_downloaded, group_error)
            if not module_paused:
                supabase_request("PATCH", "telegram_groups", {"pause_requested": False},
                    {"telegram_chat_id": f"eq.{group_id}"})
            if CANDIDATE_MODE and module_cancelled:
                supabase_request("PATCH", "telegram_groups", {"is_selected": False},
                    {"telegram_chat_id": f"eq.{group_id}"})
                supabase_request("PATCH", "telegram_group_candidates", {"is_selected": False},
                    {"telegram_chat_id": f"eq.{group_id}"})
            if CANDIDATE_MODE and scan_interrupted and not module_paused:
                # A group-history failure must not block the remaining module batches.
                # Keep membership for a safe manual resume, but remove it from this run's queue.
                supabase_request("PATCH", "telegram_groups", {"is_selected": False},
                    {"telegram_chat_id": f"eq.{group_id}"})
                supabase_request("PATCH", "telegram_group_candidates", {"is_selected": False},
                    {"telegram_chat_id": f"eq.{group_id}"})
            if should_exit_app_joined_group(
                module_paused, module_cancelled, scan_interrupted, group_access_denied,
            ):
                from group_manager import finish_download_group
                lifecycle = await finish_download_group(client, supabase_request, group_id)
                if lifecycle.get("left"):
                    totals["groups_left"] += 1
                if lifecycle.get("chat_deleted"):
                    totals["chats_deleted"] += 1
                if lifecycle.get("error"):
                    totals["failed"] += 1
                print(f"Telegram group cleanup: {lifecycle}")
            if not module_paused:
                totals["groups_completed"] += 1
            if CANDIDATE_MODE and not module_paused and not module_cancelled and (not scan_interrupted or group_access_denied):
                totals.setdefault("module_completed_group_ids", set()).add(group_id)
                completed_ids = totals["module_completed_group_ids"]
                totals["modules_processed"] = sum(
                    1 for code, ids in totals.get("module_group_map", {}).items()
                    if ids and ids.issubset(completed_ids)
                )
                totals["modules_remaining"] = max(0, totals.get("modules_total_planned", 0) - totals["modules_processed"])
            phase = "group_cancelled" if module_cancelled else ("group_paused" if module_paused else ("group_completed" if not scan_interrupted else "group_error"))
            totals["current_module"] = next(
                (code for code, ids in totals.get("module_group_map", {}).items() if group_id in ids), ""
            )
            publish_progress(totals, phase, len(selected_groups), totals["groups_scanned"], title)
            clear_group_cancel_request(group_id)
            ACTIVE_GROUPS.discard(title)

        while selected_groups:
            configured_batch_size = 2 if os.getenv("TELEGRAM_MODULE_BATCH_SIZE", "1").strip() == "2" else 1
            if COLLECTOR_MODE == "auto_pipeline" and configured_batch_size == 2:
                # One Telethon client/session handles both module groups concurrently.
                # Shared checkpoints are serialized; file transfers use shared semaphores.
                for offset in range(0, len(selected_groups), 2):
                    if not collection_enabled():
                        run_paused = True
                        print("Collection paused by administrator; stopping before the next module pair.")
                        break
                    pair = selected_groups[offset:offset + 2]
                    await asyncio.gather(*(process_dialog(dialog) for dialog in pair))
                    if run_paused:
                        print("Run budget reached; leaving remaining selected groups for the next scheduled run.")
                        break
                    if collection_stop_requested():
                        run_cancelled = True
                        print("Administrator cancellation acknowledged; no further Telegram groups will be processed.")
                        break
            else:
                for dialog in selected_groups:
                    if not collection_enabled():
                        run_paused = True
                        print("Collection paused by administrator; stopping before the next group.")
                        break
                    await process_dialog(dialog)
                    if run_paused:
                        print("Run budget reached; leaving the remaining selected groups for the next scheduled run.")
                        break
                    if collection_stop_requested():
                        run_cancelled = True
                        print("Administrator cancellation acknowledged; no further Telegram groups will be processed.")
                        break

            if run_cancelled:
                break
            if not CANDIDATE_MODE or not collection_enabled():
                if not collection_enabled():
                    run_paused = True
                break

            unresolved = supabase_request(
                "GET", "telegram_group_candidates",
                params={
                    "select": "telegram_chat_id",
                    "is_selected": "eq.true",
                    "membership_status": "eq.member",
                },
            )
            if unresolved:
                run_paused = True
                print("A group remains selected because its scan was paused or interrupted. Leaving it joined for safe resume.")
                break

            selected_groups, next_batch, active_groups, control, selected_ids = await prepare_candidate_batch()
            await refresh_module_progress_for_batch(selected_groups)
            totals["groups_discovered"] = len(active_groups)
            if not selected_groups:
                print("All selected Telegram module groups have been processed.")
                break
            selected_counts = {}
            for dialog in selected_groups:
                selected_counts[dialog.name] = selected_counts.get(dialog.name, 0) + 1
            duplicates = [name for name, count in selected_counts.items() if count > 1]
            if duplicates:
                raise RuntimeError("Selected Telegram groups have duplicate titles: " + ", ".join(repr(x) for x in duplicates))
            print(f"Next batch prepared: {len(selected_groups)} groups.")

        # Retry cleanup for every processed group, regardless of whether the
        # Telegram account joined before or during this collector run.
        from group_manager import run_group_manager
        cleanup = await run_group_manager(
            client, "leave_app_joined", supabase_request, drive_download, DRIVE_ROOT,
            os.getenv("COLLECTOR_SCOPE", "selected").strip().lower(),
        )
        totals["groups_left"] += int(cleanup.get("left", 0) or 0)
        totals["chats_deleted"] += int(cleanup.get("chats_deleted", 0) or 0)
        totals["failed"] += int(cleanup.get("errors", 0) or 0)
        print("App-joined group cleanup retry summary: " + str(cleanup))
        cleanup_finalized = True

        summary = ", ".join(f"{name}={value}" for name, value in totals.items())
        final_status = "cancelled" if run_cancelled else ("completed_with_errors" if totals["failed"] else ("paused" if run_paused else "completed"))
        publish_progress(
            totals, final_status, len(selected_groups), totals["groups_completed"],
            auto_continue=(run_budget_reached or pipeline_continue) and not run_cancelled,
        )
        update_collection_control(
            run_requested=False,
            stop_requested=False,
            last_run_finished_at=datetime.now(timezone.utc).isoformat(),
            last_run_status=final_status,
            last_run_summary=("Workflow cancelled safely. " + summary) if run_cancelled else summary,
        )
        print("\nCOLLECTION SUMMARY")
        for name, value in totals.items():
            print(f"{name}: {value}")

    except Exception as error:
        try:
            update_collection_control(
                run_requested=False,
                stop_requested=False,
                last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="failed",
                last_run_summary=f"{COLLECTOR_MODE} failed: {str(error)[:900]}",
            )
        except Exception as status_error:
            print(f"WARNING: Could not update failed workflow status: {status_error}")
        raise
    finally:
        if authorised and client.is_connected() and not cleanup_finalized:
            try:
                from group_manager import run_group_manager
                cleanup = await run_group_manager(
                    client, "leave_app_joined", supabase_request, drive_download, DRIVE_ROOT,
                    os.getenv("COLLECTOR_SCOPE", "selected").strip().lower(),
                )
                print("Temporary app-managed Telegram memberships cleaned up: " + str(cleanup))
            except Exception as cleanup_error:
                print(f"WARNING: Could not automatically exit every temporary group: {cleanup_error}")
        if client.is_connected():
            await client.disconnect()
        local_session = Path(session_base + ".session")
        if authorised and local_session.exists():
            drive_upload(local_session, f"{PRIVATE_REMOTE}/telegram_account.session")
            print("Telegram session safely updated in Google Drive.")
        shutil.rmtree(work, ignore_errors=True)


async def guarded_main():
    try:
        await main()
    except Exception as error:
        try:
            update_collection_control(
                run_requested=False,
                last_run_finished_at=datetime.now(timezone.utc).isoformat(),
                last_run_status="failed",
                last_run_summary=f"{COLLECTOR_MODE} failed before worker startup completed: {str(error)[:900]}",
            )
        except Exception as status_error:
            print(f"WARNING: Could not clear the Telegram workflow queue after startup failure: {status_error}")
        raise


if __name__ == "__main__":
    asyncio.run(guarded_main())

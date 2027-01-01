"""In-app Telegram module search, join and leave operations.

This worker is invoked only by the authenticated administrator workflow.
It reuses the existing authorised Telethon session restored by collector.py.
"""
from __future__ import annotations

import asyncio
import csv
import os
import re
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

from telethon import utils
from telethon.errors import FloodWaitError
from telethon.tl.functions.channels import JoinChannelRequest
from telethon.tl.functions.messages import CheckChatInviteRequest, ImportChatInviteRequest
from telethon.tl.types import ChatInviteAlready

BOT_USERNAME = "unisagroupsbot"
MODULE_CSV_RELATIVE = "official_undergraduate_catalogue/unisa_undergraduate_modules.csv"
MODULE_CSV_FILE_ID = os.getenv("MODULE_CSV_FILE_ID", "").strip()
MODULE_CSV_RAW_URL = os.getenv(
    "MODULE_CSV_RAW_URL",
    "https://raw.githubusercontent.com/Ndumiso19894/Student-Module-Hub-/main/UNISA-Module-Research/exports/mega_deduplicated_next_module_list_2026-12-24.csv",
).strip()


def download_module_catalogue_csv(drive_download, drive_root: str, destination: Path) -> str:
    """Load the current MEGA-deduplicated collector input from its versioned GitHub CSV."""
    if MODULE_CSV_RAW_URL:
        request = urllib.request.Request(
            MODULE_CSV_RAW_URL,
            headers={"User-Agent": "Student-Module-Hub-Collector/1.0"},
        )
        try:
            with urllib.request.urlopen(request, timeout=45) as response:
                content = response.read()
            if not content or b"module_code,module_name" not in content[:500]:
                raise RuntimeError("The GitHub module CSV is empty or has an unexpected header.")
            destination.write_bytes(content)
            return "mega_deduplicated_github_csv_2026_12_24_missing_from_mega"
        except Exception as error:
            raise RuntimeError(f"Could not load the configured GitHub module list: {error}") from error
    module_csv_file_id = configured_module_csv_file_id(None)
    remote_csv = f"gdriveid:{module_csv_file_id}" if module_csv_file_id else f"{drive_root.rstrip('/')}/{MODULE_CSV_RELATIVE}"
    drive_download(remote_csv, destination, required=True)
    return "google_drive_csv"
SEARCH_DELAY_SECONDS = 8
BOT_REPLY_TIMEOUT_SECONDS = 45
SEARCH_BATCH_SIZE = 10
GROUP_JOIN_BATCH_SIZE = 10
TELEGRAM_REQUEST_TIMEOUT_SECONDS = max(15, min(180, int(os.getenv("TELEGRAM_REQUEST_TIMEOUT_SECONDS", "60"))))
TELEGRAM_DIALOG_TIMEOUT_SECONDS = max(30, min(300, int(os.getenv("TELEGRAM_DIALOG_TIMEOUT_SECONDS", "180"))))


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


def configured_module_csv_file_id(supabase_request) -> str:
    rows = supabase_request(
        "GET", "telegram_collection_control",
        params={"id": "eq.1", "select": "module_csv_file_id"},
    )
    configured = str(rows[0].get("module_csv_file_id") or "").strip() if rows else ""
    if configured and not re.fullmatch(r"[A-Za-z0-9_-]{10,200}", configured):
        raise RuntimeError("The saved Google Drive module CSV file ID is invalid.")
    return configured or MODULE_CSV_FILE_ID


def _normalise_header(value: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", (value or "").strip().lower()).strip("_")


def read_module_csv(path: Path) -> list[dict[str, str]]:
    """Read the Drive catalogue, accepting the common UNISA CSV header variants."""
    with path.open("r", encoding="utf-8-sig", newline="") as handle:
        reader = csv.DictReader(handle)
        if not reader.fieldnames:
            raise RuntimeError("The module CSV has no header row.")
        columns = {_normalise_header(name): name for name in reader.fieldnames}
        code_key = next((columns[k] for k in (
            "module_code", "modulecode", "code", "module"
        ) if k in columns), None)
        name_key = next((columns[k] for k in (
            "module_name", "module_title", "modulename", "title", "name"
        ) if k in columns), None)
        if not code_key:
            raise RuntimeError(
                "The module CSV needs a module_code or code column. "
                f"Found headers: {', '.join(reader.fieldnames)}"
            )
        rows: dict[str, dict[str, str]] = {}
        for raw in reader:
            code = (raw.get(code_key) or "").strip().upper()
            if not code or not re.fullmatch(r"[A-Z0-9]{4,12}", code):
                continue
            title = (raw.get(name_key) or "").strip() if name_key else ""
            rows[code] = {"module_code": code, "module_name": title}
    if not rows:
        raise RuntimeError("No valid module codes were found in the CSV.")
    return [rows[key] for key in sorted(rows)]


def invite_kind(url: str) -> tuple[str, str]:
    parsed = urllib.parse.urlparse(url)
    path = parsed.path.strip("/")
    if path.startswith("+"):
        return "private_invite", path[1:].split("/")[0]
    if path.startswith("joinchat/"):
        return "private_invite", path.split("/", 1)[1].split("/")[0]
    if parsed.netloc.lower().endswith("t.me") and path:
        return "public_username", path.split("/")[0]
    return "unknown", ""


def _button_urls(message) -> list[str]:
    found: list[str] = []
    for row in (getattr(message, "buttons", None) or []):
        for button in row:
            url = getattr(button, "url", None)
            if url and url.startswith(("https://t.me/", "http://t.me/")) and url not in found:
                found.append(url)
    # Bot results use Telegram text-link entities ("Telegram group"), not
    # necessarily literal URLs in the message body or URL keyboard buttons.
    raw_text = getattr(message, "raw_text", "") or ""
    for entity in (getattr(message, "entities", None) or []):
        url = getattr(entity, "url", None)
        if not url and getattr(entity, "offset", None) is not None and getattr(entity, "length", None):
            url = raw_text[entity.offset:entity.offset + entity.length]
        if url and url.startswith(("https://t.me/", "http://t.me/")) and url not in found:
            found.append(url)
    for match in re.findall(r"https?://t\.me/(?:\+|joinchat/)?[A-Za-z0-9_/-]+", raw_text):
        clean = match.rstrip(".,);]")
        if clean not in found:
            found.append(clean)
    return found


def _linked_invites(message) -> list[dict[str, str]]:
    raw_text = getattr(message, "raw_text", "") or ""
    found: list[dict[str, str]] = []
    for entity in (getattr(message, "entities", None) or []):
        url = getattr(entity, "url", None)
        offset = getattr(entity, "offset", None)
        length = getattr(entity, "length", None)
        if not url and offset is not None and length:
            url = raw_text[offset:offset + length]
        if not url or not url.startswith(("https://t.me/", "http://t.me/")):
            continue
        title = ""
        if offset is not None:
            line_start = raw_text.rfind("\n", 0, offset) + 1
            previous = raw_text[:line_start].rstrip().splitlines()
            if previous:
                title = previous[-1].strip()
                if title.startswith(("└", "L")):
                    previous = previous[:-1]
                    title = previous[-1].strip() if previous else ""
        if url not in [item["url"] for item in found]:
            found.append({"url": url, "title": title[:200]})
    for row in (getattr(message, "buttons", None) or []):
        for button in row:
            url = getattr(button, "url", None)
            if url and url.startswith(("https://t.me/", "http://t.me/")) and url not in [item["url"] for item in found]:
                found.append({"url": url, "title": getattr(button, "text", "")[:200]})
    for match in re.findall(r"https?://t\.me/(?:\+|joinchat/)?[A-Za-z0-9_/-]+", raw_text):
        clean = match.rstrip(".,);]")
        if clean not in [item["url"] for item in found]:
            found.append({"url": clean, "title": ""})
    return found


def _fallback_candidate_title(message, index: int) -> str:
    lines = [
        line.strip() for line in (getattr(message, "raw_text", "") or "").splitlines()
        if line.strip() and "telegram group" not in line.lower()
        and not line.strip().startswith("/")
    ]
    return (lines[index] if index < len(lines) else (lines[0] if lines else f"Telegram group {index + 1}"))[:200]


def _progress(supabase_request, phase: str, total: int, done: int, current: str = "", error: str = ""):
    payload = {
        "phase": phase,
        "modules_total": total,
        "modules_processed": done,
        "current_module": current,
        "current_group": current if phase in {"joining_groups", "leaving_groups"} else "",
        "failed": 1 if error else 0,
        "last_error": error[:500],
        "updated_at": now_iso(),
    }
    if phase in {"joining_groups", "leaving_groups"}:
        payload["groups_total"] = total
        payload["groups_processed"] = done
    supabase_request("PATCH", "telegram_collection_control", {"progress": payload}, {"id": "eq.1"})


def _catalogue_upsert(supabase_request, rows: list[dict[str, str]], source: str):
    # Read existing rows before deactivating the previous source. Re-running
    # discovery must not reset completed searches to pending: doing so makes
    # the alphabetical first modules repeat forever and starves the rest.
    codes = [str(row["module_code"]).strip().upper() for row in rows]
    existing_rows = []
    for offset in range(0, len(codes), 80):
        batch = codes[offset:offset + 80]
        if not batch:
            continue
        existing_rows.extend(supabase_request(
            "GET", "telegram_module_catalogue",
            params={
                "select": "module_code,source_name,is_active_source",
                "module_code": "in.(" + ",".join(batch) + ")",
            },
        ))
    existing_by_code = {
        str(item.get("module_code", "")).upper(): item
        for item in existing_rows
    }

    supabase_request(
        "PATCH", "telegram_module_catalogue",
        {"is_active_source": False},
        {"is_active_source": "eq.true", "source_name": "not.eq.app_request_csv"},
    )

    payload = []
    for row in rows:
        code = str(row["module_code"]).strip().upper()
        item = {
            "module_code": code,
            "module_name": row.get("module_name", ""),
            "source_name": source,
            "is_active_source": True,
            "updated_at": now_iso(),
        }
        previous = existing_by_code.get(code)
        # Only initialise a genuinely new or newly activated source row.
        # Omitting these fields for an already-active row preserves its
        # found/not_found/searching status and its accumulated error history.
        if not previous or previous.get("source_name") != source or not previous.get("is_active_source"):
            item["search_status"] = "pending"
            item["last_error"] = ""
        payload.append(item)

    supabase_request(
        "POST", "telegram_module_catalogue", payload,
        {"on_conflict": "module_code"},
        "resolution=merge-duplicates,return=minimal",
    )

async def _lookup_one(client, bot, module_code: str, supabase_request=None):
    sent = await client.send_message(bot, f"/search {module_code}")
    if supabase_request:
        _save_bot_message(supabase_request, sent, "user")
    loop = asyncio.get_running_loop()
    deadline = loop.time() + BOT_REPLY_TIMEOUT_SECONDS
    captured_by_id = {}
    terminal_terms = ("not found", "no group", "no results", "verif", "approv")
    button_seen_at = None
    last_message_id = sent.id
    while loop.time() < deadline:
        messages = await client.get_messages(bot, limit=10, min_id=sent.id)
        fresh = [message for message in messages if message.id > sent.id]
        for message in fresh:
            captured_by_id[message.id] = message
        captured = sorted(captured_by_id.values(), key=lambda item: item.id)
        latest_id = max(captured_by_id, default=sent.id)
        has_buttons = any(getattr(item, "buttons", None) for item in captured)
        has_terminal_text = any(
            term in (getattr(item, "raw_text", "") or "").lower()
            for item in captured for term in terminal_terms
        )
        if has_buttons:
            if button_seen_at is None or latest_id > last_message_id:
                button_seen_at = loop.time()
            elif loop.time() - button_seen_at >= 6:
                break
        if has_terminal_text:
            break
        last_message_id = latest_id
        await asyncio.sleep(2)

    captured = sorted(captured_by_id.values(), key=lambda item: item.id)
    if supabase_request:
        for message in captured:
            _save_bot_message(supabase_request, message, "bot")
    combined_text = "\n".join((item.raw_text or "") for item in captured).lower()
    if "verif" in combined_text:
        return [], "verification_required", "The service requires Unisa email verification."
    if "approv" in combined_text:
        return [], "requires_admin_approval", "The group requires administrator approval."

    results = []
    for message in captured:
        linked = _linked_invites(message)
        for index, item in enumerate(linked):
            url = item["url"]
            kind, _ = invite_kind(url)
            results.append({
                "group_title": item["title"] or _fallback_candidate_title(message, index),
                "invite_link": url,
                "link_type": kind,
            })
    unique = {row["invite_link"]: row for row in results}
    if unique:
        return list(unique.values()), "found", ""
    if any(term in combined_text for term in ("not found", "no group", "no results")):
        return [], "not_found", "The bot reported no group for this module."
    return [], "unclear", "The bot reply did not contain a recognisable Telegram group link."


def _message_buttons(message) -> list[dict]:
    raw = getattr(message, "raw_text", "") or ""
    items = []
    for entity in (getattr(message, "entities", None) or []):
        url = getattr(entity, "url", None)
        offset, length = getattr(entity, "offset", None), getattr(entity, "length", None)
        if url and offset is not None and length:
            items.append({"type": "url", "text": raw[offset:offset + length][:160], "url": url})
    for row_index, row in enumerate(getattr(message, "buttons", None) or []):
        for col_index, button in enumerate(row):
            url = getattr(button, "url", None)
            items.append({
                "type": "url" if url else ("callback" if getattr(button, "data", None) is not None else "other"),
                "text": str(getattr(button, "text", "") or "Button")[:160],
                "url": url or "",
                "row": row_index, "col": col_index,
            })
    return items


def _save_bot_message(supabase_request, message, direction: str):
    supabase_request("POST", "telegram_bot_chat_messages", {
        "telegram_message_id": int(getattr(message, "id", 0) or 0),
        "direction": direction,
        "message_text": (getattr(message, "raw_text", "") or "")[:12000],
        "buttons": _message_buttons(message),
        "message_date": getattr(message, "date", None).isoformat() if getattr(message, "date", None) else now_iso(),
    }, {"on_conflict": "telegram_message_id,direction"}, "resolution=merge-duplicates,return=minimal")


async def bot_chat_send(client, supabase_request, text: str):
    text = (text or "").strip()
    if not text or len(text) > 300:
        raise ValueError("Enter a message of up to 300 characters.")
    bot = await client.get_entity(BOT_USERNAME)
    sent = await client.send_message(bot, text)
    _save_bot_message(supabase_request, sent, "user")
    loop = asyncio.get_running_loop()
    deadline = loop.time() + BOT_REPLY_TIMEOUT_SECONDS
    first_reply_at = None
    captured = {}
    while loop.time() < deadline:
        messages = await client.get_messages(bot, limit=20, min_id=sent.id)
        for message in messages:
            captured[message.id] = message
        if captured and first_reply_at is None:
            first_reply_at = loop.time()
        if first_reply_at is not None and loop.time() - first_reply_at >= 4:
            break
        await asyncio.sleep(2)
    for message in sorted(captured.values(), key=lambda item: item.id):
        _save_bot_message(supabase_request, message, "bot")
    return {"sent": True, "received": len(captured)}


async def bot_chat_click(client, supabase_request, message_id: int, row: int, col: int):
    if message_id <= 0 or row < 0 or col < 0:
        raise ValueError("The bot button reference is invalid.")
    bot = await client.get_entity(BOT_USERNAME)
    message = await client.get_messages(bot, ids=message_id)
    if not message or not getattr(message, "buttons", None):
        raise ValueError("That bot message no longer has active buttons. Refresh the conversation.")
    if row >= len(message.buttons) or col >= len(message.buttons[row]):
        raise ValueError("That bot button is no longer available.")
    button = message.buttons[row][col]
    if getattr(button, "url", None):
        raise ValueError("This is a link button. Open its link directly from the app.")
    await message.click(row, col)
    await asyncio.sleep(6)
    refreshed = await client.get_messages(bot, ids=message_id)
    if refreshed:
        _save_bot_message(supabase_request, refreshed, "bot")
    fresh = await client.get_messages(bot, limit=20, min_id=message_id)
    for item in sorted(fresh, key=lambda value: value.id):
        _save_bot_message(supabase_request, item, "bot")
    return {"clicked": True, "received": len(fresh)}

def _search_stop_requested(supabase_request) -> bool:
    rows = supabase_request("GET", "telegram_collection_control", params={"id": "eq.1", "select": "stop_requested"})
    return bool(rows and rows[0].get("stop_requested", False))


async def discover_modules(client, supabase_request, drive_download, drive_root: str, scope: str):
    # The authenticated workflow trigger resets stop_requested before dispatch.
    # Do not clear it here: the administrator may cancel while setup is running.
    catalogue_file = Path("/tmp/unisa_undergraduate_modules.csv")
    if scope == "all":
        # The GitHub CSV is the active, MEGA-deduplicated collector input.
        source = download_module_catalogue_csv(drive_download, drive_root, catalogue_file)
        modules = read_module_csv(catalogue_file)
        _catalogue_upsert(supabase_request, modules, source)
        active_modules = supabase_request(
            "GET", "telegram_module_catalogue",
            params={"select": "module_code,module_name", "is_active_source": "eq.true", "order": "module_code.asc"},
        )
        # Module requests are processed before the general catalogue.
        targets = supabase_request(
            "GET", "telegram_module_catalogue",
            params={"select": "module_code,module_name", "selected_for_search": "eq.true", "is_active_source": "eq.true", "search_status": "neq.searching", "order": "module_code.asc", "limit": str(SEARCH_BATCH_SIZE)},
        )
        if not targets:
            # Continue through every active CSV module, not only rows manually
            # selected in the app. Retry interrupted/unclear searches as well;
            # found and confirmed not_found results remain terminal.
            targets = supabase_request(
                "GET", "telegram_module_catalogue",
                params={
                    "select": "module_code,module_name",
                    "is_active_source": "eq.true",
                    "search_status": "in.(pending,unclear,error,searching)",
                    "order": "module_code.asc",
                    "limit": str(SEARCH_BATCH_SIZE),                },
            )
    else:
        targets = supabase_request(
            "GET", "telegram_module_catalogue",
            params={"select": "module_code,module_name", "selected_for_search": "eq.true", "is_active_source": "eq.true", "search_status": "neq.searching", "order": "module_code.asc"},
        )
        if not targets:
            raise RuntimeError("No modules are selected. Select modules in the app first.")
        targets = targets[:SEARCH_BATCH_SIZE]

    bot = await client.get_entity(BOT_USERNAME)
    attempt_rows = supabase_request(
        "GET", "telegram_module_catalogue",
        params={"select": "module_code,search_attempts"},
    )
    attempts = {str(item.get("module_code", "")).upper(): int(item.get("search_attempts") or 0) for item in attempt_rows}
    total = len(targets)
    completed = 0
    errors = 0
    cancelled = False
    for row in targets:
        if _search_stop_requested(supabase_request):
            cancelled = True
            break
        code = str(row.get("module_code", "")).strip().upper()
        title = str(row.get("module_name", ""))
        try:
            supabase_request("PATCH", "telegram_module_catalogue",
                {"search_status": "searching", "last_error": ""},
                {"module_code": f"eq.{code}"})
            candidates, status, detail = await _lookup_one(client, bot, code, supabase_request)
            if candidates:
                records = [{
                    "module_code": code,
                    "module_name": title,
                    "group_title": item["group_title"],
                    "invite_link": item["invite_link"],
                    "link_type": item["link_type"],
                    "link_status": "found",
                    "membership_status": "not_checked",
                    "last_checked_at": now_iso(),
                } for item in candidates]
                supabase_request(
                    "POST", "telegram_group_candidates", records,
                    {"on_conflict": "module_code,invite_link"},
                    "resolution=merge-duplicates,return=minimal",
                )
            supabase_request("PATCH", "telegram_module_catalogue", {
                "search_status": status,
                "search_attempts": attempts.get(code, 0) + 1,
                "last_searched_at": now_iso(),
                "last_error": detail,
                "updated_at": now_iso(),
            }, {"module_code": f"eq.{code}"})
            if status == "error":
                errors += 1
        except FloodWaitError as error:
            # Honour Telegram's requested wait; never shorten or bypass it.
            await asyncio.sleep(int(error.seconds) + 2)
            supabase_request("PATCH", "telegram_module_catalogue", {
                "search_status": "error", "last_error": f"Telegram FloodWait: {error.seconds}s",
                "last_searched_at": now_iso(), "updated_at": now_iso(),
            }, {"module_code": f"eq.{code}"})
            errors += 1
        except Exception as error:
            supabase_request("PATCH", "telegram_module_catalogue", {
                "search_status": "error", "last_error": str(error)[:1000],
                "last_searched_at": now_iso(), "updated_at": now_iso(),
            }, {"module_code": f"eq.{code}"})
            errors += 1
        # A selected module is consumed once its group search has completed,
        # including when the request is handled by the automatic pipeline.
        supabase_request("PATCH", "telegram_module_catalogue",
            {"selected_for_search": False}, {"module_code": f"eq.{code}"})
        completed += 1
        _progress(supabase_request, "module_search", total, completed, code)
        if _search_stop_requested(supabase_request):
            cancelled = True
            break
        if completed < total:
            await asyncio.sleep(SEARCH_DELAY_SECONDS)

    return {"total": total, "processed": completed, "errors": errors, "batch_size": SEARCH_BATCH_SIZE, "cancelled": cancelled}


async def _telegram_call(awaitable, operation: str, timeout_seconds: int | None = None):
    """Bound a Telegram network request so a stalled RPC cannot freeze the workflow."""
    timeout = timeout_seconds or TELEGRAM_REQUEST_TIMEOUT_SECONDS
    try:
        return await asyncio.wait_for(awaitable, timeout=timeout)
    except asyncio.TimeoutError as error:
        raise TimeoutError(f"{operation} timed out after {timeout} seconds.") from error


async def _dialogs_by_id(client):
    found = {}
    async for dialog in client.iter_dialogs():
        entity = getattr(dialog, "entity", None)
        if entity is None:
            continue
        if any(bool(getattr(entity, flag, False)) for flag in ("left", "kicked", "deactivated")):
            continue
        if dialog.is_group or dialog.is_channel:
            found[str(dialog.id)] = dialog
    return found


def _private_hash(link_or_hash: str) -> str:
    """Accept either a complete private invite URL or its already-extracted hash."""
    raw = str(link_or_hash or "").strip()
    if not raw:
        raise ValueError("The private Telegram invite link is not valid.")
    if "://" in raw or raw.startswith("t.me/"):
        kind, value = invite_kind(raw if "://" in raw else f"https://{raw}")
        if kind != "private_invite" or not value:
            raise ValueError("The private Telegram invite link is not valid.")
        return value
    # invite_kind() already returns the raw hash for private links. Do not parse
    # that token as a URL a second time; that was rejecting every valid invite.
    if re.fullmatch(r"[A-Za-z0-9_-]{5,128}", raw):
        return raw
    raise ValueError("The private Telegram invite link is not valid.")


async def _join_candidate_with_retry(client, kind: str, value: str, dialogs: dict):
    """Join one candidate with three total attempts; honour Telegram FloodWait."""
    last_error = None
    for attempt in range(3):
        try:
            if kind == "private_invite":
                check = await _telegram_call(client(CheckChatInviteRequest(_private_hash(value))), "Checking Telegram invite")
                if isinstance(check, ChatInviteAlready):
                    return check.chat, True
                result = await _telegram_call(client(ImportChatInviteRequest(_private_hash(value))), "Joining private Telegram invite")
                chats = getattr(result, "chats", []) or []
                entity = chats[0] if chats else None
                if entity is not None:
                    return entity, False

                # Some Telegram update variants acknowledge the import without
                # including the Chat object in Updates.chats. Verify the invite
                # again; a successful import is then returned as ChatInviteAlready.
                verified = await _telegram_call(client(CheckChatInviteRequest(_private_hash(value))), "Verifying private Telegram invite")
                if isinstance(verified, ChatInviteAlready):
                    return verified.chat, False

                # Last fallback: refresh dialogs after import. The caller performs
                # a title-normalised match against the bot's candidate title.
                return None, False
            if kind == "public_username":
                entity = await _telegram_call(client.get_entity(value), "Resolving Telegram group")
                chat_id = str(utils.get_peer_id(entity))
                if chat_id in dialogs:
                    return entity, True
                await _telegram_call(client(JoinChannelRequest(entity)), "Joining public Telegram group")
                return entity, False
            raise ValueError("This result does not contain a supported Telegram invite link.")
        except FloodWaitError as error:
            last_error = error
            if attempt == 2:
                raise
            wait_seconds = int(error.seconds) + 2
            print(f"Telegram join rate limit; waiting {wait_seconds}s before retry {attempt + 2}/3.")
            await asyncio.sleep(wait_seconds)
        except Exception as error:
            last_error = error
            if attempt == 2:
                raise
            delay = min(30, 2 ** (attempt + 1))
            print(f"Telegram join attempt {attempt + 1}/3 failed: {error}. Retrying in {delay}s.")
            await asyncio.sleep(delay)
    raise RuntimeError(f"Telegram join failed after three attempts: {last_error}")


async def join_selected(client, supabase_request, leave_after: bool = True, batch_size: int = GROUP_JOIN_BATCH_SIZE):
    statuses = "not_checked,not_member,error,left,member"
    rows = supabase_request(
        "GET", "telegram_group_candidates",
        params={
            "select": "*", "is_selected": "eq.true", "link_status": "eq.found",
            "membership_status": f"in.({statuses})",
            "user_confirmed_join_at": "not.is.null",
            "order": "discovered_at.asc",
            "limit": str(max(1, min(int(batch_size), GROUP_JOIN_BATCH_SIZE))),
        },
    )
    # Only join exact 100% module matches. Lower-confidence bot suggestions
    # must never be joined, even if they were included in a bulk selection.
    exact_matches = [
        row for row in rows
        if re.search(r"\[\s*100(?:\.0+)?\s*%\s*match\s*\]", str(row.get("group_title") or ""), re.IGNORECASE)
    ]
    lower_matches = [row for row in rows if row not in exact_matches]
    for row in lower_matches:
        supabase_request("PATCH", "telegram_group_candidates", {
            "is_selected": False,
            "last_error": "Skipped automatically: only exact 100% module matches may be joined.",
        }, {"id": f"eq.{row['id']}"})
    rows = exact_matches

    # A previous scan may have deleted/removed a Telegram chat while leaving
    # an old selected candidate row behind. Never attempt to rejoin a tombstoned
    # chat: invalidate that stale invite and let catalogue discovery find a
    # current group instead.
    candidate_chat_ids = sorted({
        str(row.get("telegram_chat_id"))
        for row in rows
        if row.get("telegram_chat_id")
    })
    deleted_chat_ids = set()
    if candidate_chat_ids:
        group_rows = supabase_request(
            "GET", "telegram_groups",
            params={
                "select": "telegram_chat_id,is_active,lifecycle_status,chat_deleted_at",
                "telegram_chat_id": "in.(" + ",".join(candidate_chat_ids) + ")",
            },
        )
        deleted_chat_ids = {
            str(group.get("telegram_chat_id"))
            for group in group_rows
            if group.get("lifecycle_status") == "chat_deleted" or group.get("chat_deleted_at")
        }
    if deleted_chat_ids:
        stale_rows = [row for row in rows if str(row.get("telegram_chat_id") or "") in deleted_chat_ids]
        stale_ids = [str(row["id"]) for row in stale_rows]
        if stale_ids:
            detail = "This Telegram chat was previously confirmed deleted; stale invite excluded. Fresh catalogue discovery is required."
            supabase_request("PATCH", "telegram_group_candidates", {
                "link_status": "expired",
                "membership_status": "left",
                "is_selected": False,
                "last_error": detail,
                "last_checked_at": now_iso(),
            }, {"id": "in.(" + ",".join(stale_ids) + ")"})
        supabase_request("PATCH", "telegram_groups", {
            "is_active": False,
            "is_selected": False,
        }, {"telegram_chat_id": "in.(" + ",".join(sorted(deleted_chat_ids)) + ")"})
        rows = [row for row in rows if str(row.get("telegram_chat_id") or "") not in deleted_chat_ids]
        print(f"Excluded {len(stale_rows)} selected candidate(s) linked to deleted Telegram chats; fresh discovery will replace them.")

    if not rows:
        return {
            "selected": len(lower_matches),
            "newly_joined": 0,
            "pre_existing": 0,
            "errors": 0,
            "skipped_lower_matches": len(lower_matches),
            "batch_size": max(1, min(int(batch_size), GROUP_JOIN_BATCH_SIZE)),
        }
    _progress(supabase_request, "joining_groups", len(rows), 0, "Loading Telegram group list")
    try:
        dialogs = await asyncio.wait_for(_dialogs_by_id(client), timeout=TELEGRAM_DIALOG_TIMEOUT_SECONDS)
    except asyncio.TimeoutError as error:
        detail = f"Telegram group-list loading timed out after {TELEGRAM_DIALOG_TIMEOUT_SECONDS} seconds; no candidates were processed."
        _progress(supabase_request, "joining_groups", len(rows), 0, "Loading Telegram group list", detail)
        raise TimeoutError(detail) from error
    _progress(supabase_request, "joining_groups", len(rows), 0, "Telegram group list loaded")
    joined = 0
    existing = 0
    errors = 0
    paused = False
    cancelled = False

    async def record_existing(row, entity):
        nonlocal existing, errors
        chat_id = str(utils.get_peer_id(entity))
        title = getattr(entity, "title", None) or row["group_title"]
        keep_selected = not leave_after
        existing_group = supabase_request(
            "GET", "telegram_groups",
            params={"select": "membership_origin", "telegram_chat_id": f"eq.{chat_id}"},
        )
        # If Telegram shows membership now but the candidate was previously marked
        # left/not-a-member, assume the user rejoined manually outside this run.
        # Such a group is pre-existing for this run and must never be auto-exited.
        previous_error = str(row.get("last_error") or "").lower()
        if row.get("membership_status") == "error" and "accepted the join but did not return a group identifier" in previous_error:
            # A prior import was accepted; the account is now a member, so retain
            # app ownership and allow the normal post-download exit.
            origin = "joined_by_app"
        elif row.get("membership_status") in {"left", "not_member", "not_checked"}:
            origin = "pre_existing"
        else:
            origin = (
                row.get("membership_origin")
                or (existing_group[0].get("membership_origin") if existing_group else None)
                or "pre_existing"
            )
        supabase_request("POST", "telegram_groups", [{
            "telegram_chat_id": chat_id, "title": title, "is_active": True,
            "is_selected": keep_selected, "membership_origin": origin,
        }], {"on_conflict": "telegram_chat_id"}, "resolution=merge-duplicates,return=minimal")
        supabase_request("PATCH", "telegram_groups", {
            "is_active": True, "is_selected": keep_selected,
            "membership_origin": origin, "lifecycle_status": "processing", "last_error": "",
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        supabase_request("PATCH", "telegram_group_candidates", {
            "membership_status": "member", "membership_origin": origin,
            "telegram_chat_id": chat_id, "last_error": "",
            "is_selected": keep_selected,
        }, {"id": f"eq.{row['id']}"})
        if leave_after:
            lifecycle = await finish_download_group(client, supabase_request, chat_id)
            if lifecycle.get("error"):
                errors += 1
        existing += 1

    for row in rows:
        _progress(supabase_request, "joining_groups", len(rows), joined + existing + errors, str(row.get("group_title") or "Preparing group"))
        if _search_stop_requested(supabase_request):
            cancelled = True
            print("Administrator cancellation received; no additional module groups will be joined.")
            break
        control = supabase_request("GET", "telegram_collection_control", params={
            "select": "enabled", "id": "eq.1",
        })
        if control and not control[0].get("enabled", True):
            paused = True
            print("Collection is paused; no additional Telegram groups will be joined.")
            break
        candidate_id = row["id"]
        link = row["invite_link"]
        title = row["group_title"]
        entity = None
        kind, value = invite_kind(link)
        try:
            if row.get("membership_status") == "member" and not leave_after:
                entity = await _telegram_call(client.get_entity(int(row["telegram_chat_id"])), "Resolving existing Telegram group") if row.get("telegram_chat_id") else None
                if entity is not None:
                    await record_existing(row, entity)
                    continue

            entity, was_member = await _join_candidate_with_retry(client, kind, value, dialogs)
            if was_member:
                await record_existing(row, entity)
                continue

            if entity is None:
                refreshed = await asyncio.wait_for(_dialogs_by_id(client), timeout=TELEGRAM_DIALOG_TIMEOUT_SECONDS)
                def normalise_group_title(value):
                    value = re.sub(r"\s*\[\s*100(?:\.0+)?\s*%\s*match\s*\]\s*$", "", str(value or ""), flags=re.IGNORECASE)
                    return re.sub(r"[^a-z0-9]+", " ", value.lower()).strip()
                wanted_title = normalise_group_title(title)
                match = next(
                    (dialog for dialog in refreshed.values()
                     if normalise_group_title(dialog.name) == wanted_title
                     or (wanted_title and wanted_title in normalise_group_title(dialog.name))),
                    None,
                )
                if match:
                    entity = match.entity
            if entity is None:
                raise RuntimeError("Telegram accepted the join but did not return a group identifier. Refresh groups to verify membership.")

            chat_id = str(utils.get_peer_id(entity))
            group_title = getattr(entity, "title", None) or title
            joined_at = now_iso()
            supabase_request("POST", "telegram_groups", [{
                "telegram_chat_id": chat_id, "title": group_title,
                "is_active": True, "is_selected": not leave_after,
                "membership_origin": "joined_by_app", "joined_at": joined_at,
                "left_at": None,
            }], {"on_conflict": "telegram_chat_id"}, "resolution=merge-duplicates,return=minimal")
            supabase_request("PATCH", "telegram_groups", {
                "is_active": True, "is_selected": not leave_after,
                "membership_origin": "joined_by_app", "joined_at": joined_at,
                "left_at": None, "lifecycle_status": "processing", "last_error": "",
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            supabase_request("PATCH", "telegram_group_candidates", {
                "membership_status": "member", "membership_origin": "joined_by_app",
                "telegram_chat_id": chat_id, "joined_at": joined_at,
                "left_at": None, "last_error": "", "is_selected": not leave_after,
            }, {"id": f"eq.{candidate_id}"})
            joined += 1

            if leave_after:
                lifecycle = await finish_download_group(client, supabase_request, chat_id)
                if lifecycle.get("error"):
                    errors += 1
        except Exception as error:
            name = type(error).__name__
            if name == "InviteRequestSentError":
                status = "join_request_pending"
                detail = "Join request sent; waiting for group administrator approval."
            elif name == "UserAlreadyParticipantError":
                status = "member"
                detail = "Telegram reports that this account is already a member."
                try:
                    if entity is None and kind == "private_invite":
                        check = await _telegram_call(client(CheckChatInviteRequest(_private_hash(link))), "Verifying existing Telegram membership")
                        if isinstance(check, ChatInviteAlready):
                            entity = check.chat
                    if entity is not None:
                        await record_existing(row, entity)
                        continue
                except Exception:
                    pass
            elif name in {"InviteHashExpiredError", "InviteHashInvalidError"}:
                status = "error"
                detail = "The invite link is expired or invalid."
            else:
                status = "error"
                detail = str(error)[:900]
            supabase_request("PATCH", "telegram_group_candidates", {
                "membership_status": status, "last_error": detail,
                "is_selected": False, "last_checked_at": now_iso(),
            }, {"id": f"eq.{candidate_id}"})
            errors += 1
        _progress(supabase_request, "joining_groups", len(rows), joined + existing + errors, title)
    return {
        "selected": len(rows), "newly_joined": joined,
        "pre_existing": existing, "errors": errors, "paused": paused, "cancelled": cancelled,
        "left_immediately": joined - errors if leave_after else 0,
    }


async def finish_download_group(client, supabase_request, chat_id: str):
    """Leave a processed group after extraction, including pre-existing memberships."""
    chat_id = str(chat_id)
    group_rows = supabase_request(
        "GET", "telegram_groups",
        params={"select": "title,membership_origin,lifecycle_status", "telegram_chat_id": f"eq.{chat_id}"},
    )
    candidate_rows = supabase_request(
        "GET", "telegram_group_candidates",
        params={"select": "id,membership_origin", "telegram_chat_id": f"eq.{chat_id}"},
    )
    # Collection owns the post-extraction lifecycle: once this function is
    # called, the group is left even if the account was already a member before
    # this collector run. The user's explicit collection policy is to exit every
    # processed module group, not retain pre-existing memberships.
    dialogs = await _dialogs_by_id(client)
    dialog = dialogs.get(chat_id)
    entity = dialog.entity if dialog else None
    if entity is None:
        try:
            entity = await client.get_entity(int(chat_id))
        except Exception:
            entity = None
    if entity is None:
        # The authenticated session's full dialog list is authoritative here.
        # If the chat is absent and Telegram cannot resolve its private peer,
        # there is no active membership left to exit; reconcile the stale DB row.
        completed_at = now_iso()
        supabase_request("PATCH", "telegram_groups", {
            "is_active": False, "is_selected": False, "left_at": completed_at,
            "chat_deleted_at": completed_at, "lifecycle_status": "chat_deleted", "last_error": "",
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        supabase_request("PATCH", "telegram_group_candidates", {
            "membership_status": "left", "is_selected": False,
            "left_at": completed_at, "last_error": "",
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        return {"chat_id": chat_id, "left": True, "chat_deleted": True, "already_absent": True}

    last_error = None
    delete_succeeded = False
    for attempt in range(3):
        try:
            # Telethon delete_dialog leaves the group/channel and removes this account's dialog.
            # It does not delete the group or its messages for other members.
            await client.delete_dialog(entity)
            delete_succeeded = True
            break
        except FloodWaitError as error:
            last_error = error
            if attempt < 2:
                wait_seconds = int(error.seconds) + 2
                print(f"Telegram group cleanup rate limit; waiting {wait_seconds}s before retry {attempt + 2}/3.")
                await asyncio.sleep(wait_seconds)
        except Exception as error:
            last_error = error
            if attempt < 2:
                delay = min(30, 2 ** (attempt + 1))
                print(f"Telegram group cleanup attempt {attempt + 1}/3 failed: {error}. Retrying in {delay}s.")
                await asyncio.sleep(delay)

    if delete_succeeded:
        completed_at = now_iso()
        # Database writes are deliberately outside the Telegram retry block. A
        # transient Supabase error must never cause a second leave/delete attempt.
        supabase_request("PATCH", "telegram_groups", {
            "is_active": False, "is_selected": False, "left_at": completed_at,
            "chat_deleted_at": completed_at, "lifecycle_status": "chat_deleted", "last_error": "",
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        supabase_request("PATCH", "telegram_group_candidates", {
            "membership_status": "left", "is_selected": False, "left_at": completed_at, "last_error": "",
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        return {"chat_id": chat_id, "left": True, "chat_deleted": True}

    refreshed = await _dialogs_by_id(client)
    still_member = chat_id in refreshed
    detail = f"Automatic Telegram group cleanup failed after three attempts: {str(last_error)[:700]}"
    if still_member:
        supabase_request("PATCH", "telegram_groups", {
            "is_active": True, "is_selected": False, "lifecycle_status": "exit_failed", "last_error": detail,
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        supabase_request("PATCH", "telegram_group_candidates", {
            "membership_status": "member", "is_selected": False, "last_error": detail,
        }, {"telegram_chat_id": f"eq.{chat_id}"})
        return {"chat_id": chat_id, "left": False, "chat_deleted": False, "error": detail}

    left_at = now_iso()
    supabase_request("PATCH", "telegram_groups", {
        "is_active": False, "is_selected": False, "left_at": left_at,
        "lifecycle_status": "chat_delete_failed", "last_error": detail,
    }, {"telegram_chat_id": f"eq.{chat_id}"})
    supabase_request("PATCH", "telegram_group_candidates", {
        "membership_status": "left", "is_selected": False, "left_at": left_at, "last_error": detail,
    }, {"telegram_chat_id": f"eq.{chat_id}"})
    return {"chat_id": chat_id, "left": True, "chat_deleted": False, "error": detail}


async def retry_failed_group_cleanup(client, supabase_request):
    """Retry cleanup for every processed group, including pre-existing memberships."""
    # Recover failed exits and completed/paused groups left behind by older runs.
    # Membership origin is deliberately irrelevant: extraction always ends with exit.
    query_sets = (
        {"lifecycle_status": "in.(exit_failed,chat_delete_failed)"},
        {
            "lifecycle_status": "eq.processing",
            "last_scan_status": "in.(completed,completed_with_errors,cancelled)",
        },
        {
            # A transient scan interruption used to retain the membership for
            # resume, allowing temporary collector joins to accumulate until
            # Telegram's group-join limit was reached. Exit those groups too;
            # the candidate is made eligible for a fresh join on the next run.
            "lifecycle_status": "eq.processing",
            "membership_origin": "eq.joined_by_app",
            "last_scan_status": "eq.paused",
        },
        {
            "lifecycle_status": "eq.processing",
            "last_scan_status": "eq.paused",
            "last_error": "ilike.*private*",
        },
    )
    unique_rows = {}
    for extra_filters in query_sets:
        params = {
            "select": "telegram_chat_id,title,last_scan_status",
            **extra_filters,
        }
        for row in supabase_request("GET", "telegram_groups", params=params):
            unique_rows[str(row["telegram_chat_id"])] = row
    rows = list(unique_rows.values())
    results = []
    for row in rows:
        result = await finish_download_group(client, supabase_request, row["telegram_chat_id"])
        results.append(result)
        if row.get("last_scan_status") == "paused" and result.get("left"):
            # Re-queue interrupted modules as not_member so the next run can
            # rejoin them, extract the remaining documents, and exit again.
            supabase_request("PATCH", "telegram_group_candidates", {
                "membership_status": "not_member", "is_selected": False,
            }, {"telegram_chat_id": f"eq.{row['telegram_chat_id']}"})
    return {
        "selected": len(rows),
        "left": sum(1 for item in results if item.get("left")),
        "chats_deleted": sum(1 for item in results if item.get("chat_deleted")),
        "errors": sum(1 for item in results if item.get("error")),
    }


async def leave_selected(client, supabase_request, only_app_joined: bool = False):
    group_params = {
        "select": "telegram_chat_id,title,membership_origin",
        "is_active": "eq.true", "is_selected": "eq.true",
    }
    candidate_params = {
        "select": "id,telegram_chat_id,membership_origin",
        "is_selected": "eq.true", "membership_status": "eq.member",
    }
    if only_app_joined:
        group_params["membership_origin"] = "eq.joined_by_app"
        candidate_params["membership_origin"] = "eq.joined_by_app"
    group_rows = supabase_request("GET", "telegram_groups", params=group_params)
    candidate_rows = supabase_request("GET", "telegram_group_candidates", params=candidate_params)
    targets = {str(row["telegram_chat_id"]): row.get("title", "") for row in group_rows}
    for row in candidate_rows:
        if row.get("telegram_chat_id"):
            targets.setdefault(str(row["telegram_chat_id"]), "")
    if not targets:
        if only_app_joined:
            return {"selected": 0, "left": 0, "chats_deleted": 0, "errors": 0}
        raise RuntimeError("No active groups are selected to leave.")

    dialogs = await _dialogs_by_id(client)
    done = 0
    deleted = 0
    errors = 0
    cancelled = False
    for chat_id, title in targets.items():
        if _search_stop_requested(supabase_request):
            cancelled = True
            print("Administrator cancellation received; no additional Telegram groups will be exited.")
            break
        dialog = dialogs.get(chat_id)
        entity = dialog.entity if dialog else None
        if entity is None:
            try:
                entity = await client.get_entity(int(chat_id))
            except Exception:
                entity = None
        if entity is None:
            detail = "Could not resolve this Telegram group; exit and chat removal were not confirmed."
            supabase_request("PATCH", "telegram_groups", {
                "is_selected": False, "lifecycle_status": "exit_failed", "last_error": detail,
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            supabase_request("PATCH", "telegram_group_candidates", {
                "is_selected": False, "last_error": detail,
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            errors += 1
            _progress(supabase_request, "leaving_groups", len(targets), done + errors, title)
            continue

        last_error = None
        succeeded = False
        for attempt in range(3):
            try:
                # This removes the dialog from this account and leaves the group/channel.
                await client.delete_dialog(entity)
                succeeded = True
                break
            except FloodWaitError as error:
                last_error = error
                if attempt < 2:
                    await asyncio.sleep(int(error.seconds) + 2)
            except Exception as error:
                last_error = error
                if attempt < 2:
                    await asyncio.sleep(min(30, 2 ** (attempt + 1)))

        if succeeded:
            completed_at = now_iso()
            supabase_request("PATCH", "telegram_groups", {
                "is_active": False, "is_selected": False, "left_at": completed_at,
                "chat_deleted_at": completed_at, "lifecycle_status": "chat_deleted", "last_error": "",
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            supabase_request("PATCH", "telegram_group_candidates", {
                "membership_status": "left", "is_selected": False,
                "left_at": completed_at, "last_error": "",
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            done += 1
            deleted += 1
        else:
            refreshed = await _dialogs_by_id(client)
            still_member = chat_id in refreshed
            detail = f"Exit/chat removal failed after three attempts: {str(last_error)[:700]}"
            supabase_request("PATCH", "telegram_groups", {
                "is_active": still_member, "is_selected": False,
                "lifecycle_status": "exit_failed" if still_member else "chat_delete_failed",
                "left_at": None if still_member else now_iso(), "last_error": detail,
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            supabase_request("PATCH", "telegram_group_candidates", {
                "membership_status": "member" if still_member else "left",
                "is_selected": False,
                "left_at": None if still_member else now_iso(),
                "last_error": detail,
            }, {"telegram_chat_id": f"eq.{chat_id}"})
            errors += 1
        _progress(supabase_request, "leaving_groups", len(targets), done + errors, title)
    return {"selected": len(targets), "left": done, "chats_deleted": deleted, "errors": errors, "cancelled": cancelled}


async def run_group_manager(client, mode: str, supabase_request, drive_download, drive_root: str, scope: str = "all"):
    if mode == "bot_chat_send":
        return await bot_chat_send(client, supabase_request, os.getenv("COLLECTOR_BOT_CHAT_TEXT", ""))
    if mode == "bot_chat_click":
        return await bot_chat_click(
            client, supabase_request,
            int(os.getenv("COLLECTOR_BOT_CHAT_MESSAGE_ID", "0")),
            int(os.getenv("COLLECTOR_BOT_CHAT_BUTTON_ROW", "-1")),
            int(os.getenv("COLLECTOR_BOT_CHAT_BUTTON_COL", "-1")),
        )
    if mode in {"catalogue", "discover_all", "discover_selected"}:
        if mode == "catalogue":
            path = Path("/tmp/unisa_undergraduate_modules.csv")
            source = download_module_catalogue_csv(drive_download, drive_root, path)
            modules = read_module_csv(path)
            _catalogue_upsert(supabase_request, modules, source)
            return {"catalogue_modules": len(modules)}
        return await discover_modules(
            client, supabase_request, drive_download, drive_root,
            "all" if mode == "discover_all" else "selected",
        )
    if mode == "join":
        return await join_selected(client, supabase_request, leave_after=True)
    if mode == "prepare_download":
        # Automatic mode joins up to two groups for concurrent scanning in one Telegram session.
        batch_size = 2 if scope == "double" else 1 if scope == "single" else GROUP_JOIN_BATCH_SIZE
        return await join_selected(client, supabase_request, leave_after=False, batch_size=batch_size)
    if mode == "leave_app_joined":
        return await retry_failed_group_cleanup(client, supabase_request)
    if mode == "finish_download_group":
        return await finish_download_group(client, supabase_request, os.getenv("COLLECTOR_GROUP_ID", ""))
    if mode == "leave":
        return await leave_selected(client, supabase_request)
    raise ValueError(f"Unsupported Telegram group-management mode: {mode}")
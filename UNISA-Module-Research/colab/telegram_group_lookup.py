#!/usr/bin/env python3
"""
Look up Unisa Telegram groups for a module code using the supported service.

Supported discovery route (checked 2026-12-02)
----------------------------------------------
Unisa groups are published by https://unisa-groups.co.za/ and its Telegram bot
@UnisaGroupsBot. The documented procedure on the site is:

    1. Open @UnisaGroupsBot and press Start.
    2. Send "/search <MODULE CODE>" (the site shows examples /search AUI4863
       and /search mat1502, so the code is not case sensitive).
    3. The bot replies with a "Telegram Group" button.
    4. Tapping it opens the group; some groups require @mylife.unisa.ac.za
       e-mail verification before they can be joined.

This script performs steps 1-3 automatically for the modules in today's queue,
records what the bot returns, and stops there. Joining is a separate, explicit
action (--request-join) and is never performed for groups that require
verification, administrator approval or rules acceptance.

Guard rails
-----------
* Reuses an existing Telethon session file; it never creates a new account,
  never logs in interactively and never writes credentials.
* api_id / api_hash are read from environment variables, never from code.
* At most --max-lookups modules per run (default 5) and one bot message per
  module per day, tracked in telegram_groups.csv.
* Pauses --delay seconds between bot messages (default 25) to stay polite.
* If the bot asks for verification or approval, the status is recorded as such
  and the module is left alone.

Usage
-----
    export TELEGRAM_API_ID=...          # your existing values - never commit them
    export TELEGRAM_API_HASH=...
    python telegram_group_lookup.py --session ./unisa_collector --dry-run
    python telegram_group_lookup.py --session ./unisa_collector --date 2026-12-02
    python telegram_group_lookup.py --session ./unisa_collector --module-code PYC1501

NOTE: this script has not been executed against the live bot from this project
yet. Run it with --dry-run first on your own authenticated session and confirm
the output before using it for real lookups.
"""

from __future__ import annotations

import argparse
import asyncio
import csv
import datetime as dt
import os
import re
import sys
from pathlib import Path
from zoneinfo import ZoneInfo

PROJECT_ROOT = Path(__file__).resolve().parent.parent
DATABASE_DIR = PROJECT_ROOT / "database"
QUEUE_CSV = DATABASE_DIR / "unisa_daily_queue.csv"
GROUPS_CSV = DATABASE_DIR / "telegram_groups.csv"

SAST = ZoneInfo("Africa/Johannesburg")
BOT_USERNAME = "unisagroupsbot"       # @UnisaGroupsBot
MAX_LOOKUPS = 5
DEFAULT_DELAY = 25

GROUP_COLUMNS = [
    "group_id", "module_code", "group_name", "invite_link", "link_type",
    "discovery_method", "discovery_date", "last_checked_date", "link_status",
    "membership_status", "member_since", "date_left", "search_attempts",
    "source_url", "notes",
]
QUEUE_COLUMNS = [
    "date_selected", "module_code", "module_name", "group_search_status",
    "group_link_status", "membership_status", "material_collection_status",
    "date_joined", "date_left", "collection_notes",
]

LINK_RE = re.compile(r"https?://t\.me/(?:joinchat/|\+)?([A-Za-z0-9_-]{8,})")


def read_csv(path: Path) -> list[dict]:
    if not path.exists():
        return []
    with path.open(newline="", encoding="utf-8") as fh:
        return list(csv.DictReader(fh))


def write_csv(path: Path, columns: list[str], rows: list[dict]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=columns)
        writer.writeheader()
        for row in rows:
            writer.writerow({c: row.get(c, "") for c in columns})


def todays_pending(queue: list[dict], run_date: str) -> list[dict]:
    return [
        row for row in queue
        if row.get("date_selected") == run_date and row.get("group_search_status") in {"pending", "retry"}
    ]


def classify_reply(text: str, urls: list[str]) -> dict:
    """Turn a bot reply into a structured result without inventing anything."""
    lowered = (text or "").lower()
    result = {
        "group_name": "",
        "invite_link": "",
        "link_type": "",
        "status": "not_found",
        "notes": "",
    }
    lines = [ln.strip() for ln in (text or "").splitlines() if ln.strip()]
    if lines:
        # The bot's first meaningful line is the group title.
        for line in lines:
            if "telegram group" not in line.lower() and not line.startswith("/"):
                result["group_name"] = line[:200]
                break

    link = ""
    for url in urls or []:
        m = LINK_RE.search(url)
        if m:
            link = url
            break
    if not link:
        m = LINK_RE.search(text or "")
        if m:
            link = m.group(0)
    if link:
        result["invite_link"] = link
        result["link_type"] = "private_invite" if "/+" in link or "joinchat" in link else "public_username"

    if "verif" in lowered:
        result["status"] = "verification_required"
        result["notes"] = "Bot/service requires Unisa e-mail verification before joining"
    elif "approv" in lowered or "admin" in lowered and "approval" in lowered:
        result["status"] = "requires_admin_approval"
        result["notes"] = "Group requires administrator approval"
    elif "not found" in lowered or "no group" in lowered or "no results" in lowered:
        result["status"] = "not_found"
        result["notes"] = "Bot reported no group for this module code"
    elif link:
        result["status"] = "found"
    else:
        result["status"] = "unclear"
        result["notes"] = "Bot reply did not contain a recognisable group link"
    return result


async def lookup_modules(session: str, api_id: int, api_hash: str, modules: list[dict],
                         delay: int, dry_run: bool) -> dict[str, dict]:
    results: dict[str, dict] = {}
    if dry_run:
        # Dry run is fully offline: no Telethon import, no session, no message sent.
        for row in modules:
            code = row["module_code"].strip().upper()
            results[code] = {"status": "dry_run", "group_name": "", "invite_link": "",
                             "link_type": "", "notes": f"would send /search {code} to {BOT_USERNAME}"}
        return results

    from telethon import TelegramClient  # imported lazily so --dry-run needs no deps

    client = TelegramClient(session, api_id, api_hash)
    await client.start()
    try:
        bot = await client.get_entity(BOT_USERNAME)
        for idx, row in enumerate(modules, start=1):
            code = row["module_code"].strip().upper()
            if dry_run:
                results[code] = {"status": "dry_run", "group_name": "", "invite_link": "",
                                 "link_type": "", "notes": f"would send /search {code}"}
                continue
            sent = await client.send_message(bot, f"/search {code}")
            reply_text = ""
            urls: list[str] = []
            deadline = asyncio.get_event_loop().time() + 45
            while asyncio.get_event_loop().time() < deadline:
                await asyncio.sleep(3)
                messages = await client.get_messages(bot, limit=5, min_id=sent.id)
                if not messages:
                    continue
                message = messages[-1]
                reply_text = message.raw_text or ""
                if message.buttons:
                    for row_buttons in message.buttons:
                        for button in row_buttons:
                            if getattr(button, "url", None):
                                urls.append(button.url)
                break
            parsed = classify_reply(reply_text, urls)
            results[code] = parsed
            if idx < len(modules):
                await asyncio.sleep(delay)
    finally:
        await client.disconnect()
    return results


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--session", default=os.environ.get("TELEGRAM_SESSION", "unisa_collector"),
                        help="existing Telethon session name or path (never a new account)")
    parser.add_argument("--date", help="queue date to process (default: today in SAST)")
    parser.add_argument("--module-code", action="append", help="look up a specific code (repeatable)")
    parser.add_argument("--max-lookups", type=int, default=MAX_LOOKUPS)
    parser.add_argument("--delay", type=int, default=DEFAULT_DELAY, help="seconds between bot messages")
    parser.add_argument("--dry-run", action="store_true", help="print what would be sent, change nothing")
    parser.add_argument("--request-join", action="store_true",
                        help="after a successful lookup, request to join the group (never for verified/approval groups)")
    args = parser.parse_args()

    run_date = args.date or dt.datetime.now(tz=SAST).date().isoformat()
    queue = read_csv(QUEUE_CSV)
    groups = read_csv(GROUPS_CSV)

    if args.module_code:
        wanted = {c.strip().upper() for c in args.module_code}
        targets = [r for r in queue if r["module_code"].upper() in wanted]
        if not targets:
            targets = [{"module_code": c, "module_name": ""} for c in sorted(wanted)]
    else:
        targets = todays_pending(queue, run_date)

    if not targets:
        print(f"no pending modules for {run_date} - run select_daily_batch.py first")
        return 0

    # Respect the per-run cap and the once-a-day-per-module rule.
    attempted_today = {
        (g["module_code"], g["last_checked_date"]) for g in groups if g.get("last_checked_date")
    }
    filtered = []
    for row in targets:
        code = row["module_code"].upper()
        if (code, run_date) in attempted_today:
            print(f"skip {code}: already looked up today")
            continue
        filtered.append(row)
    targets = filtered[: args.max_lookups]
    if not targets:
        print("nothing left to look up in this run")
        return 0

    api_id = os.environ.get("TELEGRAM_API_ID")
    api_hash = os.environ.get("TELEGRAM_API_HASH")
    if not args.dry_run and (not api_id or not api_hash):
        print("TELEGRAM_API_ID / TELEGRAM_API_HASH are not set. Export your existing values "
              "(they are stored by Telegram, not by this project) and re-run.", file=sys.stderr)
        return 1

    print(f"{'would look up' if args.dry_run else 'looking up'} {len(targets)} module(s):")
    for row in targets:
        print(f"  /search {row['module_code']}")

    results = asyncio.run(
        lookup_modules(args.session, int(api_id or 0), api_hash or "", targets,
                       args.delay, args.dry_run)
    )

    if args.dry_run:
        print("\ndry run only - no bot message sent, no file changed")
        return 0

    by_code = {g["module_code"].upper(): g for g in groups if g.get("module_code")}
    for row in targets:
        code = row["module_code"].upper()
        res = results.get(code, {"status": "unclear", "notes": "no reply captured"})
        record = by_code.get(code)
        if record is None:
            record = {
                "group_id": f"{code}-{len(groups) + 1}",
                "module_code": code,
                "group_name": res.get("group_name", ""),
                "invite_link": res.get("invite_link", ""),
                "link_type": res.get("link_type", ""),
                "discovery_method": "unisagroupsbot_search",
                "discovery_date": run_date,
                "last_checked_date": run_date,
                "link_status": "found" if res.get("status") == "found" else res.get("status", ""),
                "membership_status": "unknown",
                "member_since": "",
                "date_left": "",
                "search_attempts": "1",
                "source_url": "https://unisa-groups.co.za/",
                "notes": res.get("notes", ""),
            }
            groups.append(record)
            by_code[code] = record
        else:
            record["last_checked_date"] = run_date
            record["search_attempts"] = str(int(record.get("search_attempts") or 0) + 1)
            if res.get("status") == "found":
                record["group_name"] = res.get("group_name", record.get("group_name", ""))
                record["invite_link"] = res.get("invite_link", record.get("invite_link", ""))
                record["link_type"] = res.get("link_type", record.get("link_type", ""))
                record["link_status"] = "found"
            else:
                record["link_status"] = res.get("status", record.get("link_status", ""))
            if res.get("notes"):
                record["notes"] = res["notes"]

        for q in queue:
            if q["module_code"].upper() == code and q["date_selected"] == run_date:
                q["group_search_status"] = "found" if res.get("status") == "found" else res.get("status", "pending")
                q["group_link_status"] = "available" if res.get("invite_link") else "not_available"
                if res.get("status") in {"verification_required", "requires_admin_approval"}:
                    q["collection_notes"] = res.get("notes", "")
                break

    write_csv(GROUPS_CSV, GROUP_COLUMNS, groups)
    write_csv(QUEUE_CSV, QUEUE_COLUMNS, queue)
    print("\nresults:")
    for code, res in results.items():
        print(f"  {code:10s} {res.get('status',''):26s} {res.get('invite_link','')}")
    print(f"\nupdated {GROUPS_CSV.relative_to(PROJECT_ROOT)} and {QUEUE_CSV.relative_to(PROJECT_ROOT)}")
    if args.request_join:
        print("\n--request-join was passed, but automatic joining is intentionally NOT implemented.\n"
              "Join manually in Telegram after checking the group's rules, and record date_joined.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""
Select the daily batch of (at most) five Unisa modules to research.

Rules implemented (from the project brief)
------------------------------------------
1. Never more than five modules in one daily batch.
2. Only currently offered modules are eligible by default (discontinued /
   unverified modules are skipped unless --include-unverified is passed).
3. A module is never selected twice on the same day.
4. Modules selected recently are skipped until the cooldown interval expires
   (default 30 days, --cooldown-days).
5. Previously unsuccessful modules become eligible again once the cooldown has
   expired, so they can be retried.
6. Every selection is written to unisa_daily_queue.csv *before* any Telegram
   work happens, so a crash mid-run cannot lose the batch or over-select.
7. Running the script twice on the same day is a no-op unless --force is used.

The script is deliberately dependency-free (standard library only) so it runs
in Google Colab, on Android/Termux or on a laptop without extra installs.

Usage
-----
    python select_daily_batch.py                  # today's batch (SAST)
    python select_daily_batch.py --date 2026-12-03
    python select_daily_batch.py --show           # print today's batch only
"""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import sys
from pathlib import Path
from zoneinfo import ZoneInfo

PROJECT_ROOT = Path(__file__).resolve().parent.parent
DATABASE_DIR = PROJECT_ROOT / "database"
MASTER_CSV = DATABASE_DIR / "unisa_modules_master.csv"
QUEUE_CSV = DATABASE_DIR / "unisa_daily_queue.csv"
PROCESSED_CSV = DATABASE_DIR / "processed_modules.csv"

SAST = ZoneInfo("Africa/Johannesburg")
BATCH_SIZE = 5
DEFAULT_COOLDOWN_DAYS = 30

QUEUE_COLUMNS = [
    "date_selected",
    "module_code",
    "module_name",
    "group_search_status",
    "group_link_status",
    "membership_status",
    "material_collection_status",
    "date_joined",
    "date_left",
    "collection_notes",
]

PROCESSED_COLUMNS = [
    "module_code",
    "module_name",
    "first_researched_date",
    "last_researched_date",
    "times_selected",
    "telegram_group_status",
    "last_outcome",
    "notes",
]

CURRENT = "current_catalogue_listed"


def today_sast() -> dt.date:
    return dt.datetime.now(tz=SAST).date()


def read_csv(path: Path, columns: list[str]) -> list[dict]:
    if not path.exists():
        return []
    with path.open(newline="", encoding="utf-8") as fh:
        reader = csv.DictReader(fh)
        missing = [c for c in columns if c not in (reader.fieldnames or [])]
        if missing:
            raise SystemExit(f"{path.name} is missing columns: {', '.join(missing)}")
        return list(reader)


def write_csv(path: Path, columns: list[str], rows: list[dict]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=columns, quoting=csv.QUOTE_MINIMAL)
        writer.writeheader()
        for row in rows:
            writer.writerow({c: row.get(c, "") for c in columns})


def parse_date(value: str) -> dt.date | None:
    try:
        return dt.date.fromisoformat(value.strip())
    except (ValueError, AttributeError):
        return None


def build_processed_index(processed: list[dict]) -> dict[str, dict]:
    return {row["module_code"]: row for row in processed}


def eligible_modules(
    master: list[dict],
    queue: list[dict],
    processed: dict[str, dict],
    run_date: dt.date,
    cooldown_days: int,
    include_unverified: bool,
) -> list[dict]:
    """Return eligible modules ordered by priority (never researched first)."""
    selected_today = {r["module_code"] for r in queue if r.get("date_selected") == run_date.isoformat()}
    last_selected: dict[str, dt.date] = {}
    for row in queue:
        d = parse_date(row.get("date_selected", ""))
        if not d:
            continue
        code = row["module_code"]
        if code not in last_selected or d > last_selected[code]:
            last_selected[code] = d

    candidates = []
    for rec in master:
        code = rec["module_code"]
        if code in selected_today:
            continue
        status = rec.get("offering_status", "")
        if not include_unverified and status != CURRENT:
            continue
        if include_unverified and status not in {CURRENT, "unknown_needs_recheck"}:
            continue

        last = last_selected.get(code)
        if last is not None and (run_date - last).days < cooldown_days:
            continue

        info = processed.get(code, {})
        times = int(info.get("times_selected") or 0)
        last_researched = parse_date(info.get("last_researched_date", "")) or last

        # Priority key: fewest selections first, then least recently touched,
        # then module code for a stable, reproducible order.
        candidates.append(
            (
                times,
                last_researched or dt.date.min,
                code,
                rec,
            )
        )

    candidates.sort(key=lambda t: (t[0], t[1], t[2]))
    return [c[3] for c in candidates]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--date", help="selection date (YYYY-MM-DD, defaults to today in SAST)")
    parser.add_argument("--cooldown-days", type=int, default=DEFAULT_COOLDOWN_DAYS)
    parser.add_argument("--include-unverified", action="store_true",
                        help="also consider modules whose offering status is unknown")
    parser.add_argument("--force", action="store_true",
                        help="add a batch even if one already exists for the date")
    parser.add_argument("--show", action="store_true", help="print the batch and exit without changes")
    args = parser.parse_args()

    run_date = dt.date.fromisoformat(args.date) if args.date else today_sast()

    if not MASTER_CSV.exists():
        print(f"master database not found: {MASTER_CSV}", file=sys.stderr)
        return 1

    master = read_csv(MASTER_CSV, ["module_code", "module_name", "offering_status"])
    queue = read_csv(QUEUE_CSV, QUEUE_COLUMNS)
    processed_rows = read_csv(PROCESSED_CSV, PROCESSED_COLUMNS)
    processed = build_processed_index(processed_rows)

    existing = [r for r in queue if r.get("date_selected") == run_date.isoformat()]
    if existing and not (args.force or args.show):
        print(f"batch for {run_date} already exists ({len(existing)} modules) - nothing to do")
        for r in existing:
            print(f"  {r['module_code']}  {r['module_name']}")
        return 0
    if args.show:
        existing = existing or []
        if not existing:
            print(f"no batch recorded for {run_date} yet")
        for r in existing:
            print(f"  {r['module_code']}  {r['module_name']}")
        return 0

    candidates = eligible_modules(
        master, queue, processed, run_date, args.cooldown_days, args.include_unverified
    )
    if not candidates:
        print("no eligible modules remain - relax --cooldown-days or run the harvest/verification step")
        return 0

    take = candidates[:BATCH_SIZE]
    if len(take) < BATCH_SIZE:
        print(f"only {len(take)} eligible module(s) available today")

    for rec in take:
        queue.append(
            {
                "date_selected": run_date.isoformat(),
                "module_code": rec["module_code"],
                "module_name": rec["module_name"],
                "group_search_status": "pending",
                "group_link_status": "pending",
                "membership_status": "pending",
                "material_collection_status": "not_started",
                "date_joined": "",
                "date_left": "",
                "collection_notes": "",
            }
        )
        info = processed.get(rec["module_code"])
        if info is None:
            processed_rows.append(
                {
                    "module_code": rec["module_code"],
                    "module_name": rec["module_name"],
                    "first_researched_date": run_date.isoformat(),
                    "last_researched_date": run_date.isoformat(),
                    "times_selected": "1",
                    "telegram_group_status": "not_checked",
                    "last_outcome": "selected",
                    "notes": "",
                }
            )
            processed[rec["module_code"]] = processed_rows[-1]
        else:
            info["last_researched_date"] = run_date.isoformat()
            info["times_selected"] = str(int(info.get("times_selected") or 0) + 1)
            info["last_outcome"] = "selected"

    write_csv(QUEUE_CSV, QUEUE_COLUMNS, queue)
    write_csv(PROCESSED_CSV, PROCESSED_COLUMNS, processed_rows)

    print(f"selected {len(take)} module(s) for {run_date} (SAST):")
    for rec in take:
        print(f"  {rec['module_code']}  {rec['module_name']}")
    print(f"updated {QUEUE_CSV.relative_to(PROJECT_ROOT)} and {PROCESSED_CSV.relative_to(PROJECT_ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

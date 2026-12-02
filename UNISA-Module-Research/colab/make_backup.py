#!/usr/bin/env python3
"""
Dated snapshot of the research data, taken before the database is modified.

The snapshot copies only text/data that matters and is cheap to keep:

    backups/<YYYY-MM-DD_HHMM>_<label>/
        database/  staging/  research_sources/  reports/  documentation/

`build_database.py --backup` calls this automatically, and it can be run by hand
at any point:

    python make_backup.py --label pre-expansion
    python make_backup.py --list
    python make_backup.py --prune 12        # keep the newest 12 snapshots

Restoring is a plain copy back over the live directories; see
documentation/RECOVERY_GUIDE.md.
"""

from __future__ import annotations

import argparse
import datetime as dt
import shutil
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
BACKUPS_DIR = PROJECT_ROOT / "backups"
SNAPSHOT_DIRS = ("database", "staging", "research_sources", "reports", "documentation")
IGNORE = shutil.ignore_patterns("page_cache", "__pycache__", "*.pyc")


def take_snapshot(label: str = "auto", verbose: bool = True) -> Path:
    stamp = dt.datetime.now().strftime("%Y-%m-%d_%H%M%S")
    target = BACKUPS_DIR / f"{stamp}_{label}"
    BACKUPS_DIR.mkdir(parents=True, exist_ok=True)
    for name in SNAPSHOT_DIRS:
        src = PROJECT_ROOT / name
        if src.exists():
            shutil.copytree(src, target / name, ignore=IGNORE)
    (target / "SNAPSHOT.txt").write_text(
        f"snapshot: {target.name}\n"
        f"taken: {dt.datetime.now().isoformat(timespec='seconds')}\n"
        f"label: {label}\n"
        f"directories: {', '.join(SNAPSHOT_DIRS)}\n"
        "restore: copy the directories back over the live project folders\n",
        encoding="utf-8",
    )
    if verbose:
        print(f"snapshot written: {target.relative_to(PROJECT_ROOT)}")
    return target


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--label", default="manual")
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--prune", type=int, help="keep only the newest N snapshots")
    args = parser.parse_args()

    if args.list:
        snapshots = sorted(p for p in BACKUPS_DIR.glob("*") if p.is_dir()) if BACKUPS_DIR.exists() else []
        if not snapshots:
            print("no snapshots yet")
        for snap in snapshots:
            size = sum(f.stat().st_size for f in snap.rglob("*") if f.is_file())
            print(f"{snap.name:48s} {size / 1024:8.1f} KB")
        return 0

    take_snapshot(args.label)

    if args.prune:
        snapshots = sorted(p for p in BACKUPS_DIR.glob("*") if p.is_dir())
        for old in snapshots[: max(0, len(snapshots) - args.prune)]:
            shutil.rmtree(old)
            print(f"pruned {old.name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

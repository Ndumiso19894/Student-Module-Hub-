#!/usr/bin/env python3
"""
Quality control for the Unisa module database.

Checks performed
----------------
1. Required columns are present and in the documented order.
2. Every row has a module code; codes are unique (the code is the primary key).
3. No duplicate (code, qualification) pairs inside the qualification field.
4. Every module code matches a recognised Unisa code family.
5. Every row has a name, a source URL and a check date.
6. Source URLs resolve to the source registry.
7. Offering status values come from the documented vocabulary only.
8. Rows whose source is a legacy archive or static mirror are flagged in notes.
9. Row counts by college / status / qualification are reported.
10. Cross-checks the queue and processing files against the master database.

Writes reports/QUALITY_CONTROL_RESULTS.txt and exits non-zero on a hard failure.

Usage
-----
    python validate_database.py
"""

from __future__ import annotations

import csv
import datetime as dt
import sys
from collections import Counter
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
DATABASE_DIR = PROJECT_ROOT / "database"
REPORTS_DIR = PROJECT_ROOT / "reports"
SOURCES_DIR = PROJECT_ROOT / "research_sources"

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_database import (  # noqa: E402  (local import is intentional)
    MASTER_COLUMNS,
    code_quality,
)

ALLOWED_STATUS = {
    "current_catalogue_listed",
    "unverified_legacy_archive",
    "unverified_static_mirror",
    "unknown_needs_recheck",
    "phasing_out_last_offering",
}
QUEUE_COLUMNS = [
    "date_selected", "module_code", "module_name", "group_search_status",
    "group_link_status", "membership_status", "material_collection_status",
    "date_joined", "date_left", "collection_notes",
]


def read_csv(path: Path) -> tuple[list[str], list[dict]]:
    if not path.exists():
        return [], []
    with path.open(newline="", encoding="utf-8") as fh:
        reader = csv.DictReader(fh)
        return list(reader.fieldnames or []), list(reader)


def main() -> int:
    results: list[str] = []
    failures: list[str] = []
    warnings: list[str] = []

    def check(ok: bool, message: str, hard: bool = True) -> None:
        prefix = "PASS" if ok else ("FAIL" if hard else "WARN")
        results.append(f"[{ok and 'PASS' or prefix}] {message}")
        if not ok:
            (failures if hard else warnings).append(message)

    header, rows = read_csv(DATABASE_DIR / "unisa_modules_master.csv")
    check(bool(rows), "master database contains rows")
    check(header == MASTER_COLUMNS, "master database has the documented 18 columns in order")

    codes = [r.get("module_code", "").strip() for r in rows]
    check(all(codes), "every row has a module_code")
    dupes = [c for c, n in Counter(codes).items() if n > 1]
    check(not dupes, f"module codes are unique (duplicates: {dupes if dupes else 'none'})")

    families = Counter(code_quality(c) for c in codes if c)
    unexpected = families.get("needs_review", 0)
    check(unexpected == 0, f"all module codes match a recognised Unisa code family "
                          f"({dict(families)})", hard=False)

    missing_names = [r["module_code"] for r in rows if not r.get("module_name", "").strip()]
    check(not missing_names, f"every row has a module name (missing: {missing_names[:10]})")

    missing_url = [r["module_code"] for r in rows if not r.get("official_source_url", "").strip()]
    check(not missing_url, f"every row has an official source URL (missing: {missing_url[:10]})")

    bad_dates = [
        r["module_code"] for r in rows
        if not _valid_date(r.get("source_checked_date", ""))
    ]
    check(not bad_dates, f"every row has a valid source_checked_date (bad: {bad_dates[:10]})")

    _, source_rows = read_csv(SOURCES_DIR / "source_registry.csv")
    known_urls = {r["url"] for r in source_rows}
    unknown_urls = sorted({r["official_source_url"] for r in rows} - known_urls)
    check(not unknown_urls, f"all source URLs are registered in source_registry.csv "
                            f"(unregistered: {unknown_urls})")

    bad_status = sorted({r.get("offering_status", "") for r in rows} - ALLOWED_STATUS)
    check(not bad_status, f"offering_status uses the documented vocabulary (bad: {bad_status})")

    unflag = [
        r["module_code"] for r in rows
        if r["offering_status"] in {"unverified_legacy_archive", "unverified_static_mirror"}
        and "re-verification" not in r.get("notes", "")
    ]
    check(not unflag, f"every unverified row carries a re-verification note (missing: {unflag})")

    multi_qual = [r["module_code"] for r in rows if ";" in r.get("qualification", "")]
    dup_qual = [
        r["module_code"] for r in rows
        if len(set(q.strip().lower() for q in r.get("qualification", "").split(";") if q.strip()))
        != len([q for q in r.get("qualification", "").split(";") if q.strip()])
    ]
    check(not dup_qual, f"no duplicated qualification entries inside a row (bad: {dup_qual[:10]})")

    # Cross-file integrity
    q_header, queue_rows = read_csv(DATABASE_DIR / "unisa_daily_queue.csv")
    check(q_header == QUEUE_COLUMNS or not q_header,
          "unisa_daily_queue.csv has the documented columns")
    master_codes = set(codes)
    orphan_queue = sorted({r["module_code"] for r in queue_rows} - master_codes)
    check(not orphan_queue, f"queue modules all exist in master (orphans: {orphan_queue[:10]})")
    per_day = Counter(r.get("date_selected", "") for r in queue_rows if r.get("date_selected"))
    over = {d: n for d, n in per_day.items() if n > 5}
    check(not over, f"no day exceeds five modules (violations: {over})")

    _, processed = read_csv(DATABASE_DIR / "processed_modules.csv")
    orphan_processed = sorted({r["module_code"] for r in processed} - master_codes)
    check(not orphan_processed, f"processed_modules refer to master codes (orphans: {orphan_processed[:10]})")

    # Statistics
    stats = [
        "",
        "DATABASE STATISTICS",
        "------------------",
        f"rows / unique module codes : {len(rows)} / {len(set(codes))}",
        f"current catalogue listed   : {sum(1 for r in rows if r['offering_status'] == 'current_catalogue_listed')}",
        f"phasing out (last offering): {sum(1 for r in rows if r['offering_status'] == 'phasing_out_last_offering')}",
        f"unverified legacy archive  : {sum(1 for r in rows if r['offering_status'] == 'unverified_legacy_archive')}",
        f"unverified static mirror   : {sum(1 for r in rows if r['offering_status'] == 'unverified_static_mirror')}",
        f"unknown offering status    : {sum(1 for r in rows if r['offering_status'] == 'unknown_needs_recheck')}",
        f"with NQF level             : {sum(1 for r in rows if r.get('nqf_level'))}",
        f"with credits               : {sum(1 for r in rows if r.get('credits'))}",
        f"with qualification text    : {sum(1 for r in rows if r.get('qualification'))}",
        f"with multiple qualifications: {len(multi_qual)}",
        f"code families              : {dict(sorted(families.items()))}",
        "by college:",
    ]
    for college, count in Counter(r.get("college") or "(not mapped)" for r in rows).most_common():
        stats.append(f"  {college:52s} {count}")
    stats.append("by NQF level:")
    for level, count in sorted(Counter(r.get("nqf_level") or "(blank)" for r in rows).items()):
        stats.append(f"  {level:5s} {count}")
    stats.append("by subject area:")
    for subject, count in Counter(r.get("department") or "(not mapped)" for r in rows).most_common():
        stats.append(f"  {subject:52s} {count}")

    report = [
        "UNISA MODULE DATABASE - QUALITY CONTROL RESULTS",
        f"generated: {dt.datetime.now(dt.timezone.utc).strftime('%Y-%m-%d %H:%M UTC')}",
        "",
        f"hard failures: {len(failures)}",
        f"warnings     : {len(warnings)}",
        "",
        "CHECKS",
        "------",
        *results,
        *stats,
    ]
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    (REPORTS_DIR / "QUALITY_CONTROL_RESULTS.txt").write_text("\n".join(report) + "\n", encoding="utf-8")

    print("\n".join(report[:12]))
    print(f"... full report written to reports/QUALITY_CONTROL_RESULTS.txt")
    return 1 if failures else 0


def _valid_date(value: str) -> bool:
    try:
        dt.date.fromisoformat(value.strip())
        return True
    except (ValueError, AttributeError):
        return False


if __name__ == "__main__":
    raise SystemExit(main())

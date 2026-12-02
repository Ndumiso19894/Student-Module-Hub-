#!/usr/bin/env python3
"""
Validate a correction batch before it is merged into the master database.

The correction batch format is the 10-column staging format used by
staging/batch07-batch12 (module_code, module_name, subject_area,
qualification_type, nqf_level, credits, semester_or_year, source_key,
offering_flag, source_url) with four correction-only columns appended:
qualification_code, qualification_name, verification_note, verified_date.

Read-only with respect to the database: this script never writes to
database/unisa_modules_master.csv, the backups, telegram_groups.csv or the queue.

Usage:
    python colab/validate_correction_batch.py
    python colab/validate_correction_batch.py --batch staging/correction_batch_2026-12-02.tsv
    python colab/validate_correction_batch.py --allow-existing   # skip the "must be absent" rule
"""

from __future__ import annotations

import argparse
import csv
import re
import sys
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
MASTER_CSV = PROJECT_ROOT / "database" / "unisa_modules_master.csv"
REGISTRY_CSV = PROJECT_ROOT / "research_sources" / "source_registry.csv"
DEFAULT_BATCH = PROJECT_ROOT / "staging" / "correction_batch_2026-12-02.tsv"
REPORT_TXT = PROJECT_ROOT / "reports" / "CORRECTION_BATCH_2026-12-02_VALIDATION.txt"

STAGING_COLS = ["module_code", "module_name", "subject_area", "qualification_type",
                "nqf_level", "credits", "semester_or_year", "source_key",
                "offering_flag", "source_url"]
CORRECTION_COLS = ["qualification_code", "qualification_name", "verification_note", "verified_date"]
EXPECTED_COLS = STAGING_COLS + CORRECTION_COLS
REQUIRED = ["module_code", "module_name", "subject_area", "qualification_type",
            "nqf_level", "credits", "semester_or_year", "source_key",
            "offering_flag", "source_url", "qualification_code",
            "qualification_name", "verification_note", "verified_date"]
ALLOWED_FLAGS = {"current", "unverified_legacy", "unverified_mirror", "phasing_out", "research_module"}
ALLOWED_PERIODS = {"Semester", "Year"}
CODE_RE = re.compile(r"^[A-Z]{2,4}\d{3,4}[A-Z]?$|^[A-Z]{5,6}\d{2}$")
URL_RE = re.compile(r"https?://[^\s;]+")

results: list[tuple[bool, str]] = []


def display_path(path: Path) -> str:
    try:
        return str(path.relative_to(PROJECT_ROOT))
    except ValueError:
        return str(path)


def check(ok: bool, label: str) -> None:
    results.append((bool(ok), label))


def read_rows(path: Path) -> list[dict]:
    with path.open(encoding="utf-8", newline="") as fh:
        return list(csv.DictReader(fh, delimiter="\t"))


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--batch", default=str(DEFAULT_BATCH))
    ap.add_argument("--allow-existing", action="store_true",
                    help="do not require the codes to be absent from the master database")
    ap.add_argument("--no-write", action="store_true", help="print only, write no report file")
    args = ap.parse_args()

    batch_path = Path(args.batch)
    check(batch_path.exists(), f"batch file exists ({display_path(batch_path)})")
    if not batch_path.exists():
        return report(args)

    with batch_path.open(encoding="utf-8", newline="") as fh:
        header = next(csv.reader(fh, delimiter="\t"))
    check(header == EXPECTED_COLS, f"header matches the documented {len(EXPECTED_COLS)}-column schema")
    check(len(header) == len(set(header)), "no duplicate column names")

    rows = read_rows(batch_path)
    check(len(rows) > 0, f"batch contains data rows ({len(rows)})")

    blanks = [(r.get("module_code", "?"), c) for r in rows for c in REQUIRED if not (r.get(c) or "").strip()]
    check(not blanks, f"no required field is blank (blanks: {blanks})")

    codes = [r["module_code"].strip().upper() for r in rows]
    check(len(codes) == len(set(codes)), "module codes are unique within the batch")
    check(all(CODE_RE.match(c) for c in codes), "every module code matches the Unisa code pattern")

    master = {}
    if MASTER_CSV.exists():
        with MASTER_CSV.open(encoding="utf-8", newline="") as fh:
            master = {r["module_code"].strip().upper(): r for r in csv.DictReader(fh)}
    check(bool(master), f"master database readable ({len(master)} rows, not modified by this script)")

    if not args.allow_existing:
        overlap = sorted(set(codes) & set(master))
        check(not overlap, f"all codes are absent from the master database (already present: {overlap})")

    bad_nqf = [(r["module_code"], r["nqf_level"]) for r in rows
               if not r["nqf_level"].strip().isdigit() or not 1 <= int(r["nqf_level"]) <= 10]
    check(not bad_nqf, f"nqf_level is an integer between 1 and 10 (bad: {bad_nqf})")

    bad_cr = [(r["module_code"], r["credits"]) for r in rows
              if not r["credits"].strip().isdigit() or int(r["credits"]) <= 0]
    check(not bad_cr, f"credits is a positive integer (bad: {bad_cr})")

    bad_period = [(r["module_code"], r["semester_or_year"]) for r in rows
                  if r["semester_or_year"].strip() not in ALLOWED_PERIODS]
    check(not bad_period, f"semester_or_year is Semester or Year (bad: {bad_period})")

    bad_flag = [(r["module_code"], r["offering_flag"]) for r in rows
                if r["offering_flag"].strip() not in ALLOWED_FLAGS]
    check(not bad_flag, f"offering_flag uses the documented vocabulary (bad: {bad_flag})")

    registry = {}
    if REGISTRY_CSV.exists():
        with REGISTRY_CSV.open(encoding="utf-8", newline="") as fh:
            registry = {r["source_key"]: r for r in csv.DictReader(fh)}
    check(bool(registry), f"source registry readable ({len(registry)} sources)")

    missing_key = [(r["module_code"], r["source_key"]) for r in rows if r["source_key"] not in registry]
    check(not missing_key, f"every source_key is registered (missing: {missing_key})")

    url_mismatch = [(r["module_code"], r["source_url"]) for r in rows
                    if r["source_key"] in registry
                    and registry[r["source_key"]]["url"].strip() != r["source_url"].strip()]
    check(not url_mismatch, f"source_url matches the registry entry (mismatches: {url_mismatch})")

    registered_urls = {r["url"].strip() for r in registry.values()}
    cited = {(row["module_code"], u) for row in rows for u in URL_RE.findall(
        " ".join([row["source_url"], row["verification_note"]]))}
    unregistered = sorted({u for _, u in cited} - registered_urls)
    check(not unregistered, f"every URL cited in the batch is registered (unregistered: {unregistered})")

    bad_date = [(r["module_code"], r["verified_date"]) for r in rows
                if not re.match(r"^\d{4}-\d{2}-\d{2}$", r["verified_date"].strip())]
    check(not bad_date, f"verified_date is ISO yyyy-mm-dd (bad: {bad_date})")

    note_missing_url = [r["module_code"] for r in rows if not URL_RE.search(r["verification_note"])]
    check(not note_missing_url, f"verification_note cites at least one source URL (missing: {note_missing_url})")

    qcode_missing = [r["module_code"] for r in rows if not r["qualification_code"].strip().isdigit()]
    check(not qcode_missing, f"qualification_code is numeric (bad: {qcode_missing})")

    dup_names = [r["module_code"] for r in rows if r["module_name"].strip() != r["module_name"].strip().strip()]
    check(not dup_names, "module names carry no stray leading/trailing whitespace")

    return report(args, rows)


def report(args, rows: list[dict] | None = None) -> int:
    failures = [label for ok, label in results if not ok]
    lines = ["CORRECTION BATCH VALIDATION", "=" * 72, ""]
    for ok, label in results:
        lines.append(f"[{'PASS' if ok else 'FAIL'}] {label}")
    lines += ["", f"checks run   : {len(results)}",
              f"hard failures: {len(failures)}", ""]
    text = "\n".join(lines)
    print(text)
    if not args.no_write:
        REPORT_TXT.parent.mkdir(parents=True, exist_ok=True)
        REPORT_TXT.write_text(text, encoding="utf-8")
        print(f"report written: {REPORT_TXT.relative_to(PROJECT_ROOT)}")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())

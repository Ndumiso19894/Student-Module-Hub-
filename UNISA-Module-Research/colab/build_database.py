#!/usr/bin/env python3
"""
Build unisa_modules_master.csv from research staging records.

Design notes
------------
* One row per module code. The module code is the primary identifier.
* Staging files ("staging/*.tsv") hold only what was actually read off an
  official Unisa page. Nothing is inferred or generated.
* Qualification associations from several sources are merged into a single
  field, separated by "; ". Duplicates are removed but every distinct
  qualification is kept.
* Missing information is left empty (never guessed). Where a value is
  genuinely unknown it is written as "Unknown" only when the source page
  existed but simply did not publish the value; otherwise the cell is blank.
* Every row records the source it came from and a per-row verification
  status, so an unverified/legacy row can never be mistaken for a verified
  current row.

Usage
-----
    python build_database.py                 # build the master CSV
    python build_database.py --stats         # build and print a summary
"""

from __future__ import annotations

import argparse
import csv
import datetime as _dt
import re
import sys
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
STAGING_DIR = PROJECT_ROOT / "staging"
DATABASE_DIR = PROJECT_ROOT / "database"
SOURCES_DIR = PROJECT_ROOT / "research_sources"

MASTER_CSV = DATABASE_DIR / "unisa_modules_master.csv"
# Subject area is not one of the 18 required master columns, so it is kept in a
# companion file keyed by module code (the master's primary identifier).
SUBJECTS_CSV = DATABASE_DIR / "module_subjects.csv"
SOURCE_REGISTRY = SOURCES_DIR / "source_registry.csv"
COLLEGE_MAP = SOURCES_DIR / "subject_college_map.csv"

# Exact column order required by the project specification.
MASTER_COLUMNS = [
    "module_code",
    "module_name",
    "college",
    "department",
    "qualification",
    "nqf_level",
    "credits",
    "semester_or_year",
    "offering_status",
    "official_source_url",
    "source_checked_date",
    "telegram_group_status",
    "telegram_group_name",
    "telegram_invite_link",
    "last_group_check",
    "processing_status",
    "last_processed_date",
    "notes",
]

# Unisa module codes are 7 or 8 characters: a 3-letter subject prefix, a level
# digit, an NQF digit, a 2-digit sequence number and an optional check letter
# (e.g. ENG1503, PYC1501). Several legitimate non-standard families also exist
# and are recognised below instead of being reported as errors:
#   * honours / research-report codes  -> HRENG82, HRINS81, RRLLB81
#   * subject-didactics and education  -> SDENG3J, SDCAT0P, LADNSCC, HBEDCIU
#   * practical / laboratory codes     -> AMC1PRA
#   * four-letter honours prefixes     -> HAPL481, HLIN481
#   * pre-2015 seven-character codes   -> CAD161S, EWS121Q
CODE_PATTERNS = {
    "standard_8char": re.compile(r"^[A-Z]{3}[0-9]{4}$"),
    "honours_research": re.compile(r"^[A-Z]{2}[A-Z]{3}[0-9]{2}$"),
    "education_didactics": re.compile(r"^(SD|LAD|HBED|PFC)[A-Z0-9]{3,5}$"),
    "practical_lab": re.compile(r"^[A-Z]{3}[0-9][A-Z]{3}$"),
    "legacy_7char": re.compile(r"^[A-Z]{3}[0-9]{3}[A-Z]$"),
    "honours_4letter_prefix": re.compile(r"^[A-Z]{4}[0-9]{3}$"),
}

# offering_status vocabulary used in this project
STATUS_CURRENT = "current_catalogue_listed"
STATUS_LEGACY = "unverified_legacy_archive"
STATUS_MIRROR = "unverified_static_mirror"
STATUS_PHASING_OUT = "phasing_out_last_offering"
STATUS_UNKNOWN = "unknown_needs_recheck"


def load_csv(path: Path) -> list[dict]:
    with path.open(newline="", encoding="utf-8") as fh:
        return list(csv.DictReader(fh))


def load_sources() -> dict[str, dict]:
    if not SOURCE_REGISTRY.exists():
        return {}
    return {row["source_key"]: row for row in load_csv(SOURCE_REGISTRY)}


def load_college_map() -> dict[str, dict]:
    if not COLLEGE_MAP.exists():
        return {}
    return {row["subject_area"]: row for row in load_csv(COLLEGE_MAP)}


def normalise_status(flag: str) -> str:
    flag = (flag or "").strip().lower()
    if flag == "current":
        return STATUS_CURRENT
    if flag == "unverified_legacy":
        return STATUS_LEGACY
    if flag == "unverified_mirror":
        return STATUS_MIRROR
    if flag == "phasing_out":
        return STATUS_PHASING_OUT
    if flag == "research_module":
        return STATUS_CURRENT
    return STATUS_UNKNOWN


def read_staging() -> list[dict]:
    """Read all staging TSVs.

    Columns: code, name, subject_area, qualification_type, nqf_level, credits,
             semester_or_year, source_key, offering_flag[, source_url]
    The optional tenth field lets the harvester record the exact page a row came
    from; when present it wins over the source registry lookup.
    """
    records: list[dict] = []
    for path in sorted(STAGING_DIR.glob("*.tsv")):
        if path.name.startswith("correction_"):
            # Pending correction batches are validated and merged deliberately, never picked up
            # by an ordinary rebuild (they carry extra provenance columns).
            print(f"skipping pending correction batch (not merged): {path.name}", file=sys.stderr)
            continue
        with path.open(newline="", encoding="utf-8") as fh:
            for lineno, raw in enumerate(fh, start=1):
                if not raw.strip() or raw.startswith("#"):
                    continue
                parts = [p.strip() for p in raw.rstrip("\n").split("\t")]
                if len(parts) not in (9, 10):
                    raise SystemExit(
                        f"{path.name}:{lineno}: expected 9 or 10 tab-separated fields, got {len(parts)}"
                    )
                code, name, subject, qtype, nqf, credits, period, source, flag = parts[:9]
                source_url = parts[9] if len(parts) == 10 else ""
                records.append(
                    {
                        "module_code": code.upper(),
                        "module_name": name,
                        "subject_area": subject,
                        "qualification_type": qtype,
                        "nqf_level": nqf,
                        "credits": "" if credits.lower() == "unknown" else credits,
                        "semester_or_year": period,
                        "source_key": source,
                        "source_url": source_url,
                        "offering_flag": flag,
                        "staging_file": path.name,
                    }
                )
    return records


def merge(records: list[dict]) -> list[dict]:
    """Merge staging records into one record per module code."""
    merged: dict[str, dict] = {}
    for rec in records:
        code = rec["module_code"]
        cur = merged.get(code)
        if cur is None:
            cur = {
                "module_code": code,
                "module_name": rec["module_name"],
                "subject_area": rec["subject_area"],
                "qualification_types": [],
                "nqf_level": rec["nqf_level"],
                "credits": rec["credits"],
                "semester_or_year": rec["semester_or_year"],
                "source_keys": [],
                "source_url": rec.get("source_url", ""),
                "statuses": [],
                "flags": [],
            }
            merged[code] = cur

        # Name / subject: keep the first non-empty value, record a warning on conflict.
        if rec["module_name"] and not cur["module_name"]:
            cur["module_name"] = rec["module_name"]
        elif rec["module_name"] and rec["module_name"] != cur["module_name"]:
            cur["flags"].append(
                f"name conflict between sources: '{cur['module_name']}' vs '{rec['module_name']}'"
            )
        if rec["subject_area"] and not cur["subject_area"]:
            cur["subject_area"] = rec["subject_area"]

        for field, target in (
            ("qualification_type", "qualification_types"),
            ("nqf_level", "nqf_level"),
            ("credits", "credits"),
            ("semester_or_year", "semester_or_year"),
        ):
            value = rec[field]
            if not value or value.lower() == "unknown":
                continue
            if field == "qualification_type":
                for part in value.split(";"):
                    part = part.strip()
                    if part and part not in cur[target]:
                        cur[target].append(part)
            elif not cur[target]:
                cur[target] = value

        if rec["source_key"] and rec["source_key"] not in cur["source_keys"]:
            cur["source_keys"].append(rec["source_key"])
        if not cur["source_url"] and rec.get("source_url"):
            cur["source_url"] = rec["source_url"]
        cur["statuses"].append(normalise_status(rec["offering_flag"]))

    return [merged[k] for k in sorted(merged)]


def offering_status(statuses: list[str]) -> str:
    """A module is only reported as current if a current-catalogue source listed it."""
    if STATUS_PHASING_OUT in statuses and STATUS_CURRENT not in statuses:
        return STATUS_PHASING_OUT
    if STATUS_CURRENT in statuses and STATUS_PHASING_OUT in statuses:
        return STATUS_PHASING_OUT
    if STATUS_CURRENT in statuses:
        return STATUS_CURRENT
    if STATUS_LEGACY in statuses:
        return STATUS_LEGACY
    if STATUS_MIRROR in statuses:
        return STATUS_MIRROR
    return STATUS_UNKNOWN


def build_rows(records: list[dict], sources: dict[str, dict], colleges: dict[str, dict]) -> list[dict]:
    rows: list[dict] = []
    today = _dt.date.today().isoformat()
    for rec in records:
        src_keys = rec["source_keys"]
        primary = sources.get(src_keys[0], {}) if src_keys else {}
        if rec.get("source_url"):
            primary = {**primary, "url": rec["source_url"]}
        col = colleges.get(rec["subject_area"], {})

        notes: list[str] = []
        status = offering_status(rec["statuses"])
        if rec.get("offering_flag") == "research_module":
            notes.append("Single dissertation/thesis module of a postgraduate research qualification; module-level NQF level and credits are not published separately")
        if status == STATUS_PHASING_OUT:
            notes.append("The official curriculum marks this module as being offered only until a stated year (phasing out) - confirm before relying on it")
        if status == STATUS_LEGACY:
            notes.append(
                "Source is a legacy/archived copy of an official Unisa page; offering status needs re-verification on the live catalogue"
            )
        elif status == STATUS_MIRROR:
            notes.append(
                "Source is a static mirror of the official page (mirror no longer serves content); offering status needs re-verification"
            )
        if col and col.get("mapping_confidence") == "medium":
            notes.append("College/school mapped from subject area (medium confidence) - not printed on the page")
        if not rec["module_name"]:
            notes.append("Module name not captured")
        if not rec["nqf_level"]:
            notes.append("NQF level not published on the captured page")
        if not rec["credits"]:
            notes.append("Credits not published on the captured page")
        if rec["flags"]:
            notes.extend(rec["flags"])

        rows.append(
            {
                "module_code": rec["module_code"],
                "module_name": rec["module_name"],
                "college": col.get("college", ""),
                "department": col.get("department_or_school", ""),
                "qualification": "; ".join(rec["qualification_types"]),
                "nqf_level": rec["nqf_level"],
                "credits": rec["credits"],
                "semester_or_year": rec["semester_or_year"],
                "offering_status": status,
                "official_source_url": primary.get("url", ""),
                "source_checked_date": primary.get("captured_date", today),
                "telegram_group_status": "not_checked",
                "telegram_group_name": "",
                "telegram_invite_link": "",
                "last_group_check": "",
                "processing_status": "not_processed",
                "last_processed_date": "",
                "notes": " | ".join(notes),
            }
        )
    return rows


def code_quality(code: str) -> str:
    """Classify a module code against the recognised Unisa code families."""
    for name, pattern in CODE_PATTERNS.items():
        if pattern.match(code):
            return name
    return "needs_review"


def write_master(rows: list[dict]) -> None:
    DATABASE_DIR.mkdir(parents=True, exist_ok=True)
    with MASTER_CSV.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=MASTER_COLUMNS, quoting=csv.QUOTE_MINIMAL)
        writer.writeheader()
        for row in rows:
            writer.writerow(row)


def summarise(rows: list[dict]) -> None:
    total = len(rows)
    current = sum(1 for r in rows if r["offering_status"] == STATUS_CURRENT)
    phasing = sum(1 for r in rows if r["offering_status"] == STATUS_PHASING_OUT)
    legacy = sum(1 for r in rows if r["offering_status"] == STATUS_LEGACY)
    mirror = sum(1 for r in rows if r["offering_status"] == STATUS_MIRROR)
    unknown = total - current - legacy - mirror - phasing
    with_nqf = sum(1 for r in rows if r["nqf_level"])
    with_credits = sum(1 for r in rows if r["credits"])
    with_qual = sum(1 for r in rows if r["qualification"])
    by_college: dict[str, int] = {}
    for r in rows:
        key = r["college"] or "(not mapped)"
        by_college[key] = by_college.get(key, 0) + 1
    formats: dict[str, int] = {}
    for r in rows:
        f = code_quality(r["module_code"])
        formats[f] = formats.get(f, 0) + 1

    print(f"unique module codes      : {total}")
    print(f"  current catalogue      : {current}")
    print(f"  phasing out            : {phasing}")
    print(f"  unverified legacy      : {legacy}")
    print(f"  unverified mirror      : {mirror}")
    print(f"  unknown                : {unknown}")
    print(f"with NQF level           : {with_nqf}")
    print(f"with credits             : {with_credits}")
    print(f"with qualification text  : {with_qual}")
    print("code format              : " + ", ".join(f"{k}={v}" for k, v in sorted(formats.items())))
    print("by college:")
    for k, v in sorted(by_college.items(), key=lambda kv: (-kv[1], kv[0])):
        print(f"  {k:52s} {v}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stats", action="store_true", help="print a coverage summary after building")
    parser.add_argument("--backup", action="store_true",
                        help="take a dated snapshot of the data directories before overwriting the master CSV")
    parser.add_argument("--no-backup", action="store_true",
                        help="skip the automatic snapshot (default is to snapshot)")
    args = parser.parse_args()

    if not STAGING_DIR.exists():
        print(f"staging directory not found: {STAGING_DIR}", file=sys.stderr)
        return 1

    if not args.no_backup:
        sys.path.insert(0, str(Path(__file__).resolve().parent))
        from make_backup import take_snapshot

        take_snapshot("before-build")

    records = read_staging()
    merged = merge(records)
    rows = build_rows(merged, load_sources(), load_college_map())
    write_master(rows)
    with SUBJECTS_CSV.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.writer(fh)
        writer.writerow(["module_code", "subject_area", "source_keys"])
        for rec in merged:
            writer.writerow([rec["module_code"], rec["subject_area"], ";".join(rec["source_keys"])])
    print(f"wrote {MASTER_CSV.relative_to(PROJECT_ROOT)} with {len(rows)} unique module codes")
    print(f"wrote {SUBJECTS_CSV.relative_to(PROJECT_ROOT)}")
    if args.stats:
        summarise(rows)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

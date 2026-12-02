#!/usr/bin/env python3
"""
Harvest the official Unisa module catalogue — resumable edition.

What changed from v1 (and why)
------------------------------
v1 could fetch rendered pages and parse module blocks, but a Colab disconnect
mid-run could lose the whole batch, there were no retries, and re-running
re-fetched everything. v2 adds:

* **Checkpointing**  - one state entry per subject in
  `research_sources/harvest_state.json`, written after *every* subject, plus the
  parsed rows appended to `staging/harvested_auto.tsv` immediately. A disconnect
  loses at most the page in flight.
* **Resume**         - `--resume` (default) skips subjects already marked done.
* **Retries**        - 3 attempts per page with 5 s / 15 s / 45 s backoff, then the
  subject is marked `failed` and the run continues.
* **Rate limiting**  - `--delay` seconds (default 3) plus random jitter between
  page loads; one page per subject, no parallel hammering.
* **Duplicate prevention** - codes already in the master database are skipped,
  duplicates inside a run collapse to the richest record, and the same code from
  two subjects is written once.
* **Dependency check** - fails fast with an install line instead of a traceback.
* **Dry run**        - `--dry-run` prints the page queue without touching the
  network.

Dependencies (Colab)
--------------------
    !pip install -q playwright beautifulsoup4 lxml
    !python -m playwright install chromium

Usage
-----
    python unisa_module_harvest.py --dry-run
    python unisa_module_harvest.py --subjects ECONOMICS SOCIAL-WORK
    python unisa_module_harvest.py --all-subjects --delay 4
    python unisa_module_harvest.py --retry-failed
    python unisa_module_harvest.py --status

Afterwards (always):
    python make_backup.py            # dated snapshot
    python build_database.py --stats
    python validate_database.py
"""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import json
import random
import re
import sys
import time
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
STAGING_DIR = PROJECT_ROOT / "staging"
CACHE_DIR = PROJECT_ROOT / "research_sources" / "page_cache"
STATE_FILE = PROJECT_ROOT / "research_sources" / "harvest_state.json"
REPORTS_DIR = PROJECT_ROOT / "reports"
MASTER_CSV = PROJECT_ROOT / "database" / "unisa_modules_master.csv"

OUT_TSV = STAGING_DIR / "harvested_auto.tsv"

BASE = "https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa"
SUBJECT_URL = BASE + "/Subjects-&-modules/All-subjects/{slug}"
ALL_SUBJECTS_URL = BASE + "/Subjects-&-modules/All-subjects"
MASTERS_DOCTORAL_URL = BASE + "/Master%27s-&-doctoral-degrees"

MAX_ATTEMPTS = 3
BACKOFF = (5, 15, 45)

MODULE_BLOCK_RE = re.compile(
    r"\*\*(?P<name>[^*\n]{2,300}?)\s*[-–]\s*(?P<code>[A-Z0-9]{6,9})\*\*"
    r"(?P<rest>.{0,700}?)(?=\*\*|$)",
    re.S,
)
NQF_RE = re.compile(r"NQF\s*level:?\s*(\d)", re.I)
CREDITS_RE = re.compile(r"Credits:?\s*(\d+)", re.I)
PERIOD_RE = re.compile(r"\b(Semester|Year)\s+module\b", re.I)
QTYPE_RE = re.compile(
    r"^\s*-\s*(?P<types>(?:[A-Z][A-Za-z&'’\-\s]+?)(?:\s*,\s*[A-Z][A-Za-z&'’\-\s]+?)*)\s*·",
    re.M,
)
SLUG_RE = re.compile(r"/All-subjects/([A-Za-z0-9\-]+)")


# --------------------------------------------------------------------------- #
# logging / state
# --------------------------------------------------------------------------- #
def log(message: str, quiet: bool = False) -> None:
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    stamp = dt.datetime.now(tz=dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")
    line = f"[{stamp}] {message}"
    if not quiet:
        print(line)
    with (REPORTS_DIR / "harvest_log.txt").open("a", encoding="utf-8") as fh:
        fh.write(line + "\n")


def load_state() -> dict:
    if STATE_FILE.exists():
        try:
            return json.loads(STATE_FILE.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            log("harvest_state.json was unreadable - starting a fresh state file")
    return {"created": dt.date.today().isoformat(), "subjects": {}}


def save_state(state: dict) -> None:
    STATE_FILE.parent.mkdir(parents=True, exist_ok=True)
    tmp = STATE_FILE.with_suffix(".json.tmp")
    tmp.write_text(json.dumps(state, indent=1, sort_keys=True), encoding="utf-8")
    tmp.replace(STATE_FILE)          # atomic: never leaves a half-written state


def master_codes() -> set[str]:
    if not MASTER_CSV.exists():
        return set()
    with MASTER_CSV.open(newline="", encoding="utf-8") as fh:
        return {row["module_code"].strip().upper() for row in csv.DictReader(fh) if row.get("module_code")}


def harvested_codes() -> set[str]:
    codes: set[str] = set()
    if not OUT_TSV.exists():
        return codes
    with OUT_TSV.open(encoding="utf-8") as fh:
        for line in fh:
            parts = line.split("\t")
            if parts and parts[0].strip():
                codes.add(parts[0].strip().upper())
    return codes


# --------------------------------------------------------------------------- #
# fetching
# --------------------------------------------------------------------------- #
def check_dependencies(use_playwright: bool) -> None:
    missing = []
    try:
        import bs4  # noqa: F401
    except ImportError:
        missing.append("beautifulsoup4")
    try:
        import lxml  # noqa: F401
    except ImportError:
        missing.append("lxml")
    if use_playwright:
        try:
            import playwright  # noqa: F401
        except ImportError:
            missing.append("playwright")
    if missing:
        print(
            "Missing dependencies: " + ", ".join(missing) + "\n"
            "Install them with:\n"
            "  !pip install -q " + " ".join(missing) + "\n"
            + ("  !python -m playwright install chromium\n" if use_playwright else "")
            + "\nAlternatively run with --no-playwright to use plain HTTP requests "
              "(only works if Unisa serves the module list server-side).",
            file=sys.stderr,
        )
        raise SystemExit(2)


def fetch_html(url: str, use_playwright: bool, wait_ms: int = 3500) -> str:
    """One page, one attempt. Raises on failure so the caller can retry."""
    if use_playwright:
        from playwright.sync_api import sync_playwright

        with sync_playwright() as p:
            browser = p.chromium.launch(args=["--no-sandbox"])
            try:
                page = browser.new_page(
                    user_agent="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                               "(KHTML, like Gecko) Chrome/124.0 Safari/537.36"
                )
                page.goto(url, wait_until="networkidle", timeout=90_000)
                page.wait_for_timeout(wait_ms)
                return page.content()
            finally:
                browser.close()

    import requests

    resp = requests.get(
        url,
        timeout=45,
        headers={
            "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                          "(KHTML, like Gecko) Chrome/124.0 Safari/537.36",
            "Accept-Language": "en-ZA,en;q=0.9",
        },
    )
    resp.raise_for_status()
    return resp.text


def fetch_with_retries(url: str, use_playwright: bool, attempts: int = MAX_ATTEMPTS) -> str:
    last_error = ""
    for attempt in range(1, attempts + 1):
        try:
            return fetch_html(url, use_playwright)
        except Exception as exc:  # noqa: BLE001 - any failure is retried
            last_error = f"{type(exc).__name__}: {exc}"
            log(f"  attempt {attempt}/{attempts} failed for {url} -> {last_error}")
            if attempt < attempts:
                time.sleep(BACKOFF[min(attempt - 1, len(BACKOFF) - 1)])
    raise RuntimeError(last_error)


def html_to_text(html: str) -> str:
    from bs4 import BeautifulSoup

    soup = BeautifulSoup(html, "lxml")
    for tag in soup(["script", "style", "nav", "footer", "header"]):
        tag.decompose()
    main = soup.find("main") or soup.body or soup
    return re.sub(r"\n{2,}", "\n", main.get_text("\n"))


# --------------------------------------------------------------------------- #
# parsing
# --------------------------------------------------------------------------- #
def parse_modules(text: str) -> list[dict]:
    found: dict[str, dict] = {}
    for match in MODULE_BLOCK_RE.finditer(text):
        code = match.group("code").strip().upper()
        rest = match.group("rest")
        nqf = NQF_RE.search(rest)
        credits = CREDITS_RE.search(rest)
        period = PERIOD_RE.search(rest)
        qtype = QTYPE_RE.search(rest)
        record = {
            "code": code,
            "name": " ".join(match.group("name").split()),
            "qualification_type": qtype.group("types").strip() if qtype else "Unknown",
            "nqf": nqf.group(1) if nqf else "",
            "credits": credits.group(1) if credits else "",
            "period": period.group(1).capitalize() if period else "",
        }
        existing = found.get(code)
        if existing is None:
            found[code] = record
        else:
            # keep the richest occurrence
            for field in ("name", "nqf", "credits", "period"):
                if not existing.get(field) and record.get(field):
                    existing[field] = record[field]
            if existing["qualification_type"] == "Unknown" and record["qualification_type"] != "Unknown":
                existing["qualification_type"] = record["qualification_type"]
    return list(found.values())


def write_rows(rows: list[list[str]], append: bool = True) -> None:
    """Rows are appended immediately so a crash cannot lose collected data."""
    STAGING_DIR.mkdir(parents=True, exist_ok=True)
    with OUT_TSV.open("a" if append else "w", encoding="utf-8") as fh:
        for row in rows:
            fh.write("\t".join(row) + "\n")


def subject_slugs(use_playwright: bool) -> list[str]:
    html = fetch_with_retries(ALL_SUBJECTS_URL, use_playwright)
    slugs = sorted(set(SLUG_RE.findall(html)))
    if not slugs:
        raise SystemExit(
            "Could not read the subject index (the page is rendered client-side). "
            "Pass --subjects with explicit slugs, or supply --subject-file listing "
            "one slug per line."
        )
    return slugs


def normalise(slug: str) -> str:
    return slug.strip().upper().replace(" ", "-").replace("_", "-")


# --------------------------------------------------------------------------- #
# main
# --------------------------------------------------------------------------- #
def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--subjects", nargs="*", help="subject slugs, e.g. SOCIAL-WORK TAXATION")
    parser.add_argument("--subject-file", help="file with one subject slug per line")
    parser.add_argument("--all-subjects", action="store_true", help="every subject page")
    parser.add_argument("--only-missing", action="store_true",
                        help="with --all-subjects, skip subjects already marked done")
    parser.add_argument("--retry-failed", action="store_true", help="re-fetch subjects marked failed")
    parser.add_argument("--status", action="store_true", help="print harvest state and exit")
    parser.add_argument("--delay", type=float, default=3.0, help="seconds between pages (default 3)")
    parser.add_argument("--jitter", type=float, default=1.5, help="extra random delay (default 1.5)")
    parser.add_argument("--no-playwright", action="store_true", help="plain HTTP instead of a browser")
    parser.add_argument("--dry-run", action="store_true", help="list the plan, fetch nothing")
    parser.add_argument("--limit", type=int, help="stop after N subjects (useful for a first test)")
    args = parser.parse_args()

    state = load_state()
    subjects_state: dict = state.setdefault("subjects", {})

    if args.status:
        done = [s for s, v in subjects_state.items() if v.get("status") == "done"]
        failed = [s for s, v in subjects_state.items() if v.get("status") == "failed"]
        empty = [s for s, v in subjects_state.items() if v.get("status") == "empty"]
        print(f"subjects tracked : {len(subjects_state)}")
        print(f"  done           : {len(done)}")
        print(f"  empty          : {len(empty)}")
        print(f"  failed         : {len(failed)}")
        total_mods = sum(int(v.get("modules_found") or 0) for v in subjects_state.values())
        print(f"modules recorded : {total_mods}")
        if failed:
            print("failed subjects  : " + ", ".join(sorted(failed)))
        return 0

    use_playwright = not args.no_playwright

    # Build the work list -------------------------------------------------- #
    if args.subject_file:
        explicit = [normalise(line) for line in Path(args.subject_file).read_text().splitlines()
                    if line.strip() and not line.startswith("#")]
    elif args.subjects:
        explicit = [normalise(s) for s in args.subjects]
    else:
        explicit = []

    if args.dry_run and not explicit and not args.all_subjects:
        print("dry run needs --subjects/--subject-file or --all-subjects to build a plan")
        return 0

    if explicit:
        queue = explicit
    elif args.all_subjects:
        if args.dry_run:
            print("dry run: would read the subject index, then harvest every subject page")
            return 0
        queue = subject_slugs(use_playwright)
    elif args.retry_failed:
        queue = [s for s, v in subjects_state.items() if v.get("status") == "failed"]
    else:
        parser.error("pass --subjects, --subject-file, --all-subjects, --retry-failed or --status")

    if args.retry_failed and explicit:
        queue = [s for s in queue if subjects_state.get(s, {}).get("status") == "failed"]
    if args.only_missing:
        queue = [s for s in queue if subjects_state.get(s, {}).get("status") != "done"]
    else:
        # default resume behaviour: never re-fetch a subject already done
        queue = [s for s in queue if subjects_state.get(s, {}).get("status") != "done" or args.retry_failed]
    if args.limit:
        queue = queue[: args.limit]

    known = master_codes() | harvested_codes()
    print(f"{len(queue)} subject page(s) queued; {len(known)} module codes already known")
    if args.dry_run:
        for slug in queue:
            print(f"  would fetch {SUBJECT_URL.format(slug=slug)}")
        print("\nDry run: no network calls, no files changed.")
        return 0
    if not queue:
        print("nothing to do - everything queued is already harvested")
        return 0

    check_dependencies(use_playwright)

    written_total = 0
    failures = 0
    for index, slug in enumerate(queue, start=1):
        url = SUBJECT_URL.format(slug=slug)
        entry = subjects_state.setdefault(slug, {"attempts": 0})
        entry["attempts"] = int(entry.get("attempts") or 0) + 1
        entry["last_url"] = url
        entry["last_attempt"] = dt.datetime.now(tz=dt.timezone.utc).isoformat(timespec="seconds")
        print(f"[{index}/{len(queue)}] {slug}")

        try:
            cache_file = CACHE_DIR / f"{slug}.txt"
            if cache_file.exists() and cache_file.stat().st_size > 500:
                text = cache_file.read_text(encoding="utf-8", errors="ignore")
                entry["from_cache"] = True
            else:
                html = fetch_with_retries(url, use_playwright)
                text = html_to_text(html)
                CACHE_DIR.mkdir(parents=True, exist_ok=True)
                cache_file.write_text(text, encoding="utf-8")
                entry["from_cache"] = False

            modules = parse_modules(text)
            if not modules:
                entry.update(status="empty", modules_found=0,
                             finished_at=dt.datetime.now(tz=dt.timezone.utc).isoformat(timespec="seconds"))
                save_state(state)
                log(f"  no module blocks found - layout may differ; subject marked empty")
                continue

            subject_label = slug.replace("-", " ").title()
            rows, skipped = [], 0
            for module in modules:
                if module["code"] in known:
                    skipped += 1
                    continue
                rows.append([
                    module["code"], module["name"], subject_label,
                    module["qualification_type"], module["nqf"], module["credits"],
                    module["period"], "HARVEST_AUTO", "current", url,
                ])
                known.add(module["code"])

            write_rows(rows)
            written_total += len(rows)
            entry.update(status="done", modules_found=len(modules), new_rows=len(rows),
                         duplicates_skipped=skipped,
                         finished_at=dt.datetime.now(tz=dt.timezone.utc).isoformat(timespec="seconds"))
            entry.pop("error", None)
            save_state(state)                 # checkpoint after every subject
            log(f"  {len(modules)} modules parsed, {len(rows)} new, {skipped} already known")

        except Exception as exc:  # noqa: BLE001
            failures += 1
            entry.update(status="failed", error=f"{type(exc).__name__}: {exc}",
                         finished_at=dt.datetime.now(tz=dt.timezone.utc).isoformat(timespec="seconds"))
            save_state(state)
            log(f"  FAILED after {MAX_ATTEMPTS} attempts: {entry['error']}")

        if index < len(queue):
            time.sleep(args.delay + random.uniform(0, max(args.jitter, 0)))

    state["last_run"] = {
        "finished_at": dt.datetime.now(tz=dt.timezone.utc).isoformat(timespec="seconds"),
        "subjects_attempted": len(queue),
        "new_rows": written_total,
        "failures": failures,
    }
    save_state(state)

    print(f"\nrun finished: {written_total} new staging rows, {failures} subject(s) failed")
    print("next steps:")
    print("  python make_backup.py")
    print("  python build_database.py --stats")
    print("  python validate_database.py")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""
Expand the module database from the official Unisa catalogue.

Why this exists
---------------
The Unisa catalogue pages render their body client-side. A plain HTTP request
returns the page shell with an empty content area, which is why a complete
catalogue could not be harvested inside this project's sandbox. Google Colab
*can* run a headless browser, so this script renders the official pages and
extracts the module blocks in exactly the layout the site publishes:

    **Module name - CODE**
    - Qualification type · Semester module · NQF level: 7 · Credits: 12

It writes staging TSV records in the same format used by build_database.py, so
the new rows merge into unisa_master_modules.csv without hand editing.

Typical use in Colab
--------------------
    !pip install -q playwright beautifulsoup4 lxml
    !python -m playwright install chromium
    %cd /content/UNISA-Module-Research/colab
    !python unisa_module_harvest.py --subjects ECONOMICS PSYCHOLOGY PHYSICS
    !python unisa_module_harvest.py --all-subjects          # long, uses the subject index

    # then rebuild and re-validate
    !python build_database.py --stats
    !python validate_database.py

Politeness and limits
---------------------
* One request per subject page, 2 s pause by default (--delay).
* Cached copies are kept under research_sources/page_cache/ so a re-run does
  not re-download unchanged pages.
* Nothing is written to the master CSV directly; staging + build keeps the
  provenance trail intact.
* If a page cannot be read, it is logged in reports/harvest_log.txt and skipped.
  The script never invents module data to fill a gap.
"""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import re
import sys
import time
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
STAGING_DIR = PROJECT_ROOT / "staging"
CACHE_DIR = PROJECT_ROOT / "research_sources" / "page_cache"
REPORTS_DIR = PROJECT_ROOT / "reports"

BASE = "https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa"
SUBJECT_URL = BASE + "/Subjects-&-modules/All-subjects/{slug}"
ALL_SUBJECTS_URL = BASE + "/Subjects-&-modules/All-subjects"
MODULE_URL = BASE + "/Subjects-&-modules/All-modules/{slug}"

# "**Name - CODE**" (en dash or hyphen), then the metadata bullet list.
MODULE_BLOCK_RE = re.compile(
    r"\*\*(?P<name>[^*\n]{2,300}?)\s*[-–]\s*(?P<code>[A-Z0-9]{6,9})\*\*"
    r"(?P<rest>.{0,600}?)(?=\*\*|$)",
    re.S,
)
NQF_RE = re.compile(r"NQF\s*level:?\s*(\d)", re.I)
CREDITS_RE = re.compile(r"Credits:?\s*(\d+)", re.I)
PERIOD_RE = re.compile(r"\b(Semester|Year)\s+module\b", re.I)
QTYPE_RE = re.compile(
    r"^\s*-\s*(?P<types>(?:[A-Z][A-Za-z&'’\-\s]+?)(?:\s*,\s*[A-Z][A-Za-z&'’\-\s]+?)*)\s*·",
    re.M,
)


def log(message: str) -> None:
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    stamp = dt.datetime.now(tz=dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")
    line = f"[{stamp}] {message}"
    print(line)
    with (REPORTS_DIR / "harvest_log.txt").open("a", encoding="utf-8") as fh:
        fh.write(line + "\n")


def fetch_html(url: str, use_playwright: bool, wait_ms: int = 3500) -> str:
    """Return rendered HTML for a page, using a headless browser when available."""
    if use_playwright:
        from playwright.sync_api import sync_playwright

        with sync_playwright() as p:
            browser = p.chromium.launch()
            page = browser.new_page(user_agent="Mozilla/5.0 (compatible; unisa-research-bot/1.0)")
            page.goto(url, wait_until="networkidle", timeout=90_000)
            page.wait_for_timeout(wait_ms)
            html = page.content()
            browser.close()
            return html

    import requests

    resp = requests.get(url, timeout=45, headers={"User-Agent": "Mozilla/5.0 (compatible; unisa-research-bot/1.0)"})
    resp.raise_for_status()
    return resp.text


def html_to_text(html: str) -> str:
    from bs4 import BeautifulSoup

    soup = BeautifulSoup(html, "lxml")
    for tag in soup(["script", "style", "nav", "footer", "header"]):
        tag.decompose()
    main = soup.find("main") or soup.body or soup
    text = main.get_text("\n")
    return re.sub(r"\n{2,}", "\n", text)


def parse_modules(text: str) -> list[dict]:
    """Extract module blocks. Only blocks with a name and a code are kept."""
    found: list[dict] = []
    for match in MODULE_BLOCK_RE.finditer(text):
        name = " ".join(match.group("name").split())
        code = match.group("code").strip().upper()
        rest = match.group("rest")
        nqf = NQF_RE.search(rest)
        credits = CREDITS_RE.search(rest)
        period = PERIOD_RE.search(rest)
        qtype = QTYPE_RE.search(rest)
        found.append(
            {
                "code": code,
                "name": name,
                "qualification_type": qtype.group("types").strip() if qtype else "Unknown",
                "nqf": nqf.group(1) if nqf else "",
                "credits": credits.group(1) if credits else "",
                "period": period.group(1).capitalize() if period else "",
            }
        )
    # de-duplicate inside a page, keeping the first (richest) occurrence
    seen: dict[str, dict] = {}
    for row in found:
        seen.setdefault(row["code"], row)
    return list(seen.values())


def subject_slugs(use_playwright: bool) -> list[str]:
    """Return official subject-page slugs from the All subjects index."""
    html = fetch_html(ALL_SUBJECTS_URL, use_playwright)
    slugs = sorted(set(re.findall(r"/All-subjects/([A-Za-z0-9\-]+)", html)))
    if not slugs:
        raise SystemExit(
            "Could not read the subject index. Run with --subjects instead, or open the "
            "page in a browser and copy the slugs."
        )
    return slugs


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--subjects", nargs="*", help="subject slugs, e.g. ECONOMICS PSYCHOLOGY")
    parser.add_argument("--all-subjects", action="store_true", help="harvest every subject page")
    parser.add_argument("--delay", type=float, default=2.0)
    parser.add_argument("--no-playwright", action="store_true",
                        help="use plain HTTP requests (will only work if the page is server-rendered)")
    parser.add_argument("--out", default=str(STAGING_DIR / "harvested_auto.tsv"))
    args = parser.parse_args()

    use_playwright = not args.no_playwright
    if args.all_subjects:
        slugs = subject_slugs(use_playwright)
    elif args.subjects:
        slugs = [s.strip().upper().replace(" ", "-") for s in args.subjects]
    else:
        parser.error("pass --subjects or --all-subjects")

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    rows_out: list[list[str]] = []
    today = dt.date.today().isoformat()

    for idx, slug in enumerate(slugs, start=1):
        url = SUBJECT_URL.format(slug=slug)
        cache_file = CACHE_DIR / f"{slug}.html"
        try:
            if cache_file.exists() and cache_file.stat().st_size > 5000:
                html = cache_file.read_text(encoding="utf-8", errors="ignore")
            else:
                html = fetch_html(url, use_playwright)
                cache_file.write_text(html, encoding="utf-8")
            text = html_to_text(html)
            modules = parse_modules(text)
            if not modules:
                log(f"{slug}: no module blocks found (page layout may have changed) - {url}")
                continue
            subject = slug.replace("-", " ").title()
            for m in modules:
                rows_out.append([
                    m["code"], m["name"], subject, m["qualification_type"],
                    m["nqf"], m["credits"], m["period"], "HARVEST_AUTO", "current",
                ])
            log(f"{slug}: {len(modules)} modules")
        except Exception as exc:  # noqa: BLE001 - keep harvesting the rest
            log(f"{slug}: FAILED {type(exc).__name__}: {exc}")
        time.sleep(args.delay)

    if rows_out:
        out_path = Path(args.out)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        with out_path.open("w", encoding="utf-8") as fh:
            for row in rows_out:
                fh.write("\t".join(row) + "\n")
        log(f"wrote {len(rows_out)} module records to {out_path}")
        log("register a source row with key HARVEST_AUTO in research_sources/source_registry.csv, "
            "then run build_database.py --stats")
    else:
        log("no records written - see failures above")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

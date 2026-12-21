#!/usr/bin/env python3
"""Resumable, non-destructive extraction of official UNISA undergraduate curriculum links."""
from __future__ import annotations
import argparse, csv, json, re, time
from pathlib import Path
from urllib.parse import unquote, urljoin
import requests
from bs4 import BeautifulSoup

COLLEGE_URLS = {
    "College of Accounting Sciences": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=ACCOUNTING%20SCIENCES",
    "College of Agriculture and Environmental Sciences": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=AGRICULTURE%20AND%20ENVIRONMENTAL%20SCIENCES",
    "College of Economic and Management Sciences": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=ECONOMIC%20AND%20MANAGEMENT%20SCIENCES",
    "College of Education": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=EDUCATION",
    "College of Human Sciences": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=HUMAN%20SCIENCES",
    "College of Law": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=LAW",
    "College of Science, Engineering and Technology": "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=SCIENCE%2C%20ENGINEERING%20AND%20TECHNOLOGY",
}
CODE_RE = re.compile(r"(?<![A-Z0-9])([A-Z]{2,7}\d{4})(?!\d)", re.I)
QUAL_RE = re.compile(r"(?<!\d)(\d{5})(?:\s*[–—-]\s*([A-Z0-9]{2,5}))?")
HEADERS = {"User-Agent": "Scholentra-UNISA-Catalogue-Audit/1.0 (curriculum link verification)"}

def read_csv(path):
    with path.open(newline="", encoding="utf-8-sig") as f:
        return list(csv.DictReader(f))

def write_csv(path, rows, fields):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=fields, extrasaction="ignore")
        w.writeheader()
        w.writerows(rows)

def key(row):
    return f"{row.get('qualification_code','').strip()}|{row.get('stream_code','').strip().upper()}"

def discover_listing_links(session):
    found = {}
    listing_errors = []
    for college, url in COLLEGE_URLS.items():
        try:
            r = session.get(url, timeout=35)
            r.raise_for_status()
            soup = BeautifulSoup(r.text, "html.parser")
            for a in soup.find_all("a", href=True):
                href = urljoin(r.url, a["href"])
                decoded = unquote(href)
                text = " ".join(a.get_text(" ", strip=True).split())
                context = " ".join([text, unquote(a.parent.get_text(" ", strip=True)) if a.parent else ""])
                matches = list(QUAL_RE.finditer(context + " " + decoded))
                if not matches:
                    continue
                for m in matches:
                    code, stream = m.group(1), (m.group(2) or "").upper()
                    if "myunisa" in decoded.lower() or "find-your-qualification" in decoded.lower() or "all-qualifications" in decoded.lower():
                        k = f"{code}|{stream}"
                        found.setdefault(k, {"url": href, "college": college, "listing_url": r.url, "anchor_text": text})
            time.sleep(0.25)
        except Exception as e:
            listing_errors.append({"college": college, "url": url, "error": str(e)[:300]})
    return found, listing_errors

def extract_module_links(html, page_url):
    soup = BeautifulSoup(html, "html.parser")
    out = {}
    for a in soup.find_all("a", href=True):
        href = urljoin(page_url, a["href"])
        decoded = unquote(href)
        low = decoded.lower()
        if "unisa.ac.za" not in low or not any(x in low for x in ("all-modules", "all-modules", "subjects-%26-modules", "subjects-and-modules")):
            continue
        label = " ".join(a.get_text(" ", strip=True).split())
        candidates = CODE_RE.findall(label + " " + decoded)
        for code in candidates:
            out[code.upper()] = {"module_code": code.upper(), "module_link_text": label, "module_url": href}
    return [out[k] for k in sorted(out)]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--audit-dir", required=True)
    ap.add_argument("--batch-size", type=int, default=25)
    args = ap.parse_args()
    audit = Path(args.audit_dir)
    coverage_path = audit / "curriculum_page_coverage_2027.csv"
    state_path = audit / "automation_progress_2027.json"
    evidence_path = audit / "automated_curriculum_page_results_2027.csv"
    modules_path = audit / "automated_curriculum_module_evidence_2027.csv"
    coverage = read_csv(coverage_path)
    state = json.loads(state_path.read_text()) if state_path.exists() else {"version":1,"attempts":{},"processed":{},"last_batch":None}
    session = requests.Session()
    session.headers.update(HEADERS)
    listing_links, listing_errors = discover_listing_links(session)
    results = state.setdefault("processed", {})
    attempts = state.setdefault("attempts", {})
    module_rows = []
    if modules_path.exists():
        module_rows = read_csv(modules_path)
    module_seen = {(x.get("qualification_code"),x.get("stream_code"),x.get("module_code")) for x in module_rows}
    eligible = [r for r in coverage if key(r) not in results and int(attempts.get(key(r),0)) < 3]
    batch = eligible[:max(1,args.batch_size)]
    for row in batch:
        k = key(row)
        attempts[k] = int(attempts.get(k,0)) + 1
        url = (row.get("official_curriculum_url") or "").strip()
        discovered = listing_links.get(k)
        if not url and discovered:
            url = discovered["url"]
        if not url:
            results[k] = {"status":"NO_DETAIL_LINK_FOUND_IN_COLLEGE_LISTING","url":"","module_count":0,"attempts":attempts[k]}
            continue
        try:
            r = session.get(url, timeout=40)
            if r.status_code >= 500 or r.status_code in (408,429):
                raise RuntimeError(f"Temporary HTTP {r.status_code}")
            r.raise_for_status()
            links = extract_module_links(r.text, r.url)
            status = "EXACT_OFFICIAL_MODULE_LINKS_EXTRACTED" if links else "PAGE_FETCHED_NO_EXACT_MODULE_LINKS_REVIEW_REQUIRED"
            results[k] = {"status":status,"url":r.url,"module_count":len(links),"attempts":attempts[k],"http_status":r.status_code}
            for item in links:
                mk=(row.get("qualification_code",""),row.get("stream_code",""),item["module_code"])
                if mk not in module_seen:
                    module_rows.append({"qualification_code":row.get("qualification_code",""),"stream_code":row.get("stream_code",""),"qualification_name":row.get("qualification_name",""),"college":row.get("college",""),"module_code":item["module_code"],"module_link_text":item["module_link_text"],"module_url":item["module_url"],"curriculum_url":r.url,"evidence_type":"exact_official_module_link_pending_human_review"})
                    module_seen.add(mk)
            time.sleep(0.3)
        except Exception as e:
            if attempts[k] >= 3:
                results[k] = {"status":"FETCH_FAILED_AFTER_3_ATTEMPTS","url":url,"module_count":0,"attempts":attempts[k],"error":str(e)[:300]}
            else:
                state.setdefault("retry_errors",{})[k] = str(e)[:300]
    # Keep any temporarily failed rows eligible for the next self-dispatched run.
    remaining = [r for r in coverage if key(r) not in results and int(attempts.get(key(r),0)) < 3]
    exhausted_failures = [r for r in coverage if key(r) not in results and int(attempts.get(key(r),0)) >= 3]
    for row in exhausted_failures:
        k=key(row); results[k]={"status":"FETCH_FAILED_AFTER_3_ATTEMPTS","url":row.get("official_curriculum_url",""),"module_count":0,"attempts":3}
    result_rows=[]
    for row in coverage:
        k=key(row); item=results.get(k)
        if item:
            result_rows.append({"qualification_code":row.get("qualification_code",""),"stream_code":row.get("stream_code",""),"qualification_name":row.get("qualification_name",""),"college":row.get("college",""),"status":item.get("status",""),"module_count":item.get("module_count",0),"curriculum_url":item.get("url",""),"attempts":item.get("attempts",0),"http_status":item.get("http_status",""),"error":item.get("error","")})
    write_csv(evidence_path,result_rows,["qualification_code","stream_code","qualification_name","college","status","module_count","curriculum_url","attempts","http_status","error"])
    write_csv(modules_path,module_rows,["qualification_code","stream_code","qualification_name","college","module_code","module_link_text","module_url","curriculum_url","evidence_type"])
    state["last_batch"]={"processed_this_run":len(batch),"total_catalogue_entries":len(coverage),"completed_or_terminal":len(results),"remaining_retryable":len(remaining),"module_evidence_rows":len(module_rows),"listing_errors":listing_errors}
    state["status"]="processing" if remaining else "batch_queue_exhausted_needs_review"
    state["listing_errors"]=listing_errors
    state_path.write_text(json.dumps(state,ensure_ascii=False,indent=2),encoding="utf-8")
    (audit/"AUTOMATED_AUDIT_PROGRESS_2027.md").write_text(
        "# Automated UNISA curriculum-page audit — progress\n\n"
        f"- Catalogue entries: {len(coverage)}\n- Processed or terminal entries: {len(results)}\n"
        f"- Retryable entries remaining: {len(remaining)}\n- Exact official module-link evidence rows captured: {len(module_rows)}\n"
        f"- Last batch: {len(batch)} entries\n- Status: {state['status']}\n\n"
        "This automated pass discovers official qualification detail pages from the seven college listings and captures links to official module pages. It does not approve qualification lifecycle status or module-to-qualification assignments. All extracted relationships are evidence candidates requiring review. No production data, website, Supabase, Drive files or documents are changed.\n",
        encoding="utf-8")
    output= audit.parent / "workflow-output.txt"
    output.write_text(f"has_more={'true' if remaining else 'false'}\nprocessed={len(results)}\ntotal={len(coverage)}\n",encoding="utf-8")
    print(json.dumps(state["last_batch"],ensure_ascii=False))
if __name__ == "__main__":
    main()

# Workflow activation checkpoint: runner is intentionally isolated from production data.

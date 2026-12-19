#!/usr/bin/env python3
"""Evidence-based academic PDF naming v3. Uncertain files are held for review. No deletes, uploads or overwrites."""
import json, os, re, subprocess, tempfile, hashlib
from datetime import datetime, timezone
from urllib.parse import urlencode, unquote
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from pypdf import PdfReader

BASE=os.environ["SUPABASE_URL"].rstrip("/")
KEY=os.environ["SUPABASE_SERVICE_ROLE_KEY"]
BATCH=max(1,min(int(os.getenv("BATCH_SIZE","10")),50))
VERSION=4
DRY_RUN=os.getenv("DRY_RUN","false").lower() in ("1","true","yes")
TARGET_IDS=[x.strip() for x in os.getenv("TARGET_DOCUMENT_IDS","").split(",") if x.strip()]
H={"apikey":KEY,"Authorization":f"Bearer {KEY}","Content-Type":"application/json"}
CODE_RE=re.compile(r"\b[A-Z]{3,4}\s?\d{4}\b",re.I)
YEAR_RE=re.compile(r"(?<!\d)(?:19|20)\d{2}\b")
TYPE_RULES=[
 ("Memorandum",r"\b(memorand(?:um|a)|memo|suggested solutions|marking guideline|model answers?)\b"),
 ("Assignment",r"\b(assignment|assessment)\s*(?:\d+|[123])?\b"),
 ("Tutorial Letter",r"\btutorial\s*letter\b"),
 ("Previous Question Paper",r"\b(previous\s+(?:examination\s+)?question\s+paper|question\s+paper|examination\s+paper|exam\s+paper)\b"),
 ("Study Guide",r"\b(study\s+guide|learning\s+guide)\b"),
 ("Textbook",r"\b(textbook|prescribed\s+(?:book|text))\b"),
 ("Lecture Notes",r"\b(lecture\s+notes?|class\s+notes?)\b"),
 ("Practical",r"\b(practical\s+(?:guide|manual|assignment)|laboratory\s+manual)\b"),
 ("Work Integrated Learning",r"\b(work\s+integrated\s+learning|WIL\s+portfolio)\b"),
]
BAD_LINE=re.compile(r"(university of south africa|unisa|student number|student name|date of submission|answer all|answer the following|read the following|instructions?|question\s+\d|total\s+\d+\s+marks|marks\s*:\s*\d|page\s+\d+)",re.I)
def api(path,method="GET",payload=None,extra=None):
    data=json.dumps(payload).encode() if payload is not None else None
    headers=dict(H); headers.update(extra or {})
    req=Request(BASE+"/rest/v1/"+path,data=data,headers=headers,method=method)
    try:
        with urlopen(req,timeout=120) as r: return r.read()
    except HTTPError as e: raise RuntimeError(f"Supabase HTTP {e.code}: {e.read().decode('utf-8','replace')[:500]}")
def rows(table,params):
    return json.loads(api(table+"?"+urlencode(params,safe="(),.*")))
def record_job(row,status,**kw):
    payload={"storage_document_id":row["id"],"original_file_name":row.get("_original_name",row["file_name"]),
      "original_relative_path":row.get("_original_relative",row["relative_path"]),
      "original_remote_path":row.get("_original_remote",row["remote_path"]),
      "status":status,"naming_version":VERSION,"updated_at":datetime.now(timezone.utc).isoformat(),**kw}
    api("mega_pdf_rename_jobs?on_conflict=storage_document_id","POST",payload,
        {"Prefer":"resolution=merge-duplicates,return=minimal"})
def safe_text(value):
    """Remove PostgreSQL-incompatible NULs and unsafe control characters."""
    if value is None: return ""
    value=str(value).replace("\x00", "")
    return "".join(ch for ch in value if ch in "\n\r\t" or ord(ch) >= 32)

def clean(s):
    s=re.sub(r'[\/:*?"<>|\r\n]+'," ",s)
    s=re.sub(r"\s+"," ",s).strip(" .-_")
    return s[:115].strip()
def title_candidate(text):
    lines=[clean(x) for x in text.splitlines()]
    reject=re.compile(r"\b(is|are|was|were|answer|explain|discuss|describe|calculate|identify|complete|undertake|undertaken|must|should|will|may|submit|provide|write|read)\b",re.I)
    for line in lines[:12]:
        if not (8<=len(line)<=85) or len(line.split())<2 or len(line.split())>9: continue
        if BAD_LINE.search(line) or CODE_RE.search(line) or reject.search(line) or re.search(r"\bedition\b|\bed\.?$",line,re.I): continue
        if re.search(r"[?=<>]|^\d+[\).]|\[[0-9]+\]",line): continue
        words=re.findall(r"[A-Za-z]{3,}",line)
        if len(words)<2 or line.count(".")>0: continue
        if line.lower() in {"contents","table of contents","references","bibliography","introduction","study guide","tutorial letter","assignment","memorandum","learning outcomes","module outcomes"}: continue
        return line
    return ""

def metadata_sources(text, original_name=""):
    # Prefer first-page text, but retain explicit metadata already present in the source filename.
    return (text or "") + "\n" + (original_name or "")

def extract_year(source):
    years=YEAR_RE.findall(source)
    return years[0] if years else ""

def extract_assignment_year(text, original_name=""):
    # Prefer the year explicitly attached to the assignment in its source filename.
    filename=unquote(re.sub(r"[_-]+"," ",original_name or ""))
    match=YEAR_RE.search(filename)
    if match:
        return match.group(0)
    lines=(text or "").splitlines()
    for i,line in enumerate(lines):
        if re.search(r"\\bassignment\\b",line,re.I):
            nearby="\\n".join(lines[max(0,i-1):min(len(lines),i+3)])
            match=YEAR_RE.search(nearby)
            if match:
                return match.group(0)
    years=set(YEAR_RE.findall(text or ""))
    return next(iter(years)) if len(years)==1 else ""

def extract_period(source, exam=False):
    if exam:
        session=re.search(r"\b(oct(?:ober)?|nov(?:ember)?|jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|dec(?:ember)?)\s*[/&-]\s*(oct(?:ober)?|nov(?:ember)?|jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|dec(?:ember)?)\b",source,re.I)
        if session:
            names={"oct":"October","nov":"November","jan":"January","feb":"February","mar":"March","apr":"April","may":"May","jun":"June","jul":"July","aug":"August","sep":"September","dec":"December"}
            return " ".join(names.get(x[:3].lower(),x.title()) for x in session.groups())
        month=re.search(r"\b(january|february|march|april|may|june|july|august|september|october|november|december)\b",source,re.I)
        if month: return month.group(1).title()
    m=re.search(r"\b(?:semester|sem)\s*[-_ ]?0?([12])\b",source,re.I)
    if not m:
        m=re.search(r"\bS\s*[-_]?0?([12])\b",source,re.I)
    if not m:
        m=re.search(r"\b(first|second)\s+semester\b",source,re.I)
        if m: return "Semester 1" if m.group(1).lower()=="first" else "Semester 2"
    if not m:
        m=re.search(r"\bperiod\s*[-_ ]?([12])\b",source,re.I)
        if m: return "Period "+m.group(1)
    return "Semester "+m.group(1) if m else ""

def extract_exam_session(source):
    # Recognise full, abbreviated and concatenated UNISA month pairs (MayJune2023).
    month_names = {
        'jan':'January', 'january':'January', 'feb':'February', 'february':'February',
        'mar':'March', 'march':'March', 'apr':'April', 'april':'April',
        'may':'May', 'jun':'June', 'june':'June', 'jul':'July', 'july':'July',
        'aug':'August', 'august':'August', 'sep':'September', 'sept':'September',
        'september':'September', 'oct':'October', 'october':'October',
        'nov':'November', 'november':'November', 'dec':'December', 'december':'December'
    }
    names='|'.join(sorted(month_names, key=len, reverse=True))
    pair=re.search(r'(?<![A-Za-z])(' + names + r')(?:\s*[/&-]?\s*)(' + names + r')(?![A-Za-z])', source or '', re.I)
    if pair:
        return month_names[pair.group(1).lower()] + '-' + month_names[pair.group(2).lower()]
    single=re.search(r'(?<![A-Za-z])(' + names + r')(?![A-Za-z])', source or '', re.I)
    if single:
        month=month_names[single.group(1).lower()]
        paired={'January':'January-February','February':'January-February',
                'May':'May-June','June':'May-June',
                'October':'October-November','November':'October-November'}
        return paired.get(month,month)
    return ''

def textbook_title_and_edition(text, original_name=""):
    lines=[clean(x) for x in (text or "").splitlines()]
    edition_source=(text or "")+"\n"+unquote((original_name or "").replace("_"," ").replace("-"," "))
    pattern=r"\b(first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|1st|2nd|3rd|[4-9]th|\d{1,2}(?:st|nd|rd|th)?)\s+edition\b|\bedition\s*(\d{1,2})\b|\b(\d{1,2})(?:st|nd|rd|th)?\s+ed\.?\b"
    matches=list(re.finditer(pattern,edition_source,re.I))
    # Prefer explicit print/reprint edition metadata over an older first-edition line.
    em=max(matches,key=lambda m:(bool(re.search(r"\b(?:print|printed|reprint|revised|updated)\b",edition_source[max(0,m.start()-40):m.start()],re.I)),m.start())) if matches else None
    edition=""
    if em:
        raw=next((x for x in em.groups() if x), "")
        word_numbers={"first":1,"second":2,"third":3,"fourth":4,"fifth":5,"sixth":6,"seventh":7,"eighth":8,"ninth":9,"tenth":10}
        if raw.lower() in word_numbers:
            n=word_numbers[raw.lower()]
            suffix="th" if 10<=n%100<=20 else {1:"st",2:"nd",3:"rd"}.get(n%10,"th")
            edition=f"{n}{suffix} Edition"
        elif raw.isdigit():
            n=int(raw)
            suffix="th" if 10<=n%100<=20 else {1:"st",2:"nd",3:"rd"}.get(n%10,"th")
            edition=f"{n}{suffix} Edition"
        else:
            edition=raw.lower()+" Edition"
        before=edition_source[:em.start()].splitlines()
        for candidate in reversed(before[-22:]):
            candidate=clean(candidate)
            words=re.findall(r"[A-Za-z]{3,}",candidate)
            if not (8<=len(candidate)<=100 and 2<=len(words)<=12): continue
            if BAD_LINE.search(candidate) or CODE_RE.search(candidate): continue
            if re.search(r"\b(editor|editors|author|isbn|copyright|publisher|edition|chapter|contents|preface)\b",candidate,re.I): continue
            if re.search(r"\b(is|are|was|were|should|must|will|may|can|explain|describe|discuss)\b",candidate,re.I): continue
            title=candidate
            break
        else:
            title=title_candidate(text)
    else:
        title=title_candidate(text)
    if title:
        title=re.sub(r"\b(?:1st|2nd|3rd|[4-9]th|\d{1,2}(?:st|nd|rd|th)?)\s+edition\b","",title,flags=re.I).strip()
    return title,edition

def classify(text,module,original_name=""):
    text=safe_text(text)
    original_name=safe_text(original_name)
    flat=re.sub(r"\s+"," ",text or "").strip()
    if len(flat)<20:
        original_flat=unquote(re.sub(r"[_-]+"," ",original_name or ""))
        if re.search(r"\b(assignment|portfolio\s+task)\b",original_flat,re.I):
            return None,0.0,"Assignments and portfolio tasks are excluded."
        return None,0.0,"Insufficient readable text; held for review."
    original_flat=unquote(re.sub(r"[_-]+"," ",original_name or ""))
    source=(text or "")+"\n"+original_flat
    code=module.upper().replace(" ","")
    found=next((x.replace(" ","").upper() for x in CODE_RE.findall(source)),None)
    if found and found.startswith(module[:3].upper()):
        code=found

    heading="\n".join((text or "").splitlines()[:30])
    original_heading=original_flat
    # Assignment cover pages may also say "Tutorial Letter 101". An explicit
    # assignment heading takes priority so it cannot be mislabeled as a TL.
    assignment_match=re.search(r"\b(?:problems|solutions|questions)?\s*:?\s*assignment\s*0?(\d{1,2})\b|\bassignment\s*0?(\d{1,2})\b",heading,re.I)
    if not assignment_match:
        assignment_match=re.search(r"\bassignment\s*0?(\d{1,2})\b",original_heading,re.I)
    if assignment_match:
        number=next((x for x in assignment_match.groups() if x),None)
        year=extract_assignment_year(text,original_name)
        is_solution=bool(re.search(r"\b(solutions?|memorand(?:um|a)|memo)\b",heading,re.I))
        suffix=f" Assignment {int(number):02d}"
        if is_solution: suffix += " Memorandum"
        if year: suffix += " "+year
        return clean(code+suffix)+".pdf",0.96,""
    # Positive cover-page evidence is required for every automatic category.
    if re.search(r"\b(study\s+guide|learning\s+guide)\b",heading,re.I) or re.search(r"\b(study\s+guide|learning\s+guide)\b",original_heading,re.I):
        return clean(code+" Study Guide")+".pdf",0.99,""
    if re.search(r"\btutorial\s*letter\b",heading,re.I) or re.search(r"\btutorial\s*letter\b",original_heading,re.I):
        m=re.search(r"\btutorial\s*letter\s*(?:number\s*)?([0-9]{2,3})\b",source,re.I)
        if not m:
            return None,0.0,"Tutorial letter number unavailable; held for review."
        return clean(code+" Tutorial Letter "+m.group(1))+".pdf",0.99,""
    if re.search(r"\b(textbook|prescribed\s+(?:book|text))\b",heading,re.I) or re.search(r"\b(textbook|prescribed\s+(?:book|text))\b",original_heading,re.I):
        title,edition=textbook_title_and_edition(text,original_name)
        if not title:
            return None,0.0,"Textbook title unavailable; held for review."
        if not edition:
            return None,0.0,"Textbook edition unavailable; held for review."
        return clean(title+" "+edition)+".pdf",0.96,""
    # A filename saying MEMO is not sufficient when the PDF is clearly a
    # revision-class advert or coaching handout rather than an answer memorandum.
    revision_advert=bool(re.search(r"\b(final\s+)?revision\s+class\b|\bregistration\s+contact\b|\bzoom\b|\bfee\s*:",heading,re.I))
    memo_terms=r"\b(memorand(?:um|a)s?|memos?|suggested\s+solutions|marking\s+guidelines?|model\s+answers?)\b"
    is_memo=not revision_advert and bool(re.search(memo_terms,heading,re.I) or re.search(memo_terms,original_heading,re.I))
    # Some exam filenames separate "Exam" and "Paper" with month/year tokens.
    filename_exam=("exam" in original_heading.lower() and "paper" in original_heading.lower())
    is_exam=bool(
        re.search(r"\b(previous\s+(?:examination\s+)?question\s+paper|question\s+paper|examination\s+paper|exam\s+paper|university\s+examinations?)\b",heading,re.I)
        or re.search(r"\b(previous\s+(?:examination\s+)?question\s+paper|question\s+paper|examination\s+paper|exam\s+paper)\b",original_heading,re.I)
        or filename_exam
        or re.search(r"\b[A-Z]{3,4}\s?\d{4}\s+.{0,70}\bexamination\b",source,re.I))
    # Examination memorandums follow the same session/year convention as papers.
    if is_memo:
        session=extract_exam_session(source); year=extract_year(source)
        if not session or not year:
            return None,0.0,"Memorandum requires a verifiable examination session and year."
        return clean(code+" "+session+" "+year+" Memorandum")+".pdf",0.99,""
    if is_exam:
        session=extract_exam_session(source)
        year=extract_year(source)
        if not session or not year:
            missing=[]
            if not session: missing.append("exam session/month")
            if not year: missing.append("year")
            return None,0.0,"Could not verify "+" and ".join(missing)+"; held for review."
        return clean(code+" "+session+" "+year+" Examination")+".pdf",0.99,""
    # Never invent a generic filename. Unidentified PDFs are held for human review.
    return None,0.0,"Document type or required title/session could not be verified; held for review."

def run(cmd, timeout=180):
    try:
        p=subprocess.run(cmd,text=True,capture_output=True,timeout=timeout)
    except subprocess.TimeoutExpired as e:
        label=" ".join(cmd[:2])
        raise TimeoutError(f"Command timed out after {timeout}s: {label}") from e
    if p.returncode: raise RuntimeError((p.stderr or p.stdout)[-1200:])
def main():
    docs=[]; offset=0
    while len(docs)<BATCH:
        query={"select":"id,sha256,file_name,relative_path,file_size_bytes,remote_path,upload_status",
          "upload_status":"eq.stored","file_name":"ilike.*.pdf","order":"created_at.asc,id.asc","limit":"500","offset":str(offset)}
        if TARGET_IDS:
            query["id"]="in.("+",".join(TARGET_IDS)+")"
            query["limit"]=str(len(TARGET_IDS))
            query.pop("offset",None)
        page=rows("telegram_document_storage",query)
        if not page: break
        ids="("+",".join(x["id"] for x in page)+")"
        ledger=rows("mega_pdf_rename_jobs",{"select":"storage_document_id,status,naming_version,original_file_name,original_relative_path,original_remote_path",
          "storage_document_id":"in."+ids})
        byid={x["storage_document_id"]:x for x in ledger}
        for row in page:
            job=byid.get(row["id"])
            if not job or int(job.get("naming_version") or 0)<VERSION:
                if job:
                    row["_original_name"]=job.get("original_file_name") or row["file_name"]
                    row["_original_relative"]=job.get("original_relative_path") or row["relative_path"]
                    row["_original_remote"]=job.get("original_remote_path") or row["remote_path"]
                docs.append(row)
                if len(docs)>=BATCH: break
        offset+=len(page)
        if len(page)<500: break
    if not docs:
        print(json.dumps({"message":"No PDFs remain for naming version 4.","processed":0})); return
    stats={"checked":0,"renamed":0,"unchanged":0,"needs_review":0,"failed":0}
    for index,row in enumerate(docs, start=1):
        stats["checked"]+=1
        print(json.dumps({"progress":index,"batch":len(docs),"id":row["id"],"file":row["file_name"],"stage":"starting"},ensure_ascii=False),flush=True)
        oldpath=row["remote_path"]; oldname=row["file_name"]
        try:
            if not oldpath.startswith(("mega:","mega2:","mega3:","mega4:","mega5:")):
                record_job(row,"needs_review",error_message="Unrecognised MEGA remote prefix."); stats["needs_review"]+=1; continue
            with tempfile.TemporaryDirectory() as td:
                local=os.path.join(td,"source.pdf")
                # Bound each MEGA download so one stalled transfer cannot block the whole batch.
                run(["node",".github/scripts/mega_pdf_file.mjs","download",oldpath,local],timeout=180)
                with open(local,"rb") as f:
                    if f.read(5)!=b"%PDF-": raise ValueError("Invalid PDF signature.")
                print(json.dumps({"progress":index,"batch":len(docs),"id":row["id"],"stage":"download_complete"},ensure_ascii=False),flush=True)
                reader=PdfReader(local,strict=False)
                if reader.is_encrypted:
                    if not reader.decrypt(""): raise ValueError("Encrypted PDF.")
                # Use the cover plus up to four following pages. The cover normally
                # carries the exam session; nearby pages can supply a missing year/session.
                extracted=[]; methods=set()
                for page_no,page in enumerate(reader.pages[:5],start=1):
                    page_text=page.extract_text() or ""
                    if len(page_text.strip())<35:
                        prefix=os.path.join(td,f"page-{page_no}")
                        run(["pdftoppm","-f",str(page_no),"-l",str(page_no),"-r","180","-singlefile","-png",local,prefix])
                        ocr=subprocess.run(["tesseract",prefix+".png","stdout","--psm","6"],text=True,capture_output=True)
                        if ocr.returncode==0 and len(ocr.stdout.strip())>len(page_text.strip()):
                            page_text=ocr.stdout
                            methods.add("ocr")
                    page_text=safe_text(page_text)
                    if page_text.strip():
                        extracted.append(f"\n[PAGE {page_no}]\n"+page_text)
                        if "ocr" not in methods: methods.add("text")
                text=safe_text("\n".join(extracted))
                method="+".join(sorted(methods)) if methods else "none"
                module=row["relative_path"].split("/")[0]
                target,confidence,reason=classify(text,module,row.get("_original_name",oldname))
                # Safety gate: no live rename below 0.90 confidence.
                if confidence < 0.90:
                    target=None
                    if not reason: reason="Confidence below the 0.90 automatic-rename threshold."
                if not target:
                    if DRY_RUN:
                        print(json.dumps({"id":row["id"],"module":module,"current_name":oldname,"original_name":row.get("_original_name",oldname),"proposed_name":None,"status":"needs_review","reason":reason,"extraction_method":method,"first_page_text":text[:2500]},ensure_ascii=False))
                    else:
                        record_job(row,"needs_review",extracted_first_page_text=safe_text(text[:6000]),extraction_method=method,confidence=confidence,error_message=safe_text(reason))
                    stats["needs_review"]+=1; continue
                if DRY_RUN:
                    print(json.dumps({"id":row["id"],"module":module,"current_name":oldname,"original_name":row.get("_original_name",oldname),"proposed_name":target,"status":"unchanged" if target==oldname else "would_rename","confidence":confidence,"extraction_method":method,"first_page_text":text[:2500]},ensure_ascii=False))
                    key="unchanged" if target==oldname else "would_rename"
                    stats[key]=stats.get(key,0)+1
                    continue
                if target==oldname:
                    record_job(row,"unchanged",proposed_file_name=target,extracted_first_page_text=safe_text(text[:6000]),extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
                    stats["unchanged"]+=1; continue
                parent=oldpath.rsplit("/",1)[0]; newpath=parent+"/"+target
                conflicts=rows("telegram_document_storage",{"select":"id","remote_path":"eq."+newpath,"limit":"1"})
                if conflicts:
                    suffix=(row.get("sha256") or hashlib.sha256(row["id"].encode()).hexdigest())[:8]
                    target=clean(os.path.splitext(target)[0])+" "+suffix+".pdf"; newpath=parent+"/"+target
                    if rows("telegram_document_storage",{"select":"id","remote_path":"eq."+newpath,"limit":"1"}):
                        raise ValueError("Filename collision; no change made.")
                run(["node",".github/scripts/mega_pdf_file.mjs","rename",oldpath,target])
                try:
                    api("telegram_document_storage?id=eq."+row["id"],"PATCH",
                      {"file_name":target,"relative_path":row["relative_path"].rsplit("/",1)[0]+"/"+target,
                       "remote_path":newpath,"updated_at":datetime.now(timezone.utc).isoformat()},
                      {"Prefer":"return=minimal"})
                except Exception:
                    run(["node",".github/scripts/mega_pdf_file.mjs","rename",newpath,oldname]); raise
                record_job(row,"renamed",proposed_file_name=target,extracted_first_page_text=safe_text(text[:6000]),
                  extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
                stats["renamed"]+=1
        except Exception as e:
            if not DRY_RUN:
                try: record_job(row,"failed",error_message=str(e)[:700])
                except Exception: pass
            stats["failed"]+=1; print(json.dumps({"id":row["id"],"status":"failed","error":str(e)[:500]}))
    print(json.dumps({"dry_run":DRY_RUN,"stats":stats}))
if __name__=="__main__": main()

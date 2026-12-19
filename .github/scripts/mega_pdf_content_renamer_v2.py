#!/usr/bin/env python3
"""Versioned, conservative academic PDF naming. No deletes, uploads or overwrites."""
import json, os, re, subprocess, tempfile, hashlib
from datetime import datetime, timezone
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from pypdf import PdfReader

BASE=os.environ["SUPABASE_URL"].rstrip("/")
KEY=os.environ["SUPABASE_SERVICE_ROLE_KEY"]
BATCH=max(1,min(int(os.getenv("BATCH_SIZE","10")),50))
VERSION=2
DRY_RUN=os.getenv("DRY_RUN","false").lower() in ("1","true","yes")
TARGET_IDS=[x.strip() for x in os.getenv("TARGET_DOCUMENT_IDS","").split(",") if x.strip()]
H={"apikey":KEY,"Authorization":f"Bearer {KEY}","Content-Type":"application/json"}
CODE_RE=re.compile(r"\b[A-Z]{3,4}\s?\d{4}\b",re.I)
YEAR_RE=re.compile(r"\b(?:19|20)\d{2}\b")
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
def clean(s):
    s=re.sub(r'[\\/:*?"<>|\r\n]+'," ",s)
    s=re.sub(r"\s+"," ",s).strip(" .-_")
    return s[:115].strip()
def title_candidate(text):
    lines=[clean(x) for x in text.splitlines()]
    for i,line in enumerate(lines[:24]):
        if not (8<=len(line)<=95) or len(line.split())<2 or len(line.split())>11: continue
        if BAD_LINE.search(line) or CODE_RE.search(line): continue
        if line.lower() in {"contents","table of contents","references","bibliography","introduction","study guide","tutorial letter","assignment","memorandum","learning outcomes","module outcomes"}: continue
        if re.search(r"[?=<>]{1,}|^\d+[\).]",line): continue
        words=re.findall(r"[A-Za-z]{3,}",line)
        if len(words)<2: continue
        if sum(w.lower() in {"the","and","for","with","from","this","that","unisa","university","module","student","assignment","tutorial","letter","study","guide"} for w in words)/len(words)>.35: continue
        # A plausible title is a short heading, not a sentence or a question.
        if line.count(".")>1 or len(line.split())>10: continue
        if len(re.findall(r"\b(is|are|was|were|answer|explain|discuss|describe|calculate|identify|complete)\b",line,re.I))>0: continue
        return line
    return ""
def classify(text,module):
    flat=re.sub(r"\s+"," ",text).strip()
    if len(flat)<35: return None,0.0,"First page contains too little readable text."
    code=module.upper().replace(" ","")
    found=next((x.replace(" ","").upper() for x in CODE_RE.findall(flat)),None)
    if found and found.startswith(module[:3].upper()): code=found
    dtype=""
    for name,pat in TYPE_RULES:
        if re.search(pat,flat,re.I): dtype=name; break
    if not dtype: return None,0.0,"Document type could not be identified confidently."
    year=next(iter(YEAR_RE.findall(flat)), "")
    # Capture meaningful document identifiers rather than arbitrary prose.
    details=[]
    if dtype=="Tutorial Letter":
        m=re.search(r"tutorial\s*letter\s*(?:number\s*)?([0-9]{2,3})",flat,re.I)
        if m: details.append(m.group(1))
    elif dtype in ("Assignment","Memorandum"):
        m=re.search(r"\b(?:assignment|assessment)\s*(?:number\s*)?([1-9])\b",flat,re.I)
        if m: details.append(m.group(1) if dtype=="Assignment" else "Assignment "+m.group(1))
        elif dtype=="Memorandum": details=[]
    elif dtype=="Previous Question Paper":
        m=re.search(r"\b(january|february|may|june|october|november|semester\s*[12]|first\s+semester|second\s+semester)\b",flat,re.I)
        if m: details.append(m.group(1).title())
    # Do not force a title. Only add one when a standalone heading is clear.
    title=""
    if dtype in ("Study Guide","Textbook","Lecture Notes","Practical","Work Integrated Learning"):
        title=title_candidate(text)
        if title and title.lower() in {dtype.lower(),"study material","module guide","learning material"}: title=""
    parts=[code]
    if dtype=="Memorandum":
        parts.extend(details)
        parts.append("Memorandum")
    else:
        parts.append(dtype)
        parts.extend(details)
    if year and year not in " ".join(parts): parts.append(year)
    base=" ".join(parts)
    target=clean(base+("_"+title if title and title.lower() not in base.lower() else ""))+".pdf"
    confidence=.93 if code and dtype else .0
    return target,confidence,""
def run(cmd):
    p=subprocess.run(cmd,text=True,capture_output=True)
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
        print(json.dumps({"message":"No PDFs remain for naming version 2.","processed":0})); return
    stats={"checked":0,"renamed":0,"unchanged":0,"needs_review":0,"failed":0}
    for row in docs:
        stats["checked"]+=1
        oldpath=row["remote_path"]; oldname=row["file_name"]
        try:
            if not oldpath.startswith(("mega:","mega2:","mega3:","mega4:","mega5:")):
                record_job(row,"needs_review",error_message="Unrecognised MEGA remote prefix."); stats["needs_review"]+=1; continue
            with tempfile.TemporaryDirectory() as td:
                local=os.path.join(td,"source.pdf")
                run(["node",".github/scripts/mega_pdf_file.mjs","download",oldpath,local])
                with open(local,"rb") as f:
                    if f.read(5)!=b"%PDF-": raise ValueError("Invalid PDF signature.")
                reader=PdfReader(local,strict=False)
                if reader.is_encrypted:
                    if not reader.decrypt(""): raise ValueError("Encrypted PDF.")
                page=reader.pages[0]; text=page.extract_text() or ""; method="text"
                if len(text.strip())<35:
                    prefix=os.path.join(td,"first-page")
                    run(["pdftoppm","-f","1","-l","1","-r","180","-singlefile","-png",local,prefix])
                    ocr=subprocess.run(["tesseract",prefix+".png","stdout","--psm","6"],text=True,capture_output=True)
                    if ocr.returncode==0 and len(ocr.stdout.strip())>=35: text=ocr.stdout; method="ocr"
                module=row["relative_path"].split("/")[0]
                target,confidence,reason=classify(text,module)
                if not target:
                    if DRY_RUN:
                        print(json.dumps({"id":row["id"],"module":module,"current_name":oldname,"original_name":row.get("_original_name",oldname),"proposed_name":None,"status":"needs_review","reason":reason,"extraction_method":method,"first_page_text":text[:2500]},ensure_ascii=False))
                    else:
                        record_job(row,"needs_review",extracted_first_page_text=text[:6000],extraction_method=method,confidence=confidence,error_message=reason)
                    stats["needs_review"]+=1; continue
                if DRY_RUN:
                    print(json.dumps({"id":row["id"],"module":module,"current_name":oldname,"original_name":row.get("_original_name",oldname),"proposed_name":target,"status":"unchanged" if target==oldname else "would_rename","confidence":confidence,"extraction_method":method,"first_page_text":text[:2500]},ensure_ascii=False))
                    key="unchanged" if target==oldname else "would_rename"
                    stats[key]=stats.get(key,0)+1
                    continue
                if target==oldname:
                    record_job(row,"unchanged",proposed_file_name=target,extracted_first_page_text=text[:6000],extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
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
                record_job(row,"renamed",proposed_file_name=target,extracted_first_page_text=text[:6000],
                  extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
                stats["renamed"]+=1
        except Exception as e:
            if not DRY_RUN:
                try: record_job(row,"failed",error_message=str(e)[:700])
                except Exception: pass
            stats["failed"]+=1; print(json.dumps({"id":row["id"],"status":"failed","error":str(e)[:500]}))
    print(json.dumps({"dry_run":DRY_RUN,"stats":stats}))
if __name__=="__main__": main()

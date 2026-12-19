#!/usr/bin/env python3
"""Conservative first-page MEGA PDF renamer. Never deletes or overwrites files."""
import io, json, os, re, subprocess, tempfile, hashlib
from datetime import datetime, timezone
from urllib.parse import urlencode, quote
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError
from pypdf import PdfReader

BASE=os.environ["SUPABASE_URL"].rstrip("/")
KEY=os.environ["SUPABASE_SERVICE_ROLE_KEY"]
BATCH=max(1,min(int(os.getenv("BATCH_SIZE","10")),50))
ROOT="student-module-hub"
H={"apikey":KEY,"Authorization":f"Bearer {KEY}","Content-Type":"application/json"}
CODE_RE=re.compile(r"\b[A-Z]{3,4}\s?\d{4}\b")
YEAR_RE=re.compile(r"\b(?:19|20)\d{2}\b")
BAD={"assignment","memorandum","memo","tutorial","letter","study","guide","unisa","university","south","africa","module","student","name","date","page","question","answer","examination","exam"}
TYPE_RULES=[
 ("Memorandum",r"\b(memorandum|memo|suggested solutions|model answers)\b"),
 ("Assignment",r"\b(assignment|assessment)\b"),
 ("Tutorial Letter",r"\b(tutorial letter)\b"),
 ("Previous Question Paper",r"\b(previous question paper|question paper|examination paper)\b"),
 ("Study Guide",r"\b(study guide|learning guide)\b"),
 ("Textbook",r"\b(textbook|prescribed book)\b"),
]
def api(path,method="GET",payload=None,extra=None):
    url=BASE+"/rest/v1/"+path
    data=json.dumps(payload).encode() if payload is not None else None
    headers=dict(H); headers.update(extra or {})
    req=Request(url,data=data,headers=headers,method=method)
    try:
        with urlopen(req,timeout=120) as r: return r.read()
    except HTTPError as e: raise RuntimeError(f"Supabase HTTP {e.code}: {e.read().decode('utf-8','replace')[:500]}")
def rows(table,params):
    return json.loads(api(table+"?"+urlencode(params,safe="(),.*")))
def record_job(row,status,**kw):
    payload={"storage_document_id":row["id"],"original_file_name":row["file_name"],
      "original_relative_path":row["relative_path"],"original_remote_path":row["remote_path"],
      "status":status,"updated_at":datetime.now(timezone.utc).isoformat(),**kw}
    api("mega_pdf_rename_jobs?on_conflict=storage_document_id","POST",payload,
        {"Prefer":"resolution=merge-duplicates,return=minimal"})
def clean(s):
    s=re.sub(r"[\\/:*?\"<>|\r\n]+"," ",s)
    s=re.sub(r"\s+"," ",s).strip(" .-_")
    return s[:100].strip()
def infer(text,old_name,module):
    t=re.sub(r"\s+"," ",text).strip()
    if len(t)<50: return None,"",0.0
    code=next((x.replace(" ","").upper() for x in CODE_RE.findall(t)),module.upper())
    dtype=next((name for name,pat in TYPE_RULES if re.search(pat,t,re.I)),"")
    year=next(iter(YEAR_RE.findall(t)), "")
    lines=[clean(x) for x in text.splitlines()]
    candidates=[]
    for line in lines[:35]:
        line=clean(line)
        if len(line)<8 or len(line)>110: continue
        if CODE_RE.search(line) or re.search(r"university of south africa|unisa|\b(page|student number|assignment number)\b",line,re.I): continue
        words=re.findall(r"[A-Za-z]{3,}",line)
        if len(words)<2 or sum(w.lower() in BAD for w in words)/len(words)>.45: continue
        if len(line.split())>14: continue
        candidates.append(line)
    if not candidates: return None,t[:6000],0.0
    title=candidates[0]
    # Avoid generic headings and prefer a nearby descriptive title.
    if title.lower() in {"assignment","memorandum","study guide","tutorial letter","examination"}:
        title=next((x for x in candidates[1:] if x.lower()!=title.lower()),"")
    if not title: return None,t[:6000],0.0
    parts=[title]
    if code and code not in title.upper(): parts.append(code)
    if dtype and dtype.lower() not in title.lower(): parts.append(dtype)
    if year and year not in title: parts.append(year)
    target=clean(" - ".join(parts))+".pdf"
    old=old_name
    # If existing name already carries meaningful descriptive words, retain it unless first page proves a stronger title.
    stem=os.path.splitext(old)[0]
    generic=bool(re.fullmatch(r"(?:null|file|document|scan|img[_ -]?\d+|\d{1,4})",stem,re.I))
    if not generic and len(stem)>=12:
        overlap=set(re.findall(r"[a-z]{4,}",stem.lower())) & set(re.findall(r"[a-z]{4,}",title.lower()))
        if len(overlap)>=2: return old,t[:6000],0.9
    confidence=0.82 if dtype and code else 0.68 if code else 0.58
    if confidence<0.65: return None,t[:6000],confidence
    return target,t[:6000],confidence
def run(cmd):
    p=subprocess.run(cmd,text=True,capture_output=True)
    if p.returncode: raise RuntimeError((p.stderr or p.stdout)[-1200:])
def main():
    docs=[]; offset=0
    # Walk the catalogue in stable pages until a full batch of unprocessed PDFs is collected.
    while len(docs)<BATCH:
        page=rows("telegram_document_storage",{"select":"id,sha256,file_name,relative_path,file_size_bytes,remote_path,upload_status",
          "upload_status":"eq.stored","file_name":"ilike.*.pdf","order":"created_at.asc,id.asc","limit":"500","offset":str(offset)})
        if not page: break
        ids="("+",".join(x["id"] for x in page)+")"
        done=rows("mega_pdf_rename_jobs",{"select":"storage_document_id,status","storage_document_id":"in."+ids})
        seen={x["storage_document_id"]:x["status"] for x in done}
        docs.extend(x for x in page if seen.get(x["id"]) not in ("renamed","unchanged","needs_review"))
        offset+=len(page)
        if len(page)<500: break
    docs=docs[:BATCH]
    if not docs:
        print(json.dumps({"message":"No unprocessed eligible PDFs remain in the catalogue scan.","processed":0})); return
    stats={"checked":0,"renamed":0,"unchanged":0,"needs_review":0,"failed":0}
    for row in docs:
        if seen.get(row["id"]) in ("renamed","unchanged","needs_review"): continue
        stats["checked"]+=1
        oldpath=row["remote_path"]; oldname=row["file_name"]
        try:
            if not oldpath.startswith(("mega:","mega2:","mega3:","mega4:","mega5:")):
                record_job(row,"needs_review",error_message="Unrecognised MEGA remote prefix.")
                stats["needs_review"]+=1; continue
            with tempfile.TemporaryDirectory() as td:
                local=os.path.join(td,"source.pdf")
                run(["rclone","copyto",oldpath,local,"--retries","2","--low-level-retries","2"])
                with open(local,"rb") as f:
                    if f.read(5)!=b"%PDF-": raise ValueError("File does not have a PDF signature.")
                try:
                    reader=PdfReader(local,strict=False)
                    if reader.is_encrypted:
                        try: reader.decrypt("")
                        except Exception: raise ValueError("Encrypted PDF; first page unavailable.")
                    page=reader.pages[0]
                    text=page.extract_text() or ""
                    method="text"
                except Exception as e:
                    raise ValueError("First-page PDF extraction failed: "+str(e)[:250])
                if len(text.strip())<40:
                    # OCR only the first page; never rasterise or download the whole library.
                    prefix=os.path.join(td,"first-page")
                    run(["pdftoppm","-f","1","-l","1","-r","160","-singlefile","-png",local,prefix])
                    png=prefix+".png"
                    ocr=subprocess.run(["tesseract",png,"stdout","--psm","6"],text=True,capture_output=True)
                    if ocr.returncode==0 and len(ocr.stdout.strip())>=40:
                        text=ocr.stdout
                        method="ocr"
                    else:
                        record_job(row,"needs_review",extracted_first_page_text=text[:6000],
                          extraction_method="ocr",error_message="First page text and OCR were insufficient.")
                        stats["needs_review"]+=1; continue
                module=row["relative_path"].split("/")[0]
                target,extracted,confidence=infer(text,oldname,module)
                if not target:
                    record_job(row,"needs_review",extracted_first_page_text=extracted,
                      extraction_method=method,confidence=confidence,error_message="Could not infer a reliable document title.")
                    stats["needs_review"]+=1; continue
                if target==oldname:
                    record_job(row,"unchanged",proposed_file_name=target,extracted_first_page_text=extracted,
                      extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
                    stats["unchanged"]+=1; continue
                parent=oldpath.rsplit("/",1)[0]
                newpath=parent+"/"+target
                # Check both database paths and the actual MEGA destination before moving.
                conflicts=rows("telegram_document_storage",{"select":"id","remote_path":"eq."+newpath,"limit":"1"})
                if conflicts:
                    suffix=(row.get("sha256") or hashlib.sha256(row["id"].encode()).hexdigest())[:8]
                    target=clean(os.path.splitext(target)[0])+" - "+suffix+".pdf"
                    newpath=parent+"/"+target
                    conflicts=rows("telegram_document_storage",{"select":"id","remote_path":"eq."+newpath,"limit":"1"})
                    if conflicts: raise ValueError("Target filename collision; no move performed.")
                # Explicit directory listing prevents accidental overwrite on MEGA.
                check=subprocess.run(["rclone","lsjson",parent,"--files-only"],text=True,capture_output=True)
                if check.returncode: raise RuntimeError(check.stderr[-500:])
                names={x.get("Name") for x in json.loads(check.stdout or "[]")}
                if target in names: raise ValueError("Target already exists in MEGA; no overwrite allowed.")
                run(["rclone","moveto",oldpath,newpath,"--retries","2","--low-level-retries","2"])
                try:
                    api("telegram_document_storage?id=eq."+row["id"],"PATCH",
                      {"file_name":target,"relative_path":row["relative_path"].rsplit("/",1)[0]+"/"+target,
                       "remote_path":newpath,"updated_at":datetime.now(timezone.utc).isoformat()},
                      {"Prefer":"return=minimal"})
                except Exception:
                    # Restore the original MEGA path if the database update fails.
                    try: run(["rclone","moveto",newpath,oldpath,"--retries","2"])
                    except Exception as rollback:
                        record_job(row,"rollback_required",proposed_file_name=target,
                          error_message="DB update failed and MEGA rollback failed: "+str(rollback)[:350])
                        raise RuntimeError("Database update failed; rollback also failed. Manual recovery required.")
                    raise
                record_job(row,"renamed",proposed_file_name=target,extracted_first_page_text=extracted,
                  extraction_method=method,confidence=confidence,processed_at=datetime.now(timezone.utc).isoformat())
                stats["renamed"]+=1
        except Exception as e:
            try: record_job(row,"failed",error_message=str(e)[:700])
            except Exception: pass
            stats["failed"]+=1
            print(json.dumps({"id":row["id"],"error":str(e)[:500]}))
    print(json.dumps(stats))
if __name__=="__main__": main()

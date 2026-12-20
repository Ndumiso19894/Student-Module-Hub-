#!/usr/bin/env python3
"""Daily change monitor for official UNISA date pages.
It records changed source excerpts for administrator review; it never invents or publishes dates.
"""
import hashlib, html, json, os, re, sys, time
from html.parser import HTMLParser
from urllib.request import Request, urlopen
from urllib.error import URLError, HTTPError

BASE=os.environ.get("SUPABASE_URL","https://kcejjvrbuuynwxobafzg.supabase.co").rstrip("/")
KEY=os.environ["SUPABASE_SERVICE_ROLE_KEY"]
HEAD={"apikey":KEY,"Authorization":"Bearer "+KEY,"Content-Type":"application/json"}
KEYWORDS=("application","registration","examination","exam","closing date","opening date","academic calendar","semester","nsfas","results","deadline")
DATE_RE=re.compile(r"\b(?:\d{1,2}\s+(?:January|February|March|April|May|June|July|August|September|October|November|December)\s+20\d{2}|(?:0?[1-9]|[12]\d|3[01])\s*/\s*(?:0?[1-9]|1[0-2])\s*/\s*20\d{2}|20\d{2}-\d{2}-\d{2})\b",re.I)
class Text(HTMLParser):
 def __init__(self): super().__init__(); self.parts=[]; self.skip=0
 def handle_starttag(self,t,a):
  if t in ("script","style","noscript","svg"): self.skip+=1
 def handle_endtag(self,t):
  if t in ("script","style","noscript","svg") and self.skip: self.skip-=1
 def handle_data(self,d):
  if not self.skip and d.strip(): self.parts.append(d.strip())
def api(path,method="GET",payload=None,prefer=None):
 h=dict(HEAD)
 if prefer:h["Prefer"]=prefer
 data=None if payload is None else json.dumps(payload).encode()
 req=Request(BASE+"/rest/v1/"+path,data=data,headers=h,method=method)
 with urlopen(req,timeout=45) as res:
  raw=res.read()
  return json.loads(raw) if raw else None
def excerpt_for(text):
 low=text.lower(); hits=[]
 for kw in KEYWORDS:
  pos=0
  while len(hits)<25:
   i=low.find(kw,pos)
   if i<0:break
   start=max(0,i-220); end=min(len(text),i+520)
   sample=re.sub(r"\s+"," ",text[start:end]).strip()
   if DATE_RE.search(sample) or any(x in sample.lower() for x in ("open","close","deadline","date","registration","application")):
    if sample not in hits:hits.append(sample)
   pos=i+len(kw)
 return hits[:20]
def main():
 sources=api("unisa_date_sources?select=id,label,url,category,last_content_hash&enabled=eq.true&order=label.asc") or []
 if not sources: print("No enabled official UNISA sources configured."); return
 changed=0; failed=0
 for src in sources:
  url=src["url"]
  try:
   req=Request(url,headers={"User-Agent":"Scholentra UNISA dates monitor/1.0 (official-source change detection)"})
   with urlopen(req,timeout=50) as res:
    status=res.status; body=res.read(5_000_000); charset=res.headers.get_content_charset() or "utf-8"
   raw=body.decode(charset,errors="replace")
   parser=Text(); parser.feed(raw); content=html.unescape(" ".join(parser.parts))
   digest=hashlib.sha256(content.encode()).hexdigest()
   title_match=re.search(r"<title[^>]*>(.*?)</title>",raw,re.I|re.S)
   title=html.unescape(re.sub(r"<[^>]+>","",title_match.group(1))).strip()[:250] if title_match else src["label"]
   excerpts=excerpt_for(content)
   if digest!=src.get("last_content_hash"):
    changed+=1
    if excerpts:
     api("unisa_date_discoveries","POST",{"source_id":src["id"],"source_url":url,"source_label":src["label"],"page_title":title,"excerpt":"\n\n".join(excerpts)[:12000],"content_hash":digest,"detected_keywords":[k for k in KEYWORDS if k in content.lower()]}, "resolution=ignore-duplicates,return=minimal")
   api("unisa_date_sources?id=eq."+src["id"],"PATCH",{"last_checked_at":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime()),"last_content_hash":digest,"last_http_status":status,"last_error":"","updated_at":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime())},"return=minimal")
   print(("CHANGED " if digest!=src.get("last_content_hash") else "OK ")+url)
  except Exception as e:
   failed+=1
   safe=str(e)[:500]
   try: api("unisa_date_sources?id=eq."+src["id"],"PATCH",{"last_checked_at":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime()),"last_error":safe,"updated_at":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime())},"return=minimal")
   except Exception as inner: print("Could not record monitor error:",inner)
   print("FAILED",url,safe,file=sys.stderr)
 print(f"Checked {len(sources)} official sources; {changed} changed; {failed} failed.")
 if failed==len(sources): raise SystemExit(1)
if __name__=="__main__":main()

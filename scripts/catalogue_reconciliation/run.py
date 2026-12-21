#!/usr/bin/env python3
"""Resumable, non-destructive reconciliation of the existing UNISA catalogue."""
from __future__ import annotations
import argparse, csv, json, re
from collections import Counter, defaultdict
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "UNISA-Module-Research"
MASTER = DATA / "database" / "unisa_modules_master.csv"
SUBJECTS = DATA / "database" / "module_subjects.csv"
SOURCES = DATA / "research_sources" / "source_registry.csv"
COLLEGE_MAP = DATA / "research_sources" / "subject_college_map.csv"
def read_csv(path):
    with path.open(newline="", encoding="utf-8-sig") as f: return list(csv.DictReader(f))
def write_csv(path, rows, fields):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as f:
        w=csv.DictWriter(f,fieldnames=fields,extrasaction="ignore"); w.writeheader(); w.writerows(rows)
def clean(v): return (v or "").strip()
def split_keys(v): return [x.strip() for x in (v or "").split(";") if x.strip()]
def qualification_code(name):
    return ";".join(dict.fromkeys(re.findall(r"(?<!\d)\d{5}(?:-[A-Z0-9]{2,4})?(?!\d)", name or "")))
def main():
    ap=argparse.ArgumentParser(); ap.add_argument("--state-dir",required=True); ap.add_argument("--batch-size",type=int,default=100); args=ap.parse_args()
    state_dir=Path(args.state_dir); state_dir.mkdir(parents=True,exist_ok=True); state_path=state_dir/"progress.json"; output_dir=state_dir/"generated"
    modules=read_csv(MASTER); subject_rows=read_csv(SUBJECTS); source_rows=read_csv(SOURCES); college_rows=read_csv(COLLEGE_MAP)
    source_by_key={clean(x.get("source_key")):x for x in source_rows}
    subject_by_code={clean(x.get("module_code")).upper():x for x in subject_rows}
    college_by_subject={clean(x.get("subject_area")).casefold():x for x in college_rows}
    if state_path.exists(): state=json.loads(state_path.read_text(encoding="utf-8"))
    else: state={"version":1,"next_index":0,"module_rows":[],"relationship_rows":[],"unmatched_rows":[]}
    start=int(state.get("next_index",0)); end=min(len(modules),start+max(1,args.batch_size))
    module_out=state.setdefault("module_rows",[]); rel_out=state.setdefault("relationship_rows",[]); unmatched=state.setdefault("unmatched_rows",[])
    for row in modules[start:end]:
        code=clean(row.get("module_code")).upper(); subject=subject_by_code.get(code,{})
        keys=split_keys(subject.get("source_keys"))
        qual_keys=[k for k in keys if source_by_key.get(k,{}).get("source_type")=="qualification_page"]
        college=clean(row.get("college")); basis="official_module_source_field" if college else ""
        if not college:
            subject_name=clean(subject.get("subject_area")); mapped=college_by_subject.get(subject_name.casefold(),{})
            college=clean(mapped.get("college")); basis="subject_college_map" if college else "unclassified"
        module_out.append({"module_code":code,"module_name":clean(row.get("module_name")),"college":college,"college_basis":basis,"department":clean(row.get("department")),"qualification_type":clean(row.get("qualification")),"offering_status":clean(row.get("offering_status")),"source_keys":";".join(keys),"official_source_url":clean(row.get("official_source_url"))})
        if qual_keys:
            for key in qual_keys:
                source=source_by_key[key]
                rel_out.append({"module_code":code,"module_name":clean(row.get("module_name")),"college_candidate":college,"qualification_source_key":key,"qualification_source_name":clean(source.get("source_name")),"qualification_code_candidate":qualification_code(source.get("source_name")),"qualification_source_url":clean(source.get("url")),"relationship_status":"candidate_from_existing_research_source_key","verification_required":"yes"})
        else:
            unmatched.append({"module_code":code,"module_name":clean(row.get("module_name")),"college_candidate":college,"subject_area":clean(subject.get("subject_area")),"source_keys":";".join(keys),"official_source_url":clean(row.get("official_source_url")),"reason":"No qualification_page source key in the existing module_subjects record"})
    state["next_index"]=end; state["total_modules"]=len(modules); state["updated_batch"]={"start":start,"end":end}
    has_more=end<len(modules); state["status"]="processing" if has_more else "audit_complete_needs_relationship_verification"
    state_path.write_text(json.dumps(state,ensure_ascii=False,indent=2),encoding="utf-8")
    if not has_more:
        qual_keys=sorted({r["qualification_source_key"] for r in rel_out}); college_membership=defaultdict(Counter)
        for r in rel_out:
            if r["college_candidate"]: college_membership[r["qualification_source_key"]][r["college_candidate"]]+=1
        qualifications=[]
        for key in qual_keys:
            src=source_by_key[key]; counts=college_membership[key]; college=counts.most_common(1)[0][0] if counts else ""; mixed=len(counts)>1
            qualifications.append({"qualification_source_key":key,"qualification_source_name":clean(src.get("source_name")),"qualification_code_candidate":qualification_code(src.get("source_name")),"college_candidate":college,"associated_module_count":sum(counts.values()),"college_evidence":"module rows linked to this source key","college_conflict":"yes" if mixed else "no","official_source_url":clean(src.get("url")),"source_type":clean(src.get("source_type")),"source_notes":clean(src.get("access_notes")),"verification_status":"candidate_requires_official_review"})
        summary={"status":state["status"],"module_master_rows":len(modules),"module_rows_processed":len(module_out),"unique_module_codes":len({r["module_code"] for r in module_out}),"qualification_source_candidates":len(qualifications),"module_qualification_candidate_links":len(rel_out),"modules_without_qualification_source_key":len(unmatched),"modules_without_college":sum(1 for r in module_out if not r["college"]),"college_conflict_qualifications":sum(1 for r in qualifications if r["college_conflict"]=="yes"),"source_registry_rows":len(source_rows),"note":"Candidate mapping from saved research evidence; not a verified final curriculum. No production data or documents changed."}
        output_dir.mkdir(parents=True,exist_ok=True)
        write_csv(output_dir/"modules_by_college.csv",module_out,list(module_out[0].keys()) if module_out else ["module_code"])
        write_csv(output_dir/"qualification_candidates.csv",qualifications,list(qualifications[0].keys()) if qualifications else ["qualification_source_key"])
        write_csv(output_dir/"module_qualification_candidates.csv",rel_out,list(rel_out[0].keys()) if rel_out else ["module_code"])
        write_csv(output_dir/"unmatched_modules.csv",unmatched,list(unmatched[0].keys()) if unmatched else ["module_code"])
        (output_dir/"audit_summary.json").write_text(json.dumps(summary,indent=2),encoding="utf-8")
        (output_dir/"README.md").write_text("# UNISA catalogue reconciliation — candidate output\n\nGenerated from existing repository research files. Qualification relationships are candidates, not approved final mappings. Review all candidate and unmatched CSVs before importing anything into Supabase or changing the website.\n\nExisting Drive/MEGA documents, thumbnails, and folder IDs were not read or modified by this job.\n",encoding="utf-8")
    (state_dir/"workflow-output.txt").write_text(f"has_more={'true' if has_more else 'false'}\nprocessed={end}\ntotal={len(modules)}\n",encoding="utf-8")
    print(json.dumps({"batch_start":start,"batch_end":end,"total":len(modules),"has_more":has_more,"status":state["status"]}))
if __name__=="__main__": main()

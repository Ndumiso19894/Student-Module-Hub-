#!/usr/bin/env python3
"""One-off bootstrap of the permanent registries from the completed project.

This script only READS the historical records; it never edits them.  It writes
the five new registries plus the master registry.

    python3 Drive-Organisation/tools/bootstrap_registries.py
"""
import csv
import datetime
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
PROJECT_ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, os.path.join(HERE, "drive_renamer"))

import engine  # noqa: E402
from config import Config  # noqa: E402
from registry import (  # noqa: E402
    FOLDER_STATUS_EMPTY, FOLDER_STATUS_OOS, FOLDER_STATUS_PROCESSED,
    FOLDER_STATUS_PROTECTED, FOLDER_STATUS_ROOT, FOLDER_STATUS_SYSTEM,
    FOLDER_STATUS_VPN, Registry,
)

DATA = os.path.join(PROJECT_ROOT, "Drive-Organisation", "data")
TODAY = "2026-12-02"

# Fresh, authoritative root listing captured on 2026-12-02 (29 folders).
ROOT_FOLDERS = {
    "10hiAoEiPaFQnXZLLfQz4bojaQGMxTLjz": "PEN4804",
    "1GYwmDSy3Xrwf02uQRvjpbxrrHU4VLcTX": "ECS1501",
    "1LiO63ULEXJQxI2szb9r1XdACBdJ7crQc": "COM1513",
    "1KCx_9Wt1hRdd4k1w4CxLLTA4zMS98d27": "MNB1501",
    "1qfavFo7beEABSs5Da7TR1Tbj6mgP-wa2": "AFL1504",
    "1VRoHrAlEYCIEQwL6W1_8mhH0Ti46jVe-": "ENN1504",
    "1sJmaSfDl3a3Ux3B-7Y4G5WWcIsIOZOEB": "GGH2601",
    "15BpHGnaqqmM89Nd1io7wV-uW2YLO90H_": "ENG1504 Students",
    "1eEutSxjHnk67SWRJlwlqkRVYnRQtSQ6A": "PYC1501",
    "17qSbHtTEAQsdt7LCgecqZCVaPSExKAhu": "GGH3704",
    "1WDrWjKK1gOOhtw1PeyJ7NhY7nz2liwIN": "CUS3701",
    "1113SDQKAzEYV9-Ew7yds1w8TSm5CpbSx": "INC3701",
    "12tLpoC5gHs7lYexHLs5qOg85DvWjM4UC": "FOR3701 ",
    "1q1l576KdRQAm4dwJSa-uhzh9eVtPLx_5": "CIC2601",
    "1fJ5xb9jhhfysGlP1R5SE0MqbND7kawhy": "FOR3703 ",
    "1Wd8YudP57Qpl5N6C8UC6HJQcBwJMZyau": ".telegram_collector_private",
    "1SrczJ9Ua0YnboK3mhNsB3egpQIgrx5pX": "Telegram Imports",
    "1734lOKDKVaopIMQjgXD_BZGE3Thh99-o": "FOR3703",
    "1TVbK4Or50e3nOLliLpAdR9Az6Yq89krw": "PEN2604",
    "1Qa2Pze0LgReqhr29TVsO3SSVyDw4bGx9": "PEN3705",
    "1t1fQ4Aw9eQ0Pq6tlFgF2Ueb0eY6UmHob": "FOR3702",
    "16osrdv_V9kITDkXQW2OXbtyXDpBo5xZt": "FOR3701",
    "1fT6VK2hchft4jz1iPL7R3uo1bDAG4-5e": "FOR2609 Telegram Files",
    "1OTAVuedd5ulmF4sB2khprl09PWppLMwt": "CIC2601",
    "1c8-7vdqlm4kpygFQfc5B1HqsrGETpPnK": "PEN3707",
    "1tHHwNpPOIMZwW_Mx2mn28ypPFGhYFO0V": "FOR3704 ",
    "15138221Jlr1I2wPVBikjU62ru42nDdPG": "SEP3707 ",
    "1Rw6N-PTzpnixBrxYjaYKIoL71jyo13Ti": "PEN2602 ",
    "17Y2I70l_Pl67JYJegIAF7djL0__noZ7S": "PEN2601",
}
STUDENT_STUDY_LIBRARY = "1DWX6iSRmAcDRZpGT_aL9XaQLw9V2YxUB"
# Legacy inventory path labels resolved against live Drive metadata on 2026-12-02.
PATH_ALIASES = {
    "FOR3701 Telegram Files (folder: FOR3701 )": "12tLpoC5gHs7lYexHLs5qOg85DvWjM4UC",
    "PYC1501/Notes": "1D011SHWU4cLlOHvNLBXQdU8fBfa02Tkh",
}
SYSTEM_FILES = {
    "10WoegSq9fACy0UR3bH-k-Dw6fL76PO9D": ("telegram_collector_state_v2.json", "1SrczJ9Ua0YnboK3mhNsB3egpQIgrx5pX"),
}
TELEGRAM_FILES_EMPTY = "1CFXjJebAZ37cvE2ksx10rkEvct6afuIu"
VPN_FOLDER = "1Q_kczju5tJeaKw19ibSrW3HTCGpHy2qk"


def read_csv(name):
    path = os.path.join(DATA, name)
    if not os.path.exists(path):
        return []
    with open(path, newline="", encoding="utf-8-sig") as fh:
        return list(csv.DictReader(fh))


def norm(text):
    return re.sub(r"\s+", " ", (text or "").replace("\u2013", "-")).strip().casefold()


def build_folder_index(folder_map):
    """name -> folder_id, plus full path -> folder_id, from the discovery map."""
    by_name, by_path = {}, {}
    for folder_id, (parent, name) in folder_map.items():
        by_name.setdefault(norm(name), folder_id)
        parts, current, guard = [], folder_id, 0
        while current in folder_map and guard < 12:
            pid, nm = folder_map[current]
            parts.append(nm)
            current = pid
            guard += 1
        by_path["/".join(reversed(parts))] = folder_id
    for folder_id, name in ROOT_FOLDERS.items():
        by_name.setdefault(norm(name), folder_id)
        by_path[f"student-module-hub/{name}"] = folder_id
    return by_name, by_path


def resolve_folder_id(path, by_name, by_path):
    if not path:
        return ""
    if path.strip() in PATH_ALIASES:
        return PATH_ALIASES[path.strip()]
    clean = path.split(" (")[0].strip()
    for candidate in (path.strip(), clean, f"student-module-hub/{clean}", f"student-module-hub/{path.strip()}"):
        if candidate in by_path:
            return by_path[candidate]
    leaf = clean.split("/")[-1].strip()
    if leaf in by_name:
        return by_name[leaf]
    leaf_clean = re.sub(r"[()]", " ", leaf)
    if norm(leaf_clean) in by_name:
        return by_name[norm(leaf_clean)]
    return ""


def module_for_folder(path):
    match = re.search(r"\b([A-Z]{2,4}\d{3,4}[A-Z]?)\b", path or "")
    return match.group(1) if match else "UNASSIGNED"


def main():
    config = Config(os.path.join(PROJECT_ROOT, "Drive-Organisation", "config", "renaming_config.json"))
    registry = Registry(config, base_dir=PROJECT_ROOT)

    folder_map = json.load(open(os.path.join(DATA, "folder_map.json"), encoding="utf-8"))
    by_name, by_path = build_folder_index(folder_map)
    inventory = read_csv("drive_inventory_2026-12-02.csv")
    log = read_csv("drive_rename_log_2026-12-02.csv")
    errors = read_csv("error_inaccessible_register_2026-12-02.csv")
    manual = read_csv("manual_review_2026-12-02_full.csv")
    proxy = read_csv("proxy_configuration_register_2026-12-02.csv")
    project_data = read_csv("for2609_data_files_register_2026-12-02.csv")
    completion = read_csv("folder_completion_register_2026-12-02.csv")

    originals, batch_ref = {}, {}
    for row in log:
        originals.setdefault(row["file_id"], row["original_filename"])
        batch_ref.setdefault(row["file_id"], row.get("date", TODAY))

    # ---------------------------------------------------------------- folders
    processed_rows = []
    files_by_folder = {}
    for row in inventory:
        fid = resolve_folder_id(row["folder_path"], by_name, by_path)
        files_by_folder.setdefault(fid, {"total": 0, "renamed": 0})
        files_by_folder[fid]["total"] += 1
        files_by_folder[fid]["renamed"] += 1

    seen_folders = set()
    for folder_id, name in ROOT_FOLDERS.items():
        path = name.strip()
        if folder_id == VPN_FOLDER:
            status, reason = FOLDER_STATUS_VPN, "VPN/proxy configuration - permanently excluded"
        elif folder_id == "1Wd8YudP57Qpl5N6C8UC6HJQcBwJMZyau":
            status, reason = FOLDER_STATUS_SYSTEM, "Internal collector state, not study material"
        elif folder_id == TELEGRAM_FILES_EMPTY:
            status, reason = FOLDER_STATUS_EMPTY, "Enumerated; no files present"
        else:
            status, reason = FOLDER_STATUS_PROCESSED, "Completed in the 2026-12-02 project; closed to automatic reprocessing"
        counts = files_by_folder.get(folder_id, {"total": 0, "renamed": 0})
        processed_rows.append({
            "folder_id": folder_id, "parent_folder_id": config.root_id, "folder_name": name,
            "folder_path": path, "module_code": module_for_folder(name), "status": status,
            "date_processed": TODAY if status == FOLDER_STATUS_PROCESSED else "",
            "processing_result": "closed" if status == FOLDER_STATUS_PROCESSED else status.lower(),
            "files_processed": counts["total"] or "", "files_renamed": counts["renamed"] or "",
            "verification_status": "VERIFIED" if counts["total"] else "NO FILES",
            "protected_from_reprocessing": "YES", "protection_reason": reason,
        })
        seen_folders.add(folder_id)

    for folder_id, (parent, name) in folder_map.items():
        if folder_id in seen_folders or folder_id == config.root_id:
            continue
        path = "/".join(
            reversed([name] + [folder_map[c][1] for c in [parent] if c in folder_map])
        )
        status = FOLDER_STATUS_VPN if folder_id == VPN_FOLDER else FOLDER_STATUS_PROCESSED
        counts = files_by_folder.get(folder_id, {"total": 0, "renamed": 0})
        processed_rows.append({
            "folder_id": folder_id, "parent_folder_id": parent, "folder_name": name,
            "folder_path": path, "module_code": module_for_folder(path), "status": status,
            "date_processed": TODAY, "processing_result": "closed",
            "files_processed": counts["total"], "files_renamed": counts["renamed"],
            "verification_status": "VERIFIED",
            "protected_from_reprocessing": "YES",
            "protection_reason": "Completed in the 2026-12-02 project; closed to automatic reprocessing",
        })
        seen_folders.add(folder_id)

    for extra_id, extra_name, status, reason in [
        (config.root_id, "student-module-hub", FOLDER_STATUS_ROOT, "Drive root itself is never renamed or reprocessed"),
        (STUDENT_STUDY_LIBRARY, "Student Study Library", FOLDER_STATUS_PROTECTED,
         "Application/APK artefacts protected under the no-APK-change rule"),
        (TELEGRAM_FILES_EMPTY, "Telegram Files", FOLDER_STATUS_EMPTY,
         "Enumerated during batch 10; no files present"),
    ]:
        if extra_id in seen_folders:
            continue
        processed_rows.append({
            "folder_id": extra_id, "parent_folder_id": "" if extra_id == config.root_id else config.root_id,
            "folder_name": extra_name, "folder_path": extra_name, "module_code": "UNASSIGNED",
            "status": status, "date_processed": TODAY, "processing_result": status.lower(),
            "files_processed": "", "files_renamed": "", "verification_status": "VERIFIED",
            "protected_from_reprocessing": "YES", "protection_reason": reason,
        })
        seen_folders.add(extra_id)

    for row in processed_rows:
        registry.register_folder(row)

    # ------------------------------------------------------------------ files
    unresolved_paths = set()
    for row in inventory:
        folder_id = resolve_folder_id(row["folder_path"], by_name, by_path)
        if not folder_id:
            unresolved_paths.add(row["folder_path"])
        registry.register_file({
            "file_id": row["file_id"],
            "folder_id": folder_id,
            "folder_path": row["folder_path"],
            "module_code": row["module_code"],
            "original_filename": originals.get(row["file_id"], ""),
            "current_filename": row["final_filename"],
            "document_type": row["document_type"],
            "processing_status": "RENAMED",
            "date_processed": batch_ref.get(row["file_id"], TODAY),
            "processing_result": "renamed and verified against Drive metadata",
            "verification_status": "VERIFIED (name) / CHECKSUM NOT AVAILABLE",
            "protected_from_reprocessing": "YES",
            "protection_reason": "Processed during the 2026-12-02 project",
            "batch_reference": "batches 1-11",
        })

    for row in proxy:
        registry.register_file({
            "file_id": row["file_id"], "folder_id": VPN_FOLDER, "folder_path": "Telegram Imports/Sniff Files Vpn",
            "module_code": "EXCLUDED", "original_filename": "", "current_filename": row["filename"],
            "document_type": "Other", "processing_status": "EXCLUDED_VPN",
            "date_processed": TODAY, "processing_result": "permanently excluded; contents never opened",
            "verification_status": "NOT READ BY DESIGN", "protected_from_reprocessing": "YES",
            "protection_reason": "VPN configuration payload", "batch_reference": "batch 11",
        })

    for row in project_data:
        registry.register_file({
            "file_id": row["file_id"], "folder_id": "1fT6VK2hchft4jz1iPL7R3uo1bDAG4-5e",
            "folder_path": "FOR2609 Telegram Files", "module_code": "FOR2609",
            "original_filename": "", "current_filename": row["filename"],
            "document_type": "Project Data", "processing_status": "OUT_OF_SCOPE_PROJECT_DATA",
            "date_processed": TODAY, "processing_result": "closed as project working data",
            "verification_status": "CLASSIFIED", "protected_from_reprocessing": "YES",
            "protection_reason": "Not study material", "batch_reference": "batch 11",
        })

    unchanged = {
        "1b2ALBOBKpgPE-37mJaZveZwJ5Qitt5h4": ("Conclusions+Dissected.docx", "ENN1504", "RENAME_FAILED"),
        "1C7Ueb31IPnBCX6uRdzuzDazgcNIzRZPR": ("4_5801013873448323099.pdf", "INC3701", "LEFT_UNCHANGED_IMAGE_ONLY"),
        "1hOhUfLQOKu3QQXMJvSE-NDo9Ay7SV09u": ("4_5796609251342289096.pdf", "INC3701", "LEFT_UNCHANGED_OVER_READ_CAP"),
        "13xH-TVBGwblIMRB_KS-ZMy9yVzp4oKDn": ("a108-96.pdf", "INC3701", "LEFT_UNCHANGED_UNIDENTIFIED"),
    }
    for file_id, (name, module, status) in unchanged.items():
        registry.register_file({
            "file_id": file_id, "folder_id": "1113SDQKAzEYV9-Ew7yds1w8TSm5CpbSx"
            if module == "INC3701" else "1VRoHrAlEYCIEQwL6W1_8mhH0Ti46jVe-",
            "folder_path": module, "module_code": module, "original_filename": name,
            "current_filename": name, "document_type": "Unknown",
            "processing_status": status, "date_processed": TODAY,
            "processing_result": "not renamed; recorded for manual review",
            "verification_status": "UNVERIFIED", "protected_from_reprocessing": "YES",
            "protection_reason": "Left open for manual review; never auto-reopened",
            "batch_reference": "batch 11",
        })

    for file_id, (name, parent) in SYSTEM_FILES.items():
        registry.register_file({
            "file_id": file_id, "folder_id": parent, "folder_path": "Telegram Imports",
            "module_code": "UNASSIGNED", "original_filename": name, "current_filename": name,
            "document_type": "System File", "processing_status": "EXCLUDED_SYSTEM_FILE",
            "date_processed": TODAY, "processing_result": "collector state file; left untouched",
            "verification_status": "CLASSIFIED", "protected_from_reprocessing": "YES",
            "protection_reason": "Internal collector state, not study material",
            "batch_reference": "batch 12 setup",
        })

    # ------------------------------------------------------------- exceptions
    exception_source = [
        ("RENAME_FAILED", "1b2ALBOBKpgPE-37mJaZveZwJ5Qitt5h4", "ENN1504", "Conclusions+Dissected.docx",
         "update_file returned 404 twice on the id returned by search", "OPEN"),
        ("READ_CAP_EXCEEDED", "1hOhUfLQOKu3QQXMJvSE-NDo9Ay7SV09u", "INC3701", "4_5796609251342289096.pdf",
         "27 MB, above the 25 MB extraction cap; content never read", "OPEN"),
        ("IMAGE_ONLY_SCAN", "1C7Ueb31IPnBCX6uRdzuzDazgcNIzRZPR", "INC3701", "4_5801013873448323099.pdf",
         "PDF produced no text; OCR unavailable", "OPEN"),
        ("UNIDENTIFIED_FILE", "13xH-TVBGwblIMRB_KS-ZMy9yVzp4oKDn", "INC3701", "a108-96.pdf",
         "Numeric filename, never opened", "OPEN"),
        ("LEGACY_PATH_LABEL_RESOLVED", "", "FOR3701",
         "FOR3701 Telegram Files (folder: FOR3701 )",
         "167 historical inventory rows used this legacy label; live metadata confirms the files "
         "live in folder 12tLpoC5gHs7lYexHLs5qOg85DvWjM4UC", "ACKNOWLEDGED"),
        ("LEGACY_PATH_LABEL_RESOLVED", "", "PYC1501", "PYC1501/Notes",
         "Eight historical rows used this label; live metadata confirms the parent folder is "
         "1D011SHWU4cLlOHvNLBXQdU8fBfa02Tkh (PYC1501/Textbooks)", "ACKNOWLEDGED"),
        ("HISTORICAL_ID_NOTICE", "", "MULTI", "folder_completion_register (3 rows)",
         "Three rows of the preserved completion register carry placeholder folder ids "
         "(1JHCPEbg..., 1KCx_9Wt2Aj4cNSqiGHKxXfB7rv0OHb0, 1qfavFo7...). They are superseded by "
         "the verified ids in processed_folder_registry.csv; the historical file was left as recorded.",
         "ACKNOWLEDGED"),
        ("PROTECTED_FOLDER", STUDENT_STUDY_LIBRARY, "UNASSIGNED", "Student Study Library",
         "Application artefacts protected by the no-APK-change rule", "ACKNOWLEDGED"),
        ("VPN_EXCLUSION", VPN_FOLDER, "EXCLUDED", "Sniff Files Vpn",
         "25 configuration files permanently excluded; never opened", "ACKNOWLEDGED"),
    ]
    for row in manual:
        if "RESOLVED" in row.get("reason", ""):
            continue
        exception_source.append((
            "MANUAL_REVIEW", row["file_id"], row.get("module_inferred", ""), row.get("filename", ""),
            row.get("reason", ""), "OPEN",
        ))
    for kind, file_id, module, filename, description, status in exception_source:
        registry.add_exception({
            "file_id": file_id, "folder_id": "", "module_code": module, "filename": filename,
            "exception_type": kind, "description": description, "status": status,
            "requires_authorisation": "YES", "date_recorded": TODAY, "last_reviewed": TODAY,
            "notes": "Not automatically reopened under any future scan",
        })

    registry.save()
    registry.log_run({
        "run_id": "RUN-2026-12-02-BOOTSTRAP", "run_type": "REGISTRY_BOOTSTRAP",
        "date_started": TODAY, "date_completed": TODAY, "mode": "setup (no Drive writes)",
        "folders_discovered": len(processed_rows), "folders_processed": 0,
        "files_discovered": len(registry.files), "files_renamed": 0, "files_skipped": 0,
        "exceptions_raised": len(registry.exceptions), "result": "success",
        "notes": "Permanent registries built from the completed 2026-12-02 project; "
                 "no Drive metadata was changed during bootstrap.",
    })

    print(json.dumps({
        "folders": len(registry.folders),
        "files": len(registry.files),
        "master_rows": len(registry.master),
        "exceptions": len(registry.exceptions),
        "unresolved_folder_paths": sorted(unresolved_paths),
        "completion_rows_read": len(completion),
        "errors_read": len(errors),
    }, indent=2))


if __name__ == "__main__":
    main()

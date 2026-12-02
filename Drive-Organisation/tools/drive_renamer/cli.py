"""Command-line front end.

Recognised commands (exactly as typed):

    SCAN NEW MODULES
    SCAN NEW FOLDERS
    REOPEN MODULE: MODULE_CODE
    RENAME REMAINING FILES: MODULE_CODE
    SHOW PROCESSING STATUS
    BACKUP RENAMING SYSTEM

Usage examples:

    python3 -m drive_renamer.cli "SHOW PROCESSING STATUS"
    python3 -m drive_renamer.cli "SCAN NEW FOLDERS --listing plans/listing.json"
    python3 -m drive_renamer.cli "REOPEN MODULE: INC3701"
    python3 -m drive_renamer.cli "BACKUP RENAMING SYSTEM --label after_batch12"
"""
import argparse
import csv
import datetime
import json
import os
import re
import shlex
import sys

# Allow both "python3 -m drive_renamer.cli" and direct execution.
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import backup  # noqa: E402
import engine
import naming  # noqa: E402
from config import Config  # noqa: E402
from registry import Registry  # noqa: E402

PROJECT_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
COMMAND_PATTERNS = [
    ("SCAN NEW MODULES", re.compile(r"^scan\s+new\s+modules\b", re.I)),
    ("SCAN NEW FOLDERS", re.compile(r"^scan\s+new\s+folders\b", re.I)),
    ("REOPEN MODULE", re.compile(r"^reopen\s+module\s*:\s*([A-Za-z0-9]+)\b", re.I)),
    ("REOPEN FOLDER ID", re.compile(r"^reopen\s+folder\s+id\s*:\s*([A-Za-z0-9_-]{20,})\b", re.I)),
    ("RENAME REMAINING FILES", re.compile(r"^rename\s+remaining\s+files\s*:\s*([A-Za-z0-9]+)\b", re.I)),
    ("SHOW PROCESSING STATUS", re.compile(r"^show\s+processing\s+status\b", re.I)),
    ("BACKUP RENAMING SYSTEM", re.compile(r"^backup\s+renaming\s+system\b", re.I)),
    ("RECORD RESULTS", re.compile(r"^record\s+results\b", re.I)),
]


def build_parser():
    parser = argparse.ArgumentParser(prog="drive_renamer", add_help=True)
    parser.add_argument("command", nargs="*", help="the literal command string")
    parser.add_argument("--listing", help="path to a Drive listing snapshot (JSON)")
    parser.add_argument("--label", default=None, help="snapshot label")
    parser.add_argument("--plan", default=None, help="plan CSV for RECORD RESULTS")
    parser.add_argument("--results", default=None, help="applied-results CSV for RECORD RESULTS")
    parser.add_argument("--json", action="store_true", help="emit JSON instead of text")
    return parser


def write_plan(rows, config, command_tag):
    plans_dir = config.config_path("plans")
    os.makedirs(plans_dir, exist_ok=True)
    stamp = datetime.datetime.now().strftime("%Y%m%dT%H%M%S")
    path = os.path.join(plans_dir, f"plan_{command_tag}_{stamp}.csv")
    columns = ["action", "file_id", "folder_id", "folder_path", "module_code",
               "current_name", "proposed_name", "reason", "authorised"]
    with open(path, "w", newline="", encoding="utf-8") as fh:
        writer = csv.DictWriter(fh, fieldnames=columns, extrasaction="ignore")
        writer.writeheader()
        for row in rows:
            writer.writerow(row)
    return path


def cmd_status(config, registry, args):
    summary = registry.summary()
    if args.json:
        print(json.dumps(summary, indent=2, ensure_ascii=False))
        return 0
    print("PROCESSING STATUS")
    print("=" * 60)
    print(f"Drive root            : {config.root_id}")
    print(f"Baseline commit       : {config.data.get('baseline_commit', '')}")
    print(f"Folders registered    : {summary['folders_registered']} ({summary['protected_folders']} protected)")
    for status, count in summary["folders_by_status"].items():
        print(f"    {count:4d}  {status}")
    print(f"Files registered      : {summary['files_registered']} ({summary['protected_files']} protected)")
    for status, count in summary["files_by_status"].items():
        print(f"    {count:4d}  {status}")
    print(f"Exceptions open       : {summary['exceptions_open']}")
    print(f"Runs logged           : {summary['runs_logged']}")
    print("\nAll registered folders are closed. Nothing is reprocessed unless you "
          "issue REOPEN MODULE: <code> or REOPEN FOLDER ID: <id>.")
    return 0


def cmd_scan(config, registry, args, scope):
    if not args.listing:
        print("A listing snapshot is required: --listing <path>. "
              "Export it from Drive first; this tool never reads Drive itself.", file=sys.stderr)
        return 2
    listing = engine.Listing.from_json_file(args.listing)
    if not listing.root_id:
        listing.root_id = config.root_id
    eng = engine.Engine(config, registry)
    result = eng.plan_new_folders(listing, scope=scope)
    files = result["files"]
    renames = [r for r in files if r["action"] == engine.ACTION_RENAME]
    plan_path = write_plan(files, config, scope.replace("all", "folders"))
    if args.json:
        print(json.dumps({"folders": result["folders"],
                          "files": {a: sum(1 for r in files if r["action"] == a)
                                    for a in sorted({r["action"] for r in files})},
                          "plan": plan_path}, indent=2, ensure_ascii=False))
        return 0
    print(f"Scope: {'new module folders under the root' if scope == 'root' else 'all unregistered folders'}")
    print("-" * 60)
    for folder in result["folders"]:
        print(f"[{folder['action']:>22}] {folder['folder_path'] or folder['folder_name']}  ({folder['folder_id']})")
        if folder["reason"]:
            print(f"{'':25}{folder['reason']}")
    print("-" * 60)
    print(f"Files considered: {len(files)}   renames planned: {len(renames)}")
    for action in sorted({r["action"] for r in files}):
        print(f"    {sum(1 for r in files if r['action'] == action):4d}  {action}")
    print(f"Plan written to {plan_path}")
    print("No Drive changes were made. Apply the RENAME rows through the Drive connector, "
          "then run RECORD RESULTS.")
    return 0


def cmd_reopen(config, registry, args, module_code):
    eng = engine.Engine(config, registry)
    try:
        result = eng.plan_reopen_module(module_code)
    except ValueError as exc:
        print(f"REFUSED: {exc}", file=sys.stderr)
        return 1
    engine.add_authorisation(config, module_code, "REOPEN MODULE",
                             scope_note="single module reopened on explicit instruction")
    if args.json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
        return 0
    print(f"REOPENED: {result['module']}")
    print(f"Outstanding items in this module only: {len(result['outstanding'])}")
    for row in result["outstanding"]:
        print(f"    {row['processing_status']:<22} {row['current_name'][:70]}")
    print("\nNo other folder or module has been reopened.")
    return 0


def cmd_reopen_folder(config, registry, args, folder_id):
    row = registry.folders.get(folder_id)
    if row is None:
        print(f"REFUSED: folder {folder_id} is not in the processed-folder registry", file=sys.stderr)
        return 1
    if row["status"].startswith("EXCLUDED") or row["status"].startswith("ROOT"):
        print("REFUSED: VPN folders are permanently excluded and cannot be reopened", file=sys.stderr)
        return 1
    outstanding = [r for r in registry.files.rows
                   if r["folder_id"] == folder_id and r["processing_status"] != "RENAMED"]
    records = engine.load_authorisations(config)
    records.append({"folder": folder_id, "folder_name": row["folder_name"],
                    "command": "REOPEN FOLDER ID", "granted": __import__("datetime").date.today().isoformat(),
                    "active": True, "scope_note": "single folder reopened on explicit instruction"})
    engine.save_authorisations(config, records)
    if args.json:
        print(json.dumps({"folder_id": folder_id, "folder_name": row["folder_name"],
                          "outstanding": outstanding}, indent=2, ensure_ascii=False))
        return 0
    print(f"REOPENED FOLDER: {row['folder_name']} ({folder_id})")
    print(f"Outstanding files in this folder only: {len(outstanding)}")
    for item in outstanding:
        print(f"    {item['processing_status']:<28} {item['current_filename'][:64]}")
    print("\nNo other folder has been reopened.")
    return 0


def cmd_remaining(config, registry, args, module_code):
    eng = engine.Engine(config, registry)
    try:
        result = eng.plan_remaining_files(module_code, engine.load_authorisations(config))
    except PermissionError as exc:
        print(f"REFUSED: {exc}", file=sys.stderr)
        return 1
    if args.json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
        return 0
    print(f"RENAME REMAINING FILES: {result['module']}")
    print(f"Outstanding files: {len(result['outstanding'])}")
    for row in result["outstanding"]:
        print(f"    {row['file_id']}  {row['current_name'][:70]}")
    return 0


def cmd_backup(config, registry, args):
    result = backup.create_snapshot(PROJECT_ROOT, label=args.label)
    registry.log_run({
        "run_id": datetime.datetime.now().strftime("RUN-%Y%m%dT%H%M%S"),
        "run_type": "BACKUP RENAMING SYSTEM",
        "date_started": datetime.date.today().isoformat(),
        "date_completed": datetime.date.today().isoformat(),
        "mode": "snapshot",
        "result": "verified" if result["verified"] else "verification failed",
        "notes": f"{result['files']} files -> {os.path.relpath(result['path'], PROJECT_ROOT)}",
    })
    if args.json:
        print(json.dumps(result, indent=2))
        return 0 if result["verified"] else 1
    print(f"Snapshot created: {result['path']}")
    print(f"Files preserved : {result['files']}")
    print(f"Verified        : {'YES' if result['verified'] else 'NO'}")
    for problem in result["problems"]:
        print(f"    problem: {problem}")
    return 0 if result["verified"] else 1


def cmd_record(config, registry, args):
    if not args.plan or not args.results:
        print("RECORD RESULTS needs --plan and --results", file=sys.stderr)
        return 2
    with open(args.results, newline="", encoding="utf-8") as fh:
        results = list(csv.DictReader(fh))
    plan = {}
    with open(args.plan, newline="", encoding="utf-8") as fh:
        for row in csv.DictReader(fh):
            plan[row["file_id"]] = row
    renamed = skipped = 0
    for row in results:
        file_id = row["file_id"]
        plan_row = plan.get(file_id, {})
        ok = row.get("status", "").lower() in ("ok", "success", "renamed")
        registry.register_file({
            "file_id": file_id,
            "folder_id": plan_row.get("folder_id", ""),
            "folder_path": plan_row.get("folder_path", ""),
            "module_code": plan_row.get("module_code", "UNASSIGNED"),
            "original_filename": plan_row.get("current_name", ""),
            "current_filename": row.get("new_name") or plan_row.get("proposed_name", ""),
            "document_type": "",
            "processing_status": "RENAMED" if ok else "RENAME_FAILED",
            "date_processed": datetime.date.today().isoformat(),
            "processing_result": "rename applied and verified on Drive" if ok else "rename failed; see exceptions",
            "verification_status": "VERIFIED" if ok else "UNVERIFIED",
            "protected_from_reprocessing": "YES",
            "protection_reason": "Processed by the incremental renaming system",
        })
        if ok:
            renamed += 1
        else:
            skipped += 1
            registry.add_exception({
                "file_id": file_id, "folder_id": plan_row.get("folder_id", ""),
                "module_code": plan_row.get("module_code", ""),
                "filename": plan_row.get("current_name", ""),
                "exception_type": "RENAME_FAILED",
                "description": row.get("detail", "rename failed"),
                "status": "OPEN", "requires_authorisation": "NO",
                "date_recorded": datetime.date.today().isoformat(),
            })
    registry.save()
    registry.log_run({
        "run_id": datetime.datetime.now().strftime("RUN-%Y%m%dT%H%M%S"),
        "run_type": "RECORD RESULTS",
        "date_started": datetime.date.today().isoformat(),
        "date_completed": datetime.date.today().isoformat(),
        "mode": "applied",
        "files_discovered": len(results), "files_renamed": renamed,
        "files_skipped": skipped, "result": "recorded",
    })
    print(f"Recorded {renamed} renames, {skipped} failures.")
    return 0 if skipped == 0 else 1


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    if not argv:
        print(__doc__)
        return 2
    raw = " ".join(argv)
    for name, pattern in COMMAND_PATTERNS:
        match = pattern.match(raw)
        if not match:
            continue
        params = match.groups()
        args = build_parser().parse_args(shlex.split(raw))
        config = Config(os.path.join(PROJECT_ROOT, "Drive-Organisation", "config", "renaming_config.json"))
        registry = Registry(config, base_dir=PROJECT_ROOT)
        if name == "SHOW PROCESSING STATUS":
            return cmd_status(config, registry, args)
        if name == "SCAN NEW MODULES":
            return cmd_scan(config, registry, args, scope="root")
        if name == "SCAN NEW FOLDERS":
            return cmd_scan(config, registry, args, scope="all")
        if name == "REOPEN MODULE":
            return cmd_reopen(config, registry, args, params[0])
        if name == "REOPEN FOLDER ID":
            return cmd_reopen_folder(config, registry, args, params[0])
        if name == "RENAME REMAINING FILES":
            return cmd_remaining(config, registry, args, params[0])
        if name == "BACKUP RENAMING SYSTEM":
            return cmd_backup(config, registry, args)
        if name == "RECORD RESULTS":
            return cmd_record(config, registry, args)
    print(f"Unrecognised command: {raw!r}", file=sys.stderr)
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == "__main__":
    raise SystemExit(main())

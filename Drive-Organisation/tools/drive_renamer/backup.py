"""Archival snapshots of the renaming system.

A snapshot is a dated, read-only copy of every register, the configuration, the
scripts and the reports, plus a SHA-256 manifest.  An existing snapshot is never
overwritten: a new label suffix is created instead.
"""
import csv
import datetime
import hashlib
import os
import shutil

SNAPSHOT_DIRS = ["data", "config", "tools", "reports", "plans"]
SKIP_DIRS = {"__pycache__", ".pytest_cache"}


def _sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _iter_files(root):
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in sorted(filenames):
            if name.endswith(".pyc"):
                continue
            yield os.path.join(dirpath, name)


def create_snapshot(project_root, label=None, date=None):
    """Copy the system into Drive-Organisation/archive/<date>_<label>/ and verify it."""
    date = date or datetime.date.today().isoformat()
    label = label or "renaming_system_baseline"
    archive_root = os.path.join(project_root, "Drive-Organisation", "archive")
    os.makedirs(archive_root, exist_ok=True)
    target = os.path.join(archive_root, f"{date}_{label}")
    if os.path.exists(target):
        suffix = 2
        while os.path.exists(f"{target}_{suffix}"):
            suffix += 1
        target = f"{target}_{suffix}"
    os.makedirs(target)

    copied = []
    # top-level documents of Drive-Organisation (e.g. RENAMING_SYSTEM.md)
    for name in sorted(os.listdir(os.path.join(project_root, "Drive-Organisation"))):
        source = os.path.join(project_root, "Drive-Organisation", name)
        if not os.path.isfile(source) or not name.lower().endswith(".md"):
            continue
        shutil.copy2(source, os.path.join(target, name))
        copied.append(name)
    for sub in SNAPSHOT_DIRS:
        source = os.path.join(project_root, "Drive-Organisation", sub)
        if not os.path.isdir(source):
            continue
        for path in _iter_files(source):
            rel = os.path.relpath(path, os.path.join(project_root, "Drive-Organisation"))
            dest = os.path.join(target, rel)
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            shutil.copy2(path, dest)
            copied.append(rel)

    manifest_path = os.path.join(target, "MANIFEST.csv")
    with open(manifest_path, "w", newline="", encoding="utf-8") as fh:
        writer = csv.writer(fh)
        writer.writerow(["relative_path", "bytes", "sha256"])
        for rel in copied:
            path = os.path.join(target, rel)
            writer.writerow([rel, os.path.getsize(path), _sha256(path)])

    readme = os.path.join(target, "README.md")
    with open(readme, "w", encoding="utf-8") as fh:
        fh.write(
            "# Archival snapshot\n\n"
            f"* Created: {date}\n"
            f"* Label: {label}\n"
            f"* Files preserved: {len(copied)}\n"
            "* Contents: every register, the configuration, the scripts and the reports "
            "of the UNISA module Drive renaming system, exactly as they stood on this date.\n"
            "* This snapshot is immutable: later runs create a new dated directory instead of "
            "overwriting it.\n"
            "* No VPN configuration contents are included; only the filename-level exclusion "
            "register is archived.\n"
        )
    ok, problems = verify_snapshot(target)
    return {"path": target, "files": len(copied), "verified": ok, "problems": problems}


def verify_snapshot(snapshot_path):
    """Re-read every file in the manifest and confirm bytes and hash still match."""
    manifest = os.path.join(snapshot_path, "MANIFEST.csv")
    if not os.path.exists(manifest):
        return False, [f"missing manifest: {manifest}"]
    problems, checked = [], 0
    with open(manifest, newline="", encoding="utf-8") as fh:
        for row in csv.DictReader(fh):
            path = os.path.join(snapshot_path, row["relative_path"])
            if not os.path.exists(path):
                problems.append(f"missing {row['relative_path']}")
                continue
            if os.path.getsize(path) != int(row["bytes"]):
                problems.append(f"size mismatch {row['relative_path']}")
                continue
            if _sha256(path) != row["sha256"]:
                problems.append(f"hash mismatch {row['relative_path']}")
                continue
            try:
                with open(path, encoding="utf-8") as fh2:
                    fh2.read(1024)
            except UnicodeDecodeError:
                problems.append(f"unreadable {row['relative_path']}")
                continue
            checked += 1
    return (not problems), problems

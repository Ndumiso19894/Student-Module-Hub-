"""Incremental planning engine.

The engine is read-only by construction: it accepts a listing snapshot plus the
registries and returns plan rows.  It has no Drive client.  Applying a plan is a
separate, explicitly authorised step performed outside this module.
"""
import json
import os
import re
from dataclasses import dataclass, field

import naming
from registry import (
    FOLDER_STATUS_EMPTY, FOLDER_STATUS_PROCESSED, FOLDER_STATUS_PROTECTED,
    FOLDER_STATUS_VPN, today,
)

ACTION_RENAME = "RENAME"
ACTION_SKIP_REGISTERED = "SKIP_ALREADY_REGISTERED"
ACTION_SKIP_CONFORMING = "SKIP_ALREADY_CONFORMING"
ACTION_SKIP_VPN = "SKIP_VPN_EXCLUDED"
ACTION_SKIP_PROTECTED = "SKIP_PROTECTED"
ACTION_SKIP_OOS = "SKIP_OUT_OF_SCOPE"
ACTION_REVIEW_CONTENT = "REVIEW_NEEDS_CONTENT"
ACTION_REVIEW_DUPLICATE = "REVIEW_REGISTERED_ELSEWHERE"


class DriveNotAvailable(RuntimeError):
    """Raised if any code path tries to mutate Drive during planning."""


@dataclass
class Folder:
    id: str
    name: str
    parent_id: str = ""


@dataclass
class FileItem:
    id: str
    name: str
    parent_id: str
    size: str = ""


@dataclass
class Listing:
    root_id: str
    folders: list = field(default_factory=list)
    files: list = field(default_factory=list)

    @classmethod
    def from_dict(cls, data):
        return cls(
            root_id=data.get("root_id", ""),
            folders=[Folder(**f) for f in data.get("folders", [])],
            files=[FileItem(**f) for f in data.get("files", [])],
        )

    @classmethod
    def from_json_file(cls, path):
        with open(path, encoding="utf-8") as fh:
            return cls.from_dict(json.load(fh))

    def folder(self, folder_id):
        for folder in self.folders:
            if folder.id == folder_id:
                return folder
        return None

    def folders_under(self, folder_id):
        return [f for f in self.folders if f.parent_id == folder_id]

    def files_under(self, folder_id):
        return [f for f in self.files if f.parent_id == folder_id]


def root_scope(listing, root_id):
    """Folders that sit directly beneath the Drive root."""
    return [f for f in listing.folders if f.parent_id == root_id]


class Engine:
    def __init__(self, config, registry):
        self.config = config
        self.registry = registry
        self.applied = []  # populated only by apply(), never by planning

    # ------------------------------------------------------------------ scope
    def _folder_path(self, listing, folder_id):
        parts, current, guard = [], folder_id, 0
        while current and guard < 12:
            folder = listing.folder(current)
            if folder is None:
                break
            parts.append(folder.name)
            current = folder.parent_id
            guard += 1
        return "/".join(reversed(parts)) or folder_id

    def _module_for_folder(self, listing, folder):
        """Module code from the folder name, else from the nearest ancestor."""
        current, guard = folder, 0
        while current is not None and guard < 12:
            match = re.search(self.config.data["naming_convention"]["module_code_regex"], current.name or "")
            if match:
                return match.group(1)
            current = listing.folder(current.parent_id)
            guard += 1
        return "UNASSIGNED"

    def _skip_reason_for_folder(self, folder):
        if folder.id in self.config.exclusions["vpn_folder_ids"] or naming.in_vpn_folder(folder.name, self.config):
            return ACTION_SKIP_VPN, "VPN/proxy folder is permanently excluded"
        if folder.id in self.config.exclusions["system_folder_ids"]:
            return ACTION_SKIP_OOS, "Internal collector folder is outside the study library"
        if folder.id in self.config.exclusions["protected_application_folder_ids"]:
            return ACTION_SKIP_PROTECTED, "Application artefacts are protected"
        if self.registry.folder_is_processed(folder.id):
            row = self.registry.folders.get(folder.id)
            return ACTION_SKIP_REGISTERED, f"Folder already processed on {row['date_processed']} - {row['status']}"
        if self.registry.folder_is_excluded(folder.id):
            return ACTION_SKIP_PROTECTED, "Folder is registered as excluded"
        return None, ""

    def new_folders(self, listing, scope="all"):
        """Folders not present in the processed-folder registry (recursive under root)."""
        candidates = listing.folders if scope == "all" else root_scope(listing, listing.root_id or self.config.root_id)
        discovered, skipped = [], []
        for folder in candidates:
            action, reason = self._skip_reason_for_folder(folder)
            if action:
                skipped.append((folder, action, reason))
            else:
                discovered.append(folder)
        return discovered, skipped

    # ------------------------------------------------------------- file plans
    def plan_file(self, item, folder, module, authorised=False):
        base = {
            "file_id": item.id,
            "folder_id": folder.id if folder else item.parent_id,
            "folder_path": self._folder_path(self._listing, folder.id) if folder else "",
            "module_code": module,
            "current_name": item.name,
            "proposed_name": "",
            "authorised": "YES" if authorised else "NO",
        }
        if naming.is_vpn_file(item.name, self.config):
            return dict(base, action=ACTION_SKIP_VPN, reason="VPN configuration payload - permanently excluded")
        if self.registry.file_is_protected(item.id):
            if not authorised:
                row = self.registry.files.get(item.id)
                return dict(base, action=ACTION_SKIP_REGISTERED,
                            reason=f"File already registered ({row['processing_status']}) and protected from reprocessing")
            # authorised reopen: still never re-rename an already-renamed file
            row = self.registry.files.get(item.id)
            if row["processing_status"] == "RENAMED":
                return dict(base, action=ACTION_SKIP_REGISTERED,
                            reason="Authorised reopen, but this file is already renamed - no further change")
        if naming.is_conforming(item.name, module if module != "UNASSIGNED" else None):
            return dict(base, action=ACTION_SKIP_CONFORMING, reason="Name already matches the convention")
        if naming.needs_identification(item.name):
            return dict(base, action=ACTION_REVIEW_CONTENT,
                        reason="Filename carries no usable title; content extraction required before renaming")
        return dict(base, action=ACTION_RENAME, reason="Opaque filename; title derivable from the name itself")

    def plan_folder(self, listing, folder, authorised=False):
        self._listing = listing
        module = self._module_for_folder(listing, folder)
        rows = []
        for item in listing.files_under(folder.id):
            row = self.plan_file(item, folder, module, authorised=authorised)
            if row["action"] == ACTION_RENAME:
                other = self._registered_elsewhere(item.id, folder.id)
                if other:
                    row = dict(row, action=ACTION_REVIEW_DUPLICATE,
                               reason=f"File ID already registered in folder {other} - not processed again")
            rows.append(row)
        return rows

    def _registered_elsewhere(self, file_id, folder_id):
        row = self.registry.files.get(file_id)
        if row and row["folder_id"] and row["folder_id"] != folder_id:
            return row["folder_id"]
        return None

    def plan_new_folders(self, listing, scope="all"):
        discovered, skipped = self.new_folders(listing, scope=scope)
        rows, results = [], []
        for folder, action, reason in skipped:
            results.append({"folder_id": folder.id, "folder_name": folder.name,
                            "folder_path": self._folder_path(listing, folder.id),
                            "action": action, "reason": reason})
        for folder in discovered:
            plan = self.plan_folder(listing, folder)
            results.append({"folder_id": folder.id, "folder_name": folder.name,
                            "folder_path": self._folder_path(listing, folder.id),
                            "action": "PROCESS", "reason": "New folder"})
            rows.extend(plan)
        return {"folders": results, "files": rows}

    # --------------------------------------------------------------- reopening
    def plan_reopen_module(self, module_code):
        """Explicitly reopened module: only that module's outstanding items are considered."""
        code = module_code.strip().upper()
        known = {r["module_code"] for r in self.registry.files.rows}
        if code not in known:
            raise ValueError(f"Module {code} is not in the registry; reopen requires a known module")
        rows, unfinished = [], []
        for row in self.registry.files_in_module(code):
            if row["processing_status"] != "RENAMED":
                unfinished.append({
                    "file_id": row["file_id"], "current_name": row["current_filename"],
                    "processing_status": row["processing_status"],
                    "reason": "Previously unfinished / manual review - reopened because you authorised it",
                    "authorised": "YES",
                })
        return {"module": code, "outstanding": unfinished, "plan": rows}

    def plan_remaining_files(self, module_code, authorisations):
        code = module_code.strip().upper()
        if code not in {a.get("module", "").upper() for a in authorisations if a.get("active")}:
            raise PermissionError(
                f"RENAME REMAINING FILES: {code} requires an explicit authorisation. "
                f"Run 'REOPEN MODULE: {code}' first."
            )
        return self.plan_reopen_module(code)


def load_authorisations(config):
    path = config.config_path("authorisations")
    if not os.path.exists(path):
        return []
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def save_authorisations(config, records):
    with open(config.config_path("authorisations"), "w", encoding="utf-8") as fh:
        json.dump(records, fh, indent=2)


def add_authorisation(config, module_code, command, scope_note=""):
    records = load_authorisations(config)
    record = {
        "module": module_code.strip().upper(),
        "command": command,
        "granted": today(),
        "active": True,
        "scope_note": scope_note,
    }
    for existing in records:
        if existing["module"] == record["module"] and existing["active"]:
            existing.update(record)
            break
    else:
        records.append(record)
    save_authorisations(config, records)
    return record

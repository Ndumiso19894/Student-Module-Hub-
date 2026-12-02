"""CSV registries: the permanent memory of what has already been processed.

Every registry is keyed on immutable Google Drive IDs.  Filenames are stored for
human readability only and are never used as an identity.
"""
import csv
import datetime
import os

FOLDER_STATUS_PROCESSED = "PROCESSED \u2014 DO NOT REPROCESS AUTOMATICALLY"
FOLDER_STATUS_VPN = "EXCLUDED \u2014 VPN CONFIGURATION"
FOLDER_STATUS_PROTECTED = "PROTECTED \u2014 APPLICATION ARTEFACTS"
FOLDER_STATUS_EMPTY = "CLOSED \u2014 EMPTY"
FOLDER_STATUS_ROOT = "ROOT \u2014 NEVER PROCESSED AS A FOLDER"
FOLDER_STATUS_SYSTEM = "EXCLUDED \u2014 SYSTEM FOLDER"
FOLDER_STATUS_OOS = "CLOSED \u2014 OUT OF SCOPE (PROJECT DATA)"

FOLDER_COLUMNS = [
    "folder_id", "parent_folder_id", "folder_name", "folder_path", "module_code",
    "status", "date_processed", "processing_result", "files_processed",
    "files_renamed", "verification_status", "protected_from_reprocessing",
    "protection_reason",
]

FILE_COLUMNS = [
    "file_id", "folder_id", "folder_path", "module_code", "original_filename",
    "current_filename", "document_type", "processing_status", "date_processed",
    "processing_result", "verification_status", "protected_from_reprocessing",
    "protection_reason",
]

MASTER_COLUMNS = [
    "item_type", "item_id", "file_id", "folder_id", "parent_folder_id",
    "module_code", "original_filename", "current_filename", "document_type",
    "processing_status", "date_processed", "processing_result",
    "verification_status", "protected_from_reprocessing", "protection_reason",
    "batch_reference",
]

EXCEPTION_COLUMNS = [
    "exception_id", "file_id", "folder_id", "module_code", "filename",
    "exception_type", "description", "status", "requires_authorisation",
    "date_recorded", "last_reviewed", "notes",
]

HISTORY_COLUMNS = [
    "run_id", "run_type", "date_started", "date_completed", "mode",
    "folders_discovered", "folders_processed", "files_discovered",
    "files_renamed", "files_skipped", "exceptions_raised", "result", "notes",
]


def today():
    return datetime.date.today().isoformat()


class CsvTable:
    """Minimal, strict CSV table.  Header order is enforced on load."""

    def __init__(self, path, columns, key=None):
        self.path = path
        self.columns = columns
        self.key = key
        self.rows = []
        if os.path.exists(path):
            with open(path, newline="", encoding="utf-8-sig") as fh:
                reader = csv.DictReader(fh)
                header = reader.fieldnames or []
                self.rows = [{c: (r.get(c) or "") for c in columns} for r in reader]
                self.extra_columns = [c for c in header if c not in columns]

    def __len__(self):
        return len(self.rows)

    def get(self, *key_values):
        if not self.key:
            raise RuntimeError(f"{self.path} has no key")
        target = tuple(str(k) for k in key_values)
        for row in self.rows:
            if tuple(row[c] for c in self.key) == target:
                return row
        return None

    def contains(self, *key_values):
        return self.get(*key_values) is not None

    def upsert(self, row):
        for column in self.columns:
            row.setdefault(column, "")
        if self.key:
            existing = self.get(*[row[c] for c in self.key])
            if existing is not None:
                existing.update({c: row[c] for c in self.columns})
                return existing
        self.rows.append({c: row.get(c, "") for c in self.columns})
        return row

    def save(self):
        os.makedirs(os.path.dirname(os.path.abspath(self.path)), exist_ok=True)
        with open(self.path, "w", newline="", encoding="utf-8") as fh:
            writer = csv.DictWriter(fh, fieldnames=self.columns, extrasaction="ignore")
            writer.writeheader()
            writer.writerows(self.rows)


class Registry:
    """All permanent registries in one object."""

    def __init__(self, config, base_dir=None):
        self.config = config
        self.base_dir = base_dir
        self.folders = CsvTable(self._p("processed_folder_registry"), FOLDER_COLUMNS, key=("folder_id",))
        self.files = CsvTable(self._p("processed_file_registry"), FILE_COLUMNS, key=("file_id",))
        self.master = CsvTable(self._p("master_registry"), MASTER_COLUMNS, key=("item_type", "item_id"))
        self.exceptions = CsvTable(self._p("exceptions_registry"), EXCEPTION_COLUMNS, key=("exception_id",))
        self.history = CsvTable(self._p("processing_history"), HISTORY_COLUMNS, key=None)

    def _p(self, key):
        rel = self.config.config_path(key)
        if self.base_dir is None:
            return rel
        # config paths are repository-relative
        return os.path.join(self.base_dir, rel)

    # -- protection queries ----------------------------------------------------
    def folder_is_processed(self, folder_id):
        row = self.folders.get(folder_id)
        if row is None:
            return False
        return row["protected_from_reprocessing"] == "YES" and row["status"] in (
            FOLDER_STATUS_PROCESSED, FOLDER_STATUS_EMPTY, FOLDER_STATUS_OOS,
            FOLDER_STATUS_PROTECTED,
        )

    def folder_is_excluded(self, folder_id):
        row = self.folders.get(folder_id)
        if row is None:
            return folder_id in self.config.exclusions["vpn_folder_ids"]
        return row["status"] in (
            FOLDER_STATUS_VPN, FOLDER_STATUS_SYSTEM, FOLDER_STATUS_PROTECTED,
        )

    def file_is_protected(self, file_id):
        row = self.files.get(file_id)
        return bool(row) and row["protected_from_reprocessing"] == "YES"

    def files_in_module(self, module_code):
        code = module_code.strip().upper()
        return [r for r in self.files.rows if r["module_code"] == code]

    # -- writes ----------------------------------------------------------------
    def register_file(self, row):
        self.files.upsert(row)
        self.master.upsert({
            "item_type": "FILE",
            "item_id": row["file_id"],
            "file_id": row["file_id"],
            "folder_id": row.get("folder_id", ""),
            "parent_folder_id": row.get("folder_id", ""),
            "module_code": row.get("module_code", ""),
            "original_filename": row.get("original_filename", ""),
            "current_filename": row.get("current_filename", ""),
            "document_type": row.get("document_type", ""),
            "processing_status": row.get("processing_status", ""),
            "date_processed": row.get("date_processed", ""),
            "processing_result": row.get("processing_result", ""),
            "verification_status": row.get("verification_status", ""),
            "protected_from_reprocessing": row.get("protected_from_reprocessing", ""),
            "protection_reason": row.get("protection_reason", ""),
            "batch_reference": row.get("batch_reference", ""),
        })

    def register_folder(self, row):
        self.folders.upsert(row)
        self.master.upsert({
            "item_type": "FOLDER",
            "item_id": row["folder_id"],
            "file_id": "",
            "folder_id": row["folder_id"],
            "parent_folder_id": row.get("parent_folder_id", ""),
            "module_code": row.get("module_code", ""),
            "original_filename": "",
            "current_filename": row.get("folder_name", ""),
            "document_type": "Folder",
            "processing_status": row.get("status", ""),
            "date_processed": row.get("date_processed", ""),
            "processing_result": row.get("processing_result", ""),
            "verification_status": row.get("verification_status", ""),
            "protected_from_reprocessing": row.get("protected_from_reprocessing", ""),
            "protection_reason": row.get("protection_reason", ""),
            "batch_reference": "",
        })

    def add_exception(self, item):
        existing = [r for r in self.exceptions.rows
                    if r["file_id"] == item.get("file_id", "") and r["exception_type"] == item["exception_type"]]
        if existing:
            existing[0].update({k: v for k, v in item.items() if k in EXCEPTION_COLUMNS})
            return existing[0]
        if not item.get("exception_id"):
            item["exception_id"] = f"E{len(self.exceptions.rows) + 1:04d}"
        self.exceptions.upsert(item)
        return item

    def log_run(self, row):
        for column in HISTORY_COLUMNS:
            row.setdefault(column, "")
        self.history.rows.append({c: row.get(c, "") for c in HISTORY_COLUMNS})
        self.history.save()
        return row

    def save(self):
        self.folders.save()
        self.files.save()
        self.master.save()
        self.exceptions.save()
        self.history.save()

    # -- status ----------------------------------------------------------------
    def summary(self):
        from collections import Counter
        return {
            "folders_registered": len(self.folders),
            "folders_by_status": dict(Counter(r["status"] for r in self.folders.rows)),
            "files_registered": len(self.files),
            "files_by_status": dict(Counter(r["processing_status"] for r in self.files.rows)),
            "files_by_module": dict(Counter(r["module_code"] for r in self.files.rows).most_common()),
            "protected_files": sum(1 for r in self.files.rows if r["protected_from_reprocessing"] == "YES"),
            "protected_folders": sum(1 for r in self.folders.rows if r["protected_from_reprocessing"] == "YES"),
            "exceptions_open": sum(1 for r in self.exceptions.rows if r["status"] == "OPEN"),
            "runs_logged": len(self.history),
        }

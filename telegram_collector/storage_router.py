"""Strict MEGA4 -> MEGA9 routing for newly collected Telegram documents.

Google Drive remains available for separate assets such as thumbnails, but is
never a document-upload destination. MEGA1-3 are intentionally excluded.
"""
from __future__ import annotations

import json
import os
import time
from datetime import datetime, timezone
from pathlib import PurePosixPath


class StorageRouter:
    def __init__(self, supabase_request, run_rclone, primary_remote, reserve_bytes=1073741824):
        self.supabase_request = supabase_request
        self.run_rclone = run_rclone
        self.primary_remote = primary_remote.rstrip("/")
        self.default_reserve_bytes = max(0, int(reserve_bytes))
        self.feature_mode = os.getenv("MULTI_DRIVE_STORAGE_ENABLED", "auto").strip().lower()
        self.enabled = self.feature_mode in {"1", "true", "yes", "auto"}
        self._usage_cache = {}
        self._accounts_cache = None
        self.index_complete = True

    def activate(self):
        """Load storage rows; strict mode never falls back to Google Drive."""
        if self.feature_mode in {"0", "false", "no", "off"}:
            self.enabled = False
            return False
        try:
            self._accounts_cache = self._load_account_rows()
        except Exception as error:
            if self.feature_mode == "auto":
                print(f"Multi-Drive storage is not configured yet; keeping the existing primary Drive: {error}")
                self.enabled = False
                return False
            raise
        eligible = [row for row in self._accounts_cache if row.get("provider") == "mega" and str(row.get("rclone_remote_name") or "").strip().rstrip("/") in {"mega4:", "mega5:", "mega6:", "mega7:", "mega8:", "mega9:"}]
        if not eligible:
            self.enabled = False
            raise RuntimeError("Strict document routing requires at least one connected MEGA4-MEGA9 account; Google Drive fallback is disabled.")
        self.enabled = True
        print("Strict document routing active: MEGA4 through MEGA9 in priority order. Google Drive and MEGA1-3 are excluded.")
        return True

    def _load_account_rows(self):
        rows = self.supabase_request(
            "GET",
            "storage_accounts",
            params={
                "select": "id,provider,account_label,folder_id,rclone_remote_name,priority,reserve_bytes,quota_bytes,enabled,is_primary,connection_status",
                "enabled": "eq.true",
                "connection_status": "eq.connected",
                "order": "priority.asc,created_at.asc",
            },
        )
        return rows or []

    def _accounts(self):
        if not self.enabled:
            return []
        rows = self._accounts_cache if self._accounts_cache is not None else self._load_account_rows()
        by_remote = {}
        for row in rows:
            remote = str(row.get("rclone_remote_name") or "").strip().rstrip("/")
            if row.get("provider") != "mega" or remote not in {"mega4:", "mega5:", "mega6:", "mega7:", "mega8:", "mega9:"}:
                continue
            by_remote[remote] = {
                "id": row.get("id"),
                "label": row.get("account_label") or ("MEGA Account " + remote[4]),
                "provider": "mega",
                "root": remote + "student-module-hub",
                "priority": int(row.get("priority") or int(remote[4])),
                "reserve": max(0, int(row.get("reserve_bytes") or 0)),
                "is_primary": False,
            }
        return sorted(by_remote.values(), key=lambda account: (account["priority"], account["root"]))

    def existing_md5_hashes(self):
        """Index secondary Drive hashes; failed listings remain retryable next run."""
        hashes = set()
        self.index_complete = True
        for account in self._accounts():
            if account["is_primary"]:
                continue
            if account.get("provider") == "mega":
                # MEGA does not expose rclone content hashes. SHA-256 records in
                # telegram_document_storage remain authoritative for app uploads.
                self.index_complete = False
                continue
            entries = None
            for attempt in range(3):
                try:
                    result = self.run_rclone(
                        "lsjson", account["root"], "--recursive", "--hash", check=False
                    )
                    if result.returncode == 0:
                        entries = json.loads(result.stdout or "[]")
                        break
                    detail = result.stderr[-500:]
                except Exception as error:
                    detail = str(error)[:500]
                print(f"Drive hash index attempt {attempt + 1}/3 failed for {account['label']}: {detail}")
                if attempt < 2:
                    time.sleep(2 ** (attempt + 1))
            if entries is None:
                self.index_complete = False
                print(f"Could not index existing files in {account['label']}; the next collector run will retry.")
                continue
            for entry in entries:
                if entry.get("IsDir"):
                    continue
                md5 = str((entry.get("Hashes") or {}).get("MD5") or "").lower()
                if len(md5) == 32:
                    hashes.add(md5)
        return hashes

    def _available_bytes(self, account):
        # rclone's quota command is account-scoped; the configured root may
        # include the primary account's student-module-hub folder suffix.
        usage_remote = account["root"].split(":", 1)[0] + ":"
        cached = self._usage_cache.get(usage_remote)
        now = datetime.now(timezone.utc).timestamp()
        if cached and now - cached["checked_at"] < 60:
            return cached["free"]
        result = self.run_rclone("about", usage_remote, "--json", check=False)
        if result.returncode:
            raise RuntimeError(
                f"Could not check storage for {account['label']}: {result.stderr[-1000:]}"
            )
        try:
            usage = json.loads(result.stdout or "{}")
            free = int(usage.get("free", 0))
            total = int(usage.get("total", 0) or 0)
            used = int(usage.get("used", 0) or 0)
        except (TypeError, ValueError, json.JSONDecodeError) as error:
            raise RuntimeError(f"Storage provider returned invalid quota information for {account['label']}.") from error
        if account.get("provider") == "mega":
            # MEGA must report a positive, internally consistent quota.
            if total <= 0 or free <= 0 or free > total or used < 0 or used > total:
                raise RuntimeError(f"Storage provider returned unverifiable quota information for {account['label']}.")
        else:
            raise RuntimeError("Non-MEGA document destinations are prohibited.")
        self._usage_cache[usage_remote] = {
            "free": free, "total": total, "used": used, "checked_at": now,
        }
        if account.get("id"):
            self.supabase_request(
                "PATCH",
                "storage_accounts",
                {
                    "total_bytes": total or None,
                    "used_bytes": used or None,
                    "free_bytes": free,
                    "last_verified_at": datetime.now(timezone.utc).isoformat(),
                    "last_error": "",
                },
                {"id": f"eq.{account['id']}"},
            )
        return free

    def _choose_account(self, file_size):
        accounts = self._accounts()
        if not accounts:
            raise RuntimeError("Multi-Drive storage is enabled but no usable storage accounts are configured.")
        checked = []
        for account in accounts:
            try:
                free = self._available_bytes(account)
            except Exception as error:
                checked.append(f"{account['label']}: unavailable ({error})")
                continue
            required = int(file_size) + account["reserve"]
            if free >= required:
                print(
                    f"Storage destination: {account['label']} "
                    f"({free} bytes free; {account['reserve']} bytes reserved)."
                )
                return account
            checked.append(
                f"{account['label']}: {free} bytes free, {required} required including reserve"
            )
        raise RuntimeError("No connected storage provider has enough available space. " + "; ".join(checked))

    def _existing_record(self, sha256):
        rows = self.supabase_request(
            "GET",
            "telegram_document_storage",
            params={
                "select": "id,storage_account_id,remote_path,relative_path,file_name,file_size_bytes,md5,upload_status",
                "sha256": f"eq.{sha256}",
                "limit": "1",
            },
        )
        return rows[0] if rows else None

    def _mark(self, sha256, fields):
        self.supabase_request(
            "PATCH",
            "telegram_document_storage",
            fields,
            {"sha256": f"eq.{sha256}"},
        )

    def upload(self, local_file, relative_path, file_name, file_size, md5, sha256,
               telegram_chat_id=None, telegram_message_id=None):
        """Upload once to a stable destination; retries reuse the original destination."""
        existing = self._existing_record(sha256)
        if existing and existing.get("upload_status") == "stored":
            if str(existing.get("relative_path") or "") == str(relative_path):
                return {"stored": False, "duplicate": True, "remote_path": existing.get("remote_path")}
            mapped = self.supabase_request(
                "GET", "telegram_document_locations",
                params={"select": "remote_path", "sha256": f"eq.{sha256}",
                        "relative_path": f"eq.{relative_path}", "limit": "1"},
            )
            if mapped:
                return {"stored": False, "duplicate": True, "remote_path": mapped[0].get("remote_path")}
            source_path = str(existing.get("remote_path") or "")
            source_remote = source_path.split(":", 1)[0] + ":" if ":" in source_path else ""
            if source_remote not in {"mega4:", "mega5:", "mega6:", "mega7:", "mega8:", "mega9:"}:
                raise RuntimeError("Existing duplicate is not stored on an approved MEGA account; refusing an unsafe copy.")
            account = self._choose_account(file_size)
            requested = PurePosixPath(relative_path)
            remote_folder = str(PurePosixPath(account["root"]) / requested.parent)
            self.run_rclone("mkdir", remote_folder)
            destination = str(PurePosixPath(account["root"]) / requested)
            probe = self.run_rclone("lsjson", destination, check=False)
            if probe.returncode == 0 and (probe.stdout or "").strip() not in {"", "[]"}:
                raise RuntimeError("The destination filename already exists but has no matching module-location record; refusing to overwrite it.")
            self.run_rclone("copyto", source_path, destination)
            location_payload = {
                "sha256": sha256, "relative_path": str(relative_path),
                "remote_path": destination, "storage_account_id": account["id"],
                "file_name": str(PurePosixPath(relative_path).name),
                "file_size_bytes": int(file_size), "md5": md5,
            }
            self.supabase_request(
                "POST", "telegram_document_locations", location_payload,
                {"on_conflict": "sha256,relative_path"},
                "resolution=ignore-duplicates,return=minimal",
            )
            print(f"Reused existing MEGA object for additional module folder: {relative_path}")
            return {"stored": True, "duplicate": False, "reused": True, "remote_path": destination}

        if existing:
            account_id = existing.get("storage_account_id")
            remote_path = str(existing.get("remote_path") or "")
            remote_name = remote_path.split(":", 1)[0] + ":" if ":" in remote_path else ""
            if remote_name not in {"mega4:", "mega5:", "mega6:", "mega7:", "mega8:", "mega9:"}:
                raise RuntimeError(
                    "This document has an unfinished upload record outside MEGA4-MEGA9. "
                    "It was not retried to Google Drive; review or migrate that record separately."
                )
            if not remote_path:
                raise RuntimeError("A previous upload record has no destination path; refusing to create a second copy.")
            # If the prior attempt reached Drive but failed before the database update,
            # the deterministic destination already exists. Reuse it rather than routing elsewhere.
            probe = self.run_rclone("lsjson", remote_path, check=False)
            if probe.returncode == 0 and (probe.stdout or "").strip() not in {"", "[]"}:
                self._mark(sha256, {"upload_status": "stored", "uploaded_at": datetime.now(timezone.utc).isoformat(), "last_error": ""})
                return {"stored": False, "duplicate": True, "remote_path": remote_path}
            self._mark(sha256, {"upload_status": "uploading", "last_error": ""})
        else:
            account = self._choose_account(file_size)
            requested_path = PurePosixPath(relative_path)
            remote_folder = str(PurePosixPath(account["root"]) / requested_path.parent)
            self.run_rclone("mkdir", remote_folder)
            listing = None
            for attempt in range(3):
                candidate = self.run_rclone("lsf", remote_folder, "--files-only", check=False)
                if candidate.returncode == 0:
                    listing = candidate
                    break
                print(f"Destination folder listing attempt {attempt + 1}/3 failed for {account['label']}: {candidate.stderr[-500:]}")
                if attempt < 2:
                    time.sleep(2 ** (attempt + 1))
            target_name = requested_path.name
            stem = PurePosixPath(target_name).stem
            suffix = PurePosixPath(target_name).suffix
            message_tag = str(telegram_message_id or "telegram")
            if listing is None:
                # A stable message-ID name avoids overwriting unrelated files when
                # Drive's folder listing API is temporarily unavailable.
                target_name = f"{stem}_message_{message_tag}{suffix}"
                print(f"WARNING: Folder listing unavailable on {account['label']}; using {target_name}.")
            else:
                existing_names = {line.strip() for line in listing.stdout.splitlines() if line.strip()}
                if target_name in existing_names:
                    target_name = f"{stem}_message_{message_tag}{suffix}"
                    counter = 2
                    while target_name in existing_names:
                        target_name = f"{stem}_message_{message_tag}_{counter}{suffix}"
                        counter += 1
            relative_path = str(requested_path.parent / target_name)
            file_name = target_name
            remote_path = str(PurePosixPath(account["root"]) / relative_path)
            if account["id"]:
                payload = {
                    "sha256": sha256,
                    "md5": md5,
                    "file_name": file_name,
                    "relative_path": relative_path,
                    "file_size_bytes": int(file_size),
                    "storage_account_id": account["id"],
                    "remote_path": remote_path,
                    "telegram_chat_id": str(telegram_chat_id) if telegram_chat_id is not None else None,
                    "telegram_message_id": int(telegram_message_id) if telegram_message_id is not None else None,
                    "upload_status": "uploading",
                    "last_error": "",
                }
                self.supabase_request(
                    "POST",
                    "telegram_document_storage",
                    payload,
                    {"on_conflict": "sha256"},
                    "resolution=ignore-duplicates,return=minimal",
                )

        try:
            self.run_rclone("copyto", str(local_file), remote_path)
        except Exception as error:
            if not existing and account.get("id"):
                self._mark(sha256, {"upload_status": "failed", "last_error": str(error)[:1000]})
            elif existing:
                self._mark(sha256, {"upload_status": "failed", "last_error": str(error)[:1000]})
            raise

        uploaded_at = datetime.now(timezone.utc).isoformat()
        storage_account_id = existing.get("storage_account_id") if existing else account.get("id")
        if storage_account_id:
            self._mark(sha256, {"upload_status": "stored", "uploaded_at": uploaded_at, "last_error": ""})
            self.supabase_request(
                "PATCH",
                "storage_accounts",
                {
                    "last_used_at": uploaded_at,
                    "last_upload_at": uploaded_at,
                    "last_upload_file_name": file_name,
                },
                {"id": f"eq.{storage_account_id}"},
            )
        usage_remote = remote_path.split(":", 1)[0] + ":"
        if usage_remote in self._usage_cache:
            self._usage_cache[usage_remote]["free"] = max(0, self._usage_cache[usage_remote]["free"] - int(file_size))
            self._usage_cache[usage_remote]["used"] += int(file_size)
        return {"stored": True, "duplicate": False, "remote_path": remote_path}

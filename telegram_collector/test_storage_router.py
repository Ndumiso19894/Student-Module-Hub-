"""Dry-run tests for MEGA-first storage routing. No remote files are written."""
import json
import subprocess
import unittest

from storage_router import StorageRouter

GIB = 1024 ** 3


class StorageRouterPriorityTests(unittest.TestCase):
    def setUp(self):
        self.rows = [
            {
                "id": "mega-account",
                "provider": "mega",
                "account_label": "MEGA",
                "rclone_remote_name": "mega:",
                "priority": 4,
                "reserve_bytes": GIB,
                "is_primary": False,
            },
            {
                "id": "mega-account-2",
                "provider": "mega",
                "account_label": "MEGA Account 2",
                "rclone_remote_name": "mega2:",
                "priority": 5,
                "reserve_bytes": GIB,
                "is_primary": False,
            },
            {
                "id": "primary-drive",
                "provider": "google_drive",
                "account_label": "Primary Google Drive",
                "rclone_remote_name": "gdrive_imports:",
                "priority": 1,
                "reserve_bytes": GIB,
                "is_primary": True,
            },
        ]
        self.quota = {
            "mega:": {"free": 10 * GIB, "total": 20 * GIB, "used": 10 * GIB},
            "mega2:": {"free": 8 * GIB, "total": 20 * GIB, "used": 12 * GIB},
            "gdrive_imports:": {"free": 15 * GIB, "total": 20 * GIB, "used": 5 * GIB},
        }
        self.calls = []

        def fake_rclone(*args, **kwargs):
            self.calls.append(args)
            if args[0] == "about":
                value = self.quota.get(args[1])
                if value is None:
                    return subprocess.CompletedProcess(args, 1, "", "quota unavailable")
                return subprocess.CompletedProcess(args, 0, json.dumps(value), "")
            return subprocess.CompletedProcess(args, 0, "[]", "")

        self.router = StorageRouter(
            supabase_request=lambda *args, **kwargs: [],
            run_rclone=fake_rclone,
            primary_remote="gdrive:student-module-hub",
        )
        self.router.enabled = True
        self.router._accounts_cache = self.rows

    def test_valid_mega_quota_selects_mega_before_primary_drive(self):
        selected = self.router._choose_account(5 * 1024 * 1024)
        self.assertEqual(selected["provider"], "mega")
        self.assertEqual(selected["root"], "mega:student-module-hub")
        self.assertEqual([call[0] for call in self.calls], ["about"])

    def test_first_mega_unavailable_falls_back_to_second_mega(self):
        self.quota["mega:"] = None
        selected = self.router._choose_account(5 * 1024 * 1024)
        self.assertEqual(selected["provider"], "mega")
        self.assertEqual(selected["root"], "mega2:student-module-hub")
        self.assertEqual([call[0] for call in self.calls], ["about", "about"])

    def test_drive_is_fallback_only_after_both_mega_accounts_fail(self):
        self.quota["mega:"] = None
        self.quota["mega2:"] = None
        selected = self.router._choose_account(5 * 1024 * 1024)
        self.assertEqual(selected["provider"], "google_drive")
        self.assertEqual(selected["root"], "gdrive_imports:")
        self.assertEqual([call[0] for call in self.calls], ["about", "about", "about"])

    def test_mega_below_reserve_falls_back_to_primary_drive(self):
        self.quota["mega:"] = {
            "free": GIB,
            "total": 20 * GIB,
            "used": 19 * GIB,
        }
        selected = self.router._choose_account(1)
        self.assertEqual(selected["root"], "mega2:student-module-hub")

    def test_invalid_mega_quota_is_rejected_and_falls_back(self):
        self.quota["mega:"] = {
            "free": 30 * GIB,
            "total": 20 * GIB,
            "used": 0,
        }
        selected = self.router._choose_account(1)
        self.assertEqual(selected["root"], "mega2:student-module-hub")

    def test_drive_fallback_keeps_legacy_free_quota_without_total(self):
        self.quota["mega:"] = None
        self.quota["mega2:"] = None
        self.quota["gdrive_imports:"] = {"free": 15 * GIB, "total": 0, "used": 0}
        selected = self.router._choose_account(1024)
        self.assertEqual(selected["provider"], "google_drive")

    def test_routing_selection_never_writes_files(self):
        self.router._choose_account(1024)
        self.assertFalse(any(call[0] in {"mkdir", "copyto", "delete", "move"} for call in self.calls))


if __name__ == "__main__":
    unittest.main()

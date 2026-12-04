import unittest
from unittest.mock import patch

from storage_router import StorageRouter


class FakeResult:
    def __init__(self, stdout="", returncode=0, stderr=""):
        self.stdout = stdout
        self.returncode = returncode
        self.stderr = stderr


class StorageRouterTests(unittest.TestCase):
    def test_prefers_primary_when_reserve_is_available(self):
        calls = []
        def run(*args, check=True):
            calls.append(args)
            if args[0] == "about":
                return FakeResult('{"free": 9000}')
            return FakeResult("[]")
        router = StorageRouter(lambda *a, **k: [], run, "gdrive:student-module-hub", reserve_bytes=1000)
        router.enabled = True
        chosen = router._choose_account(5000)
        self.assertEqual(chosen["root"], "gdrive:student-module-hub")
        self.assertEqual(len([c for c in calls if c[0] == "about"]), 1)

    def test_falls_through_to_next_account_when_primary_below_reserve(self):
        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "storage_accounts":
                return [{
                    "id": "secondary-id", "account_label": "Secondary", "folder_id": "folder",
                    "rclone_remote_name": "gdrive2:", "priority": 2, "reserve_bytes": 100,
                    "enabled": True, "is_primary": False, "connection_status": "connected",
                }]
            return []
        def run(*args, check=True):
            if args[0] == "about" and args[1] == "gdrive:":
                return FakeResult('{"free": 100}')
            if args[0] == "about" and args[1] == "gdrive2:":
                return FakeResult('{"free": 5000}')
            return FakeResult("[]")
        router = StorageRouter(request, run, "gdrive:student-module-hub", reserve_bytes=1000)
        router.enabled = True
        chosen = router._choose_account(1000)
        self.assertEqual(chosen["root"], "gdrive2:")

    def test_first_mega_full_routes_to_second_mega_before_drive(self):
        rows = [
            {"id": "mega-one", "provider": "mega", "account_label": "MEGA Account 1",
             "rclone_remote_name": "mega:", "priority": 4, "reserve_bytes": 100,
             "is_primary": False},
            {"id": "mega-two", "provider": "mega", "account_label": "MEGA Account 2",
             "rclone_remote_name": "mega2:", "priority": 5, "reserve_bytes": 100,
             "is_primary": False},
            {"id": "drive", "provider": "google_drive", "account_label": "Primary Drive",
             "rclone_remote_name": "gdrive_imports:", "priority": 1, "reserve_bytes": 100,
             "is_primary": True},
        ]
        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "storage_accounts":
                return rows
            return []
        def run(*args, check=True):
            if args[0] == "about" and args[1] == "mega:":
                return FakeResult('{"free": 50, "total": 2000, "used": 1950}')
            if args[0] == "about" and args[1] == "mega2:":
                return FakeResult('{"free": 1500, "total": 2000, "used": 500}')
            if args[0] == "about" and args[1] == "gdrive_imports:":
                return FakeResult('{"free": 5000}')
            return FakeResult("[]")
        router = StorageRouter(request, run, "gdrive:student-module-hub")
        router.enabled = True
        router._accounts_cache = rows
        chosen = router._choose_account(1000)
        self.assertEqual(chosen["id"], "mega-two")
        self.assertEqual(chosen["root"], "mega2:student-module-hub")

    def test_reuses_saved_destination_on_retry(self):
        saved = {"id": "record", "storage_account_id": "account", "remote_path": "gdrive2:/BCH2601/Assignments/a.pdf", "upload_status": "failed"}
        requests = []
        def request(method, table, payload=None, params=None, prefer=None):
            requests.append((method, table, payload, params))
            if method == "GET" and table == "telegram_document_storage":
                return [saved]
            return []
        def run(*args, check=True):
            if args[0] == "lsjson":
                return FakeResult("[]")
            return FakeResult()
        router = StorageRouter(request, run, "gdrive:student-module-hub")
        router.enabled = True
        result = router.upload("local.pdf", "BCH2601/Assignments/a.pdf", "a.pdf", 10, "md5", "a" * 64)
        self.assertEqual(result["remote_path"], saved["remote_path"])
        self.assertTrue(any(call[0] == "PATCH" for call in requests))

    def test_indexes_existing_secondary_drive_md5_hashes(self):
        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "storage_accounts":
                return [{
                    "id": "secondary-id", "account_label": "Secondary", "folder_id": "folder",
                    "rclone_remote_name": "gdrive2:", "priority": 2, "reserve_bytes": 100,
                    "enabled": True, "is_primary": False, "connection_status": "connected",
                }]
            return []
        def run(*args, check=True):
            if args[0] == "lsjson":
                return FakeResult('[{"IsDir":false,"Hashes":{"MD5":"0123456789abcdef0123456789abcdef"}}]')
            return FakeResult()
        router = StorageRouter(request, run, "gdrive:student-module-hub")
        router.enabled = True
        self.assertIn("0123456789abcdef0123456789abcdef", router.existing_md5_hashes())


    def test_mega_hash_index_is_skipped_without_marking_index_complete(self):
        mega = {
            "id": "mega-id", "account_label": "MEGA", "provider": "mega",
            "mega_email": "mega@example.com", "rclone_remote_name": "mega:",
            "priority": 2, "reserve_bytes": 100, "enabled": True,
            "is_primary": False, "connection_status": "connected",
        }
        calls = []
        def run(*args, check=True):
            calls.append(args)
            return FakeResult("[]")
        router = StorageRouter(lambda *a, **k: [], run, "gdrive_imports:")
        router.enabled = True
        router._accounts_cache = [mega]
        self.assertEqual(router.existing_md5_hashes(), set())
        self.assertFalse(router.index_complete)
        self.assertFalse(any(call[0] == "lsjson" for call in calls))

    def test_secondary_hash_index_retries_and_remains_incomplete(self):
        account = {
            "id": "secondary-id", "account_label": "Secondary", "folder_id": "folder",
            "rclone_remote_name": "gdrive2:", "priority": 2, "reserve_bytes": 100,
            "enabled": True, "is_primary": False, "connection_status": "connected",
        }
        router = StorageRouter(lambda *a, **k: [], lambda *a, **k: FakeResult(
            returncode=1, stderr="Drive listing unavailable",
        ), "gdrive_imports:")
        router.enabled = True
        router._accounts_cache = [account]
        with patch("storage_router.time.sleep"):
            self.assertEqual(router.existing_md5_hashes(), set())
        self.assertFalse(router.index_complete)

    def test_upload_uses_message_id_name_when_folder_listing_fails(self):
        account = {
            "id": "secondary-id", "account_label": "Secondary", "folder_id": "folder",
            "rclone_remote_name": "gdrive2:", "priority": 2, "reserve_bytes": 100,
            "enabled": True, "is_primary": False, "connection_status": "connected",
        }
        calls = []
        def request(method, table, payload=None, params=None, prefer=None):
            calls.append((method, table, payload, params))
            if method == "GET" and table == "telegram_document_storage":
                return []
            return []
        def run(*args, check=True):
            if args[0] == "about":
                return FakeResult('{"free": 100000}')
            if args[0] == "lsf":
                return FakeResult(returncode=1, stderr="temporary listing failure")
            return FakeResult()
        router = StorageRouter(request, run, "gdrive_imports:")
        router.enabled = True
        router._accounts_cache = [account]
        with patch("storage_router.time.sleep"):
            result = router.upload(
                "local.pdf", "BCH2601/Assignments/guide.pdf", "guide.pdf",
                100, "a" * 32, "b" * 64,
                telegram_chat_id="-100123", telegram_message_id=77,
            )
        self.assertTrue(result["stored"])
        self.assertTrue(result["remote_path"].endswith("guide_message_77.pdf"))
        self.assertTrue(any(method == "POST" and table == "telegram_document_storage" for method, table, _, _ in calls))

    def test_stored_hash_is_never_uploaded_again(self):
        saved = {"id": "record", "storage_account_id": "account", "remote_path": "gdrive2:/a.pdf", "upload_status": "stored"}
        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "telegram_document_storage":
                return [saved]
            return []
        calls = []
        def run(*args, check=True):
            calls.append(args)
            return FakeResult()
        router = StorageRouter(request, run, "gdrive:student-module-hub")
        result = router.upload("local.pdf", "a.pdf", "a.pdf", 10, "md5", "b" * 64)
        self.assertTrue(result["duplicate"])
        self.assertEqual(calls, [])


if __name__ == "__main__":
    unittest.main()

import unittest

from storage_router import StorageRouter


class FakeResult:
    def __init__(self, stdout="", returncode=0, stderr=""):
        self.stdout = stdout
        self.returncode = returncode
        self.stderr = stderr


def account(remote, account_id, priority):
    return {
        "id": account_id,
        "provider": "mega",
        "account_label": remote.upper(),
        "rclone_remote_name": f"{remote}:",
        "priority": priority,
        "reserve_bytes": 100,
        "enabled": True,
        "connection_status": "connected",
    }


class StorageRouterTests(unittest.TestCase):
    def make_router(self, rows, free_by_remote):
        calls = []

        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "storage_accounts":
                return rows
            return []

        def run(*args, check=True):
            calls.append(args)
            if args[0] == "about":
                remote = args[1].split(":", 1)[0]
                if remote not in free_by_remote:
                    return FakeResult(returncode=1, stderr="unavailable")
                free = free_by_remote[remote]
                return FakeResult(
                    '{"free": %d, "total": 20000, "used": %d}' % (free, 20000-free)
                )
            if args[0] == "lsf":
                return FakeResult("")
            return FakeResult("[]")

        router = StorageRouter(request, run, "gdrive_imports:")
        router.enabled = True
        router._accounts_cache = rows
        return router, calls

    def test_mega4_to_mega9_are_eligible(self):
        rows = [
            account("mega", "m1", 1),
            account("mega2", "m2", 2),
            account("mega3", "m3", 3),
            account("mega4", "m4", 7),
            account("mega5", "m5", 8),
            account("mega6", "m6", 9),
            account("mega7", "m7", 10),
            account("mega8", "m8", 11),
            account("mega9", "m9", 12),
            {
                "id": "drive", "provider": "google_drive",
                "rclone_remote_name": "gdrive_imports:", "priority": 1,
                "enabled": True, "connection_status": "connected",
            },
        ]
        router, _ = self.make_router(rows, {"mega4": 10000, "mega5": 10000})
        self.assertEqual(
            [x["root"] for x in router._accounts()],
            ["mega4:student-module-hub", "mega5:student-module-hub",
             "mega6:student-module-hub", "mega7:student-module-hub", "mega8:student-module-hub",
             "mega9:student-module-hub"],
        )

    def test_mega4_is_selected_first(self):
        rows = [account("mega4", "m4", 7), account("mega5", "m5", 8)]
        router, _ = self.make_router(rows, {"mega4": 10000, "mega5": 10000})
        self.assertEqual(router._choose_account(1000)["id"], "m4")

    def test_mega5_is_used_when_mega4_is_full_or_unavailable(self):
        rows = [account("mega4", "m4", 7), account("mega5", "m5", 8)]
        router, _ = self.make_router(rows, {"mega4": 50, "mega5": 10000})
        self.assertEqual(router._choose_account(1000)["id"], "m5")

    def test_mega6_is_used_when_mega4_and_mega5_are_full(self):
        rows = [account("mega4", "m4", 7), account("mega5", "m5", 8),
                account("mega6", "m6", 9), account("mega7", "m7", 10)]
        router, _ = self.make_router(rows, {"mega4": 50, "mega5": 50,
                                            "mega6": 10000, "mega7": 10000})
        self.assertEqual(router._choose_account(1000)["id"], "m6")

    def test_mega7_is_used_when_mega4_to_mega6_are_full(self):
        rows = [account("mega4", "m4", 7), account("mega5", "m5", 8),
                account("mega6", "m6", 9), account("mega7", "m7", 10)]
        router, _ = self.make_router(rows, {"mega4": 50, "mega5": 50,
                                            "mega6": 50, "mega7": 10000})
        self.assertEqual(router._choose_account(1000)["id"], "m7")

    def test_mega8_is_used_when_mega4_to_mega7_are_full(self):
        rows = [account(f"mega{n}", f"m{n}", n + 3) for n in range(4, 9)]
        free = {f"mega{n}": (10000 if n == 8 else 50) for n in range(4, 9)}
        router, _ = self.make_router(rows, free)
        self.assertEqual(router._choose_account(1000)["id"], "m8")

    def test_mega9_is_used_when_mega4_to_mega8_are_full(self):
        rows = [account(f"mega{n}", f"m{n}", n + 3) for n in range(4, 10)]
        free = {f"mega{n}": (10000 if n == 9 else 50) for n in range(4, 10)}
        router, _ = self.make_router(rows, free)
        self.assertEqual(router._choose_account(1000)["id"], "m9")

    def test_no_google_drive_or_mega1_to_mega3_fallback(self):
        rows = [
            account("mega", "m1", 1),
            account("mega2", "m2", 2),
            account("mega3", "m3", 3),
            {
                "id": "drive", "provider": "google_drive",
                "rclone_remote_name": "gdrive_imports:", "priority": 1,
                "enabled": True, "connection_status": "connected",
            },
        ]
        router, _ = self.make_router(rows, {})
        with self.assertRaisesRegex(RuntimeError, "no usable storage accounts"):
            router._choose_account(1000)

    def test_refuses_unfinished_legacy_drive_upload_retry(self):
        saved = {
            "id": "record",
            "storage_account_id": "drive",
            "remote_path": "gdrive_imports:/BCH2601/a.pdf",
            "upload_status": "failed",
        }

        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "telegram_document_storage":
                return [saved]
            return []

        router = StorageRouter(request, lambda *a, **k: FakeResult(), "gdrive_imports:")
        with self.assertRaisesRegex(RuntimeError, "outside MEGA4-MEGA9"):
            router.upload("local.pdf", "BCH2601/a.pdf", "a.pdf", 10, "md5", "a" * 64)

    def test_stored_hash_is_not_uploaded_again(self):
        saved = {
            "id": "record",
            "storage_account_id": "m4",
            "remote_path": "mega4:student-module-hub/a.pdf",
            "relative_path": "a.pdf",
            "file_name": "a.pdf",
            "file_size_bytes": 10,
            "upload_status": "stored",
        }
        calls = []

        def request(method, table, payload=None, params=None, prefer=None):
            if method == "GET" and table == "telegram_document_storage":
                return [saved]
            return []

        def run(*args, **kwargs):
            calls.append(args)
            return FakeResult()

        router = StorageRouter(request, run, "gdrive_imports:")
        result = router.upload("local.pdf", "a.pdf", "a.pdf", 10, "md5", "b" * 64)
        self.assertTrue(result["duplicate"])
        self.assertEqual(calls, [])


if __name__ == "__main__":
    unittest.main()

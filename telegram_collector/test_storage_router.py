"""Dry-run tests for strict MEGA4 -> MEGA5 routing. No remote files are written."""
import json
import subprocess
import unittest

from storage_router import StorageRouter

GIB = 1024 ** 3


class StorageRouterPriorityTests(unittest.TestCase):
    def setUp(self):
        self.rows = [
            {
                "id": "mega-account-4",
                "provider": "mega",
                "account_label": "MEGA Account 4",
                "rclone_remote_name": "mega4:",
                "priority": 7,
                "reserve_bytes": GIB,
                "is_primary": False,
            },
            {
                "id": "mega-account-5",
                "provider": "mega",
                "account_label": "MEGA Account 5",
                "rclone_remote_name": "mega5:",
                "priority": 8,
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
            "mega4:": {"free": 6 * GIB, "total": 20 * GIB, "used": 14 * GIB},
            "mega5:": {"free": 5 * GIB, "total": 20 * GIB, "used": 15 * GIB},
        }


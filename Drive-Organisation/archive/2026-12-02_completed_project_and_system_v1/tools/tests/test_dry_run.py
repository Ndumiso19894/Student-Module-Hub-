#!/usr/bin/env python3
"""Dry-run acceptance tests for the incremental renaming system.

These tests run the real registries against a synthetic Drive listing.  Nothing
in this file can modify Drive: the engine has no Drive client, and the tests
assert that fact rather than assuming it.

    python3 -m unittest discover -s Drive-Organisation/tools/tests -v
"""
import json
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLS = os.path.dirname(HERE)
PROJECT_ROOT = os.path.abspath(os.path.join(TOOLS, "..", ".."))
sys.path.insert(0, os.path.join(TOOLS, "drive_renamer"))

import engine  # noqa: E402
from config import Config  # noqa: E402
from registry import Registry  # noqa: E402

CONFIG_PATH = os.path.join(PROJECT_ROOT, "Drive-Organisation", "config", "renaming_config.json")

# -- real ids taken from the completed project -------------------------------
INC3701_ROOT = "1113SDQKAzEYV9-Ew7yds1w8TSm5CpbSx"
MNB1501_TEXTBOOKS = "1s1chU4U1Q37JKCpqQaHLA7FklIGIs4AJ"
VPN_FOLDER = "1Q_kczju5tJeaKw19ibSrW3HTCGpHy2qk"
REGISTERED_FILE = "1fJSWxtA0Hse-jUJjNiyoNnZ-oHbcIkFf"      # PYC1501 study notes
FINISHED_FILE = "1cQFzA9iH4m2fnFyDidG1_t8FuqcSsVp7"        # FOR3701 Oct 2017 paper
UNFINISHED_FILE = "13xH-TVBGwblIMRB_KS-ZMy9yVzp4oKDn"      # INC3701 a108-96.pdf (never renamed)
NEW_MODULE_ID = "NEWMODULE00000000000000000000000001"
NEW_SUBFOLDER_ID = "NEWSUB0000000000000000000000000002"


def build_listing():
    """A hypothetical new module plus a resurfaced already-processed folder."""
    return engine.Listing.from_dict({
        "root_id": "1gV343nbi5ByqKonOWlgVhtZQv72hevgn",
        "folders": [
            {"id": INC3701_ROOT, "name": "INC3701", "parent_id": "1gV343nbi5ByqKonOWlgVhtZQv72hevgn"},
            {"id": VPN_FOLDER, "name": "Sniff Files Vpn", "parent_id": "1SrczJ9Ua0YnboK3mhNsB3egpQIgrx5pX"},
            {"id": NEW_MODULE_ID, "name": "ABC1501", "parent_id": "1gV343nbi5ByqKonOWlgVhtZQv72hevgn"},
            {"id": NEW_SUBFOLDER_ID, "name": "Assignments", "parent_id": NEW_MODULE_ID},
        ],
        "files": [
            # inside the already-processed INC3701 folder
            {"id": UNFINISHED_FILE, "name": "a108-96.pdf", "parent_id": INC3701_ROOT, "size": "0"},
            {"id": FINISHED_FILE, "name": "October 2017 Examination Paper \u2013 FOR3701 \u2013 Exam Paper.pdf",
             "parent_id": INC3701_ROOT, "size": "56178"},
            # hypothetical new module: one registered file, one opaque, one conforming, one VPN payload
            {"id": REGISTERED_FILE, "name": "Study Notes The Brain \u2013 PYC1501 \u2013 Lecture Notes.pdf",
             "parent_id": NEW_SUBFOLDER_ID, "size": "100"},
            {"id": "NEWFILE00000000000000000000000000003", "name": "Assignment 1 2025.pdf",
             "parent_id": NEW_SUBFOLDER_ID, "size": "200"},
            {"id": "NEWFILE00000000000000000000000000004",
             "name": "May 2025 Examination Paper \u2013 ABC1501 \u2013 Exam Paper.pdf",
             "parent_id": NEW_SUBFOLDER_ID, "size": "300"},
            {"id": "NEWFILE00000000000000000000000000005", "name": "provider.hc",
             "parent_id": NEW_MODULE_ID, "size": "400"},
        ],
    })


class DryRunTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.config = Config(CONFIG_PATH)
        cls.registry = Registry(cls.config, base_dir=PROJECT_ROOT)
        cls.engine = engine.Engine(cls.config, cls.registry)
        cls.listing = build_listing()

    # 1 ----------------------------------------------------------------------
    def test_01_previously_processed_folders_are_skipped(self):
        discovered, skipped = self.engine.new_folders(self.listing, scope="all")
        discovered_ids = {f.id for f in discovered}
        self.assertNotIn(INC3701_ROOT, discovered_ids, "processed folder must not be rediscovered")
        self.assertNotIn(VPN_FOLDER, discovered_ids, "VPN folder must never be processed")
        reasons = {f.id: (action, reason) for f, action, reason in skipped}
        self.assertEqual(reasons[INC3701_ROOT][0], engine.ACTION_SKIP_REGISTERED)
        self.assertEqual(reasons[VPN_FOLDER][0], engine.ACTION_SKIP_VPN)

    # 2 ----------------------------------------------------------------------
    def test_02_previously_processed_files_are_skipped(self):
        new_folder = self.listing.folder(NEW_SUBFOLDER_ID)
        rows = {r["file_id"]: r for r in self.engine.plan_folder(self.listing, new_folder)}
        self.assertEqual(rows[REGISTERED_FILE]["action"], engine.ACTION_SKIP_REGISTERED)
        self.assertIn("already registered", rows[REGISTERED_FILE]["reason"])
        self.assertEqual(rows[REGISTERED_FILE]["proposed_name"], "")

    # 3 ----------------------------------------------------------------------
    def test_03_hypothetical_new_module_is_detected(self):
        discovered, _ = self.engine.new_folders(self.listing, scope="root")
        ids = {f.id for f in discovered}
        self.assertEqual(ids, {NEW_MODULE_ID}, "only the new root-level module should be discovered")
        plan = self.engine.plan_new_folders(self.listing, scope="root")
        processed = {f["folder_id"] for f in plan["folders"] if f["action"] == "PROCESS"}
        self.assertIn(NEW_MODULE_ID, processed)

    # 4 ----------------------------------------------------------------------
    def test_04_unfinished_file_is_not_automatically_reopened(self):
        plan = self.engine.plan_new_folders(self.listing, scope="all")
        touched = {r["file_id"] for r in plan["files"] if r["action"] == engine.ACTION_RENAME}
        self.assertNotIn(UNFINISHED_FILE, touched, "manual-review file must not be renamed by a scan")
        row = [r for r in self.registry.files.rows if r["file_id"] == UNFINISHED_FILE][0]
        self.assertEqual(row["processing_status"], "LEFT_UNCHANGED_UNIDENTIFIED")
        self.assertEqual(row["protected_from_reprocessing"], "YES")

    # 5 ----------------------------------------------------------------------
    def test_05_vpn_configuration_is_excluded(self):
        new_module = self.listing.folder(NEW_MODULE_ID)
        rows = self.engine.plan_folder(self.listing, new_module)
        vpn_rows = [r for r in rows if r["current_name"] == "provider.hc"]
        self.assertEqual(len(vpn_rows), 1)
        self.assertEqual(vpn_rows[0]["action"], engine.ACTION_SKIP_VPN)
        self.assertEqual(vpn_rows[0]["proposed_name"], "")
        # and no VPN file is ever present in an applied plan
        plan = self.engine.plan_new_folders(self.listing, scope="all")
        self.assertFalse([r for r in plan["files"] if r["action"] == engine.ACTION_SKIP_VPN and r["proposed_name"]])

    # 6 ----------------------------------------------------------------------
    def test_06_explicit_reopening_is_limited_to_the_requested_module(self):
        result = self.engine.plan_reopen_module("INC3701")
        self.assertEqual(result["module"], "INC3701")
        self.assertTrue(all(r["file_id"] for r in result["outstanding"]))
        modules = {r["module_code"] for r in self.registry.files.rows if r["file_id"] in
                   {o["file_id"] for o in result["outstanding"]}}
        self.assertEqual(modules, {"INC3701"}, "reopen must not reach other modules")
        with self.assertRaises(ValueError):
            self.engine.plan_reopen_module("NOTAMODULE999")

    def test_06b_remaining_files_requires_authorisation(self):
        with self.assertRaises(PermissionError):
            self.engine.plan_remaining_files("MNB1501", [])

    # 7 ----------------------------------------------------------------------
    def test_07_planning_cannot_change_drive(self):
        with open(os.path.join(TOOLS, "drive_renamer", "engine.py"), encoding="utf-8") as fh:
            source = fh.read()
        for forbidden in ("update_file", "delete_file", "trash_file", "requests.", "httpx", "googleapiclient"):
            self.assertNotIn(forbidden, source,
                             f"engine.py must not reference {forbidden}: planning has no Drive access")
        plan = self.engine.plan_new_folders(self.listing, scope="all")
        self.assertEqual(self.engine.applied, [], "planning must not record any applied change")
        for row in plan["files"]:
            self.assertIn(row["action"], {
                engine.ACTION_RENAME, engine.ACTION_SKIP_REGISTERED, engine.ACTION_SKIP_CONFORMING,
                engine.ACTION_SKIP_VPN, engine.ACTION_REVIEW_CONTENT, engine.ACTION_REVIEW_DUPLICATE,
                engine.ACTION_SKIP_PROTECTED, engine.ACTION_SKIP_OOS,
            })

    # extra ------------------------------------------------------------------
    def test_08_completed_module_is_fully_protected(self):
        protected = [r for r in self.registry.files.rows if r["module_code"] == "INC3701"]
        self.assertGreater(len(protected), 0)
        self.assertTrue(all(r["protected_from_reprocessing"] == "YES" for r in protected))

    def test_09_conforming_names_are_left_alone(self):
        new_folder = self.listing.folder(NEW_SUBFOLDER_ID)
        rows = {r["file_id"]: r for r in self.engine.plan_folder(self.listing, new_folder)}
        conforming = "NEWFILE00000000000000000000000000004"
        self.assertEqual(rows[conforming]["action"], engine.ACTION_SKIP_CONFORMING)


if __name__ == "__main__":
    unittest.main(verbosity=2)

import asyncio
import json
import tempfile
import threading
import time
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

import collector


class FakeDocumentMessage:
    active = 0
    peak = 0
    lock = threading.Lock()

    def __init__(self, message_id):
        self.id = message_id

    async def download_media(self, file):
        with self.lock:
            type(self).active += 1
            type(self).peak = max(type(self).peak, type(self).active)
        await asyncio.sleep(0.01)
        Path(file).write_bytes(b"%PDF-1.4 test")
        with self.lock:
            type(self).active -= 1
        return file


class CollectorPerformanceTests(unittest.IsolatedAsyncioTestCase):
    async def test_download_helper_respects_semaphore_limit(self):
        with tempfile.TemporaryDirectory() as folder:
            semaphore = asyncio.Semaphore(2)
            FakeDocumentMessage.active = 0
            FakeDocumentMessage.peak = 0
            messages = [FakeDocumentMessage(i) for i in range(1, 7)]
            results = await asyncio.gather(*[
                collector.download_document_with_retry(
                    message, Path(folder) / f"{message.id}.pdf", semaphore,
                )
                for message in messages
            ])
            self.assertTrue(all(error is None for _, error in results))
            self.assertTrue(all(path.is_file() for path, _ in results))
            self.assertLessEqual(FakeDocumentMessage.peak, 2)
            self.assertEqual(FakeDocumentMessage.active, 0)

    async def test_upload_helper_respects_semaphore_limit(self):
        active = 0
        peak = 0
        lock = threading.Lock()

        def fake_upload(_local, _remote):
            nonlocal active, peak
            with lock:
                active += 1
                peak = max(peak, active)
            time.sleep(0.03)
            with lock:
                active -= 1

        with tempfile.TemporaryDirectory() as folder:
            files = []
            for index in range(5):
                path = Path(folder) / f"{index}.pdf"
                path.write_bytes(b"document")
                files.append(path)
            semaphore = asyncio.Semaphore(2)
            with patch.object(collector, "drive_upload", side_effect=fake_upload):
                results = await asyncio.gather(*[
                    collector.upload_document_with_retry(path, f"remote/{path.name}", semaphore)
                    for path in files
                ])
        self.assertTrue(all(result is None for result in results))
        self.assertLessEqual(peak, 2)

    def test_folder_listing_returns_filename_to_md5_index(self):
        payload = [{"Name": "guide.pdf", "Hashes": {"MD5": "ABC123"}}]
        with patch.object(collector, "run_rclone", return_value=SimpleNamespace(
            returncode=0, stdout=json.dumps(payload), stderr="",
        )):
            result = collector.list_folder_files("gdrive_imports:/Module")
        self.assertEqual(result, {"guide.pdf": "abc123"})

    def test_folder_listing_retries_then_falls_back_without_raising(self):
        failure = SimpleNamespace(returncode=1, stdout="", stderr="temporary Drive error")
        with patch.object(collector, "run_rclone", return_value=failure) as run:
            with patch("time.sleep"):
                result = collector.list_folder_files("gdrive_imports:/Module")
        self.assertIsNone(result)
        self.assertEqual(run.call_count, 3)

    def test_duplicate_index_failure_is_non_fatal_and_retryable(self):
        failure = SimpleNamespace(returncode=1, stdout="", stderr="temporary Drive error")
        with patch.object(collector, "run_rclone", return_value=failure) as run:
            with patch("time.sleep"):
                result = collector.load_existing_drive_index("gdrive_imports:")
        self.assertIsNone(result)
        self.assertEqual(run.call_count, 3)

    def test_state_can_be_written_locally_without_remote_upload(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "state.json"
            with patch.object(collector, "drive_upload") as upload:
                collector.save_state(path, {"last_document_message_id": {"123": 9}}, upload=False)
            self.assertTrue(path.is_file())
            self.assertEqual(json.loads(path.read_text())["last_document_message_id"]["123"], 9)
            upload.assert_not_called()

    def test_state_checkpoint_uploads_once_when_requested(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "state.json"
            with patch.object(collector, "drive_upload") as upload:
                collector.save_state(path, {"last_document_message_id": {"123": 12}})
            upload.assert_called_once()


if __name__ == "__main__":
    unittest.main()

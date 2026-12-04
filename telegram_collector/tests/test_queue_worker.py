import os
import unittest
from unittest.mock import patch

from queue_worker import collector_environment, worker_id


class QueueWorkerTests(unittest.TestCase):
    def test_collector_environment_maps_job_fields(self):
        job = {
            "id": "123",
            "job_type": "bot_chat_click",
            "payload": {
                "scope": "selected",
                "bot_chat_message_id": 77,
                "bot_chat_button_row": 1,
                "bot_chat_button_col": 2,
            },
        }
        with patch.dict(os.environ, {}, clear=True):
            env = collector_environment(job, "worker-test-123")
        self.assertEqual(env["COLLECTOR_MODE"], "bot_chat_click")
        self.assertEqual(env["COLLECTOR_SCOPE"], "selected")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_MESSAGE_ID"], "77")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_ROW"], "1")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_COL"], "2")
        self.assertEqual(env["TELEGRAM_WORKER_JOB_ID"], "123")

    def test_unknown_job_type_is_rejected(self):
        with self.assertRaises(ValueError):
            collector_environment(
                {"id": "123", "job_type": "delete_everything", "payload": {}},
                "worker-test-123",
            )

    def test_non_object_payload_is_rejected(self):
        with self.assertRaises(ValueError):
            collector_environment(
                {"id": "123", "job_type": "download", "payload": []},
                "worker-test-123",
            )

    def test_worker_id_is_stable_across_short_lived_actions_runners(self):
        with patch.dict(os.environ, {"GITHUB_RUN_ID": "12345", "GITHUB_RUN_ATTEMPT": "2"}, clear=True):
            self.assertEqual(worker_id(), "github-actions-telegram-worker")


if __name__ == "__main__":
    unittest.main()

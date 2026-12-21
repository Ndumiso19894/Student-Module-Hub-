import unittest
from unittest.mock import patch

import queue_worker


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
        with patch.dict("os.environ", {}, clear=True):
            env = queue_worker.collector_environment(job, "worker-test-123")
        self.assertEqual(env["COLLECTOR_MODE"], "bot_chat_click")
        self.assertEqual(env["COLLECTOR_SCOPE"], "selected")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_MESSAGE_ID"], "77")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_ROW"], "1")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_COL"], "2")
        self.assertEqual(env["TELEGRAM_WORKER_JOB_ID"], "123")

    def test_unknown_job_type_is_rejected(self):
        with self.assertRaises(ValueError):
            queue_worker.collector_environment(
                {"id": "123", "job_type": "delete_everything", "payload": {}},
                "worker-test-123",
            )

    def test_non_object_payload_is_rejected(self):
        with self.assertRaises(ValueError):
            queue_worker.collector_environment(
                {"id": "123", "job_type": "download", "payload": []},
                "worker-test-123",
            )


    def test_empty_queue_is_idle_not_completed(self):
        calls = []

        def fake_rest_json(method, path, payload=None, prefer=None):
            calls.append((method, path, payload))
            if method == "GET" and "last_run_status" in path:
                return [{"last_run_status": "running", "enabled": True, "stop_requested": False}]
            if method == "GET" and "status=eq.queued" in path:
                return []
            if method == "GET" and "status=eq.running" in path:
                return []
            return None

        with patch.object(queue_worker, "rest_json", side_effect=fake_rest_json):
            queue_worker.settle_idle_control_state()

        patch_calls = [call for call in calls if call[0] == "PATCH"]
        self.assertEqual(len(patch_calls), 1)
        self.assertEqual(patch_calls[0][2]["last_run_status"], "idle")
        self.assertIn("coverage has not been certified", patch_calls[0][2]["last_run_summary"])

    def test_worker_id_uses_action_run_identity(self):
        with patch.dict("os.environ", {"GITHUB_RUN_ID": "12345", "GITHUB_RUN_ATTEMPT": "2"}, clear=True):
            self.assertEqual(queue_worker.worker_id(), "gha-12345-2")


if __name__ == "__main__":
    unittest.main()

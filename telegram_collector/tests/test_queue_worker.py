import os
import unittest
from unittest.mock import patch

import queue_worker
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
                "module_batch_size": 2,
            },
        }
        with patch.dict(os.environ, {}, clear=True):
            env = collector_environment(job, "worker-test-123")
        self.assertEqual(env["COLLECTOR_MODE"], "bot_chat_click")
        self.assertEqual(env["COLLECTOR_SCOPE"], "selected")
        self.assertEqual(env["TELEGRAM_MODULE_BATCH_SIZE"], "2")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_MESSAGE_ID"], "77")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_ROW"], "1")
        self.assertEqual(env["COLLECTOR_BOT_CHAT_BUTTON_COL"], "2")
        self.assertEqual(env["TELEGRAM_WORKER_JOB_ID"], "123")

    def test_auto_pipeline_defaults_to_two_module_batch(self):
        job = {"id": "124", "job_type": "auto_pipeline", "payload": {"scope": "all"}}
        with patch.dict(os.environ, {}, clear=True):
            env = collector_environment(job, "worker-test-124")
        self.assertEqual(env["TELEGRAM_MODULE_BATCH_SIZE"], "2")

    def test_auto_pipeline_continuation_preserves_two_module_batch(self):
        job = {
            "id": "job-2",
            "job_type": "auto_pipeline",
            "payload": {"scope": "all", "module_batch_size": 2},
        }
        with patch("queue_worker.rest_json") as request:
            request.side_effect = [
                [{"enabled": True, "stop_requested": False, "progress": {"auto_continue": True}}],
                None,
            ]
            self.assertTrue(queue_worker.queue_continuation(job))
        queued_payload = request.call_args_list[1].args[2]["payload"]
        self.assertEqual(queued_payload["module_batch_size"], 2)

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

    def test_idle_paused_queue_keeps_pending_jobs_and_updates_ui_status(self):
        with patch("queue_worker.rest_json") as request:
            request.side_effect = [
                [{"enabled": False, "stop_requested": False, "last_run_status": "queued"}],
                [{"id": "pending-job"}],
                [],
                None,
            ]
            queue_worker.settle_idle_control_state()
        patch_call = request.call_args
        self.assertIn("telegram_collection_control?id=eq.1", patch_call.args[1])
        self.assertEqual(patch_call.args[2]["last_run_status"], "paused")
        self.assertFalse(patch_call.args[2]["run_requested"])

    def test_idle_stop_clears_stale_stop_flag_after_queue_cancel(self):
        with patch("queue_worker.rest_json") as request:
            request.side_effect = [
                [{"enabled": True, "stop_requested": True, "last_run_status": "queued"}],
                [],
                [],
                None,
            ]
            queue_worker.settle_idle_control_state()
        patch_call = request.call_args
        self.assertEqual(patch_call.args[2]["last_run_status"], "cancelled")
        self.assertFalse(patch_call.args[2]["stop_requested"])

    def test_worker_id_uses_unique_actions_run_identity(self):
        with patch.dict(os.environ, {"GITHUB_RUN_ID": "12345", "GITHUB_RUN_ATTEMPT": "2"}, clear=True):
            self.assertEqual(worker_id(), "gha-12345-2")


if __name__ == "__main__":
    unittest.main()

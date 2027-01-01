import unittest
from unittest.mock import AsyncMock, patch

import group_manager
from collector import (
    ALLOWED_EXTENSIONS,
    is_permanent_group_access_error,
    should_exit_app_joined_group,
    should_count_group_interruption_failure,
)
from group_manager import finish_download_group, join_selected, retry_failed_group_cleanup


class FakeEntity:
    def __init__(self, chat_id=123, left=False):
        self.id = chat_id
        self.left = left
        self.kicked = False
        self.deactivated = False
        self.megagroup = True
        self.broadcast = False


class FakeDialog:
    def __init__(self, entity):
        self.id = entity.id
        self.entity = entity
        self.is_group = True
        self.is_channel = False
        self.name = "Test module group"


class FakeClient:
    def __init__(self, entity=None, visible=True, fail_delete=False, unresolvable=False):
        self.entity = entity or FakeEntity()
        self.dialogs = [FakeDialog(self.entity)] if visible else []
        self.fail_delete = fail_delete
        self.unresolvable = unresolvable
        self.delete_calls = 0

    async def iter_dialogs(self):
        for dialog in self.dialogs:
            yield dialog

    async def get_entity(self, _chat_id):
        if self.unresolvable:
            raise ValueError("Telegram peer is not accessible in this account.")
        return self.entity

    async def delete_dialog(self, _entity):
        self.delete_calls += 1
        if self.fail_delete:
            raise RuntimeError("simulated Telegram failure")
        self.dialogs = []


class FakeSupabase:
    def __init__(self, origin="joined_by_app", selected=True):
        self.group = {
            "telegram_chat_id": "123",
            "title": "Test module group",
            "membership_origin": origin,
            "lifecycle_status": "processing",
        }
        self.candidate = {
            "id": "candidate-1",
            "telegram_chat_id": "123",
            "membership_origin": origin,
        }
        self.selected = selected
        self.patches = []
        self.gets = []

    def __call__(self, method, table, payload=None, params=None, prefer=None):
        params = params or {}
        if method == "GET":
            self.gets.append((table, params))
            if table == "telegram_groups":
                return [self.group]
            if table == "telegram_group_candidates":
                return [self.candidate] if self.selected else []
            return []
        if method == "PATCH":
            self.patches.append((table, payload, params))
            return []
        if method == "POST":
            return []
        raise AssertionError(f"Unexpected Supabase method: {method}")


class TelegramLifecycleTests(unittest.IsolatedAsyncioTestCase):
    def test_only_study_document_formats_are_allowed(self):
        for extension in (".pdf", ".docx", ".pptx", ".xlsx", ".odt", ".rtf", ".txt", ".csv", ".epub"):
            self.assertIn(extension, ALLOWED_EXTENSIONS)
        for extension in (".jpg", ".png", ".gif", ".zip", ".rar", ".7z", ".mp4", ".mp3"):
            self.assertNotIn(extension, ALLOWED_EXTENSIONS)

    def test_private_channel_access_error_is_permanent(self):
        class ChannelPrivateError(Exception):
            pass

        self.assertTrue(is_permanent_group_access_error(
            ChannelPrivateError("The channel specified is private and you lack permission to access it")
        ))

    def test_temporary_scan_error_does_not_trigger_permanent_exit(self):
        self.assertFalse(is_permanent_group_access_error(RuntimeError("temporary network timeout")))

    def test_completed_scan_exits_app_joined_group_in_regular_download_mode(self):
        self.assertTrue(should_exit_app_joined_group(False, False, False, False))

    def test_permanent_access_denial_exits_app_joined_group(self):
        self.assertTrue(should_exit_app_joined_group(False, False, True, True))

    def test_permanent_access_denial_counts_as_one_group_failure(self):
        self.assertFalse(should_count_group_interruption_failure(False, True))
        self.assertTrue(should_count_group_interruption_failure(False, False))
        self.assertFalse(should_count_group_interruption_failure(True, False))

    def test_pause_cancel_and_temporary_failure_preserve_membership(self):
        self.assertFalse(should_exit_app_joined_group(True, False, False, False))
        self.assertFalse(should_exit_app_joined_group(False, True, False, False))
        self.assertFalse(should_exit_app_joined_group(False, False, True, False))

    async def test_pre_existing_group_is_left_after_extraction(self):
        client = FakeClient()
        db = FakeSupabase(origin="pre_existing")

        result = await finish_download_group(client, db, "123")

        self.assertTrue(result["left"])
        self.assertTrue(result["chat_deleted"])
        self.assertEqual(client.delete_calls, 1)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "chat_deleted"
            for table, payload, _ in db.patches
        ))

    async def test_app_joined_group_is_left_and_chat_removed(self):
        client = FakeClient()
        db = FakeSupabase()

        result = await finish_download_group(client, db, "123")

        self.assertTrue(result["left"])
        self.assertTrue(result["chat_deleted"])
        self.assertEqual(client.delete_calls, 1)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "chat_deleted"
            and payload.get("chat_deleted_at")
            for table, payload, _ in db.patches
        ))
        self.assertTrue(any(
            table == "telegram_group_candidates" and payload.get("membership_status") == "left"
            for table, payload, _ in db.patches
        ))

    async def test_failed_cleanup_is_retried_three_times_and_recorded(self):
        client = FakeClient(fail_delete=True)
        db = FakeSupabase()

        result = await finish_download_group(client, db, "123")

        self.assertFalse(result["left"])
        self.assertFalse(result["chat_deleted"])
        self.assertEqual(client.delete_calls, 3)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "exit_failed"
            for table, payload, _ in db.patches
        ))

    async def test_missing_private_peer_is_reconciled_as_already_left(self):
        client = FakeClient(visible=False, unresolvable=True)
        db = FakeSupabase()
        result = await finish_download_group(client, db, "123")
        self.assertTrue(result["left"])
        self.assertTrue(result["already_absent"])
        self.assertEqual(client.delete_calls, 0)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "chat_deleted"
            and payload.get("left_at")
            for table, payload, _ in db.patches
        ))
        self.assertTrue(any(
            table == "telegram_group_candidates" and payload.get("membership_status") == "left"
            for table, payload, _ in db.patches
        ))

    async def test_left_but_dialog_removal_failure_is_recorded_separately(self):
        client = FakeClient(visible=False, fail_delete=True)
        db = FakeSupabase()

        result = await finish_download_group(client, db, "123")

        self.assertTrue(result["left"])
        self.assertFalse(result["chat_deleted"])
        self.assertEqual(client.delete_calls, 3)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "chat_delete_failed"
            for table, payload, _ in db.patches
        ))

    async def test_completed_groups_left_processing_by_old_download_path_are_recovered(self):
        client = FakeClient()
        db = FakeSupabase()
        result = await retry_failed_group_cleanup(client, db)
        self.assertEqual(result["selected"], 1)
        self.assertEqual(result["left"], 1)
        self.assertEqual(client.delete_calls, 1)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "chat_deleted"
            for table, payload, _ in db.patches
        ))

    async def test_group_join_retries_until_third_attempt_succeeds(self):
        class JoinRetryClient:
            def __init__(self):
                self.calls = 0
                self.entity = FakeEntity()

            async def get_entity(self, _username):
                return self.entity

            async def __call__(self, _request):
                self.calls += 1
                if self.calls < 3:
                    raise RuntimeError("simulated temporary join failure")
                return None

        client = JoinRetryClient()
        with patch("group_manager.utils.get_peer_id", return_value="123"), \
             patch("group_manager.JoinChannelRequest", side_effect=lambda entity: entity), \
             patch("group_manager.asyncio.sleep", new=AsyncMock()):
            entity, was_member = await group_manager._join_candidate_with_retry(
                client, "public_username", "test_group", {},
            )

        self.assertIs(entity, client.entity)
        self.assertFalse(was_member)
        self.assertEqual(client.calls, 3)

    async def test_group_join_stops_after_three_failed_attempts(self):
        class JoinRetryClient:
            def __init__(self):
                self.calls = 0
                self.entity = FakeEntity()

            async def get_entity(self, _username):
                return self.entity

            async def __call__(self, _request):
                self.calls += 1
                raise RuntimeError("simulated persistent join failure")

        client = JoinRetryClient()
        with patch("group_manager.utils.get_peer_id", return_value="123"), \
             patch("group_manager.JoinChannelRequest", side_effect=lambda entity: entity), \
             patch("group_manager.asyncio.sleep", new=AsyncMock()):
            with self.assertRaises(RuntimeError):
                await group_manager._join_candidate_with_retry(
                    client, "public_username", "test_group", {},
                )

        self.assertEqual(client.calls, 3)

    async def test_automatic_double_batch_requests_two_group_joins(self):
        db = FakeSupabase()
        with patch("group_manager.join_selected", new=AsyncMock(return_value={"selected": 2})) as join:
            result = await group_manager.run_group_manager(
                object(), "prepare_download", db, lambda *args, **kwargs: None, "gdrive:", "double"
            )
        self.assertEqual(result["selected"], 2)
        self.assertEqual(join.await_args.kwargs["batch_size"], 2)
        self.assertFalse(join.await_args.kwargs["leave_after"])

    async def test_deleted_chat_candidate_is_invalidated_without_join_attempt(self):
        class JoinMustNotRunClient(FakeClient):
            async def get_entity(self, _chat_id):
                raise AssertionError("deleted chat candidate must not be joined")

        db = FakeSupabase()
        db.group["lifecycle_status"] = "chat_deleted"
        db.group["chat_deleted_at"] = "2026-01-01T00:00:00+00:00"
        db.candidate.update({
            "id": "candidate-deleted",
            "telegram_chat_id": "123",
            "group_title": "TMS3731: Teaching Social Sciences [100% match]",
            "invite_link": "https://t.me/+ExpiredInvite",
            "membership_status": "not_member",
            "is_selected": True,
            "user_confirmed_join_at": "2026-01-01T00:00:00+00:00",
        })

        result = await join_selected(JoinMustNotRunClient(), db, leave_after=False)

        self.assertEqual(result["selected"], 0)
        self.assertEqual(result["errors"], 0)
        self.assertTrue(any(
            table == "telegram_group_candidates"
            and payload.get("link_status") == "invalid"
            and payload.get("membership_status") == "left"
            and payload.get("is_selected") is False
            for table, payload, _ in db.patches
        ))
        self.assertTrue(any(
            table == "telegram_groups"
            and payload.get("is_active") is False
            and payload.get("is_selected") is False
            for table, payload, _ in db.patches
        ))

    async def test_join_selection_is_limited_to_ten_candidates(self):
        class EmptyClient:
            pass

        db = FakeSupabase()
        db.selected = False
        result = await join_selected(EmptyClient(), db, leave_after=False)

        self.assertEqual(result["selected"], 0)
        candidate_queries = [params for table, params in db.gets if table == "telegram_group_candidates"]
        self.assertEqual(candidate_queries[0].get("limit"), "10")


    def test_private_invite_hash_accepts_full_plus_link(self):
        self.assertEqual(group_manager._private_hash("https://t.me/+AbCd_12345"), "AbCd_12345")

    def test_private_invite_hash_accepts_legacy_joinchat_link(self):
        self.assertEqual(group_manager._private_hash("https://t.me/joinchat/AbCd-12345"), "AbCd-12345")

    def test_private_invite_hash_accepts_already_extracted_token(self):
        self.assertEqual(group_manager._private_hash("AbCd_12345"), "AbCd_12345")

    def test_private_invite_hash_rejects_invalid_values(self):
        with self.assertRaises(ValueError):
            group_manager._private_hash("https://example.com/not-a-telegram-invite")


if __name__ == "__main__":
    unittest.main()

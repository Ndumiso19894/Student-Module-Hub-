import unittest

from group_manager import finish_download_group, join_selected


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
    def __init__(self, entity=None, visible=True, fail_delete=False):
        self.entity = entity or FakeEntity()
        self.dialogs = [FakeDialog(self.entity)] if visible else []
        self.fail_delete = fail_delete
        self.delete_calls = 0

    async def iter_dialogs(self):
        for dialog in self.dialogs:
            yield dialog

    async def get_entity(self, _chat_id):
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
    async def test_pre_existing_group_is_preserved(self):
        client = FakeClient()
        db = FakeSupabase(origin="pre_existing")

        result = await finish_download_group(client, db, "123")

        self.assertFalse(result["left"])
        self.assertFalse(result["chat_deleted"])
        self.assertEqual(client.delete_calls, 0)
        self.assertTrue(any(
            table == "telegram_groups" and payload.get("lifecycle_status") == "preserved_pre_existing"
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

    async def test_join_selection_is_limited_to_ten_candidates(self):
        class EmptyClient:
            pass

        db = FakeSupabase()
        db.selected = False
        result = await join_selected(EmptyClient(), db, leave_after=False)

        self.assertEqual(result["selected"], 0)
        candidate_queries = [params for table, params in db.gets if table == "telegram_group_candidates"]
        self.assertEqual(candidate_queries[0].get("limit"), "10")


if __name__ == "__main__":
    unittest.main()

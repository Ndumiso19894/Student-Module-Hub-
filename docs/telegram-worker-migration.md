# Supabase Telegram worker migration

## Status
This branch adds the durable control-plane schema only. It does not switch the production collector, start collection, move Telegram credentials, or change the existing Telegram session backup.

## Design
- Supabase owns the durable job queue, job leases, worker heartbeat and administrator visibility.
- The Python Telegram worker remains responsible for Telethon, Telegram group operations, downloading and rclone uploads.
- The existing `telegram_account.session` file remains encrypted/controlled by the existing private Drive credential workflow. It is never stored in Supabase.
- Existing `telegram_collection_control`, group records, message cursors, content hashes and storage routing remain authoritative during migration.
- A worker must register, claim jobs atomically, heartbeat its lease, and finish each job. Expired leases are requeued without resetting collection progress.

## Runtime constraint
Supabase Database and Edge Functions are not a persistent Python/Telethon process host. Edge Functions have bounded execution and are not suitable for holding a long-lived Telegram client. The queue therefore needs a separate Python worker runtime. The current GitHub Actions runner is ephemeral and starts only on schedule/dispatch; it can be used as a transitional queue consumer, but it does not provide a permanently connected process. A genuinely always-running worker needs an always-on host (self-hosted machine or an appropriate worker service). No paid host is assumed or provisioned by this change.

## Safe rollout
1. Apply this additive migration and verify queue RPC permissions.
2. Implement and test the Python queue adapter behind a disabled feature flag.
3. Add a worker runtime deployment target and persistent session-file mount/restore.
4. Add Android enqueue/status controls while retaining existing workflow triggers as fallback.
5. Test pause, stop, lease expiry, retry, deduplication and Telegram session recovery.
6. Cut over only after tests pass; leave collection disabled until the administrator explicitly resumes it.

## Security
Worker RPCs require the Supabase service role. The app-facing enqueue RPC requires an authenticated administrator. Worker metadata must never contain API hashes, Telegram login codes, session strings, passwords or storage tokens.

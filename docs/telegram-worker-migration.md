# Supabase Telegram worker migration

## Current implementation
- Supabase owns the durable Telegram job queue, job leases, worker heartbeat, administrator visibility and queue scheduling.
- A Supabase Cron job checks every two minutes and securely dispatches a worker only when collection is enabled and queued work exists.
- The scheduler secret is stored in Supabase Vault; the reservation RPC uses a short dispatch lease to prevent duplicate workflow dispatches.
- The Android administrator app can enqueue work, pause, resume, stop, and monitor the queue and worker.
- GitHub Actions is the short-lived Python execution environment. It is no longer the periodic scheduler.
- The existing Telegram session file remains in the existing private Google Drive location. It is never stored in Supabase.

## Worker lifecycle
1. Supabase Cron calls the protected scheduler Edge Function.
2. The scheduler reserves a dispatch lease and starts the GitHub Actions queue consumer.
3. The Python worker registers, claims one job atomically, and renews its lease while the collector runs.
4. The existing collector downloads the saved Telegram session from private Drive, verifies authorisation, processes the requested operation, and saves the session back through the existing workflow.
5. The worker reports the final job status and goes offline. The authenticated session file remains available for the next run.
6. Pending jobs are dispatched in sequence. Expired leases are recovered without resetting message cursors, content hashes or document history.

## Runtime constraint
Supabase Database and Edge Functions do not host a persistent Python/Telethon process. The current GitHub Actions worker is ephemeral and connects to Telegram only while processing a job. The saved session remains authenticated between runs, but the Telegram client is not held continuously online. A genuinely always-running Telegram connection would require an always-on Python host (self-hosted machine or an appropriate worker service). No paid host is assumed or provisioned.

## Safety and preservation
- Collection remains disabled until the administrator resumes it from the app.
- Pause preserves queued work; resume wakes the worker immediately.
- Stop cancels queued jobs and asks the active collector to stop at a safe checkpoint.
- Existing Telegram session, private Drive credential locations, collection cursors, document hashes, group records and storage routing remain unchanged.
- MEGA2 is optional. Its authentication failure does not block verified MEGA1 or Google Drive fallback.

## Security
Worker RPCs require the Supabase service role. The app-facing enqueue RPC requires an authenticated administrator. The scheduler endpoint checks a Vault-backed secret before reserving a dispatch. Worker metadata must never contain API hashes, Telegram login codes, session strings, passwords or storage tokens.

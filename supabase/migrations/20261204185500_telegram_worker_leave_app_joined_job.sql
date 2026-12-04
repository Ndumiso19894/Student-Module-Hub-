-- Add a dedicated queue operation for leaving only app-joined Telegram groups.
-- The collector validates membership_origin before issuing Telegram delete_dialog,
-- so pre-existing memberships remain protected.
alter table public.telegram_worker_jobs
  drop constraint if exists telegram_worker_jobs_job_type_check;

alter table public.telegram_worker_jobs
  add constraint telegram_worker_jobs_job_type_check
  check (
    job_type = any (
      array[
        'refresh',
        'download',
        'backfill',
        'catalogue',
        'discover_all',
        'discover_selected',
        'join',
        'leave',
        'leave_app_joined',
        'download_candidates',
        'bot_chat_send',
        'bot_chat_click',
        'auto_pipeline'
      ]::text[]
    )
  );

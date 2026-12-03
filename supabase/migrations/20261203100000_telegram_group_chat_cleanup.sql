-- Persist the Telegram chat cleanup result for each automatically processed module group.
alter table public.telegram_groups
  add column if not exists lifecycle_status text not null default 'not_started'
    check (lifecycle_status in ('not_started', 'processing', 'preserved_pre_existing', 'left', 'chat_deleted', 'exit_failed', 'chat_delete_failed')),
  add column if not exists chat_deleted_at timestamptz;


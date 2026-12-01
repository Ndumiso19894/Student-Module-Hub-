alter table public.telegram_collection_control
  add column if not exists progress jsonb not null default '{}'::jsonb;

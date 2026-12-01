alter table public.telegram_groups
  add column if not exists pause_requested boolean not null default false;

create index if not exists telegram_groups_pause_requested_idx
  on public.telegram_groups (pause_requested)
  where pause_requested = true;

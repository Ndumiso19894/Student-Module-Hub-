create table if not exists public.telegram_groups (
  telegram_chat_id text primary key,
  title text not null,
  is_selected boolean not null default false,
  is_active boolean not null default true,
  discovered_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  last_scan_at timestamptz,
  last_scan_status text not null default 'waiting',
  documents_downloaded bigint not null default 0,
  last_error text not null default ''
);

create index if not exists telegram_groups_active_selected_idx
  on public.telegram_groups (is_active, is_selected);

create table if not exists public.telegram_collection_control (
  id integer primary key check (id = 1),
  enabled boolean not null default true,
  run_requested boolean not null default false,
  last_group_sync_at timestamptz,
  last_run_started_at timestamptz,
  last_run_finished_at timestamptz,
  last_run_status text not null default 'not_started',
  last_run_summary text not null default '',
  updated_at timestamptz not null default now()
);

insert into public.telegram_collection_control (id)
values (1)
on conflict (id) do nothing;

alter table public.telegram_groups enable row level security;
alter table public.telegram_collection_control enable row level security;

revoke all on public.telegram_groups, public.telegram_collection_control from anon, authenticated;
grant select, update on public.telegram_groups, public.telegram_collection_control to authenticated;

drop policy if exists telegram_groups_admin_read on public.telegram_groups;
create policy telegram_groups_admin_read
  on public.telegram_groups for select to authenticated
  using ((select public.is_admin()));

drop policy if exists telegram_groups_admin_update on public.telegram_groups;
create policy telegram_groups_admin_update
  on public.telegram_groups for update to authenticated
  using ((select public.is_admin()))
  with check ((select public.is_admin()));

drop policy if exists telegram_control_admin_read on public.telegram_collection_control;
create policy telegram_control_admin_read
  on public.telegram_collection_control for select to authenticated
  using ((select public.is_admin()));

drop policy if exists telegram_control_admin_update on public.telegram_collection_control;
create policy telegram_control_admin_update
  on public.telegram_collection_control for update to authenticated
  using ((select public.is_admin()))
  with check ((select public.is_admin()));


alter table public.telegram_collection_control
  add column if not exists progress jsonb not null default '{}'::jsonb;

-- In-app Telegram module discovery and membership lifecycle.
-- Existing telegram_groups rows and document cursors are preserved.

alter table public.telegram_groups
  add column if not exists membership_origin text not null default 'pre_existing'
    check (membership_origin in ('pre_existing', 'joined_by_app')),
  add column if not exists joined_at timestamptz,
  add column if not exists left_at timestamptz,
  add column if not exists has_downloaded_documents boolean not null default false;

update public.telegram_groups set has_downloaded_documents = true where documents_downloaded > 0;

create table if not exists public.telegram_module_catalogue (
  module_code text primary key,
  module_name text not null default '',
  source_name text not null default 'google_drive_csv',
  selected_for_search boolean not null default false,
  is_active_source boolean not null default false,
  search_status text not null default 'pending'
    check (search_status in ('pending', 'searching', 'found', 'not_found', 'verification_required', 'requires_admin_approval', 'unclear', 'error')),
  search_attempts integer not null default 0 check (search_attempts >= 0),
  last_searched_at timestamptz,
  last_error text not null default '',
  updated_at timestamptz not null default now()
);

create table if not exists public.telegram_group_candidates (
  id uuid primary key default gen_random_uuid(),
  module_code text not null references public.telegram_module_catalogue(module_code) on update cascade on delete cascade,
  module_name text not null default '',
  group_title text not null,
  invite_link text not null,
  link_type text not null default 'unknown'
    check (link_type in ('private_invite', 'public_username', 'unknown')),
  link_status text not null default 'found'
    check (link_status in ('found', 'expired', 'verification_required', 'requires_admin_approval', 'not_found', 'unclear', 'error')),
  membership_status text not null default 'not_checked'
    check (membership_status in ('not_checked', 'not_member', 'member', 'join_request_pending', 'left', 'blocked', 'error')),
  membership_origin text not null default ''
    check (membership_origin in ('', 'pre_existing', 'joined_by_app')),
  telegram_chat_id text,
  is_selected boolean not null default false,
  user_confirmed_join_at timestamptz,
  discovered_at timestamptz not null default now(),
  last_checked_at timestamptz,
  joined_at timestamptz,
  left_at timestamptz,
  last_error text not null default '',
  unique (module_code, invite_link)
);

create index if not exists telegram_module_catalogue_search_idx
  on public.telegram_module_catalogue (selected_for_search, search_status, module_code);
create index if not exists telegram_group_candidates_selected_idx
  on public.telegram_group_candidates (is_selected, membership_status);
create index if not exists telegram_group_candidates_chat_idx
  on public.telegram_group_candidates (telegram_chat_id);

alter table public.telegram_module_catalogue enable row level security;
alter table public.telegram_group_candidates enable row level security;

revoke all on public.telegram_module_catalogue, public.telegram_group_candidates from anon, authenticated;
grant select, insert, update on public.telegram_module_catalogue, public.telegram_group_candidates to authenticated;

drop policy if exists telegram_module_catalogue_admin_read on public.telegram_module_catalogue;
create policy telegram_module_catalogue_admin_read
  on public.telegram_module_catalogue for select to authenticated
  using ((select public.is_admin()));
drop policy if exists telegram_module_catalogue_admin_insert on public.telegram_module_catalogue;
create policy telegram_module_catalogue_admin_insert
  on public.telegram_module_catalogue for insert to authenticated
  with check ((select public.is_admin()));
drop policy if exists telegram_module_catalogue_admin_update on public.telegram_module_catalogue;
create policy telegram_module_catalogue_admin_update
  on public.telegram_module_catalogue for update to authenticated
  using ((select public.is_admin()))
  with check ((select public.is_admin()));

drop policy if exists telegram_group_candidates_admin_read on public.telegram_group_candidates;
create policy telegram_group_candidates_admin_read
  on public.telegram_group_candidates for select to authenticated
  using ((select public.is_admin()));
drop policy if exists telegram_group_candidates_admin_insert on public.telegram_group_candidates;
create policy telegram_group_candidates_admin_insert
  on public.telegram_group_candidates for insert to authenticated
  with check ((select public.is_admin()));
drop policy if exists telegram_group_candidates_admin_update on public.telegram_group_candidates;
create policy telegram_group_candidates_admin_update
  on public.telegram_group_candidates for update to authenticated
  using ((select public.is_admin()))
  with check ((select public.is_admin()));


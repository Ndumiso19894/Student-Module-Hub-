-- Multi-account Google Drive storage foundation.
-- This migration is staged on a feature branch only; it is NOT applied to production.
-- OAuth refresh tokens must live in Supabase Vault (or another server-side secret
-- manager), never in these rows, GitHub source, or the Android application.

create table if not exists public.storage_accounts (
  id uuid primary key default gen_random_uuid(),
  provider text not null default 'google_drive'
    check (provider = 'google_drive'),
  account_label text not null check (char_length(account_label) between 1 and 100),
  google_subject text unique,
  google_email text,
  folder_id text,
  rclone_remote_name text not null unique,
  priority integer not null default 100 check (priority >= 0),
  quota_bytes bigint,
  total_bytes bigint,
  used_bytes bigint,
  free_bytes bigint,
  reserve_bytes bigint not null default 1073741824 check (reserve_bytes >= 0),
  enabled boolean not null default false,
  is_primary boolean not null default false,
  connection_status text not null default 'pending'
    check (connection_status in ('pending','connected','reauthorization_required','disabled','error')),
  credential_secret_name text unique,
  last_verified_at timestamptz,
  last_used_at timestamptz,
  last_upload_at timestamptz,
  last_upload_file_name text not null default '',
  last_error text not null default '',
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint storage_account_folder_required
    check (is_primary or folder_id is not null),
  constraint storage_account_oauth_required_when_connected
    check (connection_status <> 'connected' or is_primary or
      (google_subject is not null and google_email is not null and credential_secret_name is not null))
);

create unique index if not exists storage_accounts_one_primary_idx
  on public.storage_accounts (is_primary) where is_primary;


create unique index if not exists storage_accounts_folder_idx
  on public.storage_accounts (folder_id) where folder_id is not null;

create table if not exists public.storage_oauth_states (
  state_hash text primary key,
  storage_account_id uuid not null references public.storage_accounts(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  expires_at timestamptz not null,
  created_at timestamptz not null default now()
);

alter table public.storage_oauth_states enable row level security;
revoke all on public.storage_oauth_states from anon, authenticated;
grant all on public.storage_oauth_states to service_role;
grant all on public.storage_accounts, public.telegram_document_storage to service_role;

-- Only the trusted server-side OAuth callback/worker can read or write Drive tokens.
create or replace function public.store_drive_refresh_token(
  p_secret_name text,
  p_refresh_token text,
  p_description text default null
) returns uuid
language plpgsql
security definer
set search_path = ''
as $
declare
  v_id uuid;
begin
  if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
    raise exception 'service role required';
  end if;
  select id into v_id from vault.secrets where name = p_secret_name limit 1;
  if v_id is null then
    select vault.create_secret(p_refresh_token, p_secret_name, p_description) into v_id;
  else
    perform vault.update_secret(v_id, p_refresh_token, p_secret_name, p_description);
  end if;
  return v_id;
end;
$;

create or replace function public.read_drive_refresh_tokens()
returns table(secret_name text, refresh_token text)
language plpgsql
security definer
set search_path = ''
as $
begin
  if coalesce(current_setting('request.jwt.claim.role', true), '') <> 'service_role' then
    raise exception 'service role required';
  end if;
  return query
    select v.name, v.decrypted_secret
    from vault.decrypted_secrets v
    join public.storage_accounts a on a.credential_secret_name = v.name
    where a.credential_secret_name is not null;
end;
$;

revoke all on function public.store_drive_refresh_token(text, text, text) from public, anon, authenticated;
revoke all on function public.read_drive_refresh_tokens() from public, anon, authenticated;
grant execute on function public.store_drive_refresh_token(text, text, text) to service_role;
grant execute on function public.read_drive_refresh_tokens() to service_role;

create table if not exists public.telegram_document_storage (
  id uuid primary key default gen_random_uuid(),
  sha256 text not null unique check (sha256 ~ '^[0-9a-f]{64}$'),
  md5 text,
  file_name text not null,
  relative_path text not null,
  file_size_bytes bigint not null check (file_size_bytes >= 0),
  storage_account_id uuid not null references public.storage_accounts(id),
  remote_path text not null,
  telegram_chat_id text,
  telegram_message_id bigint,
  upload_status text not null default 'stored'
    check (upload_status in ('pending','uploading','stored','failed')),
  uploaded_at timestamptz,
  last_error text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

grant all on public.storage_accounts, public.telegram_document_storage to service_role;

create index if not exists telegram_document_storage_account_idx
  on public.telegram_document_storage(storage_account_id);
create index if not exists telegram_document_storage_status_idx
  on public.telegram_document_storage(upload_status);

alter table public.storage_accounts enable row level security;
alter table public.telegram_document_storage enable row level security;

revoke all on public.storage_accounts, public.telegram_document_storage from anon, authenticated;
grant select, insert, update, delete on public.storage_accounts, public.telegram_document_storage to authenticated;

create policy storage_accounts_admin_all on public.storage_accounts
  for all to authenticated using (public.is_admin()) with check (public.is_admin());

create policy telegram_document_storage_admin_all on public.telegram_document_storage
  for all to authenticated using (public.is_admin()) with check (public.is_admin());

-- The collector uses the service-role key and bypasses RLS. No student-facing
-- policies are created: students should access documents through existing app APIs.

-- Add MEGA as an optional secondary document-storage provider.
-- Credentials are supplied only through GitHub Actions secrets and are never
-- stored in public tables, app builds, or repository files.

alter table public.storage_accounts
  add column if not exists mega_email text;

alter table public.storage_accounts
  drop constraint if exists storage_accounts_provider_check;

alter table public.storage_accounts
  add constraint storage_accounts_provider_check
  check (provider in ('google_drive', 'mega'));

alter table public.storage_accounts
  drop constraint if exists storage_account_folder_required;

alter table public.storage_accounts
  add constraint storage_account_folder_required
  check (is_primary or provider = 'mega' or folder_id is not null);

alter table public.storage_accounts
  drop constraint if exists storage_account_oauth_required_when_connected;

alter table public.storage_accounts
  add constraint storage_account_oauth_required_when_connected
  check (
    connection_status <> 'connected'
    or is_primary
    or (
      provider = 'google_drive'
      and google_subject is not null
      and google_email is not null
      and credential_secret_name is not null
    )
    or (
      provider = 'mega'
      and mega_email is not null
    )
  );

alter table public.storage_accounts
  add constraint storage_account_provider_remote_check
  check (
    (provider = 'mega' and rclone_remote_name = 'mega:')
    or
    (provider = 'google_drive' and rclone_remote_name <> 'mega:')
  );

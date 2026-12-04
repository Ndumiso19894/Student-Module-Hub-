-- Add a second independently authenticated MEGA destination.
-- Account credentials are supplied through GitHub Actions secrets, never stored here.

alter table public.storage_accounts
  drop constraint if exists storage_account_provider_remote_check;

alter table public.storage_accounts
  add constraint storage_account_provider_remote_check
  check (
    (provider = 'mega' and rclone_remote_name ~ '^mega[0-9]*:$')
    or
    (provider = 'google_drive' and rclone_remote_name !~ '^mega[0-9]*:$')
  );

-- Preserve the existing MEGA account as priority 4; the second account is
-- priority 5, so it is selected only when the first account cannot fit a file
-- while maintaining its configured reserve.
update public.storage_accounts
set priority = 4
where provider = 'mega'
  and rclone_remote_name = 'mega:'
  and is_primary = false;

insert into public.storage_accounts (
  provider,
  account_label,
  mega_email,
  rclone_remote_name,
  priority,
  reserve_bytes,
  enabled,
  is_primary,
  connection_status,
  created_by
)
values (
  'mega',
  'MEGA Account 2',
  null,
  'mega2:',
  5,
  1073741824,
  true,
  false,
  'pending',
  (select created_by from public.storage_accounts where provider = 'mega' and rclone_remote_name = 'mega:' limit 1)
)
on conflict (rclone_remote_name) do update
set account_label = excluded.account_label,
    priority = excluded.priority,
    reserve_bytes = excluded.reserve_bytes,
    enabled = true,
    is_primary = false;


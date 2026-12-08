-- Register two additional MEGA destinations for the existing verified storage router.
-- Credentials are provided by GitHub Actions secrets and synced to Supabase Edge Function secrets.
-- These rows start pending and are only eligible for uploads after the collector verifies login and quota.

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
select
  'mega',
  v.account_label,
  null,
  v.remote_name,
  v.priority,
  1073741824,
  true,
  false,
  'pending',
  primary_account.created_by
from (
  values
    ('MEGA Account 4', 'mega4:', 7),
    ('MEGA Account 5', 'mega5:', 8)
) as v(account_label, remote_name, priority)
cross join lateral (
  select created_by
  from public.storage_accounts
  where provider = 'mega'
    and rclone_remote_name = 'mega:'
  limit 1
) as primary_account
on conflict (rclone_remote_name) do update
set account_label = excluded.account_label,
    priority = excluded.priority,
    reserve_bytes = excluded.reserve_bytes,
    enabled = true,
    is_primary = false;

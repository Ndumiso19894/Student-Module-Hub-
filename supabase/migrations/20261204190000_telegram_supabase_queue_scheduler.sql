-- Supabase-native dispatch scheduler for the durable Telegram worker queue.
-- Telegram collection remains gated by telegram_collection_control.enabled.
create table if not exists public.telegram_worker_scheduler_state (
  singleton boolean primary key default true check (singleton),
  dispatch_lease_until timestamptz,
  last_dispatch_at timestamptz,
  updated_at timestamptz not null default now()
);
insert into public.telegram_worker_scheduler_state(singleton)
values (true) on conflict (singleton) do nothing;
alter table public.telegram_worker_scheduler_state enable row level security;

do $$
begin
  if not exists (select 1 from vault.secrets where name = 'telegram_scheduler_secret') then
    perform vault.create_secret(
      encode(extensions.gen_random_bytes(32), 'hex'),
      'telegram_scheduler_secret',
      'Internal authentication token used only by the Supabase Telegram queue scheduler',
      null
    );
  end if;
end $$;

create or replace function public.telegram_scheduler_reserve_dispatch(p_scheduler_secret text)
returns boolean
language plpgsql
security definer
set search_path = public, vault, pg_temp
as $$
declare
  v_secret text;
  v_enabled boolean;
  v_stop_requested boolean;
  v_has_queued boolean;
  v_has_running boolean;
  v_reserved boolean := false;
begin
  select decrypted_secret into v_secret
  from vault.decrypted_secrets
  where name = 'telegram_scheduler_secret'
  limit 1;

  if v_secret is null or p_scheduler_secret is null or p_scheduler_secret <> v_secret then
    return false;
  end if;

  select enabled, stop_requested
  into v_enabled, v_stop_requested
  from public.telegram_collection_control
  where id = 1;

  if coalesce(v_enabled, false) is not true or coalesce(v_stop_requested, false) is true then
    return false;
  end if;

  select exists(select 1 from public.telegram_worker_jobs where status = 'queued')
  into v_has_queued;
  select exists(select 1 from public.telegram_worker_jobs where status = 'running')
  into v_has_running;

  if not coalesce(v_has_queued, false) or coalesce(v_has_running, false) then
    return false;
  end if;

  update public.telegram_worker_scheduler_state
  set dispatch_lease_until = now() + interval '3 minutes',
      last_dispatch_at = now(),
      updated_at = now()
  where singleton = true
    and (dispatch_lease_until is null or dispatch_lease_until <= now())
  returning true into v_reserved;

  return coalesce(v_reserved, false);
end;
$$;

revoke all on function public.telegram_scheduler_reserve_dispatch(text) from public, authenticated;
grant execute on function public.telegram_scheduler_reserve_dispatch(text) to anon, service_role;

select cron.schedule(
  'telegram-supabase-queue-dispatch',
  '*/2 * * * *',
  $cron$
    select net.http_post(
      url := 'https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/telegram-worker-scheduler',
      body := jsonb_build_object(
        'scheduler_secret',
        (select decrypted_secret from vault.decrypted_secrets where name = 'telegram_scheduler_secret' limit 1)
      ),
      headers := jsonb_build_object('Content-Type', 'application/json'),
      timeout_milliseconds := 10000
    );
  $cron$
);

-- Durable Supabase control plane for the Telegram worker.
-- Additive only: preserves existing collection controls, cursors, hashes and storage records.
-- The worker session file and Telegram credentials remain outside Supabase.

create table if not exists public.telegram_worker_instances (
    worker_id text primary key,
    runtime text not null default 'python',
    worker_version text not null default 'unknown',
    status text not null default 'offline'
        check (status in ('online','busy','offline','error')),
    telegram_session_status text not null default 'unknown'
        check (telegram_session_status in ('unknown','authorised','reauth_required','disconnected')),
    current_job_id uuid,
    started_at timestamptz not null default now(),
    heartbeat_at timestamptz,
    last_error text not null default '',
    metadata jsonb not null default '{}'::jsonb
);

create table if not exists public.telegram_worker_jobs (
    id uuid primary key default gen_random_uuid(),
    job_type text not null check (job_type in (
        'refresh','download','backfill','catalogue','discover_all',
        'discover_selected','join','leave','download_candidates',
        'bot_chat_send','bot_chat_click','auto_pipeline'
    )),
    status text not null default 'queued'
        check (status in ('queued','running','completed','failed','cancelled')),
    priority integer not null default 100,
    payload jsonb not null default '{}'::jsonb
        check (jsonb_typeof(payload) = 'object'),
    result jsonb not null default '{}'::jsonb
        check (jsonb_typeof(result) = 'object'),
    idempotency_key text,
    requested_by uuid references auth.users(id) on delete set null,
    created_at timestamptz not null default now(),
    available_at timestamptz not null default now(),
    claimed_by text references public.telegram_worker_instances(worker_id) on delete set null,
    claimed_at timestamptz,
    heartbeat_at timestamptz,
    lease_expires_at timestamptz,
    started_at timestamptz,
    finished_at timestamptz,
    attempt_count integer not null default 0 check (attempt_count >= 0),
    max_attempts integer not null default 3 check (max_attempts between 1 and 20),
    last_error text not null default ''
);

create index if not exists telegram_worker_jobs_claim_idx
    on public.telegram_worker_jobs (priority asc, available_at asc, created_at asc)
    where status = 'queued';

create index if not exists telegram_worker_jobs_lease_idx
    on public.telegram_worker_jobs (lease_expires_at)
    where status = 'running';

create unique index if not exists telegram_worker_jobs_idempotency_idx
    on public.telegram_worker_jobs (idempotency_key)
    where idempotency_key is not null;

alter table public.telegram_worker_instances enable row level security;
alter table public.telegram_worker_jobs enable row level security;

revoke all on public.telegram_worker_instances from anon, authenticated;
revoke all on public.telegram_worker_jobs from anon, authenticated;
grant all on public.telegram_worker_instances to service_role;
grant all on public.telegram_worker_jobs to service_role;

drop policy if exists telegram_worker_instances_admin_read on public.telegram_worker_instances;
create policy telegram_worker_instances_admin_read
    on public.telegram_worker_instances for select to authenticated
    using (public.is_admin());

drop policy if exists telegram_worker_jobs_admin_read on public.telegram_worker_jobs;
create policy telegram_worker_jobs_admin_read
    on public.telegram_worker_jobs for select to authenticated
    using (public.is_admin());

-- App-facing enqueue: administrators only. Queueing does not start work while
-- telegram_collection_control.enabled is false.
create or replace function public.telegram_enqueue_worker_job(
    p_job_type text,
    p_payload jsonb default '{}'::jsonb,
    p_priority integer default 100,
    p_idempotency_key text default null
)
returns public.telegram_worker_jobs
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_job public.telegram_worker_jobs;
begin
    if auth.uid() is null or coalesce(public.is_admin(), false) is not true then
        raise exception 'Administrator access is required.' using errcode = '42501';
    end if;

    if p_job_type not in (
        'refresh','download','backfill','catalogue','discover_all',
        'discover_selected','join','leave','download_candidates',
        'bot_chat_send','bot_chat_click','auto_pipeline'
    ) then
        raise exception 'Unsupported Telegram job type.';
    end if;
    if p_payload is null or jsonb_typeof(p_payload) <> 'object' then
        raise exception 'Job payload must be a JSON object.';
    end if;
    if p_priority < 0 or p_priority > 10000 then
        raise exception 'Job priority must be between 0 and 10000.';
    end if;

    insert into public.telegram_worker_jobs (
        job_type, payload, priority, idempotency_key, requested_by
    ) values (
        p_job_type, p_payload, p_priority, nullif(trim(p_idempotency_key), ''), auth.uid()
    )
    on conflict (idempotency_key) where idempotency_key is not null
    do nothing
    returning * into v_job;

    if v_job.id is null and nullif(trim(p_idempotency_key), '') is not null then
        select * into v_job
        from public.telegram_worker_jobs
        where idempotency_key = trim(p_idempotency_key);
    end if;

    return v_job;
end;
$$;

-- Worker-only registration. No Telegram credentials or session bytes are accepted.
create or replace function public.telegram_register_worker(
    p_worker_id text,
    p_runtime text default 'python',
    p_worker_version text default 'unknown',
    p_metadata jsonb default '{}'::jsonb
)
returns public.telegram_worker_instances
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_worker public.telegram_worker_instances;
begin
    if auth.role() <> 'service_role' then
        raise exception 'Worker service role required.' using errcode = '42501';
    end if;
    if p_worker_id is null or length(trim(p_worker_id)) < 8 or length(p_worker_id) > 160 then
        raise exception 'Worker ID must contain between 8 and 160 characters.';
    end if;
    if p_metadata is null or jsonb_typeof(p_metadata) <> 'object' then
        raise exception 'Worker metadata must be a JSON object.';
    end if;

    insert into public.telegram_worker_instances (
        worker_id, runtime, worker_version, status, heartbeat_at, metadata
    ) values (
        trim(p_worker_id), coalesce(nullif(trim(p_runtime), ''), 'python'),
        coalesce(nullif(trim(p_worker_version), ''), 'unknown'),
        'online', now(), p_metadata
    )
    on conflict (worker_id) do update set
        runtime = excluded.runtime,
        worker_version = excluded.worker_version,
        status = case
            when public.telegram_worker_instances.current_job_id is null then 'online'
            else 'busy'
        end,
        heartbeat_at = now(),
        metadata = excluded.metadata
    returning * into v_worker;

    return v_worker;
end;
$$;

-- Atomically claim one job with SKIP LOCKED. Expired leases are safely requeued;
-- attempts that are exhausted are marked failed. Collection must be enabled.
create or replace function public.telegram_claim_worker_job(
    p_worker_id text,
    p_lease_seconds integer default 120
)
returns setof public.telegram_worker_jobs
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_job public.telegram_worker_jobs;
begin
    if auth.role() <> 'service_role' then
        raise exception 'Worker service role required.' using errcode = '42501';
    end if;
    if p_lease_seconds < 30 or p_lease_seconds > 900 then
        raise exception 'Lease must be between 30 and 900 seconds.';
    end if;
    if not exists (
        select 1 from public.telegram_worker_instances
        where worker_id = p_worker_id
    ) then
        raise exception 'Worker must register before claiming jobs.';
    end if;
    if not exists (
        select 1 from public.telegram_collection_control
        where id = 1 and enabled = true and stop_requested = false
    ) then
        return;
    end if;

    update public.telegram_worker_jobs
       set status = case when attempt_count >= max_attempts then 'failed' else 'queued' end,
           claimed_by = null,
           claimed_at = null,
           heartbeat_at = null,
           lease_expires_at = null,
           finished_at = case when attempt_count >= max_attempts then now() else null end,
           available_at = case when attempt_count >= max_attempts then available_at else now() end,
           last_error = case
               when attempt_count >= max_attempts then 'Worker lease expired; maximum attempts reached.'
               else 'Worker lease expired; job returned to queue.'
           end
     where status = 'running' and lease_expires_at < now();

    select * into v_job
      from public.telegram_worker_jobs
     where status = 'queued' and available_at <= now()
     order by priority asc, available_at asc, created_at asc
     for update skip locked
     limit 1;

    if v_job.id is null then
        update public.telegram_worker_instances
           set status = 'online', current_job_id = null, heartbeat_at = now()
         where worker_id = p_worker_id;
        return;
    end if;

    update public.telegram_worker_jobs
       set status = 'running',
           claimed_by = p_worker_id,
           claimed_at = now(),
           heartbeat_at = now(),
           lease_expires_at = now() + make_interval(secs => p_lease_seconds),
           started_at = coalesce(started_at, now()),
           attempt_count = attempt_count + 1,
           last_error = ''
     where id = v_job.id
     returning * into v_job;

    update public.telegram_worker_instances
       set status = 'busy', current_job_id = v_job.id, heartbeat_at = now()
     where worker_id = p_worker_id;

    return next v_job;
end;
$$;

create or replace function public.telegram_worker_heartbeat(
    p_worker_id text,
    p_job_id uuid default null,
    p_lease_seconds integer default 120,
    p_session_status text default 'unknown'
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_updated integer;
begin
    if auth.role() <> 'service_role' then
        raise exception 'Worker service role required.' using errcode = '42501';
    end if;
    if p_session_status not in ('unknown','authorised','reauth_required','disconnected') then
        raise exception 'Invalid Telegram session status.';
    end if;
    if p_lease_seconds < 30 or p_lease_seconds > 900 then
        raise exception 'Lease must be between 30 and 900 seconds.';
    end if;

    update public.telegram_worker_instances
       set status = case when p_job_id is null then 'online' else 'busy' end,
           current_job_id = p_job_id,
           heartbeat_at = now(),
           telegram_session_status = p_session_status,
           last_error = ''
     where worker_id = p_worker_id;
    if not found then return false; end if;

    if p_job_id is not null then
        update public.telegram_worker_jobs
           set heartbeat_at = now(),
               lease_expires_at = now() + make_interval(secs => p_lease_seconds)
         where id = p_job_id and status = 'running' and claimed_by = p_worker_id;
        get diagnostics v_updated = row_count;
        return v_updated = 1;
    end if;
    return true;
end;
$$;

create or replace function public.telegram_finish_worker_job(
    p_worker_id text,
    p_job_id uuid,
    p_status text,
    p_result jsonb default '{}'::jsonb,
    p_error text default ''
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_updated integer;
begin
    if auth.role() <> 'service_role' then
        raise exception 'Worker service role required.' using errcode = '42501';
    end if;
    if p_status not in ('completed','failed','cancelled') then
        raise exception 'Invalid terminal job status.';
    end if;
    if p_result is null or jsonb_typeof(p_result) <> 'object' then
        raise exception 'Job result must be a JSON object.';
    end if;

    update public.telegram_worker_jobs
       set status = p_status,
           result = p_result,
           last_error = left(coalesce(p_error, ''), 4000),
           finished_at = now(),
           lease_expires_at = null,
           heartbeat_at = now()
     where id = p_job_id and status = 'running' and claimed_by = p_worker_id;
    get diagnostics v_updated = row_count;

    update public.telegram_worker_instances
       set status = case when p_status = 'failed' then 'error' else 'online' end,
           current_job_id = null,
           heartbeat_at = now(),
           last_error = case when p_status = 'failed' then left(coalesce(p_error, ''), 4000) else '' end
     where worker_id = p_worker_id;

    return v_updated = 1;
end;
$$;

revoke all on function public.telegram_enqueue_worker_job(text,jsonb,integer,text) from public, anon;
grant execute on function public.telegram_enqueue_worker_job(text,jsonb,integer,text) to authenticated;

revoke all on function public.telegram_register_worker(text,text,text,jsonb) from public, anon, authenticated;
revoke all on function public.telegram_claim_worker_job(text,integer) from public, anon, authenticated;
revoke all on function public.telegram_worker_heartbeat(text,uuid,integer,text) from public, anon, authenticated;
revoke all on function public.telegram_finish_worker_job(text,uuid,text,jsonb,text) from public, anon, authenticated;
grant execute on function public.telegram_register_worker(text,text,text,jsonb) to service_role;
grant execute on function public.telegram_claim_worker_job(text,integer) to service_role;
grant execute on function public.telegram_worker_heartbeat(text,uuid,integer,text) to service_role;
grant execute on function public.telegram_finish_worker_job(text,uuid,text,jsonb,text) to service_role;

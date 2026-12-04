-- Make idempotency keys directly usable by PostgREST upserts.
-- PostgreSQL UNIQUE indexes permit multiple NULL values, so no partial index is needed.
drop index if exists public.telegram_worker_jobs_idempotency_idx;
create unique index telegram_worker_jobs_idempotency_idx
    on public.telegram_worker_jobs (idempotency_key);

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
    on conflict (idempotency_key) do nothing
    returning * into v_job;

    if v_job.id is null and nullif(trim(p_idempotency_key), '') is not null then
        select * into v_job
        from public.telegram_worker_jobs
        where idempotency_key = trim(p_idempotency_key);
    end if;
    return v_job;
end;
$$;

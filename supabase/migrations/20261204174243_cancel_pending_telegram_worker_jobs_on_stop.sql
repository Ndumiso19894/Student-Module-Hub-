-- Stop requests cancel queued jobs as well as the active safe batch.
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
    if not exists (select 1 from public.telegram_worker_instances where worker_id = p_worker_id) then
        raise exception 'Worker must register before claiming jobs.';
    end if;
    if exists (select 1 from public.telegram_collection_control where id = 1 and stop_requested = true) then
        update public.telegram_worker_jobs
           set status = 'cancelled', finished_at = now(),
               last_error = 'Cancelled by administrator before execution.'
         where status = 'queued';
        return;
    end if;
    if not exists (select 1 from public.telegram_collection_control where id = 1 and enabled = true) then
        return;
    end if;

    update public.telegram_worker_jobs
       set status = case when attempt_count >= max_attempts then 'failed' else 'queued' end,
           claimed_by = null, claimed_at = null, heartbeat_at = null, lease_expires_at = null,
           finished_at = case when attempt_count >= max_attempts then now() else null end,
           available_at = case when attempt_count >= max_attempts then available_at else now() end,
           last_error = case when attempt_count >= max_attempts
               then 'Worker lease expired; maximum attempts reached.'
               else 'Worker lease expired; job returned to queue.' end
     where status = 'running' and lease_expires_at < now();

    select * into v_job from public.telegram_worker_jobs
     where status = 'queued' and available_at <= now()
     order by priority asc, available_at asc, created_at asc
     for update skip locked limit 1;

    if v_job.id is null then
        update public.telegram_worker_instances
           set status = 'online', current_job_id = null, heartbeat_at = now()
         where worker_id = p_worker_id;
        return;
    end if;

    update public.telegram_worker_jobs
       set status = 'running', claimed_by = p_worker_id, claimed_at = now(),
           heartbeat_at = now(), lease_expires_at = now() + make_interval(secs => p_lease_seconds),
           started_at = coalesce(started_at, now()), attempt_count = attempt_count + 1, last_error = ''
     where id = v_job.id returning * into v_job;

    update public.telegram_worker_instances
       set status = 'busy', current_job_id = v_job.id, heartbeat_at = now()
     where worker_id = p_worker_id;
    return next v_job;
end;
$$;

create or replace function public.telegram_finish_worker_job(
    p_worker_id text, p_job_id uuid, p_status text,
    p_result jsonb default '{}'::jsonb, p_error text default ''
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare v_updated integer;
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
       set status = p_status, result = p_result,
           last_error = left(coalesce(p_error, ''), 4000),
           finished_at = now(), lease_expires_at = null, heartbeat_at = now()
     where id = p_job_id and status = 'running' and claimed_by = p_worker_id;
    get diagnostics v_updated = row_count;

    if p_status = 'cancelled' then
        update public.telegram_worker_jobs
           set status = 'cancelled', finished_at = now(),
               last_error = 'Cancelled by administrator with the active operation.'
         where status = 'queued';
    end if;

    update public.telegram_worker_instances
       set status = case when p_status = 'failed' then 'error' else 'online' end,
           current_job_id = null, heartbeat_at = now(),
           last_error = case when p_status = 'failed' then left(coalesce(p_error, ''), 4000) else '' end
     where worker_id = p_worker_id;
    return v_updated = 1;
end;
$$;

-- Preserve an authenticated session state when the lease heartbeat does not
-- carry a new authentication result. The worker reports 'authorised' after
-- Telethon confirms the existing saved session is valid.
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
           telegram_session_status = case
               when p_session_status = 'unknown' then telegram_session_status
               else p_session_status
           end,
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

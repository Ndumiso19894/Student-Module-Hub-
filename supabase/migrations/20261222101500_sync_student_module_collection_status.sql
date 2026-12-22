-- Keep student-facing collection status in sync with the existing durable Telegram worker.
create or replace function public.sync_student_module_collection_request_status()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_code text := upper(coalesce(new.payload->>'requested_module_code',''));
  v_status text;
begin
  if v_code !~ '^[A-Z]{2,5}[0-9]{3,5}$' then
    return new;
  end if;
  v_status := case new.status
    when 'queued' then 'queued'
    when 'running' then 'searching'
    when 'completed' then 'verifying'
    when 'failed' then 'failed'
    when 'cancelled' then 'needs_review'
    else null
  end;
  if v_status is not null then
    update public.student_module_collection_requests
       set status=v_status, updated_at=now()
     where module_code=v_code and status not in ('available','not_found');
  end if;
  return new;
end;
$$;

drop trigger if exists sync_student_module_collection_request_status on public.telegram_worker_jobs;
create trigger sync_student_module_collection_request_status
after insert or update of status on public.telegram_worker_jobs
for each row execute function public.sync_student_module_collection_request_status();

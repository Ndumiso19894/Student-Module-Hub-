-- Screenshot assignment planner collection requests.
-- Uses the existing Telegram module catalogue and durable worker queue.
create table if not exists public.student_module_collection_requests (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  module_code text not null check (module_code ~ '^[A-Z]{2,5}[0-9]{3,5}$'),
  status text not null default 'queued'
    check (status in ('queued','searching','downloading','verifying','available','not_found','needs_review','failed')),
  telegram_job_id uuid references public.telegram_worker_jobs(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (user_id, module_code)
);
create index if not exists student_module_collection_requests_user_idx
  on public.student_module_collection_requests(user_id, created_at desc);
create index if not exists student_module_collection_requests_code_idx
  on public.student_module_collection_requests(module_code, status);

alter table public.student_module_collection_requests enable row level security;
revoke all on public.student_module_collection_requests from anon, authenticated;
grant select on public.student_module_collection_requests to authenticated;
drop policy if exists "Students read their own module collection requests" on public.student_module_collection_requests;
create policy "Students read their own module collection requests"
  on public.student_module_collection_requests for select to authenticated
  using (auth.uid() = user_id);

create or replace function public.request_student_module_collection(p_module_code text)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_code text := upper(regexp_replace(coalesce(p_module_code,''), '[^A-Za-z0-9]', '', 'g'));
  v_request public.student_module_collection_requests;
  v_job public.telegram_worker_jobs;
begin
  if auth.uid() is null then
    raise exception 'Sign in is required.' using errcode = '42501';
  end if;
  if v_code !~ '^[A-Z]{2,5}[0-9]{3,5}$' then
    raise exception 'Enter a valid module code.' using errcode = '22023';
  end if;

  insert into public.student_module_collection_requests(user_id,module_code,status)
  values(auth.uid(),v_code,'queued')
  on conflict(user_id,module_code) do update
    set updated_at=now(),
        status=case when public.student_module_collection_requests.status in ('available','searching','downloading','verifying') then public.student_module_collection_requests.status else 'queued' end
  returning * into v_request;

  if v_request.status = 'available' then
    return jsonb_build_object('request_id',v_request.id,'status','available','module_code',v_code,'message','This module has already been collected.');
  end if;

  update public.telegram_module_catalogue
     set selected_for_search = true
   where upper(module_code) = v_code and is_active_source = true;

  if not found then
    update public.student_module_collection_requests
       set status='needs_review', updated_at=now()
     where id=v_request.id
     returning * into v_request;
    return jsonb_build_object('request_id',v_request.id,'status','needs_review','module_code',v_code,'message','This module is not yet in the collector catalogue. It has been recorded for catalogue review.');
  end if;

  select * into v_job
    from public.telegram_worker_jobs
   where status in ('queued','running')
     and payload->>'requested_module_code'=v_code
   order by created_at desc
   limit 1;

  if v_job.id is null then
    insert into public.telegram_worker_jobs(job_type,status,priority,payload,idempotency_key,requested_by)
    values(
      'auto_pipeline','queued',20,
      jsonb_build_object('scope','selected','requested_module_code',v_code,'source','student_dashboard'),
      'student-module:'||v_code||':'||v_request.id::text,
      auth.uid()
    )
    returning * into v_job;
  end if;

  update public.student_module_collection_requests
     set telegram_job_id=v_job.id, updated_at=now()
   where id=v_request.id;

  return jsonb_build_object(
    'request_id',v_request.id,
    'job_id',v_job.id,
    'status','queued',
    'module_code',v_code,
    'message','Your module has been added to the shared Telegram collection queue.'
  );
end;
$$;

revoke all on function public.request_student_module_collection(text) from public, anon;
grant execute on function public.request_student_module_collection(text) to authenticated;

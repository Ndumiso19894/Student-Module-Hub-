create or replace function public.get_module_recent_uploads()
returns table(module_folder text, latest_upload timestamptz)
language sql
stable
security invoker
set search_path = public
as $$
  select
    split_part(relative_path, '/', 1) as module_folder,
    max(coalesce(uploaded_at, created_at)) as latest_upload
  from public.telegram_document_storage
  where upload_status = 'stored'
    and relative_path is not null
    and position('/' in relative_path) > 0
  group by split_part(relative_path, '/', 1);
$$;

revoke all on function public.get_module_recent_uploads() from public, anon, authenticated;
grant execute on function public.get_module_recent_uploads() to service_role;

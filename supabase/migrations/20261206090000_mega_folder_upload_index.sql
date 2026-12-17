create or replace function public.get_mega_folder_upload_index(p_relative_prefix text)
returns table (
  relative_path text,
  remote_path text,
  file_size_bytes bigint,
  latest_upload timestamptz
)
language sql
stable
security invoker
set search_path = public
as $$
  select
    t.relative_path,
    t.remote_path,
    t.file_size_bytes,
    max(coalesce(t.uploaded_at, t.created_at)) as latest_upload
  from public.telegram_document_storage t
  where t.upload_status = 'stored'
    and t.relative_path is not null
    and p_relative_prefix is not null
    and left(t.relative_path, length(p_relative_prefix)) = p_relative_prefix
  group by t.relative_path, t.remote_path, t.file_size_bytes;
$$;

revoke all on function public.get_mega_folder_upload_index(text) from public, anon, authenticated;
grant execute on function public.get_mega_folder_upload_index(text) to service_role;

alter table public.telegram_collection_control
  add column if not exists module_csv_file_id text not null default '';

do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.telegram_collection_control'::regclass
      and conname = 'telegram_collection_control_module_csv_file_id_check'
  ) then
    alter table public.telegram_collection_control
      add constraint telegram_collection_control_module_csv_file_id_check
      check (module_csv_file_id = '' or module_csv_file_id ~ '^[A-Za-z0-9_-]{10,200}$');
  end if;
end
$$;

comment on column public.telegram_collection_control.module_csv_file_id
  is 'Optional Google Drive file ID for the UNISA module catalogue CSV; blank uses the configured default.';

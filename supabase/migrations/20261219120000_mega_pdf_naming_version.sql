alter table public.mega_pdf_rename_jobs
  add column if not exists naming_version integer not null default 0;
create index if not exists mega_pdf_rename_jobs_naming_version_idx
  on public.mega_pdf_rename_jobs(naming_version, status);

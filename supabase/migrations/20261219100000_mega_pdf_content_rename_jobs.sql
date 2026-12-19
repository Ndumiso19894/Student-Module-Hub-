create table if not exists public.mega_pdf_rename_jobs (
  storage_document_id uuid primary key references public.telegram_document_storage(id) on delete cascade,
  original_file_name text not null,
  original_relative_path text not null,
  original_remote_path text not null,
  proposed_file_name text,
  extracted_first_page_text text,
  extraction_method text,
  confidence numeric(4,3),
  status text not null default 'pending'
    check (status in ('pending','renamed','unchanged','needs_review','failed','rollback_required')),
  error_message text,
  processed_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

alter table public.mega_pdf_rename_jobs enable row level security;
revoke all on public.mega_pdf_rename_jobs from anon, authenticated;
grant all on public.mega_pdf_rename_jobs to service_role;
create index if not exists mega_pdf_rename_jobs_status_idx
  on public.mega_pdf_rename_jobs(status, created_at);

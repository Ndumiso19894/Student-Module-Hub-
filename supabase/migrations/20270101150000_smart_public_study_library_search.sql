-- Add indexed trigram search over the public study-material file catalogue.
-- The search RPC is refined in the immediately following migration.
create index if not exists telegram_document_storage_stored_path_trgm_idx
  on public.telegram_document_storage using gin (lower(relative_path) extensions.gin_trgm_ops)
  where upload_status = 'stored' and relative_path is not null;

-- Shared, short-lived cache for MEGA module and folder listings.
-- Stores metadata only; PDF bytes and credentials are never stored here.
create table if not exists public.mega_materials_metadata_cache (
  cache_key text primary key,
  payload jsonb not null,
  expires_at timestamptz not null,
  updated_at timestamptz not null default now()
);

create index if not exists mega_materials_metadata_cache_expires_at_idx
  on public.mega_materials_metadata_cache (expires_at);

alter table public.mega_materials_metadata_cache enable row level security;
revoke all on table public.mega_materials_metadata_cache from public, anon, authenticated;
grant select, insert, update, delete on table public.mega_materials_metadata_cache to service_role;

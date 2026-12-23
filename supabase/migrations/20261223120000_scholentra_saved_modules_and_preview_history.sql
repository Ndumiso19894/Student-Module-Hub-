-- Student-owned module bookmarks and PDF preview history for Scholentra.
create table if not exists public.student_saved_modules (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  folder_id text not null,
  module_code text not null default '' check (char_length(module_code) <= 40),
  module_name text not null default '' check (char_length(module_name) <= 180),
  created_at timestamptz not null default now(),
  unique (user_id, folder_id)
);
create index if not exists student_saved_modules_user_created_idx
  on public.student_saved_modules(user_id, created_at desc);
alter table public.student_saved_modules enable row level security;
grant select, insert, delete on public.student_saved_modules to authenticated;
drop policy if exists "Students manage their saved modules" on public.student_saved_modules;
create policy "Students manage their saved modules"
  on public.student_saved_modules for all to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

create table if not exists public.student_preview_history (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  external_file_id text not null,
  file_name text not null default '' check (char_length(file_name) <= 500),
  module_code text not null default '' check (char_length(module_code) <= 180),
  folder_id text not null default '',
  viewed_at timestamptz not null default now()
);
create index if not exists student_preview_history_user_viewed_idx
  on public.student_preview_history(user_id, viewed_at desc);
alter table public.student_preview_history enable row level security;
grant select, insert, delete on public.student_preview_history to authenticated;
drop policy if exists "Students manage their own preview history" on public.student_preview_history;
create policy "Students manage their own preview history"
  on public.student_preview_history for all to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

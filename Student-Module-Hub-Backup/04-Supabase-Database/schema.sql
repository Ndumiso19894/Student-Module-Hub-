-- Student Module Hub — logical PostgreSQL schema export
-- Source: Supabase project kcejjvrbuuynwxobafzg (PostgreSQL 17.11)
-- Exported: 2026-12-02 UTC through the Supabase Management API catalog.
-- This is a catalog-derived logical schema, not a pg_dump archive. It covers
-- public tables, constraints, indexes, functions, triggers, RLS and grants.
-- Supabase-managed schemas (auth, storage, realtime, vault) are platform-managed;
-- the auth user records and storage metadata are exported separately.

begin;

create extension if not exists pgcrypto with schema extensions;
create extension if not exists "uuid-ossp" with schema extensions;
create extension if not exists pg_stat_statements with schema extensions;
create extension if not exists pg_net with schema extensions;
create extension if not exists pg_cron;
create extension if not exists supabase_vault with schema vault;

-- Tables --------------------------------------------------------------------

create table if not exists public.colleges (
  id text primary key,
  name text not null unique,
  official_url text not null default '',
  created_at timestamp with time zone not null default now()
);

create table if not exists public.qualifications (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  description text not null default '',
  published boolean not null default false,
  created_at timestamp with time zone not null default now(),
  college_id text references public.colleges(id) on delete restrict,
  qualification_code text not null default '',
  qualification_level text not null default '',
  academic_year integer,
  official_url text not null default ''
);

create table if not exists public.modules (
  id uuid primary key default gen_random_uuid(),
  qualification_id uuid not null references public.qualifications(id) on delete restrict,
  title text not null,
  code text not null default '',
  description text not null default '',
  published boolean not null default false,
  created_at timestamp with time zone not null default now(),
  credits integer,
  nqf_level integer,
  semester text not null default '',
  academic_year integer,
  official_url text not null default ''
);

create table if not exists public.documents (
  id uuid primary key default gen_random_uuid(),
  module_id uuid not null references public.modules(id) on delete restrict,
  title text not null,
  description text not null default '',
  published boolean not null default false,
  created_at timestamp with time zone not null default now(),
  category text not null default 'Other Study Materials',
  academic_year integer,
  semester text not null default '',
  constraint documents_category_check check (category = any (array[
    'Study Guides','Tutorial Letters','Assignment Questions',
    'Examination Question Papers','Examination Memorandums','Prescribed Books',
    'Lecture Notes','Other Study Materials']::text[]))
);

create table if not exists public.document_sources (
  document_id uuid primary key references public.documents(id) on delete cascade,
  provider text not null default 'google_drive' check (provider = 'google_drive'),
  external_file_id text not null unique,
  mime_type text not null default 'application/pdf' check (mime_type = 'application/pdf'),
  size_bytes bigint,
  drive_modified_at timestamp with time zone,
  created_at timestamp with time zone not null default now(),
  updated_at timestamp with time zone not null default now(),
  storage_path text
);

create table if not exists public.drive_import_candidates (
  id uuid primary key default gen_random_uuid(),
  drive_file_id text not null unique,
  file_name text not null,
  mime_type text not null default 'application/pdf',
  size_bytes bigint,
  drive_modified_at timestamp with time zone,
  parent_folder_id text,
  suggested_module_id uuid references public.modules(id) on delete set null,
  suggested_category text not null default 'Other Study Materials',
  confidence numeric not null default 0 check (confidence >= 0 and confidence <= 1),
  evidence jsonb not null default '[]'::jsonb,
  status text not null default 'pending',
  imported_document_id uuid references public.documents(id) on delete set null,
  content_sha256 text,
  last_scanned_at timestamp with time zone not null default now(),
  created_at timestamp with time zone not null default now(),
  updated_at timestamp with time zone not null default now(),
  suggested_title text,
  constraint drive_import_candidates_status_check check (status = any (array[
    'pending','needs_review','approved','rejected','imported','unclassified']::text[])),
  constraint drive_import_candidates_suggested_category_check check (suggested_category = any (array[
    'Study Guides','Tutorial Letters','Assignment Questions',
    'Examination Question Papers','Examination Memorandums','Prescribed Books',
    'Lecture Notes','Other Study Materials']::text[]))
);

create table if not exists public.drive_importer_cron_auth (
  id integer primary key check (id = 1),
  secret text not null
);

create table if not exists public.module_requests (
  id uuid primary key default gen_random_uuid(),
  requester_id uuid not null references auth.users(id) on delete cascade,
  module_code text not null,
  module_name text not null,
  qualification text not null default '',
  notes text not null default '',
  status text not null default 'pending',
  created_at timestamp with time zone not null default now(),
  constraint module_requests_status_check check (status = any (array[
    'pending','reviewed','fulfilled','rejected']::text[]))
);

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default '',
  role text not null default 'student',
  created_at timestamp with time zone not null default now(),
  constraint profiles_display_name_check check (char_length(display_name) <= 120),
  constraint profiles_role_check check (role = any (array['student','admin']::text[]))
);

create table if not exists public.student_reviews (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  display_name text not null default 'Student',
  rating smallint not null,
  comment text not null,
  approved boolean not null default false,
  created_at timestamp with time zone not null default now(),
  constraint student_reviews_display_name_check check (char_length(display_name) <= 120),
  constraint student_reviews_rating_check check (rating >= 1 and rating <= 5),
  constraint student_reviews_comment_check check (
    char_length(btrim(comment)) >= 5 and char_length(btrim(comment)) <= 1000)
);

create table if not exists public.telegram_collection_control (
  id integer primary key check (id = 1),
  enabled boolean not null default true,
  run_requested boolean not null default false,
  last_group_sync_at timestamp with time zone,
  last_run_started_at timestamp with time zone,
  last_run_finished_at timestamp with time zone,
  last_run_status text not null default 'not_started',
  last_run_summary text not null default '',
  updated_at timestamp with time zone not null default now(),
  progress jsonb not null default '{}'::jsonb
);

create table if not exists public.telegram_groups (
  telegram_chat_id text primary key,
  title text not null,
  is_selected boolean not null default false,
  is_active boolean not null default true,
  discovered_at timestamp with time zone not null default now(),
  last_seen_at timestamp with time zone not null default now(),
  last_scan_at timestamp with time zone,
  last_scan_status text not null default 'waiting',
  documents_downloaded bigint not null default 0,
  last_error text not null default '',
  pause_requested boolean not null default false
);

create table if not exists public.telegram_group_cancel_requests (
  telegram_chat_id text primary key references public.telegram_groups(telegram_chat_id) on delete cascade,
  cancel_requested boolean not null default false,
  requested_at timestamp with time zone,
  updated_at timestamp with time zone not null default now()
);

create table if not exists public.youtube_featured_video (
  id integer primary key check (id = 1),
  video_url text not null default '',
  updated_at timestamp with time zone not null default now()
);

-- Secondary indexes ----------------------------------------------------------

create index if not exists documents_category_idx on public.documents using btree (category);
create index if not exists documents_module_idx on public.documents using btree (module_id);
create index if not exists drive_import_candidates_imported_document_id_idx
  on public.drive_import_candidates using btree (imported_document_id);
create index if not exists drive_import_candidates_module_idx
  on public.drive_import_candidates using btree (suggested_module_id);
create index if not exists drive_import_candidates_status_idx
  on public.drive_import_candidates using btree (status, confidence desc);
create index if not exists module_requests_created_at_idx
  on public.module_requests using btree (created_at desc);
create index if not exists modules_qualification_idx on public.modules using btree (qualification_id);
create index if not exists qualifications_college_idx on public.qualifications using btree (college_id);
create index if not exists student_reviews_approved_created_idx
  on public.student_reviews using btree (approved, created_at desc);
create index if not exists student_reviews_user_created_idx
  on public.student_reviews using btree (user_id, created_at desc);
create index if not exists telegram_groups_active_selected_idx
  on public.telegram_groups using btree (is_active, is_selected);
create index if not exists telegram_groups_pause_requested_idx
  on public.telegram_groups using btree (pause_requested) where (pause_requested = true);

-- Functions ------------------------------------------------------------------

create or replace function public.create_profile_for_user()
returns trigger
language plpgsql
security definer
set search_path to ''
as $function$
begin
  insert into public.profiles(id, display_name)
  values (new.id, left(coalesce(new.raw_user_meta_data->>'display_name',''),120));
  return new;
end
$function$;

create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path to ''
as $function$
  select exists(select 1 from public.profiles where id = auth.uid() and role = 'admin')
$function$;

create or replace function public.set_student_review_display_name()
returns trigger
language plpgsql
set search_path to ''
as $function$
begin
  new.display_name := coalesce(
    (select p.display_name from public.profiles p where p.id = new.user_id),
    'Student'
  );
  if trim(new.display_name) = '' then new.display_name := 'Student'; end if;
  return new;
end;
$function$;

-- Triggers -------------------------------------------------------------------

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.create_profile_for_user();

drop trigger if exists student_reviews_set_display_name on public.student_reviews;
create trigger student_reviews_set_display_name
  before insert on public.student_reviews
  for each row execute function public.set_student_review_display_name();

-- Row-level security ---------------------------------------------------------

alter table public.colleges enable row level security;
alter table public.document_sources enable row level security;
alter table public.documents enable row level security;
alter table public.drive_import_candidates enable row level security;
alter table public.drive_importer_cron_auth enable row level security;
alter table public.module_requests enable row level security;
alter table public.modules enable row level security;
alter table public.profiles enable row level security;
alter table public.qualifications enable row level security;
alter table public.student_reviews enable row level security;
alter table public.telegram_collection_control enable row level security;
alter table public.telegram_group_cancel_requests enable row level security;
alter table public.telegram_groups enable row level security;
alter table public.youtube_featured_video enable row level security;

create policy colleges_admin on public.colleges for all to authenticated
  using (is_admin()) with check (is_admin());
create policy colleges_read on public.colleges for select to authenticated using (true);

create policy documents_admin on public.documents for all to authenticated
  using (is_admin()) with check (is_admin());
create policy documents_read on public.documents for select to authenticated using (
  is_admin() or (published and exists (
    select 1 from modules m join qualifications q on q.id = m.qualification_id
    where m.id = documents.module_id and m.published and q.published)));

create policy "Admins read module requests" on public.module_requests for select to authenticated
  using (is_admin());
create policy "Admins update module requests" on public.module_requests for update to authenticated
  using (is_admin()) with check (is_admin());
create policy "Students create own module requests" on public.module_requests for insert to authenticated
  with check (requester_id = (select auth.uid()));

create policy modules_admin on public.modules for all to authenticated
  using (is_admin()) with check (is_admin());
create policy modules_read on public.modules for select to authenticated using (
  is_admin() or (published and exists (
    select 1 from qualifications q where q.id = modules.qualification_id and q.published)));

create policy profiles_read on public.profiles for select to authenticated
  using ((id = auth.uid()) or is_admin());
create policy profiles_update_self on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

create policy qualifications_admin on public.qualifications for all to authenticated
  using (is_admin()) with check (is_admin());
create policy qualifications_read on public.qualifications for select to authenticated
  using (published or is_admin());

create policy student_reviews_moderate on public.student_reviews for update to authenticated
  using (is_admin()) with check (is_admin());
create policy student_reviews_read_authenticated on public.student_reviews for select to authenticated
  using (approved or is_admin());
create policy student_reviews_read_public on public.student_reviews for select to anon
  using (approved);
create policy student_reviews_submit on public.student_reviews for insert to authenticated
  with check (((select auth.uid()) = user_id) and (approved = false));

create policy telegram_control_admin_read on public.telegram_collection_control for select to authenticated
  using ((select is_admin()));
create policy telegram_control_admin_update on public.telegram_collection_control for update to authenticated
  using ((select is_admin())) with check ((select is_admin()));

create policy "Admins manage telegram group cancellation" on public.telegram_group_cancel_requests
  for all to authenticated using (is_admin()) with check (is_admin());

create policy telegram_groups_admin_read on public.telegram_groups for select to authenticated
  using ((select is_admin()));
create policy telegram_groups_admin_update on public.telegram_groups for update to authenticated
  using ((select is_admin())) with check ((select is_admin()));

create policy "Admins update featured YouTube video" on public.youtube_featured_video
  for update to authenticated using (is_admin()) with check (is_admin());
create policy "Authenticated users read featured YouTube video" on public.youtube_featured_video
  for select to authenticated using (true);

-- Table grants (RLS still applies) ------------------------------------------

revoke all on public.document_sources from anon, authenticated;
revoke all on public.drive_import_candidates from anon, authenticated;
revoke all on public.drive_importer_cron_auth from anon, authenticated;

grant select, insert, update, delete on public.colleges to authenticated;
grant select, insert, update, delete on public.documents to authenticated;
grant select, insert, update on public.module_requests to authenticated;
grant select, insert, update, delete on public.modules to authenticated;
grant select on public.profiles to authenticated;
grant update (display_name) on public.profiles to authenticated;
grant select, insert, update, delete on public.qualifications to authenticated;
grant select on public.student_reviews to anon;
grant select, insert on public.student_reviews to authenticated;
grant update (approved) on public.student_reviews to authenticated;
grant select, update on public.telegram_collection_control to authenticated;
grant select, insert, update on public.telegram_group_cancel_requests to authenticated;
grant select, update on public.telegram_groups to authenticated;
grant select, update on public.youtube_featured_video to authenticated;

grant all on all tables in schema public to service_role;

-- Function execution grants (match the live project ACLs)
revoke all on function public.is_admin() from public, anon;
grant execute on function public.is_admin() to authenticated;
grant execute on function public.is_admin() to service_role;
grant execute on function public.create_profile_for_user() to anon, authenticated, service_role;
grant execute on function public.set_student_review_display_name() to anon, authenticated, service_role;

commit;

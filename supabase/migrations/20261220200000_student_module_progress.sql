-- Private academic progress and examination dates for each signed-in student.
create table if not exists public.student_module_progress (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  module_code text not null check (char_length(btrim(module_code)) between 3 and 40),
  module_title text not null default '' check (char_length(module_title) <= 180),
  qualification text not null default '' check (char_length(qualification) <= 220),
  status text not null default 'outstanding' check (status in ('outstanding','in_progress','passed')),
  credits numeric(6,2) check (credits is null or credits between 0 and 999),
  exam_date date,
  notes text not null default '' check (char_length(notes) <= 1000),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique(user_id, module_code)
);
create index if not exists student_module_progress_user_status_idx
  on public.student_module_progress(user_id, status);
create index if not exists student_module_progress_user_exam_idx
  on public.student_module_progress(user_id, exam_date) where exam_date is not null;
alter table public.student_module_progress enable row level security;
revoke all on public.student_module_progress from anon, public;
grant select, insert, update, delete on public.student_module_progress to authenticated;
drop policy if exists "Students manage their own module progress" on public.student_module_progress;
create policy "Students manage their own module progress"
  on public.student_module_progress for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

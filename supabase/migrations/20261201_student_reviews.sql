-- Publicly readable student feedback with administrator moderation.
create table if not exists public.student_reviews (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  display_name text not null default 'Student' check (char_length(display_name) <= 120),
  rating smallint not null check (rating between 1 and 5),
  comment text not null check (char_length(trim(comment)) between 5 and 1000),
  approved boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists student_reviews_approved_created_idx on public.student_reviews (approved, created_at desc);
create index if not exists student_reviews_user_created_idx on public.student_reviews (user_id, created_at desc);
alter table public.student_reviews enable row level security;
revoke all on public.student_reviews from anon, authenticated;
grant select on public.student_reviews to anon, authenticated;
grant insert on public.student_reviews to authenticated;
grant update(approved) on public.student_reviews to authenticated;
create policy student_reviews_read_public on public.student_reviews for select to anon using (approved);
create policy student_reviews_read_authenticated on public.student_reviews for select to authenticated using (approved or public.is_admin());
create policy student_reviews_submit on public.student_reviews for insert to authenticated with check ((select auth.uid()) = user_id and approved = false);
create policy student_reviews_moderate on public.student_reviews for update to authenticated using (public.is_admin()) with check (public.is_admin());

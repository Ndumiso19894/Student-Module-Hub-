-- Private student-created revision flashcards.
create table if not exists public.student_revision_cards (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  module_code text not null check (char_length(btrim(module_code)) between 3 and 40),
  topic text not null default '' check (char_length(topic) <= 120),
  front text not null check (char_length(btrim(front)) between 1 and 1500),
  back text not null check (char_length(btrim(back)) between 1 and 3000),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists student_revision_cards_user_module_idx
  on public.student_revision_cards(user_id, module_code, created_at desc);
alter table public.student_revision_cards enable row level security;
revoke all on public.student_revision_cards from anon, public;
grant select, insert, update, delete on public.student_revision_cards to authenticated;
drop policy if exists "Students manage their own revision cards" on public.student_revision_cards;
create policy "Students manage their own revision cards"
  on public.student_revision_cards for all to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

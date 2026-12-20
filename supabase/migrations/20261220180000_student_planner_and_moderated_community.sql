-- Scholentra student tools: personal planner and moderated student community.
create table if not exists public.study_planner_tasks (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(btrim(title)) between 1 and 180),
  module_code text not null default '' check (char_length(module_code) <= 40),
  due_date date,
  notes text not null default '' check (char_length(notes) <= 1500),
  completed boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists study_planner_tasks_user_due_idx
  on public.study_planner_tasks(user_id, due_date, completed);

alter table public.study_planner_tasks enable row level security;
grant select, insert, update, delete on public.study_planner_tasks to authenticated;
drop policy if exists "Students manage their own planner tasks" on public.study_planner_tasks;
create policy "Students manage their own planner tasks"
  on public.study_planner_tasks for all to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

create table if not exists public.community_posts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  display_name text not null default 'Student' check (char_length(display_name) <= 80),
  title text not null check (char_length(btrim(title)) between 4 and 140),
  body text not null check (char_length(btrim(body)) between 10 and 3000),
  status text not null default 'pending' check (status in ('pending','approved','rejected')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists community_posts_status_created_idx
  on public.community_posts(status, created_at desc);

create table if not exists public.community_replies (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.community_posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  display_name text not null default 'Student' check (char_length(display_name) <= 80),
  body text not null check (char_length(btrim(body)) between 2 and 1500),
  status text not null default 'pending' check (status in ('pending','approved','rejected')),
  created_at timestamptz not null default now()
);
create index if not exists community_replies_post_status_created_idx
  on public.community_replies(post_id, status, created_at);

alter table public.community_posts enable row level security;
alter table public.community_replies enable row level security;
grant select, insert, update, delete on public.community_posts to authenticated;
grant select, insert, update, delete on public.community_replies to authenticated;

drop policy if exists "Read approved posts or own posts or admin" on public.community_posts;
create policy "Read approved posts or own posts or admin"
  on public.community_posts for select to authenticated
  using (
    status = 'approved'
    or user_id = auth.uid()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );
drop policy if exists "Students submit pending posts" on public.community_posts;
create policy "Students submit pending posts"
  on public.community_posts for insert to authenticated
  with check (user_id = auth.uid() and status = 'pending');
drop policy if exists "Authors edit pending posts or admin" on public.community_posts;
create policy "Authors edit pending posts or admin"
  on public.community_posts for update to authenticated
  using (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  )
  with check (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );
drop policy if exists "Authors delete pending posts or admin" on public.community_posts;
create policy "Authors delete pending posts or admin"
  on public.community_posts for delete to authenticated
  using (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );

drop policy if exists "Read approved replies or own replies or admin" on public.community_replies;
create policy "Read approved replies or own replies or admin"
  on public.community_replies for select to authenticated
  using (
    status = 'approved'
    or user_id = auth.uid()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );
drop policy if exists "Students submit pending replies to approved posts" on public.community_replies;
create policy "Students submit pending replies to approved posts"
  on public.community_replies for insert to authenticated
  with check (
    user_id = auth.uid()
    and status = 'pending'
    and exists (select 1 from public.community_posts p where p.id = post_id and p.status = 'approved')
  );
drop policy if exists "Authors edit pending replies or admin" on public.community_replies;
create policy "Authors edit pending replies or admin"
  on public.community_replies for update to authenticated
  using (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  )
  with check (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );
drop policy if exists "Authors delete pending replies or admin" on public.community_replies;
create policy "Authors delete pending replies or admin"
  on public.community_replies for delete to authenticated
  using (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );

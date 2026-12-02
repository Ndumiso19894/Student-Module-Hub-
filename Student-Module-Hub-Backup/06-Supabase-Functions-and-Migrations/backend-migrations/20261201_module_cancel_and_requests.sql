create table if not exists public.telegram_group_cancel_requests (
  telegram_chat_id text primary key references public.telegram_groups(telegram_chat_id) on delete cascade,
  cancel_requested boolean not null default false,
  requested_at timestamptz,
  updated_at timestamptz not null default now()
);
alter table public.telegram_group_cancel_requests enable row level security;
revoke all on public.telegram_group_cancel_requests from anon, authenticated;
grant select, insert, update on public.telegram_group_cancel_requests to authenticated;
drop policy if exists "Admins manage telegram group cancellation" on public.telegram_group_cancel_requests;
create policy "Admins manage telegram group cancellation"
on public.telegram_group_cancel_requests for all to authenticated
using (public.is_admin()) with check (public.is_admin());

create table if not exists public.module_requests (
  id uuid primary key default gen_random_uuid(),
  requester_id uuid not null references auth.users(id) on delete cascade,
  module_code text not null,
  module_name text not null,
  qualification text not null default '',
  notes text not null default '',
  status text not null default 'pending' check (status in ('pending','reviewed','fulfilled','rejected')),
  created_at timestamptz not null default now()
);
create index if not exists module_requests_created_at_idx on public.module_requests(created_at desc);
alter table public.module_requests enable row level security;
revoke all on public.module_requests from anon, authenticated;
grant select, insert, update on public.module_requests to authenticated;
drop policy if exists "Students create own module requests" on public.module_requests;
create policy "Students create own module requests"
on public.module_requests for insert to authenticated
with check (requester_id = (select auth.uid()));
drop policy if exists "Admins read module requests" on public.module_requests;
create policy "Admins read module requests"
on public.module_requests for select to authenticated
using (public.is_admin());
drop policy if exists "Admins update module requests" on public.module_requests;
create policy "Admins update module requests"
on public.module_requests for update to authenticated
using (public.is_admin()) with check (public.is_admin());
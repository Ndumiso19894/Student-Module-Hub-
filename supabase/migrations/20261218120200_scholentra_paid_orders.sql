-- Scholentra self-service paid orders. Apply through the reviewed Supabase migration workflow.
-- Paid academic-support orders are deliberately separate from public.module_requests.

create table if not exists public.scholentra_services (
  id uuid primary key default gen_random_uuid(),
  slug text not null unique check (slug ~ '^[a-z0-9-]{2,80}$'),
  title text not null check (char_length(title) between 3 and 160),
  description text not null default '',
  price_cents bigint check (price_cents is null or price_cents >= 500),
  currency text not null default 'ZAR' check (currency = 'ZAR'),
  active boolean not null default false,
  requires_module boolean not null default false,
  display_order integer not null default 100,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.scholentra_orders (
  id uuid primary key default gen_random_uuid(),
  customer_id uuid not null references auth.users(id) on delete restrict,
  customer_email text not null,
  customer_name text not null default '',
  service_id uuid not null references public.scholentra_services(id) on delete restrict,
  service_title_snapshot text not null,
  amount_cents bigint not null check (amount_cents >= 500),
  currency text not null default 'ZAR' check (currency = 'ZAR'),
  module_code text not null default '',
  instructions text not null check (char_length(instructions) between 10 and 5000),
  deadline date,
  order_status text not null default 'awaiting_payment'
    check (order_status in ('awaiting_payment','paid','in_progress','awaiting_student','completed','cancelled','refunded')),
  payment_status text not null default 'pending'
    check (payment_status in ('pending','complete','failed','refunded','partially_refunded')),
  payment_reference text not null unique,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.scholentra_payments (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null unique references public.scholentra_orders(id) on delete restrict,
  provider text not null default 'payfast' check (provider = 'payfast'),
  provider_reference text unique,
  amount_cents bigint not null check (amount_cents >= 500),
  status text not null default 'pending'
    check (status in ('pending','complete','failed','refunded')),
  provider_payload jsonb not null default '{}'::jsonb,
  confirmed_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.scholentra_order_updates (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.scholentra_orders(id) on delete cascade,
  created_by uuid references auth.users(id) on delete set null,
  message text not null check (char_length(message) between 1 and 2000),
  visible_to_customer boolean not null default true,
  created_at timestamptz not null default now()
);


insert into public.scholentra_services (slug, title, description, price_cents, active, requires_module, display_order)
values
 ('assignment-writing-guidance','Assignment writing guidance','Help unpacking questions, planning responses, developing arguments and improving academic structure.',null,false,true,10),
 ('model-answers-worked-examples','Model answers & worked examples','Illustrative answers and worked examples designed to explain concepts and support independent learning.',null,false,true,20),
 ('research-assistance','Research assistance','Research planning, source discovery, literature support and help understanding relevant academic material.',null,false,true,30),
 ('editing-proofreading','Editing & proofreading','Improve grammar, clarity, flow, academic tone and presentation in your own draft.',null,false,true,40),
 ('referencing-assistance','Referencing assistance','Help applying Harvard and other required referencing styles, including checking citations and reference lists.',null,false,true,50),
 ('exam-preparation','Exam preparation','Revision notes, practice questions, mock tests, topic explanations and worked solutions for learning before an exam.',null,false,true,60),
 ('practice-questions-mock-tests','Practice questions & mock tests','Original practice materials and mock assessments for preparation before an examination.',null,false,true,70),
 ('assignment-feedback','Assignment feedback','Constructive feedback on your draft, reasoning, organisation and alignment with assignment instructions.',null,false,true,80),
 ('one-to-one-academic-coaching','One-to-one academic coaching','Personalised support with difficult topics, study planning and building confidence in academic work.',null,false,false,90)
on conflict (slug) do nothing;

create index if not exists scholentra_orders_customer_created_idx
  on public.scholentra_orders(customer_id, created_at desc);
create index if not exists scholentra_orders_status_created_idx
  on public.scholentra_orders(order_status, created_at desc);
create index if not exists scholentra_payments_order_idx
  on public.scholentra_payments(order_id);
create index if not exists scholentra_order_updates_order_idx
  on public.scholentra_order_updates(order_id, created_at desc);

alter table public.scholentra_services enable row level security;
alter table public.scholentra_orders enable row level security;
alter table public.scholentra_payments enable row level security;
alter table public.scholentra_order_updates enable row level security;

drop policy if exists "Public can view active Scholentra services" on public.scholentra_services;
create policy "Public can view active Scholentra services"
  on public.scholentra_services for select to anon, authenticated using (active = true or (select public.is_admin()));
drop policy if exists "Admins manage Scholentra services" on public.scholentra_services;
create policy "Admins manage Scholentra services"
  on public.scholentra_services for all to authenticated
  using ((select public.is_admin())) with check ((select public.is_admin()));

drop policy if exists "Customers read own Scholentra orders" on public.scholentra_orders;
create policy "Customers read own Scholentra orders"
  on public.scholentra_orders for select to authenticated
  using (customer_id = (select auth.uid()) or (select public.is_admin()));
drop policy if exists "Admins update Scholentra orders" on public.scholentra_orders;
create policy "Admins update Scholentra orders"
  on public.scholentra_orders for update to authenticated
  using ((select public.is_admin())) with check ((select public.is_admin()));

drop policy if exists "Customers read own Scholentra payments" on public.scholentra_payments;
create policy "Customers read own Scholentra payments"
  on public.scholentra_payments for select to authenticated
  using (exists (
    select 1 from public.scholentra_orders o
    where o.id = order_id and (o.customer_id = (select auth.uid()) or (select public.is_admin()))
  ));

drop policy if exists "Customers read visible Scholentra order updates" on public.scholentra_order_updates;
create policy "Customers read visible Scholentra order updates"
  on public.scholentra_order_updates for select to authenticated
  using (visible_to_customer and exists (
    select 1 from public.scholentra_orders o
    where o.id = order_id and (o.customer_id = (select auth.uid()) or (select public.is_admin()))
  ));
drop policy if exists "Admins manage Scholentra order updates" on public.scholentra_order_updates;
create policy "Admins manage Scholentra order updates"
  on public.scholentra_order_updates for all to authenticated
  using ((select public.is_admin())) with check ((select public.is_admin()));

-- Prevent a user from changing their own role through the existing profile update policy.
-- Service-role backend operations (auth.uid() is null) can still perform controlled administration.
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
create or replace function private.prevent_profile_role_self_promotion()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is not null
     and old.role is distinct from new.role
     and auth.uid() = old.id then
    raise exception 'Profile role cannot be changed by the account owner';
  end if;
  return new;
end;
$$;
revoke all on function private.prevent_profile_role_self_promotion() from public, anon, authenticated;
drop trigger if exists prevent_profile_role_self_promotion on public.profiles;
create trigger prevent_profile_role_self_promotion
before update of role on public.profiles
for each row execute function private.prevent_profile_role_self_promotion();

grant select on public.scholentra_services to anon, authenticated;
grant select on public.scholentra_orders, public.scholentra_payments, public.scholentra_order_updates to authenticated;
grant insert, update, delete on public.scholentra_order_updates to authenticated;
grant insert, update, delete on public.scholentra_services to authenticated;
grant update on public.scholentra_orders to authenticated;

-- Edge Functions use the service role through PostgREST; explicit grants are
-- required on projects where new public tables are not exposed by default.
grant select, insert, update, delete on public.scholentra_services to service_role;
grant select, insert, update, delete on public.scholentra_orders to service_role;
grant select, insert, update, delete on public.scholentra_payments to service_role;
grant select, insert, update, delete on public.scholentra_order_updates to service_role;

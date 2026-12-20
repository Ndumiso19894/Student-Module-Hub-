create table if not exists public.unisa_important_dates (
 id uuid primary key default gen_random_uuid(),
 title text not null check(char_length(btrim(title)) between 3 and 180),
 description text not null default '' check(char_length(description)<=2500),
 category text not null check(category in ('applications','registration','examinations','results','nsfas','academic_calendar','other')),
 academic_year integer not null check(academic_year between 2020 and 2100),
 audience text not null default 'All students' check(char_length(audience)<=180),
 opens_on date,
 closes_on date,
 source_url text not null,
 source_label text not null default 'Official UNISA source',
 verified_at timestamptz not null default now(),
 opening_alert_days integer not null default 14 check(opening_alert_days between 0 and 90),
 closing_alert_days integer not null default 14 check(closing_alert_days between 0 and 90),
 status text not null default 'draft' check(status in ('draft','published','closed','cancelled')),
 display_priority integer not null default 100,
 admin_notes text not null default '' check(char_length(admin_notes)<=2000),
 created_by uuid references auth.users(id) on delete set null,
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now(),
 check(opens_on is not null or closes_on is not null),
 check(closes_on is null or opens_on is null or closes_on>=opens_on)
);
create index if not exists unisa_important_dates_public_idx on public.unisa_important_dates(status,opens_on,closes_on,display_priority);
create table if not exists public.unisa_date_sources (
 id uuid primary key default gen_random_uuid(),
 label text not null,
 url text not null unique,
 category text not null default 'other',
 enabled boolean not null default true,
 last_checked_at timestamptz,
 last_content_hash text,
 last_http_status integer,
 last_error text not null default '',
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now()
);
create table if not exists public.unisa_date_discoveries (
 id uuid primary key default gen_random_uuid(),
 source_id uuid references public.unisa_date_sources(id) on delete set null,
 source_url text not null,
 source_label text not null,
 page_title text not null default '',
 excerpt text not null default '',
 content_hash text not null,
 detected_keywords text[] not null default '{}',
 review_status text not null default 'pending' check(review_status in ('pending','reviewed','dismissed')),
 detected_at timestamptz not null default now(),
 reviewed_at timestamptz,
 reviewed_by uuid references auth.users(id) on delete set null,
 unique(source_url,content_hash)
);
create index if not exists unisa_date_discoveries_pending_idx on public.unisa_date_discoveries(review_status,detected_at desc);
alter table public.unisa_important_dates enable row level security;
alter table public.unisa_date_sources enable row level security;
alter table public.unisa_date_discoveries enable row level security;
revoke all on public.unisa_important_dates,public.unisa_date_sources,public.unisa_date_discoveries from anon,public;
grant select on public.unisa_important_dates to anon,authenticated;
grant insert,update,delete on public.unisa_important_dates to authenticated;
grant select,insert,update on public.unisa_date_sources to authenticated;
grant select,insert,update on public.unisa_date_discoveries to authenticated;
create policy "Public can read published UNISA dates" on public.unisa_important_dates for select to anon,authenticated using(status='published');
create policy "Admins manage UNISA important dates" on public.unisa_important_dates for all to authenticated using(public.is_admin()) with check(public.is_admin());
create policy "Admins manage UNISA date sources" on public.unisa_date_sources for all to authenticated using(public.is_admin()) with check(public.is_admin());
create policy "Admins review UNISA date discoveries" on public.unisa_date_discoveries for all to authenticated using(public.is_admin()) with check(public.is_admin());
insert into public.unisa_date_sources(label,url,category) values
 ('UNISA undergraduate application FAQs','https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/FAQs','applications'),
 ('UNISA honours and postgraduate diploma applications','https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Honours-degrees-%26-postgraduate-diplomas','applications'),
 ('UNISA registration information','https://www.unisa.ac.za/register','registration')
on conflict(url) do update set label=excluded.label,category=excluded.category,enabled=true,updated_at=now();

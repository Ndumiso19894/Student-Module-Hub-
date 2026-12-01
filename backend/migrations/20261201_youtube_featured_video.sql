create table if not exists public.youtube_featured_video (
  id integer primary key check (id = 1),
  video_url text not null default '',
  updated_at timestamptz not null default now()
);
insert into public.youtube_featured_video (id, video_url)
values (1, '')
on conflict (id) do nothing;
alter table public.youtube_featured_video enable row level security;
revoke all on public.youtube_featured_video from anon, authenticated;
grant select, update on public.youtube_featured_video to authenticated;
drop policy if exists "Authenticated users read featured YouTube video" on public.youtube_featured_video;
create policy "Authenticated users read featured YouTube video"
on public.youtube_featured_video for select to authenticated
using (true);
drop policy if exists "Admins update featured YouTube video" on public.youtube_featured_video;
create policy "Admins update featured YouTube video"
on public.youtube_featured_video for update to authenticated
using (public.is_admin()) with check (public.is_admin());

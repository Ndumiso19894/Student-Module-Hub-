-- Keep community display names tied to each authenticated user's profile.
drop policy if exists "Students submit pending posts" on public.community_posts;
create policy "Students submit pending posts"
  on public.community_posts for insert to authenticated
  with check (
    user_id = auth.uid()
    and status = 'pending'
    and display_name = coalesce(
      (select nullif(btrim(p.display_name), '') from public.profiles p where p.id = auth.uid()),
      'Student'
    )
  );

drop policy if exists "Authors edit pending posts or admin" on public.community_posts;
create policy "Authors edit pending posts or admin"
  on public.community_posts for update to authenticated
  using (
    (user_id = auth.uid() and status = 'pending')
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  )
  with check (
    (
      user_id = auth.uid()
      and status = 'pending'
      and display_name = coalesce(
        (select nullif(btrim(p.display_name), '') from public.profiles p where p.id = auth.uid()),
        'Student'
      )
    )
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );

drop policy if exists "Students submit pending replies to approved posts" on public.community_replies;
create policy "Students submit pending replies to approved posts"
  on public.community_replies for insert to authenticated
  with check (
    user_id = auth.uid()
    and status = 'pending'
    and display_name = coalesce(
      (select nullif(btrim(p.display_name), '') from public.profiles p where p.id = auth.uid()),
      'Student'
    )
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
    (
      user_id = auth.uid()
      and status = 'pending'
      and display_name = coalesce(
        (select nullif(btrim(p.display_name), '') from public.profiles p where p.id = auth.uid()),
        'Student'
      )
    )
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'admin')
  );

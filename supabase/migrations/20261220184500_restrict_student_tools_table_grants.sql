-- Restrict table privileges to authenticated users; RLS remains the row-level boundary.
revoke all privileges on table public.study_planner_tasks, public.community_posts, public.community_replies from public, anon, authenticated;
grant select, insert, update, delete on table public.study_planner_tasks, public.community_posts, public.community_replies to authenticated;

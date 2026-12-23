-- Keep Telegram module counters in the shared live-progress JSON.
-- This is a database-side fix: existing Android and website clients receive the
-- counters through the progress field without requiring an APK rebuild.

create or replace function public.sync_telegram_module_progress_counters()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_total integer := 0;
    v_processed integer := 0;
    v_found integer := 0;
    v_unclear integer := 0;
    v_pending integer := 0;
    v_selected integer := 0;
begin
    select
        count(*)::integer,
        count(*) filter (where coalesce(search_attempts, 0) > 0)::integer,
        count(*) filter (where search_status = 'found')::integer,
        count(*) filter (where search_status = 'unclear')::integer,
        count(*) filter (
            where coalesce(search_attempts, 0) = 0
               or search_status in ('pending', 'searching', 'error')
        )::integer,
        count(*) filter (where selected_for_search)::integer
    into v_total, v_processed, v_found, v_unclear, v_pending, v_selected
    from public.telegram_module_catalogue
    where is_active_source = true;

    new.progress := coalesce(new.progress, '{}'::jsonb) || jsonb_build_object(
        'modules_total', v_total,
        'modules_processed', v_processed,
        'modules_found', v_found,
        'modules_unclear', v_unclear,
        'modules_pending', v_pending,
        'modules_selected', v_selected,
        'module_counters_updated_at', now()
    );

    return new;
end;
$$;

drop trigger if exists trg_sync_telegram_module_progress_counters
    on public.telegram_collection_control;

create trigger trg_sync_telegram_module_progress_counters
before insert or update on public.telegram_collection_control
for each row
execute function public.sync_telegram_module_progress_counters();

-- Backfill the current live progress immediately.
update public.telegram_collection_control
set progress = coalesce(progress, '{}'::jsonb)
where id = 1;

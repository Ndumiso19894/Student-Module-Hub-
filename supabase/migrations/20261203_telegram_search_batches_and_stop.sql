alter table public.telegram_collection_control
    add column if not exists stop_requested boolean not null default false;

update public.telegram_collection_control
set stop_requested = false
where stop_requested is null;

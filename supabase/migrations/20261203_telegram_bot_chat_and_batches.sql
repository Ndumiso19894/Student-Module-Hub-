alter table public.telegram_collection_control
    add column if not exists stop_requested boolean not null default false;

create table if not exists public.telegram_bot_chat_messages (
    id bigserial primary key,
    telegram_message_id bigint not null,
    direction text not null check (direction in ('user', 'bot')),
    message_text text not null default '',
    buttons jsonb not null default '[]'::jsonb,
    message_date timestamptz not null default now(),
    created_at timestamptz not null default now()
);

create unique index if not exists telegram_bot_chat_message_unique
    on public.telegram_bot_chat_messages (telegram_message_id, direction);
create index if not exists telegram_bot_chat_messages_created_idx
    on public.telegram_bot_chat_messages (created_at desc);

alter table public.telegram_bot_chat_messages enable row level security;
drop policy if exists telegram_bot_chat_admin_read on public.telegram_bot_chat_messages;
create policy telegram_bot_chat_admin_read
    on public.telegram_bot_chat_messages
    for select to authenticated
    using (public.is_admin());

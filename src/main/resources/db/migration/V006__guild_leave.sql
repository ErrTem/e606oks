alter table guilds
    add column if not exists active boolean not null default true,
    add column if not exists left_at timestamptz;
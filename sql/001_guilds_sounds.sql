create table if not exists guilds (
    guild_id BIGINT PRIMARY KEY
)

create table if not exists sounds (
    id BIGSERIAL PRIMARY KEY,
    guild_id BIGINT not null references guilds (guild_id),
    name text not null,
    file_path text not null,
    created_at timestamptz not null default now(),
    unique (guild_id, name)
);
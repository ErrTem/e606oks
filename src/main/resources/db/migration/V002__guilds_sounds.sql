create table if not exists guild_settings (
    guild_id BIGINT PRIMARY KEY references guilds (guild_id) on delete cascade,
    max_sounds int not null default 50 check (max_sounds > 0 and max_sounds <=50),
    updated_at timestamptz not null default now()
);

ALTER TABLE sounds
DROP CONSTRAINT sounds_guild_id_fkey,
    ADD CONSTRAINT sounds_guild_id_fkey
        FOREIGN KEY (guild_id)
        REFERENCES guilds (guild_id)
        ON DELETE CASCADE;
create table if not exists play_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    guild_id BIGINT not null references guilds (guild_id) on delete cascade,
    sound_id BIGINT references sounds (id) on delete SET NULL,
    user_id BIGINT,
    played_at timestamptz not null default now()
);

create index if not exists idx_play_events_guild_played_at
    on play_events (guild_id, played_at DESC);


-- SELECT
--     guild_id,
--     sound_id,
--     played_at,
--     LEAD(sound_id) OVER (
--         PARTITION BY guild_id
--         ORDER BY played_at ASC
--     ) AS next_sound_id
-- FROM play_events
-- ORDER BY guild_id, played_at ASC;


-- with daily_stats AS (
-- 	select date_trunc('day', played_at) as day, count (*) as cnt
-- 	from play_events
-- 	where guild_id = 1579551327829102594
-- 	group by day
-- )

-- select day, cnt, sum(cnt) over (order by day) as cumulative_cnt
-- from daily_stats
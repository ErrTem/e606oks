alter table sounds
    add column if not exists play_count bigint not null default 0
    constraint chk_sounds_play_count_non_negative CHECK (play_count>=0);

update sounds s
    set play_count = (
        select count (*)
        from play_events pe
        where pe.sound_id = s.id
        );

-- UPDATE sounds SET play_count = play_count + 1 WHERE id = ?;

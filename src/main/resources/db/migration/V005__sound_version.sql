alter table sounds
    add column if not exists version int not null default 0;
package org.example;

import java.util.HashMap;
import java.util.Map;

public class GuildMusicRegistry {
    private final Map<Long, MusicManager> map = new HashMap<>();

    public MusicManager getOrCreate(long guildId) {
        map.putIfAbsent(guildId, new MusicManager());
        return map.get(guildId);
    }
}

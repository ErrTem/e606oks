package org.example;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class GuildMusicRegistry {
    private final Map<Long, MusicManager> map = new ConcurrentHashMap<>();

    public MusicManager getOrCreate(long guildId) {
        return map.computeIfAbsent(guildId, id -> new MusicManager());
    }

    public void stopAllWorkers() {
        for (MusicManager manager: map.values()) {
            manager.shutdownWorker();
        }
    }
}

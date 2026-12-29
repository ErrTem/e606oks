package database;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class PlayRepository {
    private final JdbcClient jdbc;

    public PlayRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record SoundPlayCount(String name, long playCount) {
    }

    @Transactional(readOnly = true)
    public List<SoundPlayCount> topSoundsLast30Days(long guildId) {
        String sql = """
                SELECT s.name, COUNT(*) AS play_count
                FROM play_events ev
                INNER JOIN sounds s ON s.id = ev.sound_id
                WHERE ev.guild_id = ?
                  AND ev.played_at >= now() - interval '30 days'
                GROUP BY s.name, ev.sound_id
                ORDER BY COUNT(*) DESC
                LIMIT 10
                """;

        System.out.println(Thread.currentThread().getName() + "topSoundsLast30Days");

        return jdbc.sql(sql)
                .param(guildId)
                .query((rs, rowNum) -> new SoundPlayCount(
                        rs.getString("name"),
                        rs.getLong("play_count")
                ))
                .list();
    }

    @Transactional
    public void incrementPlayCountAtomic(long soundId) {
        int updated = jdbc.sql("UPDATE sounds SET play_count = play_count + 1 WHERE id = ?")
                .param(soundId)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("sound not found id=" + soundId);
        }
    }

    @Transactional
    public void recordPlay(long guildId, long soundId, long userId) {
        jdbc.sql("INSERT INTO play_events(guild_id, sound_id, user_id) values (?,?,?)")
                .params(guildId, soundId, userId)
                .update();

        int updated = jdbc.sql("UPDATE sounds SET play_count = play_count + 1 WHERE id = ?")
                .param(soundId)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("sound not found id=" + soundId);
        }
    }

    @Transactional
    public long insertPlayEvent(long guildId, long soundId, long userId) {
        String sql = """
                INSERT INTO play_events(guild_id, sound_id, user_id)
                VALUES (:guildId, :soundId, :userId)
                RETURNING id
                """;

        return jdbc.sql(sql)
                .param("guildId", guildId)
                .param("soundId", soundId)
                .param("userId", userId)
                .query(Long.class)
                .single();
    }

    @Transactional
    public void renameSoundOptimistic(long soundId, String newName) {
        int version = jdbc.sql("SELECT version FROM sounds WHERE id = ?")
                .param(soundId)
                .query(Integer.class)
                .optional()
                .orElseThrow(() -> new IllegalArgumentException("sound not found id=" + soundId));

        int updated = jdbc.sql("""
                        UPDATE sounds
                        SET name = ?, version = version + 1
                        WHERE id = ? AND version = ?
                        """)
                .param(newName)
                .param(soundId)
                .param(version)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("concurrent update or sound missing id=" + soundId);
        }
    }

    @Transactional
    public void renameSoundPessimistic(long soundId, String newName) {
        jdbc.sql("SELECT version FROM sounds WHERE id = ? FOR UPDATE")
                .param(soundId)
                .query(Integer.class)
                .optional()
                .orElseThrow(() -> new IllegalArgumentException("sound not found id=" + soundId));

        int updated = jdbc.sql("""
                        UPDATE sounds
                        SET name = ?, version = version + 1
                        WHERE id = ?
                        """)
                .param(newName)
                .param(soundId)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("sound not found id=" + soundId);
        }
    }

    public record SoundDraft(String name, String filePath) {
    }

    @Transactional
    public void importSounds(long guildId, List<SoundDraft> drafts) {
        String sql = """
                INSERT INTO sounds (guild_id, name, file_path)
                VALUES (?, ?, ?)
                """;

        for (SoundDraft item : drafts) {
            jdbc.sql(sql)
                    .param(guildId)
                    .param(item.name())
                    .param(item.filePath())
                    .update();
        }
    }

    @Transactional
    public long createSound(long guildId, String name, String filePath) {
        String sql = """
                INSERT INTO sounds (guild_id, name, file_path)
                VALUES (?, ?, ?)
                RETURNING id
                """;

        return jdbc.sql(sql)
                .param(guildId)
                .param(name)
                .param(filePath)
                .query(Long.class)
                .single();
    }

    @Transactional
    public void onGuildLeft(long guildId) {
        int updated = jdbc.sql("""
                        UPDATE guilds
                        SET active = false, left_at = now()
                        WHERE guild_id = ?
                        """)
                .param(guildId)
                .update();

        if (updated != 1) {
            throw new IllegalStateException("guild not found id=" + guildId);
        }
    }
}

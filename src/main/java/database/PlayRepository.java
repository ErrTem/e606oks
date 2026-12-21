package database;

import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class PlayRepository {
    private final String url;
    private final String user;
    private final String password;

    public PlayRepository() {
        this.url = System.getenv("DB_URL");
        this.user = System.getenv("DB_USER");
        this.password = System.getenv("DB_PASSWORD");

        if (this.url == null || this.password == null || this.user == null) {
            throw new IllegalStateException("env variables doesnt set");
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }


    public record SoundPlayCount(String name, long playCount) {
    }

    public List<SoundPlayCount> topSoundsLast30Days(long guildId) throws SQLException {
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

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, guildId);

            try (ResultSet rs = stmt.executeQuery()) {
                List<SoundPlayCount> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new SoundPlayCount(
                            rs.getString("name"),
                            rs.getLong("play_count")
                    ));
                }
                return result;
            }
        }
    }

    public void incrementPlayCountAtomic(long soundId) throws SQLException {
        String sql = "UPDATE sounds SET play_count = play_count + 1 WHERE id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, soundId);

            int updated = stmt.executeUpdate();
            if (updated != 1) {
                throw new SQLException("sound not found id=" + soundId);
            }
        }
    }

    public void recordPlay(long guildId, long soundId, long userId) throws SQLException {
        String events = "INSERT INTO play_events(guild_id, sound_id, user_id) values (?,?,?)";
        String update = "UPDATE sounds SET play_count = play_count + 1 WHERE id = ?";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement ev = conn.prepareStatement(events);
                 PreparedStatement up = conn.prepareStatement(update)
            ) {
                ev.setLong(1, guildId);
                ev.setLong(2, soundId);
                ev.setLong(3, userId);
                ev.executeUpdate();


                up.setLong(1, soundId);
                int updated = up.executeUpdate();
                if (updated != 1) {
                    throw new SQLException("sound not found id=" + soundId);
                }

                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }

        }
    }

    public long insertPlayEvent(long guildId, long soundId, long userId) throws SQLException {
        String sql = "INSERT INTO play_events(guild_id, sound_id, user_id) values (?,?,?) returning id";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, guildId);
            stmt.setLong(2, soundId);
            stmt.setLong(3, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
                throw new SQLException("cannot get id of created play_event");
            }

        }
    }

    public void renameSoundOptimistic(long soundId, String newName) throws SQLException {
        String selectSql = "SELECT version FROM sounds WHERE id = ?";
        String updateSql = """
                UPDATE sounds
                SET name = ?, version = version + 1
                WHERE id = ? AND version = ?
                """;

        int version;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectSql)) {
            stmt.setLong(1, soundId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("sound not found id=" + soundId);
                }
                version = rs.getInt("version");
            }
        }

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(updateSql)) {
            stmt.setString(1, newName);
            stmt.setLong(2, soundId);
            stmt.setInt(3, version);

            int updated = stmt.executeUpdate();
            if (updated != 1) {
                throw new SQLException(
                        "concurrent update or sound missing id=" + soundId);
            }
        }
    }

    public void renameSoundPessimistic(long soundId, String newName) throws SQLException {
        String selectSql = "SELECT version FROM sounds WHERE id = ? FOR UPDATE";
        String updateSql = """
                UPDATE sounds
                SET name = ?, version = version + 1
                WHERE id = ? 
                """;


        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement selectStmt = conn.prepareStatement(selectSql);
                 PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {

                selectStmt.setLong(1, soundId);
                try (ResultSet rs = selectStmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Sound not found id=" + soundId);
                    }

                }

                updateStmt.setString(1, newName);
                updateStmt.setLong(2, soundId);
                updateStmt.executeUpdate();
                conn.commit();

            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public record SoundDraft(String name, String filePath) {
    }

    public void importSounds(long guildId, List<SoundDraft> drafts) throws SQLException {
        String sql = "INSERT INTO sounds (guild_id, name, file_path) values (?,?,?)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                for (SoundDraft item : drafts) {
                    stmt.setLong(1, guildId);
                    stmt.setString(2, item.name());
                    stmt.setString(3, item.filePath());

                    stmt.addBatch();
                }
                stmt.executeBatch();
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public long createSound(long guildId, String name, String filePath) throws SQLException {
        String sql = "INSERT INTO sounds (guild_id, name, file_path) values (?,?,?) returning id";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, guildId);
            stmt.setString(2, name);
            stmt.setString(3, filePath);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
                throw new SQLException("cannot get id of created sound");
            }

        }
    }

    public void onGuildLeft(long guildId) throws SQLException {
        String sql = """
            UPDATE guilds
            SET active = false, left_at = now()
            WHERE guild_id = ?
            """;
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, guildId);
            int updated = stmt.executeUpdate();
            if (updated != 1) {
                throw new SQLException("guild not found id=" + guildId);
            }
        }
    }
}


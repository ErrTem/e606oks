package database;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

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
}


package ma.tawkit.auth;

import ma.tawkit.database.DatabaseConnection;  // adapte ce chemin à ton projet

import java.sql.*;
import java.util.Optional;

public class UserDao {

    public record LoginRow(User user, String passwordHash, boolean locked, boolean lockExpired, int lockMinutesLeft) {}

    private Connection conn() throws SQLException {
        return DatabaseConnection.getConnection();
    }

    private User mapUser(ResultSet rs) throws SQLException {
        return new User(rs.getInt("id"), rs.getString("username"), rs.getString("email"),
                Role.valueOf(rs.getString("role")), (Integer) rs.getObject("city_id"), rs.getBoolean("active"));
    }

    public Optional<LoginRow> findForLogin(String usernameOrEmail) throws SQLException {
        String sql = """
                SELECT id, username, email, role, city_id, active, password_hash,
                       (locked_until IS NOT NULL AND locked_until > now())  AS locked,
                       (locked_until IS NOT NULL AND locked_until <= now()) AS lock_expired,
                       CASE WHEN locked_until IS NOT NULL AND locked_until > now()
                            THEN CEIL(EXTRACT(EPOCH FROM (locked_until - now())) / 60)::int
                            ELSE 0 END AS minutes_left
                FROM app_user
                WHERE lower(username) = lower(?) OR lower(email) = lower(?)
                LIMIT 1
                """;
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, usernameOrEmail);
            ps.setString(2, usernameOrEmail);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new LoginRow(mapUser(rs), rs.getString("password_hash"),
                        rs.getBoolean("locked"), rs.getBoolean("lock_expired"), rs.getInt("minutes_left")));
            }
        }
    }

    public void registerFailure(int userId, int maxAttempts, int lockMinutes) throws SQLException {
        String sql = """
                UPDATE app_user
                SET failed_attempts = failed_attempts + 1,
                    locked_until = CASE WHEN failed_attempts + 1 >= ?
                                        THEN now() + make_interval(mins => ?)
                                        ELSE locked_until END
                WHERE id = ?
                """;
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, maxAttempts);
            ps.setInt(2, lockMinutes);
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    public void resetFailures(int userId) throws SQLException {
        String sql = "UPDATE app_user SET failed_attempts = 0, locked_until = NULL WHERE id = ?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    public Optional<User> findById(int id) throws SQLException {
        String sql = "SELECT id, username, email, role, city_id, active FROM app_user WHERE id = ?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        }
    }

    public int create(String username, String email, String passwordHash, Role role, Integer cityId) throws SQLException {
        String sql = "INSERT INTO app_user(username, email, password_hash, role, city_id) VALUES (?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setString(4, role.name());
            if (cityId == null) ps.setNull(5, Types.INTEGER); else ps.setInt(5, cityId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void updatePassword(int userId, String newHash) throws SQLException {
        String sql = "UPDATE app_user SET password_hash = ? WHERE id = ?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }
}
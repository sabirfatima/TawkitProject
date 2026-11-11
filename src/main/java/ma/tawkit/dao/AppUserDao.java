package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AppUserDao extends BaseDao {

    // 1. Récupérer tous les utilisateurs
    public List<AppUser> findAll() throws SQLException {
        List<AppUser> users = new ArrayList<>();

        String sql = "SELECT * FROM app_user";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                users.add(mapResultSet(rs));
            }
        }

        return users;
    }

    // 2. Récupérer un utilisateur par ID
    public AppUser findById(int id) throws SQLException {
        String sql = "SELECT * FROM app_user WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }

        return null;
    }

    // 3. Ajouter un utilisateur
    public void insert(AppUser user) throws SQLException {
        String sql = """
            INSERT INTO app_user
            (username, email, password_hash, role, city_id)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, user.getUsername());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getRole());

            if (user.getCityId() == null) {
                ps.setNull(5, Types.INTEGER);
            } else {
                ps.setInt(5, user.getCityId());
            }

            ps.executeUpdate();
        }
    }

    // 4. Modifier un utilisateur
    public void update(AppUser user) throws SQLException {
        String sql = """
            UPDATE app_user
            SET username = ?, email = ?, role = ?,
                city_id = ?, active = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, user.getUsername());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getRole());

            if (user.getCityId() == null) {
                ps.setNull(4, Types.INTEGER);
            } else {
                ps.setInt(4, user.getCityId());
            }

            ps.setBoolean(5, user.isActive());
            ps.setInt(6, user.getId());

            ps.executeUpdate();
        }
    }

    // 5. Supprimer un utilisateur
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM app_user WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // Convertir une ligne SQL en objet AppUser
    private AppUser mapResultSet(ResultSet rs) throws SQLException {
        AppUser user = new AppUser();

        user.setId(rs.getInt("id"));
        user.setUsername(rs.getString("username"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(rs.getString("role"));

        int cityId = rs.getInt("city_id");
        user.setCityId(rs.wasNull() ? null : cityId);

        user.setActive(rs.getBoolean("active"));
        user.setFailedAttempts(rs.getInt("failed_attempts"));

        Timestamp locked = rs.getTimestamp("locked_until");
        user.setLockedUntil(
            locked == null ? null : locked.toLocalDateTime()
        );

        Timestamp created = rs.getTimestamp("created_at");
        user.setCreatedAt(
            created == null ? null : created.toLocalDateTime()
        );

        return user;
    }
}


package ma.tawkit.dao;

import ma.tawkit.model.AppUser;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AppUserDao extends BaseDao {

    // 1. RÉCUPÉRER TOUS LES UTILISATEURS

    public List<AppUser> findAll() throws SQLException {

        List<AppUser> users = new ArrayList<>();

        String sql = "SELECT * FROM app_user ORDER BY id";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                users.add(mapResultSet(rs));
            }
        }

        return users;
    }

    // 2. RÉCUPÉRER UNIQUEMENT LES ADMINISTRATEURS

    public List<AppUser> findAllAdmins() throws SQLException {

        List<AppUser> admins = new ArrayList<>();

        String sql = """
                SELECT *
                FROM app_user
                WHERE role = 'ADMIN'
                ORDER BY id
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                admins.add(mapResultSet(rs));
            }
        }

        return admins;
    }

    // 2 bis. RÉCUPÉRER LES SUPER ADMINISTRATEURS

    public List<AppUser> findAllSuperAdmins() throws SQLException {

        List<AppUser> list = new ArrayList<>();

        String sql = """
                SELECT *
                FROM app_user
                WHERE role = 'SUPER_ADMIN'
                ORDER BY id
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapResultSet(rs));
            }
        }

        return list;
    }

    // 2 ter. VÉRIFIER L'UNICITÉ (excludeId = compte en cours de modification, 0 pour un ajout)

    public boolean usernameExists(String username, int excludeId) throws SQLException {
        return exists("lower(username) = lower(?)", username, excludeId);
    }

    public boolean emailExists(String email, int excludeId) throws SQLException {
        return exists("lower(email) = lower(?)", email, excludeId);
    }

    private boolean exists(String condition, String value, int excludeId) throws SQLException {

        String sql = "SELECT 1 FROM app_user WHERE " + condition + " AND id <> ? LIMIT 1";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, value);
            ps.setInt(2, excludeId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // 2 quater. RÉINITIALISER LE MOT DE PASSE (et débloquer le compte)

    public void updatePassword(int userId, String passwordHash) throws SQLException {

        String sql = """
                UPDATE app_user
                SET password_hash = ?,
                    failed_attempts = 0,
                    locked_until = NULL
                WHERE id = ?
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, passwordHash);
            ps.setInt(2, userId);

            if (ps.executeUpdate() == 0) {
                throw new SQLException("Utilisateur introuvable.");
            }
        }
    }

    // 3. RECHERCHER UN UTILISATEUR PAR ID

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

    // 4. AJOUTER UN UTILISATEUR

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

    // 5. MODIFIER UN UTILISATEUR

    public void update(AppUser user) throws SQLException {

        String sql = """
                UPDATE app_user
                SET username = ?,
                    email = ?,
                    role = ?,
                    city_id = ?,
                    active = ?
                WHERE id = ?
                """;

        try (Connection con = getConnection()) {

            con.setAutoCommit(false);

            try {

                lockSuperAdmins(con);

                AppUser existingUser =
                        findByIdForUpdate(con, user.getId());

                if (existingUser == null) {
                    throw new SQLException("Utilisateur introuvable.");
                }

                checkSuperAdminUpdate(existingUser, user, con);

                try (PreparedStatement ps = con.prepareStatement(sql)) {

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

                con.commit();

            } catch (SQLException e) {

                con.rollback();
                throw e;
            }
        }
    }

    // 6. SUPPRIMER UN UTILISATEUR

    public void delete(int id) throws SQLException {

        String sql = "DELETE FROM app_user WHERE id = ?";

        try (Connection con = getConnection()) {

            con.setAutoCommit(false);

            try {

                lockSuperAdmins(con);

                AppUser user = findByIdForUpdate(con, id);

                if (user == null) {
                    throw new SQLException("Utilisateur introuvable.");
                }

                if ("SUPER_ADMIN".equals(user.getRole())) {

                    int totalSuperAdmins = countSuperAdmins(con, false);
                    int activeSuperAdmins = countSuperAdmins(con, true);

                    if (totalSuperAdmins <= 1) {
                        throw new SQLException(
                                "Impossible de supprimer le dernier SUPER_ADMIN."
                        );
                    }

                    if (user.isActive() && activeSuperAdmins <= 1) {
                        throw new SQLException(
                                "Impossible de supprimer le dernier SUPER_ADMIN actif."
                        );
                    }
                }

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                    ps.setInt(1, id);
                    ps.executeUpdate();
                }

                con.commit();

            } catch (SQLException e) {

                con.rollback();
                throw e;
            }
        }
    }

    // 7. VERROUILLER LES COMPTES SUPER_ADMIN

    private void lockSuperAdmins(Connection con) throws SQLException {

        String sql = """
                SELECT id
                FROM app_user
                WHERE role = 'SUPER_ADMIN'
                FOR UPDATE
                """;

        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                // Verrouillage PostgreSQL
            }
        }
    }

    // 8. RÉCUPÉRER UN UTILISATEUR AVEC VERROU

    private AppUser findByIdForUpdate(Connection con, int id)
            throws SQLException {

        String sql = """
                SELECT *
                FROM app_user
                WHERE id = ?
                FOR UPDATE
                """;

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }

        return null;
    }

    // 9. COMPTER LES SUPER_ADMIN

    private int countSuperAdmins(Connection con, boolean activeOnly)
            throws SQLException {

        String sql = """
                SELECT COUNT(*)
                FROM app_user
                WHERE role = 'SUPER_ADMIN'
                """;

        if (activeOnly) {
            sql += " AND active = TRUE";
        }

        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }
        }

        return 0;
    }

    // 10. VÉRIFIER UNE MODIFICATION SENSIBLE

    private void checkSuperAdminUpdate(
            AppUser existingUser,
            AppUser updatedUser,
            Connection con
    ) throws SQLException {

        if (!"SUPER_ADMIN".equals(existingUser.getRole())) {
            return;
        }

        int totalSuperAdmins = countSuperAdmins(con, false);
        int activeSuperAdmins = countSuperAdmins(con, true);

        if (!"SUPER_ADMIN".equals(updatedUser.getRole())
                && totalSuperAdmins <= 1) {

            throw new SQLException(
                    "Impossible de rétrograder le dernier SUPER_ADMIN."
            );
        }

        if (existingUser.isActive()
                && !updatedUser.isActive()
                && activeSuperAdmins <= 1) {

            throw new SQLException(
                    "Impossible de désactiver le dernier SUPER_ADMIN actif."
            );
        }
    }

    // 11. CONVERTIR UNE LIGNE SQL EN APPUSER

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

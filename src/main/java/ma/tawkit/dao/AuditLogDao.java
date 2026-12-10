
package ma.tawkit.dao;

import ma.tawkit.model.AuditLog;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AuditLogDao extends BaseDao {

    // Ajouter une trace
    public void insert(AuditLog x) throws SQLException {

        String sql = """
            INSERT INTO audit_log
            (user_id, action, entity, details, created_at)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setObject(1, x.getUserId(), Types.INTEGER);
            ps.setString(2, x.getAction());
            ps.setString(3, x.getEntity());
            ps.setString(4, x.getDetails());

            LocalDateTime date = x.getCreatedAt();

            if (date == null) {
                date = LocalDateTime.now();
            }

            ps.setTimestamp(5, Timestamp.valueOf(date));

            executeUpdate(ps);
        }
    }

    // Consulter une trace par ID
    public AuditLog findById(long id) throws SQLException {

        String sql = "SELECT * FROM audit_log WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = executeQuery(ps)) {

                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }

        return null;
    }

    // Consulter les dernières traces
    public List<AuditLog> findRecent(int limit) throws SQLException {

        if (limit <= 0) {
            throw new IllegalArgumentException(
                "La limite doit être positive."
            );
        }

        List<AuditLog> list = new ArrayList<>();

        String sql = """
            SELECT * FROM audit_log
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, limit);

            try (ResultSet rs = executeQuery(ps)) {

                while (rs.next()) {
                    list.add(mapResultSet(rs));
                }
            }
        }

        return list;
    }

    // Consulter toutes les traces
    public List<AuditLog> findAll() throws SQLException {

        List<AuditLog> list = new ArrayList<>();

        String sql = """
            SELECT * FROM audit_log
            ORDER BY created_at DESC, id DESC
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                list.add(mapResultSet(rs));
            }
        }

        return list;
    }

    // Historique des actions d'un utilisateur (les plus récentes d'abord)
    public List<AuditLog> findByUserId(int userId, int limit) throws SQLException {

        List<AuditLog> list = new ArrayList<>();

        String sql = """
            SELECT * FROM audit_log
            WHERE user_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, limit);

            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(mapResultSet(rs));
                }
            }
        }

        return list;
    }

    // Dernière connexion réussie de chaque utilisateur (action LOGIN_OK)
    public Map<Integer, LocalDateTime> lastLoginByUser() throws SQLException {
        return lastByUser("WHERE action = 'LOGIN_OK'");
    }

    // Dernière activité (n'importe quelle action) de chaque utilisateur
    public Map<Integer, LocalDateTime> lastActivityByUser() throws SQLException {
        return lastByUser("");
    }

    private Map<Integer, LocalDateTime> lastByUser(String where) throws SQLException {

        Map<Integer, LocalDateTime> map = new HashMap<>();

        String sql = "SELECT user_id, MAX(created_at) AS last_at FROM audit_log "
                + (where.isEmpty() ? "WHERE user_id IS NOT NULL" : where + " AND user_id IS NOT NULL")
                + " GROUP BY user_id";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                map.put(rs.getInt("user_id"), rs.getObject("last_at", LocalDateTime.class));
            }
        }

        return map;
    }

    // Les n dernières connexions réussies d'un utilisateur
    public List<LocalDateTime> recentLogins(int userId, int n) throws SQLException {

        List<LocalDateTime> list = new ArrayList<>();

        String sql = """
            SELECT created_at FROM audit_log
            WHERE user_id = ? AND action = 'LOGIN_OK'
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, n);

            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(rs.getObject("created_at", LocalDateTime.class));
                }
            }
        }

        return list;
    }

    // Nombre total d'actions d'un utilisateur
    public int countByUserId(int userId) throws SQLException {

        String sql = "SELECT COUNT(*) FROM audit_log WHERE user_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = executeQuery(ps)) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    // Convertir une ligne SQL en objet Java
    private AuditLog mapResultSet(ResultSet rs) throws SQLException {

        AuditLog x = new AuditLog();

        x.setId(rs.getLong("id"));
        x.setUserId((Integer) rs.getObject("user_id"));
        x.setAction(rs.getString("action"));
        x.setEntity(rs.getString("entity"));
        x.setDetails(rs.getString("details"));
        x.setCreatedAt(
            rs.getObject("created_at", LocalDateTime.class)
        );

        return x;
    }
}

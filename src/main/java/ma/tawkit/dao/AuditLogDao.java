package ma.tawkit.dao;

import ma.tawkit.model.AuditLog;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuditLogDao extends BaseDao {

    // 1. READ ALL
    public List<AuditLog> findAll() throws SQLException {
        List<AuditLog> list = new ArrayList<>();
        String sql = "SELECT * FROM audit_log ORDER BY created_at DESC";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {
            while (rs.next()) {
                list.add(mapResultSet(rs));
            }
        }
        return list;
    }

    // 2. READ BY ID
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

    // 3. INSERT
    public void insert(AuditLog x) throws SQLException {
        String sql = "INSERT INTO audit_log (user_id, action, entity, details, created_at) VALUES (?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, x.getUserId(), Types.INTEGER);
            ps.setString(2, x.getAction());
            ps.setString(3, x.getEntity());
            ps.setString(4, x.getDetails());
            ps.setObject(5, x.getCreatedAt());
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(AuditLog x) throws SQLException {
        String sql = "UPDATE audit_log SET user_id = ?, action = ?, entity = ?, details = ?, created_at = ? WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, x.getUserId(), Types.INTEGER);
            ps.setString(2, x.getAction());
            ps.setString(3, x.getEntity());
            ps.setString(4, x.getDetails());
            ps.setObject(5, x.getCreatedAt());
            ps.setLong(6, x.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM audit_log WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            executeUpdate(ps);
        }
    }

    // Dernières actions (pour l'écran d'administration)
    public List<AuditLog> findRecent(int limit) throws SQLException {
        List<AuditLog> list = new ArrayList<>();
        String sql = "SELECT * FROM audit_log ORDER BY created_at DESC, id DESC LIMIT ?";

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

    // MAPPING
    private AuditLog mapResultSet(ResultSet rs) throws SQLException {
        AuditLog x = new AuditLog();
        x.setId(rs.getLong("id"));
        x.setUserId((Integer) rs.getObject("user_id"));
        x.setAction(rs.getString("action"));
        x.setEntity(rs.getString("entity"));
        x.setDetails(rs.getString("details"));
        x.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return x;
    }
}

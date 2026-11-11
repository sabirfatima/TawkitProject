package ma.tawkit.auth;

import ma.tawkit.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

public class AuditService {

    public void log(Integer userId, String action, String entity, String details) {
        String sql = "INSERT INTO audit_log(user_id, action, entity, details) VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection()) {
            if (c == null) {
                System.err.println("Audit impossible : pas de connexion à la base");
                return;
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (userId == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, userId);
                ps.setString(2, action);
                ps.setString(3, entity);
                ps.setString(4, details);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.err.println("Audit impossible : " + e.getMessage());
        }
    }

    public void logCurrentUser(String action, String entity, String details) {
        User u = SessionManager.getCurrentUser();
        log(u == null ? null : u.id(), action, entity, details);
    }
}
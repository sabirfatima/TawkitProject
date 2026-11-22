
package ma.tawkit.ui.admin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AuditLogDao;
import ma.tawkit.model.AuditLog;

import java.sql.SQLException;
import java.time.LocalDateTime;

public final class AdminAudit {

    private static final AuditLogDao DAO = new AuditLogDao();

    private AdminAudit() {
    }

    public static void log(
            String action,
            String entity,
            String details) {

        try {
            AuditLog log = new AuditLog();

            User user = SessionManager.getCurrentUser();

            if (user != null) {
                log.setUserId(user.id());
            }

            log.setAction(action);
            log.setEntity(entity);
            log.setDetails(details);
            log.setCreatedAt(LocalDateTime.now());

            DAO.insert(log);

        } catch (SQLException e) {
            System.err.println(
                "Erreur lors de l'enregistrement de l'audit : "
                + e.getMessage()
            );
        }
    }
}

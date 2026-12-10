package ma.tawkit.service;

import ma.tawkit.dao.NotificationDao;
import ma.tawkit.dao.NotificationDao.NotificationStats;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.NotificationItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;

public class NotificationService {

    private final NotificationDao dao;

    public NotificationService() {
        this(new NotificationDao());
    }

    public NotificationService(NotificationDao dao) {
        this.dao = dao;
    }

    public NotificationStats getStats() throws SQLException {
        return dao.loadStats();
    }

    public List<NotificationItem> listAllNotifications() throws SQLException {
        return dao.findAllForAdmin();
    }

    public int saveDraft(NotificationItem item) throws SQLException {
        validateRequired(item);
        item.setStatus("DRAFT");
        item.setSentAt(null);
        if (item.getId() > 0) {
            dao.update(item);
            return item.getId();
        }
        return dao.insert(item);
    }

    public int scheduleNotification(NotificationItem item, LocalDateTime scheduledAt) throws SQLException {
        validateRequired(item);
        if (scheduledAt == null) {
            throw new IllegalArgumentException("Veuillez indiquer la date et l'heure d'envoi.");
        }
        if (scheduledAt.isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new IllegalArgumentException("La date programmée doit être future.");
        }

        item.setStatus("SCHEDULED");
        item.setScheduledAt(scheduledAt);
        item.setSentAt(null);

        if (item.getId() > 0) {
            dao.update(item);
            return item.getId();
        }
        return dao.insert(item);
    }

    public int sendNow(NotificationItem item) throws SQLException {
        validateRequired(item);
        LocalDateTime now = LocalDateTime.now();
        item.setStatus("SENT");
        item.setSentAt(now);

        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int id;
                if (item.getId() > 0) {
                    id = item.getId();
                    updateWithConnection(conn, item);
                } else {
                    id = insertWithConnection(conn, item);
                }

                List<Integer> recipients = dao.resolveRecipientUserIds(
                        conn,
                        item.getTargetType(),
                        item.getTargetCountryId(),
                        item.getTargetCityId()
                );
                dao.insertDeliveries(conn, id, recipients);

                conn.commit();
                return id;
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof SQLException sqlEx) throw sqlEx;
                if (ex instanceof RuntimeException rtEx) throw rtEx;
                throw new SQLException("Erreur lors de l'envoi de la notification.", ex);
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public boolean cancelScheduled(int notificationId) throws SQLException {
        return dao.updateStatus(notificationId, "CANCELLED", null);
    }

    public boolean deleteDraft(int notificationId) throws SQLException {
        return dao.deleteDraft(notificationId);
    }

    public int processDueScheduledNotifications() throws SQLException {
        List<NotificationItem> dueList = dao.findDueScheduled(LocalDateTime.now());
        int processed = 0;
        for (NotificationItem item : dueList) {
            sendNow(item);
            processed++;
        }
        return processed;
    }

    private void validateRequired(NotificationItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Notification invalide.");
        }
        if (item.getTitle() == null || item.getTitle().trim().isEmpty()) {
            throw new IllegalArgumentException("Le titre de la notification est obligatoire.");
        }
        if (item.getMessage() == null || item.getMessage().trim().isEmpty()) {
            throw new IllegalArgumentException("Le message de la notification est obligatoire.");
        }
        if (item.getCategory() == null || item.getCategory().isBlank()) {
            item.setCategory("RELIGIEUSE");
        }
        if (item.getPriority() == null || item.getPriority().isBlank()) {
            item.setPriority("NORMALE");
        }
        if (item.getTargetType() == null || item.getTargetType().isBlank()) {
            item.setTargetType("ALL");
        }
    }

    private int insertWithConnection(Connection conn, NotificationItem item) throws SQLException {
        String sql = """
                INSERT INTO public.notification (
                    title, message, category, priority, image_url, target_url,
                    target_type, target_country_id, target_city_id,
                    status, scheduled_at, sent_at, created_by
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getTitle());
            ps.setString(2, item.getMessage());
            ps.setString(3, item.getCategory());
            ps.setString(4, item.getPriority());
            ps.setString(5, item.getImageUrl());
            ps.setString(6, item.getTargetUrl());
            ps.setString(7, item.getTargetType());
            if (item.getTargetCountryId() == null) ps.setNull(8, Types.INTEGER);
            else ps.setInt(8, item.getTargetCountryId());
            if (item.getTargetCityId() == null) ps.setNull(9, Types.INTEGER);
            else ps.setInt(9, item.getTargetCityId());
            ps.setString(10, item.getStatus());
            if (item.getScheduledAt() == null) ps.setNull(11, Types.TIMESTAMP);
            else ps.setTimestamp(11, Timestamp.valueOf(item.getScheduledAt()));
            if (item.getSentAt() == null) ps.setNull(12, Types.TIMESTAMP);
            else ps.setTimestamp(12, Timestamp.valueOf(item.getSentAt()));
            if (item.getCreatedBy() == null) ps.setNull(13, Types.INTEGER);
            else ps.setInt(13, item.getCreatedBy());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    item.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("Échec de l'insertion de la notification.");
    }

    private void updateWithConnection(Connection conn, NotificationItem item) throws SQLException {
        String sql = """
                UPDATE public.notification
                SET title = ?, message = ?, category = ?, priority = ?,
                    image_url = ?, target_url = ?, target_type = ?,
                    target_country_id = ?, target_city_id = ?,
                    status = ?, scheduled_at = ?, sent_at = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getTitle());
            ps.setString(2, item.getMessage());
            ps.setString(3, item.getCategory());
            ps.setString(4, item.getPriority());
            ps.setString(5, item.getImageUrl());
            ps.setString(6, item.getTargetUrl());
            ps.setString(7, item.getTargetType());
            if (item.getTargetCountryId() == null) ps.setNull(8, Types.INTEGER);
            else ps.setInt(8, item.getTargetCountryId());
            if (item.getTargetCityId() == null) ps.setNull(9, Types.INTEGER);
            else ps.setInt(9, item.getTargetCityId());
            ps.setString(10, item.getStatus());
            if (item.getScheduledAt() == null) ps.setNull(11, Types.TIMESTAMP);
            else ps.setTimestamp(11, Timestamp.valueOf(item.getScheduledAt()));
            if (item.getSentAt() == null) ps.setNull(12, Types.TIMESTAMP);
            else ps.setTimestamp(12, Timestamp.valueOf(item.getSentAt()));
            ps.setInt(13, item.getId());
            ps.executeUpdate();
        }
    }
}
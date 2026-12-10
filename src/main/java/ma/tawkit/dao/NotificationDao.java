package ma.tawkit.dao;

import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.NotificationItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class NotificationDao {

    public record NotificationStats(
            int sentCount,
            int scheduledCount,
            int draftCount,
            int totalRecipients,
            int totalReadCount
    ) {}

    public int insert(NotificationItem item) throws SQLException {
        String sql = """
                INSERT INTO public.notification (
                    title, message, category, priority, image_url, target_url,
                    target_type, target_country_id, target_city_id,
                    status, scheduled_at, sent_at, created_by
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, item.getTitle());
            ps.setString(2, item.getMessage());
            ps.setString(3, item.getCategory());
            ps.setString(4, item.getPriority());
            ps.setString(5, item.getImageUrl());
            ps.setString(6, item.getTargetUrl());
            ps.setString(7, item.getTargetType());
            setNullableInt(ps, 8, item.getTargetCountryId());
            setNullableInt(ps, 9, item.getTargetCityId());
            ps.setString(10, item.getStatus());
            setNullableTimestamp(ps, 11, item.getScheduledAt());
            setNullableTimestamp(ps, 12, item.getSentAt());
            setNullableInt(ps, 13, item.getCreatedBy());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int id = rs.getInt("id");
                    item.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("Impossible d'insérer la notification.");
    }

    public boolean update(NotificationItem item) throws SQLException {
        String sql = """
                UPDATE public.notification
                SET title = ?, message = ?, category = ?, priority = ?,
                    image_url = ?, target_url = ?, target_type = ?,
                    target_country_id = ?, target_city_id = ?,
                    status = ?, scheduled_at = ?, sent_at = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status IN ('DRAFT', 'SCHEDULED')
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, item.getTitle());
            ps.setString(2, item.getMessage());
            ps.setString(3, item.getCategory());
            ps.setString(4, item.getPriority());
            ps.setString(5, item.getImageUrl());
            ps.setString(6, item.getTargetUrl());
            ps.setString(7, item.getTargetType());
            setNullableInt(ps, 8, item.getTargetCountryId());
            setNullableInt(ps, 9, item.getTargetCityId());
            ps.setString(10, item.getStatus());
            setNullableTimestamp(ps, 11, item.getScheduledAt());
            setNullableTimestamp(ps, 12, item.getSentAt());
            ps.setInt(13, item.getId());

            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateStatus(int notificationId, String newStatus, LocalDateTime sentAt) throws SQLException {
        String sql = """
                UPDATE public.notification
                SET status = ?, sent_at = COALESCE(?, sent_at), updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, newStatus);
            setNullableTimestamp(ps, 2, sentAt);
            ps.setInt(3, notificationId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteDraft(int notificationId) throws SQLException {
        String sql = "DELETE FROM public.notification WHERE id = ? AND status = 'DRAFT'";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, notificationId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Integer> resolveRecipientUserIds(Connection conn, String targetType,
                                                 Integer countryId, Integer cityId) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT DISTINCT u.id FROM public.app_user u ");
        List<Object> params = new ArrayList<>();

        if ("COUNTRY".equalsIgnoreCase(targetType) && countryId != null) {
            sql.append("JOIN public.city c ON u.city_id = c.id WHERE c.country_id = ? ");
            params.add(countryId);
        } else if ("CITY".equalsIgnoreCase(targetType) && cityId != null) {
            sql.append("WHERE u.city_id = ? ");
            params.add(cityId);
        }

        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("id"));
                }
            }
        }
        return ids;
    }

    public int insertDeliveries(Connection conn, int notificationId, List<Integer> userIds) throws SQLException {
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }

        String sql = """
                INSERT INTO public.user_notification (notification_id, user_id, delivered_at, is_read, toast_shown)
                VALUES (?, ?, CURRENT_TIMESTAMP, FALSE, FALSE)
                ON CONFLICT (notification_id, user_id) DO NOTHING
                """;

        int inserted = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Integer userId : new LinkedHashSet<>(userIds)) {
                ps.setInt(1, notificationId);
                ps.setInt(2, userId);
                ps.addBatch();
            }
            int[] results = ps.executeBatch();
            for (int r : results) {
                if (r > 0 || r == Statement.SUCCESS_NO_INFO) {
                    inserted++;
                }
            }
        }
        return inserted;
    }

    public List<NotificationItem> findAllForAdmin() throws SQLException {
        String sql = """
                SELECT n.*,
                       COALESCE(cnt.total_dest, 0) AS recipient_count,
                       COALESCE(cnt.total_read, 0) AS read_count,
                       CASE
                           WHEN n.target_type = 'COUNTRY' THEN COALESCE(co.name_fr, co.name_en, co.name_ar, 'Pays #' || n.target_country_id)
                           WHEN n.target_type = 'CITY' THEN COALESCE(ci.name_fr, ci.name_en, ci.name_ar, 'Ville #' || n.target_city_id)
                           ELSE 'Tous les utilisateurs'
                       END AS target_label
                FROM public.notification n
                LEFT JOIN public.country co ON n.target_country_id = co.id
                LEFT JOIN public.city ci ON n.target_city_id = ci.id
                LEFT JOIN (
                    SELECT notification_id,
                           COUNT(*) AS total_dest,
                           COUNT(*) FILTER (WHERE is_read = TRUE) AS total_read
                    FROM public.user_notification
                    GROUP BY notification_id
                ) cnt ON cnt.notification_id = n.id
                ORDER BY n.created_at DESC, n.id DESC
                """;

        List<NotificationItem> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public List<NotificationItem> findDueScheduled(LocalDateTime now) throws SQLException {
        String sql = """
                SELECT n.*, 0 AS recipient_count, 0 AS read_count, '' AS target_label
                FROM public.notification n
                WHERE n.status = 'SCHEDULED'
                  AND n.scheduled_at IS NOT NULL
                  AND n.scheduled_at <= ?
                ORDER BY n.scheduled_at ASC
                """;

        List<NotificationItem> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(now));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public NotificationStats loadStats() throws SQLException {
        String sql = """
                SELECT
                    COUNT(*) FILTER (WHERE status = 'SENT') AS sent_count,
                    COUNT(*) FILTER (WHERE status = 'SCHEDULED') AS scheduled_count,
                    COUNT(*) FILTER (WHERE status = 'DRAFT') AS draft_count,
                    (SELECT COUNT(*) FROM public.user_notification) AS total_recipients,
                    (SELECT COUNT(*) FROM public.user_notification WHERE is_read = TRUE) AS total_read
                FROM public.notification
                """;

        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new NotificationStats(
                        rs.getInt("sent_count"),
                        rs.getInt("scheduled_count"),
                        rs.getInt("draft_count"),
                        rs.getInt("total_recipients"),
                        rs.getInt("total_read")
                );
            }
        }
        return new NotificationStats(0, 0, 0, 0, 0);
    }

    private NotificationItem mapRow(ResultSet rs) throws SQLException {
        NotificationItem item = new NotificationItem();
        item.setId(rs.getInt("id"));
        item.setTitle(rs.getString("title"));
        item.setMessage(rs.getString("message"));
        item.setCategory(rs.getString("category"));
        item.setPriority(rs.getString("priority"));
        item.setImageUrl(rs.getString("image_url"));
        item.setTargetUrl(rs.getString("target_url"));
        item.setTargetType(rs.getString("target_type"));

        int cId = rs.getInt("target_country_id");
        item.setTargetCountryId(rs.wasNull() ? null : cId);

        int cityId = rs.getInt("target_city_id");
        item.setTargetCityId(rs.wasNull() ? null : cityId);

        item.setTargetLabel(rs.getString("target_label"));
        item.setStatus(rs.getString("status"));

        Timestamp sched = rs.getTimestamp("scheduled_at");
        item.setScheduledAt(sched != null ? sched.toLocalDateTime() : null);

        Timestamp sent = rs.getTimestamp("sent_at");
        item.setSentAt(sent != null ? sent.toLocalDateTime() : null);

        int createdBy = rs.getInt("created_by");
        item.setCreatedBy(rs.wasNull() ? null : createdBy);

        Timestamp created = rs.getTimestamp("created_at");
        item.setCreatedAt(created != null ? created.toLocalDateTime() : null);

        item.setRecipientCount(rs.getInt("recipient_count"));
        item.setReadCount(rs.getInt("read_count"));
        return item;
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private void setNullableTimestamp(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, Timestamp.valueOf(value));
        }
    }
}
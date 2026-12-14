package ma.tawkit.dao;

import ma.tawkit.model.Holiday;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lecture des notifications et des jours fériés côté utilisateur connecté. */
public class UserNotificationDao extends BaseDao {

    public record Notice(int id, String title, String message, String url,
                         boolean read, boolean toastShown, Timestamp date) {}

    public List<Notice> findForUser(int userId) throws SQLException {
        String sql = """
            SELECT n.id, n.title, n.message, n.target_url,
                   un.is_read, un.toast_shown, un.delivered_at
            FROM user_notification un
            JOIN notification n ON n.id = un.notification_id
            WHERE un.user_id = ? AND n.status = 'SENT'
            ORDER BY un.delivered_at DESC, n.id DESC
            LIMIT 30
            """;
        List<Notice> list = new ArrayList<>();
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Notice(rs.getInt("id"), rs.getString("title"),
                            rs.getString("message"), rs.getString("target_url"),
                            rs.getBoolean("is_read"), rs.getBoolean("toast_shown"),
                            rs.getTimestamp("delivered_at")));
                }
            }
        }
        return list;
    }

    public void markToastShown(int userId, List<Integer> ids) throws SQLException {
        mark("UPDATE user_notification SET toast_shown = TRUE WHERE user_id = ? AND notification_id = ?",
                userId, ids);
    }

    public void markRead(int userId, List<Integer> ids) throws SQLException {
        mark("UPDATE user_notification SET is_read = TRUE, toast_shown = TRUE "
                + "WHERE user_id = ? AND notification_id = ?", userId, ids);
    }

    private void mark(String sql, int userId, List<Integer> ids) throws SQLException {
        if (ids.isEmpty()) return;
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int id : ids) {
                ps.setInt(1, userId);
                ps.setInt(2, id);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Jours fériés valables pour le pays de l'utilisateur (ou pour tous les pays). */
    public List<Holiday> findHolidays(Integer cityId) throws SQLException {
        String sql = """
            SELECT * FROM holiday
            WHERE country_id IS NULL
               OR CAST(? AS INT) IS NULL
               OR country_id = (SELECT country_id FROM city WHERE id = ?)
            ORDER BY id
            """;
        Map<String, Holiday> unique = new LinkedHashMap<>();
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, cityId, Types.INTEGER);
            ps.setObject(2, cityId, Types.INTEGER);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Holiday h = new Holiday();
                    h.setId(rs.getInt("id"));
                    h.setType(rs.getString("type"));
                    h.setNameFr(rs.getString("name_fr"));
                    h.setNameAr(rs.getString("name_ar"));
                    h.setNameEn(rs.getString("name_en"));
                    h.setHijriMonth((Integer) rs.getObject("hijri_month"));
                    h.setHijriDay((Integer) rs.getObject("hijri_day"));
                    h.setGregMonth((Integer) rs.getObject("greg_month"));
                    h.setGregDay((Integer) rs.getObject("greg_day"));
                    unique.putIfAbsent(h.getType() + "|" + h.getNameFr(), h);
                }
            }
        }
        return new ArrayList<>(unique.values());
    }
}

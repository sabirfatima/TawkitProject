
package ma.tawkit.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class NationalMessageDao extends BaseDao {

    // 1. ENVOYER UN MESSAGE À PLUSIEURS DESTINATAIRES

    public int sendMessage(
            int senderId,
            String subject,
            String body,
            List<Integer> recipientIds
    ) throws SQLException {

        if (recipientIds == null || recipientIds.isEmpty()) {
            throw new SQLException("Aucun destinataire sélectionné.");
        }

        String messageSql = """
                INSERT INTO national_message
                (sender_id, subject, body)
                VALUES (?, ?, ?)
                RETURNING id
                """;

        String recipientSql = """
                INSERT INTO national_message_recipient
                (message_id, recipient_id)
                VALUES (?, ?)
                """;

        try (Connection con = getConnection()) {

            con.setAutoCommit(false);

            try {
                int messageId;

                try (PreparedStatement ps =
                             con.prepareStatement(messageSql)) {

                    ps.setInt(1, senderId);
                    ps.setString(2, subject);
                    ps.setString(3, body);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException(
                                    "Impossible de créer le message."
                            );
                        }

                        messageId = rs.getInt("id");
                    }
                }

                try (PreparedStatement ps =
                             con.prepareStatement(recipientSql)) {

                    for (Integer recipientId : recipientIds) {

                        ps.setInt(1, messageId);
                        ps.setInt(2, recipientId);
                        ps.addBatch();
                    }

                    ps.executeBatch();
                }

                con.commit();
                return messageId;

            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // 2. RÉCUPÉRER LES MESSAGES ENVOYÉS

    public List<String[]> findSentMessages(int senderId)
            throws SQLException {

        List<String[]> messages = new ArrayList<>();

        String sql = """
                SELECT m.id, m.subject, m.body, m.sent_at,
                       COUNT(r.id) AS recipient_count
                FROM national_message m
                LEFT JOIN national_message_recipient r
                    ON r.message_id = m.id
                WHERE m.sender_id = ?
                GROUP BY m.id
                ORDER BY m.sent_at DESC
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, senderId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    messages.add(new String[]{
                            String.valueOf(rs.getInt("id")),
                            rs.getString("subject"),
                            rs.getString("body"),
                            String.valueOf(rs.getTimestamp("sent_at")),
                            String.valueOf(rs.getInt("recipient_count"))
                    });
                }
            }
        }

        return messages;
    }

    // 3. RÉCUPÉRER LES MESSAGES REÇUS

    public List<String[]> findReceivedMessages(int recipientId)
            throws SQLException {

        List<String[]> messages = new ArrayList<>();

        String sql = """
                SELECT m.id, m.subject, m.body, m.sent_at,
                       u.username AS sender_name,
                       r.is_read
                FROM national_message_recipient r
                JOIN national_message m
                    ON m.id = r.message_id
                JOIN app_user u
                    ON u.id = m.sender_id
                WHERE r.recipient_id = ?
                ORDER BY m.sent_at DESC
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, recipientId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    messages.add(new String[]{
                            String.valueOf(rs.getInt("id")),
                            rs.getString("subject"),
                            rs.getString("body"),
                            String.valueOf(rs.getTimestamp("sent_at")),
                            rs.getString("sender_name"),
                            String.valueOf(rs.getBoolean("is_read"))
                    });
                }
            }
        }

        return messages;
    }

    // 4. MARQUER UN MESSAGE COMME LU

    public void markAsRead(int messageId, int recipientId)
            throws SQLException {

        String sql = """
                UPDATE national_message_recipient
                SET is_read = TRUE,
                    read_at = CURRENT_TIMESTAMP
                WHERE message_id = ?
                  AND recipient_id = ?
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, messageId);
            ps.setInt(2, recipientId);

            ps.executeUpdate();
        }
    }

    // 5. RÉCUPÉRER LES DESTINATAIRES D'UN MESSAGE

    public List<String[]> findRecipients(int messageId)
            throws SQLException {

        List<String[]> recipients = new ArrayList<>();

        String sql = """
                SELECT u.id, u.username, u.email,
                       r.is_read, r.read_at
                FROM national_message_recipient r
                JOIN app_user u
                    ON u.id = r.recipient_id
                WHERE r.message_id = ?
                ORDER BY u.username
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, messageId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    recipients.add(new String[]{
                            String.valueOf(rs.getInt("id")),
                            rs.getString("username"),
                            rs.getString("email"),
                            String.valueOf(rs.getBoolean("is_read")),
                            String.valueOf(rs.getTimestamp("read_at"))
                    });
                }
            }
        }

        return recipients;
    }
}


package ma.tawkit.dao;

import ma.tawkit.database.DatabaseManager;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MeetingDao {

    // Créer une réunion
    public int createMeeting(
            String title,
            String description,
            Timestamp meetingDate,
            String location,
            int createdBy
    ) throws SQLException {

        String sql = """
                INSERT INTO national_meeting
                (title, description, meeting_date, location, created_by)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setString(2, description);
            statement.setTimestamp(3, meetingDate);
            statement.setString(4, location);
            statement.setInt(5, createdBy);

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        throw new SQLException("Impossible de créer la réunion.");
    }

    // Récupérer toutes les réunions
    public List<String[]> findAllMeetings() throws SQLException {

        String sql = """
                SELECT m.id, m.title,
                       COALESCE(m.description, ''),
                       m.meeting_date::TEXT,
                       COALESCE(m.location, ''),
                       m.status,
                       u.username
                FROM national_meeting m
                JOIN app_user u ON u.id = m.created_by
                ORDER BY m.meeting_date DESC
                """;

        List<String[]> meetings = new ArrayList<>();

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                meetings.add(new String[]{
                        String.valueOf(rs.getInt(1)),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(7)
                });
            }
        }

        return meetings;
    }

    // Ajouter un participant à une réunion
    public void addParticipant(int meetingId, int userId)
            throws SQLException {

        String sql = """
                INSERT INTO meeting_participant (meeting_id, user_id)
                VALUES (?, ?)
                ON CONFLICT (meeting_id, user_id) DO NOTHING
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, meetingId);
            statement.setInt(2, userId);
            statement.executeUpdate();
        }
    }

    // Récupérer les participants d'une réunion
    public List<String[]> findParticipants(int meetingId)
            throws SQLException {

        String sql = """
                SELECT u.id, u.username, p.attendance_status
                FROM meeting_participant p
                JOIN app_user u ON u.id = p.user_id
                WHERE p.meeting_id = ?
                ORDER BY u.username
                """;

        List<String[]> participants = new ArrayList<>();

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, meetingId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    participants.add(new String[]{
                            String.valueOf(rs.getInt(1)),
                            rs.getString(2),
                            rs.getString(3)
                    });
                }
            }
        }

        return participants;
    }

    // Modifier la présence d'un participant
    public void updateAttendance(
            int meetingId,
            int userId,
            String attendanceStatus
    ) throws SQLException {

        String sql = """
                UPDATE meeting_participant
                SET attendance_status = ?
                WHERE meeting_id = ? AND user_id = ?
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, attendanceStatus);
            statement.setInt(2, meetingId);
            statement.setInt(3, userId);
            statement.executeUpdate();
        }
    }

    // Créer une décision
    public int createDecision(
            int meetingId,
            String title,
            String description,
            Integer responsibleId,
            Date dueDate
    ) throws SQLException {

        String sql = """
                INSERT INTO meeting_decision
                (meeting_id, title, description, responsible_id, due_date)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, meetingId);
            statement.setString(2, title);
            statement.setString(3, description);

            if (responsibleId == null) {
                statement.setNull(4, Types.INTEGER);
            } else {
                statement.setInt(4, responsibleId);
            }

            if (dueDate == null) {
                statement.setNull(5, Types.DATE);
            } else {
                statement.setDate(5, dueDate);
            }

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        throw new SQLException("Impossible de créer la décision.");
    }

    // Récupérer toutes les décisions
    public List<String[]> findAllDecisions() throws SQLException {

        String sql = """
                SELECT d.id, d.meeting_id, m.title,
                       d.title, COALESCE(d.description, ''),
                       COALESCE(u.username, 'Non désigné'),
                       COALESCE(d.due_date::TEXT, ''),
                       d.status
                FROM meeting_decision d
                JOIN national_meeting m ON m.id = d.meeting_id
                LEFT JOIN app_user u ON u.id = d.responsible_id
                ORDER BY d.created_at DESC
                """;

        List<String[]> decisions = new ArrayList<>();

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                decisions.add(new String[]{
                        String.valueOf(rs.getInt(1)),
                        String.valueOf(rs.getInt(2)),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(7),
                        rs.getString(8)
                });
            }
        }

        return decisions;
    }

    // Modifier le statut d'une décision
    public void updateDecisionStatus(int decisionId, String status)
            throws SQLException {

        String sql = """
                UPDATE meeting_decision
                SET status = ?
                WHERE id = ?
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status);
            statement.setInt(2, decisionId);
            statement.executeUpdate();
        }
    }
}

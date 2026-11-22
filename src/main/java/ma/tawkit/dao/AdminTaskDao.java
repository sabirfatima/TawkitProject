
package ma.tawkit.dao;

import ma.tawkit.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AdminTaskDao {

    // Créer une tâche
    public int createTask(
            String title,
            String description,
            Integer assignedTo,
            int createdBy,
            LocalDate dueDate
    ) throws SQLException {

        String sql = """
                INSERT INTO admin_task
                (title, description, assigned_to, created_by, due_date)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setString(2, description);

            if (assignedTo == null) {
                statement.setNull(3, java.sql.Types.INTEGER);
            } else {
                statement.setInt(3, assignedTo);
            }

            statement.setInt(4, createdBy);

            if (dueDate == null) {
                statement.setNull(5, java.sql.Types.DATE);
            } else {
                statement.setDate(5, java.sql.Date.valueOf(dueDate));
            }

            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }

        throw new SQLException("Impossible de créer la tâche.");
    }

    // Récupérer toutes les tâches
    public List<String[]> findAllTasks() throws SQLException {
        return findTasks(null);
    }

    // Récupérer les tâches d'un administrateur
    public List<String[]> findTasksAssignedTo(int userId) throws SQLException {
        return findTasks(userId);
    }

    private List<String[]> findTasks(Integer userId) throws SQLException {

        String sql = """
                SELECT
                    t.id,
                    t.title,
                    COALESCE(t.description, ''),
                    COALESCE(a.username, 'Non assignée'),
                    COALESCE(t.due_date::TEXT, ''),
                    t.status,
                    c.username,
                    t.created_at::TEXT
                FROM admin_task t
                LEFT JOIN app_user a ON t.assigned_to = a.id
                JOIN app_user c ON t.created_by = c.id
                WHERE (? IS NULL OR t.assigned_to = ?)
                ORDER BY t.created_at DESC
                """;

        List<String[]> tasks = new ArrayList<>();

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (userId == null) {
                statement.setNull(1, java.sql.Types.INTEGER);
                statement.setNull(2, java.sql.Types.INTEGER);
            } else {
                statement.setInt(1, userId);
                statement.setInt(2, userId);
            }

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    tasks.add(new String[]{
                            String.valueOf(rs.getInt("id")),
                            rs.getString("title"),
                            rs.getString("coalesce"),
                            rs.getString(4),
                            rs.getString(5),
                            rs.getString("status"),
                            rs.getString(7),
                            rs.getString(8)
                    });
                }
            }
        }

        return tasks;
    }

    // Modifier le statut d'une tâche
    public void updateTaskStatus(int taskId, String status)
            throws SQLException {

        String sql = """
                UPDATE admin_task
                SET status = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, status);
            statement.setInt(2, taskId);

            statement.executeUpdate();
        }
    }

    // Supprimer une tâche
    public void deleteTask(int taskId) throws SQLException {

        String sql = "DELETE FROM admin_task WHERE id = ?";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, taskId);
            statement.executeUpdate();
        }
    }
}

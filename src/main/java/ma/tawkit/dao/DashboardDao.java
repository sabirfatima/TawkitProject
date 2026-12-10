
package ma.tawkit.dao;

import ma.tawkit.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DashboardDao {

    public int countUsers() throws SQLException {
        return count("SELECT COUNT(*) FROM app_user");
    }

    public int countActiveUsers() throws SQLException {
        return count(
            "SELECT COUNT(*) FROM app_user WHERE active = TRUE"
        );
    }

    public int countInactiveUsers() throws SQLException {
        return count(
            "SELECT COUNT(*) FROM app_user WHERE active = FALSE"
        );
    }

    public int countAdmins() throws SQLException {
        return countByRole("ADMIN");
    }

    public int countSuperAdmins() throws SQLException {
        return countByRole("SUPER_ADMIN");
    }

    public int countRegularUsers() throws SQLException {
        return countByRole("USER");
    }

    public int countCities() throws SQLException {
        return count("SELECT COUNT(*) FROM city");
    }

    public int countAnnouncements() throws SQLException {
        return count("SELECT COUNT(*) FROM announcement");
    }

    public int countReciters() throws SQLException {
        return count("SELECT COUNT(*) FROM reciter");
    }

    public int countActiveReciters() throws SQLException {
        return count(
            "SELECT COUNT(*) FROM reciter WHERE active = TRUE"
        );
    }

    private int countByRole(String role) throws SQLException {

        String sql = "SELECT COUNT(*) FROM app_user WHERE role = ?";

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, role);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getInt(1);
                }
                return 0;
            }
        }
    }

    private int count(String sql) throws SQLException {

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            if (result.next()) {
                return result.getInt(1);
            }

            return 0;
        }
    }
}

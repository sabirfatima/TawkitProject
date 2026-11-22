package ma.tawkit.database;

import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseConnection {

    public static Connection getConnection() {
        try {
            return DatabaseManager.getConnection();
        } catch (SQLException e) {
            System.err.println("Erreur connexion base : " + e.getMessage());
            return null;
        }
    }
}
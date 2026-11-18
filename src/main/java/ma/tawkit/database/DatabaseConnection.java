package ma.tawkit.database;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Point d'accès historique aux connexions. Utilise le pool HikariCP
 * (DatabaseManager) : les identifiants viennent de config.properties.
 * Retourne null si la base est injoignable.
 */
public class DatabaseConnection {

    public static Connection getConnection() {
        try {
            return DatabaseManager.getConnection();
        } catch (SQLException | RuntimeException e) {
            System.err.println("Connexion à la base impossible : " + e.getMessage());
            return null;
        }
    }
}

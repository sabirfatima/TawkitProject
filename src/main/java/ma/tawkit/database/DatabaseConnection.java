package ma.tawkit.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    public static Connection getConnection() {

        String url = "jdbc:postgresql://localhost:5432/salat_db";
        String user = "salat_user";
        String password = "salat_pass";

        try {
            Connection con = DriverManager.getConnection(url, user, password);
            System.out.println("Connexion réussie !");
            return con;

        } catch (SQLException e) {
            System.out.println("Erreur : " + e.getMessage());
            return null;
        }
    }
}
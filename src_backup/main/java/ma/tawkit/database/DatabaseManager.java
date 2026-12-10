package ma.tawkit.database;

import ma.tawkit.config.AppConfig;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Pool de connexions HikariCP, créé à la première utilisation.
 * Si la base est injoignable, getConnection() lève une SQLException
 * (au lieu de faire échouer le chargement de la classe).
 */
public class DatabaseManager {

    private static HikariDataSource dataSource;

    private DatabaseManager() {
    }

    private static synchronized HikariDataSource dataSource() {
        if (dataSource == null || dataSource.isClosed()) {
            HikariConfig config = new HikariConfig();

            config.setJdbcUrl(AppConfig.getUrl());
            config.setUsername(AppConfig.getUsername());
            config.setPassword(AppConfig.getPassword());

            config.setMaximumPoolSize(10);
            config.setMinimumIdle(2);
            config.setConnectionTimeout(5000);
            config.setInitializationFailTimeout(-1); // ne pas échouer au démarrage

            dataSource = new HikariDataSource(config);
        }
        return dataSource;
    }

    public static Connection getConnection() throws SQLException {
        return dataSource().getConnection();
    }

    public static synchronized void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}

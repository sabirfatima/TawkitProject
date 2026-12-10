package ma.tawkit.config;


import java.io.InputStream;
import java.io.IOException;
import java.util.Properties;

public class AppConfig {

    private static Properties properties = new Properties();

    static {
        try (InputStream input = AppConfig.class
                .getResourceAsStream("/config.properties")) {

            if (input == null) {
                throw new RuntimeException("Fichier config.properties introuvable !");
            }

            properties.load(input);

        } catch (IOException e) {
            throw new RuntimeException("Erreur de lecture du fichier", e);
        }
    }

    public static String getUrl() {
        return properties.getProperty("db.url");
    }

    public static String getUsername() {
        return properties.getProperty("db.username");
    }

    public static String getPassword() {
        return properties.getProperty("db.password");
    }
}

package ma.tawkit.ui.user.audio;

import ma.tawkit.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Lecture seule des réglages de l'admin (table app_setting). */
public final class AdminSettings {

    private AdminSettings() { }

    public static String get(String key, String fallback) {
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement s = c.prepareStatement("SELECT value FROM app_setting WHERE key = ?")) {
            s.setString(1, key);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? rs.getString(1) : fallback;
            }
        } catch (Exception e) {
            System.err.println("AdminSettings (" + key + ") : " + e.getMessage());
            return fallback;
        }
    }

    public static boolean isEnabled(String key) {
        return !"false".equalsIgnoreCase(get(key, "true").trim());
    }
}

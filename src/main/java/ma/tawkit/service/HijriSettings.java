package ma.tawkit.service;

import ma.tawkit.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Décalage hégirien (-2 à +2 jours) choisi par l'admin et commun à tous les utilisateurs. */
public final class HijriSettings {

    private static final String KEY = "hijri_day_offset";
    private static final long CACHE_MS = 15_000;

    private static int cached;
    private static long loadedAt;

    private HijriSettings() { }

    public static synchronized int offset() {
        if (System.currentTimeMillis() - loadedAt > CACHE_MS) {
            try (Connection c = DatabaseManager.getConnection();
                 PreparedStatement ps = c.prepareStatement("SELECT value FROM app_setting WHERE key = ?")) {
                ps.setString(1, KEY);
                try (ResultSet rs = ps.executeQuery()) {
                    cached = rs.next() ? clamp(Integer.parseInt(rs.getString(1).trim())) : 0;
                }
            } catch (SQLException | NumberFormatException e) {
                System.err.println("HijriSettings : " + e.getMessage());
            }
            loadedAt = System.currentTimeMillis();
        }
        return cached;
    }

    public static synchronized void save(int value) throws SQLException {
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO app_setting (key, value) VALUES (?, ?) "
                             + "ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value")) {
            ps.setString(1, KEY);
            ps.setString(2, String.valueOf(clamp(value)));
            ps.executeUpdate();
        }
        cached = clamp(value);
        loadedAt = System.currentTimeMillis();
    }

    private static int clamp(int v) {
        return Math.max(-2, Math.min(2, v));
    }
}

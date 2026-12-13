package ma.tawkit.service;

import ma.tawkit.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * Décalage hégirien (-2 à +2 jours) commun à tous les utilisateurs. Il est calculé automatiquement
 * par HijriSyncService à partir de l'API Aladhan, puis gardé dans app_setting.
 */
public final class HijriSettings {

    private static final String KEY = "hijri_day_offset";
    private static final String KEY_SYNCED_ON = "hijri_synced_on";
    private static final long CACHE_MS = 15_000;

    private static int cached;
    private static long loadedAt;

    private HijriSettings() { }

    public static synchronized int offset() {
        HijriSyncService.syncIfNeeded(); // non bloquant : au plus une fois par jour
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

    /** Enregistre le décalage trouvé par la synchronisation avec l'API. */
    static synchronized void saveAutomatic(int value, LocalDate syncedOn) {
        cached = clamp(value);
        loadedAt = System.currentTimeMillis();
        try {
            put(KEY, String.valueOf(cached));
            put(KEY_SYNCED_ON, syncedOn.toString());
        } catch (SQLException e) {
            System.err.println("HijriSettings : " + e.getMessage());
        }
    }

    private static void put(String key, String value) throws SQLException {
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO app_setting (key, value) VALUES (?, ?) "
                             + "ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value")) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }

    private static int clamp(int v) {
        return Math.max(-2, Math.min(2, v));
    }
}

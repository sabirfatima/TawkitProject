package ma.tawkit.ui.user;

import java.util.prefs.Preferences;

/**
 * User settings kept on this PC (Java Preferences).
 * They apply immediately, even if the account does not exist in the database (preview mode).
 * Every read receives a fallback value (the database value, or the default one).
 */
public final class UserSettings {

    private static final String NODE = "ma/tawkit";

    private UserSettings() { }

    private static Preferences prefs() {
        return Preferences.userRoot().node(NODE);
    }

    private static void put(String key, String value) {
        try {
            Preferences p = prefs();
            p.put(key, value);
            p.flush();
        } catch (Exception e) {
            System.err.println("UserSettings: cannot save (" + key + ") : " + e.getMessage());
        }
    }

    private static String read(String key) {
        try {
            return prefs().get(key, null);
        } catch (Exception e) {
            return null;
        }
    }

    private static int readInt(String key, int fallback) {
        String v = read(key);
        if (v == null) return fallback;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    // --- Time format: 12 or 24 ---
    public static int getTimeFormat(int fallback) {
        return readInt("time_format", fallback) == 12 ? 12 : 24;
    }

    public static void setTimeFormat(int value) {
        put("time_format", String.valueOf(value == 12 ? 12 : 24));
    }

    // --- Hijri date offset: -2 to +2 ---
    public static int getHijriOffset(int fallback) {
        return Math.max(-2, Math.min(2, readInt("hijri_offset", fallback)));
    }

    public static void setHijriOffset(int value) {
        put("hijri_offset", String.valueOf(Math.max(-2, Math.min(2, value))));
    }

    // --- 5-minute alert before each prayer ---
    public static boolean isAlertEnabled(boolean fallback) {
        String v = read("alert_enabled");
        return v == null ? fallback : Boolean.parseBoolean(v);
    }

    public static void setAlertEnabled(boolean value) {
        put("alert_enabled", String.valueOf(value));
    }

    // --- Adhan chosen by the user (empty = default) ---
    public static String getAdhanFile() {
        String v = read("adhan_file");
        return v == null ? "" : v;
    }

    public static void setAdhanFile(String path) {
        put("adhan_file", path == null ? "" : path);
    }

    // --- Hadith display time, in seconds ---
    public static int getQuoteSeconds(int fallback) {
        return Math.max(5, Math.min(120, readInt("quote_seconds", fallback)));
    }

    public static void setQuoteSeconds(int value) {
        put("quote_seconds", String.valueOf(Math.max(5, Math.min(120, value))));
    }
}
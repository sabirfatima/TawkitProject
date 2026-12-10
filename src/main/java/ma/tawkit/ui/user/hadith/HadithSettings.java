package ma.tawkit.ui.user.hadith;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

public final class HadithSettings {
    public enum Translation { AUTO, FR, EN, NONE }   // AUTO = follow the app language

    private static final Preferences P = Preferences.userNodeForPackage(HadithSettings.class);
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    public static Translation getTranslation() {
        try { return Translation.valueOf(P.get("hadith.translation", "AUTO")); }
        catch (IllegalArgumentException e) { return Translation.AUTO; }
    }

    public static void setTranslation(Translation t) {
        P.put("hadith.translation", t.name());
        LISTENERS.forEach(Runnable::run);   // tells the open HadithPanel to refresh
    }

    public static boolean isDefinitionsEnabled() { return P.getBoolean("hadith.definitions", true); }
    public static void setDefinitionsEnabled(boolean b) { P.putBoolean("hadith.definitions", b); }

    public static void addListener(Runnable r) { LISTENERS.add(r); }
}
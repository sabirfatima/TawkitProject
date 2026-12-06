package ma.tawkit.ui.theme;

import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/**
 * Gestionnaire de theme centralise pour Tawkit Salat.
 * Direction artistique :
 * - Vert emeraude profond (#0F3828)
 * - Vert foret (#1B5E3C)
 * - Ivoire et blanc chaud (#FAF8F5)
 * - Touches dorees discretes (#C9A84C / #D4AF37)
 */
public final class ThemeManager {

    public enum Theme {
        LIGHT,
        DARK
    }

    private static Theme currentTheme = Theme.LIGHT;

    private static final Map<String, Color> LIGHT_COLORS = new HashMap<>();
    private static final Map<String, Color> DARK_COLORS = new HashMap<>();

    static {
        // ─── Theme Clair (Ivoire / Emeraude / Or) ───────────────────────────
        LIGHT_COLORS.put("background",     new Color(247, 245, 240)); // Ivoire chaud
        LIGHT_COLORS.put("surface",        new ColorUIResource(new Color(255, 255, 255))); // Blanc pur
        LIGHT_COLORS.put("surface_alt",    new Color(250, 248, 243));
        LIGHT_COLORS.put("text",           new Color(26, 36, 30));    // Slate sombre riche
        LIGHT_COLORS.put("text_secondary", new Color(92, 108, 100));  // Gris emeraude doux
        LIGHT_COLORS.put("primary",        new Color(21, 87, 56));    // Vert emeraude profond
        LIGHT_COLORS.put("forest",         new Color(27, 94, 60));    // Vert foret
        LIGHT_COLORS.put("gold",           new Color(201, 168, 76));  // Or subtil
        LIGHT_COLORS.put("gold_light",     new Color(245, 230, 180)); // Or clair
        LIGHT_COLORS.put("border",         new Color(225, 230, 226)); // Bordure discrete

        // ─── Theme Sombre (Nuit Emeraude / Or) ──────────────────────────────
        DARK_COLORS.put("background",     new Color(13, 27, 20));    // Nuit emeraude profonde
        DARK_COLORS.put("surface",        new ColorUIResource(new Color(22, 42, 32))); // Ardoise emeraude
        DARK_COLORS.put("surface_alt",    new Color(28, 52, 40));
        DARK_COLORS.put("text",           new Color(242, 246, 244)); // Blanc chaud
        DARK_COLORS.put("text_secondary", new Color(165, 185, 175)); // Menthe douce
        DARK_COLORS.put("primary",        new Color(46, 158, 108));  // Emeraude vif
        DARK_COLORS.put("forest",         new Color(36, 120, 80));
        DARK_COLORS.put("gold",           new Color(218, 182, 92));  // Or satine
        DARK_COLORS.put("gold_light",     new Color(75, 65, 30));
        DARK_COLORS.put("border",         new Color(40, 68, 52));    // Bordure sombre
    }

    private ThemeManager() {}

    public static Theme getCurrentTheme() {
        return currentTheme;
    }

    public static boolean isDarkMode() {
        return currentTheme == Theme.DARK;
    }

    public static Color getColor(String key) {
        Map<String, Color> colors = (currentTheme == Theme.LIGHT) ? LIGHT_COLORS : DARK_COLORS;
        Color color = colors.get(key);
        if (color == null) {
            throw new IllegalArgumentException("Unknown theme color: " + key);
        }
        return color;
    }

    public static void setTheme(Theme theme) {
        if (theme == null) {
            throw new IllegalArgumentException("Theme cannot be null.");
        }
        currentTheme = theme;
        applyTheme();
    }

    public static void styleButton(javax.swing.AbstractButton button) {
        button.setBackground(getColor("primary"));
        button.setForeground(Color.WHITE);
    }

    public static void toggleTheme() {
        currentTheme = isDarkMode() ? Theme.LIGHT : Theme.DARK;
        applyTheme();
    }

    private static void applyTheme() {
        Color background = new ColorUIResource(getColor("background"));
        Color surface = new ColorUIResource(getColor("surface"));
        Color text = new ColorUIResource(getColor("text"));
        Color primary = new ColorUIResource(getColor("primary"));
        Color border = new ColorUIResource(getColor("border"));

        UIManager.put("Panel.background", background);
        UIManager.put("OptionPane.background", background);
        UIManager.put("OptionPane.messageForeground", text);

        UIManager.put("Label.foreground", text);
        UIManager.put("Button.background", getColor("primary"));
        UIManager.put("Button.foreground", Color.WHITE);
        UIManager.put("Button.focus", getColor("primary"));

        UIManager.put("TextField.background", surface);
        UIManager.put("TextField.foreground", text);
        UIManager.put("TextField.caretForeground", text);
        UIManager.put("TextField.border", javax.swing.BorderFactory.createLineBorder(border));

        UIManager.put("PasswordField.background", surface);
        UIManager.put("PasswordField.foreground", text);
        UIManager.put("PasswordField.caretForeground", text);

        UIManager.put("ComboBox.background", surface);
        UIManager.put("ComboBox.foreground", text);

        UIManager.put("Table.background", surface);
        UIManager.put("Table.foreground", text);
        UIManager.put("Table.gridColor", border);
        UIManager.put("Table.selectionBackground", primary);
        UIManager.put("Table.selectionForeground", new ColorUIResource(Color.WHITE));

        UIManager.put("ScrollPane.background", background);
        UIManager.put("Viewport.background", background);
    }
}

package ma.tawkit.ui.theme;

import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

public final class ThemeManager {

    public enum Theme {
        LIGHT,
        DARK
    }

    private static Theme currentTheme = Theme.LIGHT;

    private static final Map<String, Color> LIGHT_COLORS = new HashMap<>();
    private static final Map<String, Color> DARK_COLORS = new HashMap<>();

    static {
        // Light theme colors
        LIGHT_COLORS.put("background", new Color(245, 247, 250));
        LIGHT_COLORS.put("surface", new ColorUIResource(Color.WHITE));
        LIGHT_COLORS.put("text", new Color(35, 39, 47));
        LIGHT_COLORS.put("primary", new Color(35, 115, 85));
        LIGHT_COLORS.put("border", new Color(220, 225, 230));

        // Dark theme colors
        DARK_COLORS.put("background", new Color(11, 18, 32));
        DARK_COLORS.put("surface", new Color(19, 29, 50));
        DARK_COLORS.put("text", new Color(237, 240, 247));
        DARK_COLORS.put("primary", new Color(45, 108, 240));
        DARK_COLORS.put("border", new Color(44, 60, 92));
    }

    private ThemeManager() {
        // Prevent instantiation
    }

    public static Theme getCurrentTheme() {
        return currentTheme;
    }

    public static boolean isDarkMode() {
        return currentTheme == Theme.DARK;
    }

    public static Color getColor(String key) {
        Map<String, Color> colors =
                currentTheme == Theme.LIGHT
                        ? LIGHT_COLORS
                        : DARK_COLORS;

        Color color = colors.get(key);

        if (color == null) {
            throw new IllegalArgumentException(
                    "Unknown theme color: " + key
            );
        }

        return color;
    }

    public static void setTheme(Theme theme) {
        if (theme == null) {
            throw new IllegalArgumentException(
                    "Theme cannot be null."
            );
        }

        currentTheme = theme;
        applyTheme();
    }

    /** Applique la couleur principale à un bouton (à rappeler après un changement de thème). */
    public static void styleButton(javax.swing.AbstractButton button) {
        button.setBackground(getColor("primary"));
        button.setForeground(Color.WHITE);
    }

    public static void toggleTheme() {
        currentTheme = isDarkMode() ? Theme.LIGHT : Theme.DARK;
        applyTheme();
    }

    // Les couleurs sont enveloppées dans ColorUIResource : sans cela, Swing les considère
    // comme « imposées » et les composants existants ne changent pas au changement de thème.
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
        UIManager.put("TextField.border", javax.swing.BorderFactory
                .createLineBorder(border));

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

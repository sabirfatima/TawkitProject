
package ma.tawkit.ui.admin;

import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;

public final class AdminTheme {

    private AdminTheme() {
        // Empêcher la création d'objets
    }

    // Couleurs du thème actuel

    public static Color background() {
        return ThemeManager.getColor("background");
    }

    public static Color surface() {
        return ThemeManager.getColor("surface");
    }

    public static Color text() {
        return ThemeManager.getColor("text");
    }

    public static Color primary() {
        return ThemeManager.getColor("primary");
    }

    public static Color border() {
        return ThemeManager.getColor("border");
    }

    // Style des panneaux

    public static void stylePanel(JPanel panel) {
        panel.setBackground(background());
        panel.setForeground(text());
    }

    // Style des cartes du dashboard

    public static void styleCard(JPanel card) {
        card.setBackground(surface());
        card.setForeground(text());
        card.setBorder(
            new LineBorder(border(), 1, true)
        );
    }

    // Style des titres

    public static void styleTitle(JLabel label) {
        label.setForeground(text());
        label.setFont(
            new Font("Arial", Font.BOLD, 18)
        );
    }

    // Style des boutons principaux

    public static void stylePrimaryButton(
            AbstractButton button) {

        button.setBackground(primary());
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setCursor(
            Cursor.getPredefinedCursor(
                Cursor.HAND_CURSOR
            )
        );
    }

    // Actualiser une fenêtre après un changement de thème

    public static void refresh(Window window) {
        if (window == null) {
            return;
        }

        SwingUtilities.updateComponentTreeUI(window);
        window.repaint();
    }
}

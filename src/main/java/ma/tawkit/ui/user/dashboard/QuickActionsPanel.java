package ma.tawkit.ui.user.dashboard;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Grille de raccourcis d'accès rapide vers les modules de l'application :
 * - Horaires de prière
 * - Le Saint Coran
 * - Bibliothèque Hadith
 * - Calendrier
 * - Paramètres
 */
public class QuickActionsPanel extends BasePanel {

    private final JLabel sectionTitle = new JLabel();
    private final JPanel grid = new JPanel(new GridLayout(1, 5, 12, 0));
    private final List<ShortcutCard> cardList = new ArrayList<>();
    private final Consumer<String> pageNavigator;

    private static class ShortcutCard extends JPanel {
        private final String pageId;
        private final String icon;
        private final String titleKey;
        private final String descKey;

        private final JLabel iconLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel titleLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel descLabel = new JLabel("", SwingConstants.CENTER);

        public ShortcutCard(String pageId, String icon, String titleKey, String descKey, Consumer<String> navigator) {
            this.pageId = pageId;
            this.icon = icon;
            this.titleKey = titleKey;
            this.descKey = descKey;

            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                    new EmptyBorder(14, 10, 14, 10)
            ));

            iconLabel.setText(icon);
            iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 28));
            iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            titleLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
            titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            descLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
            descLabel.setForeground(Color.GRAY);
            descLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            add(iconLabel);
            add(Box.createVerticalStrut(6));
            add(titleLabel);
            add(Box.createVerticalStrut(3));
            add(descLabel);

            // Clic de navigation
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (navigator != null) navigator.accept(pageId);
                }

                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(ThemeManager.getColor("primary"), 1, true),
                            new EmptyBorder(14, 10, 14, 10)
                    ));
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    updateColors();
                }
            });

            updateTexts();
            updateColors();
        }

        public void updateTexts() {
            titleLabel.setText(I18n.get("user", titleKey));
            descLabel.setText(I18n.get("user", descKey));
        }

        public void updateColors() {
            Color surface = ThemeManager.getColor("surface");
            Color primary = ThemeManager.getColor("primary");
            Color text = ThemeManager.getColor("text");
            Color border = ThemeManager.getColor("border");

            setBackground(surface);
            titleLabel.setForeground(text);
            iconLabel.setForeground(primary);
            descLabel.setForeground(Color.GRAY);

            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(border, 1, true),
                    new EmptyBorder(14, 10, 14, 10)
            ));
        }
    }

    public QuickActionsPanel(Consumer<String> pageNavigator) {
        this.pageNavigator = pageNavigator;
        setLayout(new BorderLayout(0, 8));
        setOpaque(false);

        sectionTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        sectionTitle.setForeground(ThemeManager.getColor("primary"));
        sectionTitle.setBorder(new EmptyBorder(0, 4, 4, 4));
        add(sectionTitle, BorderLayout.NORTH);

        grid.setOpaque(false);
        String[][] shortcuts = {
                {"prayer", "◷", "user.dashboard.shortcuts.prayer.title", "user.dashboard.shortcuts.prayer.desc"},
                {"quran", "📖", "user.dashboard.shortcuts.quran.title", "user.dashboard.shortcuts.quran.desc"},
                {"hadith", "📜", "user.dashboard.shortcuts.hadith.title", "user.dashboard.shortcuts.hadith.desc"},
                {"calendar", "📅", "user.dashboard.shortcuts.calendar.title", "user.dashboard.shortcuts.calendar.desc"},
                {"settings", "⚙", "user.dashboard.shortcuts.settings.title", "user.dashboard.shortcuts.settings.desc"}
        };

        for (String[] s : shortcuts) {
            ShortcutCard card = new ShortcutCard(s[0], s[1], s[2], s[3], pageNavigator);
            cardList.add(card);
            grid.add(card);
        }

        add(grid, BorderLayout.CENTER);
        refreshTexts();
    }

    public void refreshTexts() {
        sectionTitle.setText("⚡ " + I18n.get("user", "user.dashboard.shortcuts.title").toUpperCase());
        for (ShortcutCard card : cardList) {
            card.updateTexts();
            card.updateColors();
        }
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        sectionTitle.setForeground(ThemeManager.getColor("primary"));
        for (ShortcutCard card : cardList) {
            card.updateColors();
        }
    }
}
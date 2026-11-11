
package ma.tawkit.ui.base;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.ComponentOrientation;

public class BasePanel extends JPanel {

    private final Runnable languageChangeListener =
            () -> SwingUtilities.invokeLater(this::refreshLanguageDirection);

    private boolean listenerRegistered = false;

    public BasePanel() {
        initializePanel();
    }

    private void initializePanel() {
        setOpaque(true);
        setBackground(ThemeManager.getColor("background"));
        refreshLanguageDirection();
    }

    private void refreshLanguageDirection() {
        ComponentOrientation orientation = I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;

        applyComponentOrientation(orientation);
        revalidate();
        repaint();
    }

    public void refreshTheme() {
        setBackground(ThemeManager.getColor("background"));
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();

        if (!listenerRegistered) {
            I18n.addLanguageChangeListener(languageChangeListener);
            listenerRegistered = true;
        }

        refreshLanguageDirection();
    }

    @Override
    public void removeNotify() {
        if (listenerRegistered) {
            I18n.removeLanguageChangeListener(languageChangeListener);
            listenerRegistered = false;
        }

        super.removeNotify();
    }
}

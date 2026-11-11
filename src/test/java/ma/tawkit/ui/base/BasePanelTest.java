
package ma.tawkit.ui.base;
import javax.swing.SwingUtilities;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.theme.ThemeManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.ComponentOrientation;

import static org.junit.jupiter.api.Assertions.*;

class BasePanelTest {

    @BeforeEach
    void resetSettings() {
        I18n.setLanguage("fr");
        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
    }

    @Test
    void shouldUseLeftToRightForFrench() {
        I18n.setLanguage("fr");

        BasePanel panel = new BasePanel();

        assertTrue(panel.getComponentOrientation().isLeftToRight());
    }

    @Test
    void shouldUseRightToLeftForArabic() {
        I18n.setLanguage("ar");

        BasePanel panel = new BasePanel();

        assertEquals(
                ComponentOrientation.RIGHT_TO_LEFT,
                panel.getComponentOrientation()
        );
    }

    @Test
    void shouldUseLeftToRightForEnglish() {
        I18n.setLanguage("en");

        BasePanel panel = new BasePanel();

        assertTrue(panel.getComponentOrientation().isLeftToRight());
    }

    @Test
    void shouldRefreshBackgroundAfterThemeChange() {
        BasePanel panel = new BasePanel();

        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        panel.refreshTheme();

        assertEquals(
                ThemeManager.getColor("background"),
                panel.getBackground()
        );
    }
   @Test
void shouldUpdateDirectionWhenLanguageChanges() throws Exception {
    BasePanel panel = new BasePanel();

    panel.addNotify();

    try {
        I18n.setLanguage("ar");
        SwingUtilities.invokeAndWait(() -> {});

        assertEquals(
            ComponentOrientation.RIGHT_TO_LEFT,
            panel.getComponentOrientation()
        );

        I18n.setLanguage("fr");
        SwingUtilities.invokeAndWait(() -> {});

        assertEquals(
            ComponentOrientation.LEFT_TO_RIGHT,
            panel.getComponentOrientation()
        );
    } finally {
        panel.removeNotify();
    }
}
}

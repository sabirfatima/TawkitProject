
package ma.tawkit.ui.theme;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class ThemeManagerTest {

    @BeforeEach
    void resetTheme() {
        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
    }

    @Test
    void shouldUseLightThemeByDefault() {
        assertEquals(ThemeManager.Theme.LIGHT,
                ThemeManager.getCurrentTheme());
        assertFalse(ThemeManager.isDarkMode());
    }

    @Test
    void shouldSwitchToDarkTheme() {
        ThemeManager.setTheme(ThemeManager.Theme.DARK);

        assertEquals(ThemeManager.Theme.DARK,
                ThemeManager.getCurrentTheme());
        assertTrue(ThemeManager.isDarkMode());
    }

    @Test
    void shouldToggleBetweenThemes() {
        ThemeManager.toggleTheme();
        assertTrue(ThemeManager.isDarkMode());

        ThemeManager.toggleTheme();
        assertFalse(ThemeManager.isDarkMode());
    }

    @Test
    void shouldReturnValidColors() {
        assertNotNull(ThemeManager.getColor("background"));
        assertNotNull(ThemeManager.getColor("surface"));
        assertNotNull(ThemeManager.getColor("text"));
        assertNotNull(ThemeManager.getColor("primary"));
        assertNotNull(ThemeManager.getColor("border"));
    }

    @Test
    void shouldReturnDifferentBackgroundColorsForEachTheme() {
        Color lightBackground = ThemeManager.getColor("background");

        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        Color darkBackground = ThemeManager.getColor("background");

        assertNotEquals(lightBackground, darkBackground);
    }

    @Test
    void shouldRejectUnknownColor() {
        assertThrows(IllegalArgumentException.class,
                () -> ThemeManager.getColor("unknown"));
    }

    @Test
    void shouldRejectNullTheme() {
        assertThrows(IllegalArgumentException.class,
                () -> ThemeManager.setTheme(null));
    }
}

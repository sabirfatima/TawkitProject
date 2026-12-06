package ma.tawkit.ui.user.dashboard;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.theme.ThemeManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DashboardPanelTest {

    @BeforeAll
    static void setUp() {
        System.setProperty("java.awt.headless", "true");
        SessionManager.setCurrentUser(new User(1, "testuser", "test@tawkit.ma", Role.USER, 1, true));
    }

    @Test
    void testDashboardInstantiationAndRefresh() {
        AtomicReference<String> navigatedPage = new AtomicReference<>();
        DashboardPanel panel = new DashboardPanel(() -> {}, navigatedPage::set);

        assertNotNull(panel);
        assertNotNull(panel.getHomePanel());

        // Test theme toggling
        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        assertDoesNotThrow(panel::refreshTheme);

        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
        assertDoesNotThrow(panel::refreshTheme);

        // Test i18n switching
        I18n.setLanguage("ar");
        assertDoesNotThrow(panel::refreshTexts);

        I18n.setLanguage("en");
        assertDoesNotThrow(panel::refreshTexts);

        I18n.setLanguage("fr");
        assertDoesNotThrow(panel::refreshTexts);
    }

    @Test
    void testNextPrayerCountdownCard() {
        NextPrayerCountdownCard card = new NextPrayerCountdownCard();
        assertNotNull(card);
        assertNotNull(card.getNextPrayerKey());
        assertTrue(card.getNextPrayerKey().matches("fajr|sunrise|dhuhr|asr|maghrib|isha"));

        assertDoesNotThrow(card::calculateNextPrayer);
        assertDoesNotThrow(card::refreshTexts);
        assertDoesNotThrow(card::refreshTheme);
    }

    @Test
    void testTasbihCard() {
        TasbihCard tasbih = new TasbihCard();
        assertNotNull(tasbih);
        assertDoesNotThrow(tasbih::refreshTexts);
        assertDoesNotThrow(tasbih::refreshTheme);
    }

    @Test
    void testQuickActionsPanel() {
        AtomicReference<String> navigated = new AtomicReference<>();
        QuickActionsPanel actions = new QuickActionsPanel(navigated::set);
        assertNotNull(actions);
        assertDoesNotThrow(actions::refreshTexts);
        assertDoesNotThrow(actions::refreshTheme);
    }

    @Test
    void testHeroBannerPanel() {
        HeroBannerPanel hero = new HeroBannerPanel();
        assertNotNull(hero);
        assertDoesNotThrow(hero::refreshTexts);
        assertDoesNotThrow(hero::refreshTheme);
    }
}
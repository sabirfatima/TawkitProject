
package ma.tawkit.i18n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class I18nTest {

    @Test
    void shouldUseFrenchByDefault() {
        I18n.setLanguage("fr");

        
        assertFalse(I18n.isRightToLeft());
    }

    @Test
    void shouldSwitchToEnglish() {
        I18n.setLanguage("en");

        
        assertFalse(I18n.isRightToLeft());
    }

    @Test
    void shouldSwitchToArabicAndEnableRightToLeft() {
        I18n.setLanguage("ar");

        
        assertTrue(I18n.isRightToLeft());
    }

    @Test
    void shouldReturnToFrench() {
        I18n.setLanguage("ar");
        I18n.setLanguage("fr");

        
        assertFalse(I18n.isRightToLeft());
    }

    @Test
    void shouldReturnCommonTranslation() {
        I18n.setLanguage("fr");

        String result = I18n.get("login.title");

        assertNotNull(result);
        assertFalse(result.isBlank());
    }

    @Test
    void shouldReturnAdminTranslation() {
        I18n.setLanguage("fr");

        String result = I18n.get("admin", "admin.dashboard");

        assertNotNull(result);
        assertFalse(result.isBlank());
    }

    @Test
    void shouldReturnUserTranslation() {
        I18n.setLanguage("fr");

        String result = I18n.get("user", "user.prayerTimes");

        assertNotNull(result);
        assertFalse(result.isBlank());
    }
}

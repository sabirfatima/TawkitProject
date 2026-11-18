package ma.tawkit.i18n;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** Vérifie que fr / en / ar ont exactement les mêmes clés dans chaque fichier. */
class I18nKeysTest {

    private static Set<String> keys(String section, String lang) throws IOException {
        Properties p = new Properties();
        try (InputStream in = I18nKeysTest.class.getResourceAsStream("/i18n/" + section + "_" + lang + ".properties")) {
            assertNotNull(in, "fichier manquant : " + section + "_" + lang);
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return new TreeSet<>(p.stringPropertyNames());
    }

    @Test
    void allLanguagesHaveSameKeys() throws IOException {
        for (String section : new String[]{"messages", "admin", "user"}) {
            Set<String> fr = keys(section, "fr");
            assertFalse(fr.isEmpty(), section + " est vide");
            assertEquals(fr, keys(section, "en"), section + " : fr != en");
            assertEquals(fr, keys(section, "ar"), section + " : fr != ar");
        }
    }

    @Test
    void loginTextIsDifferentInEachLanguage() {
        I18n.setLanguage("fr");
        String fr = I18n.get("login.button");
        I18n.setLanguage("en");
        String en = I18n.get("login.button");
        I18n.setLanguage("ar");
        String ar = I18n.get("login.button");
        I18n.setLanguage("fr");

        assertNotEquals(fr, en);
        assertNotEquals(fr, ar);
        assertFalse(fr.startsWith("!") || en.startsWith("!") || ar.startsWith("!"));
    }

    @Test
    void passwordPolicyKeysAreTranslated() {
        for (String lang : new String[]{"fr", "en", "ar"}) {
            I18n.setLanguage(lang);
            for (String k : new String[]{"tooShort", "tooLong", "needLetter", "needDigit", "tooCommon"}) {
                assertFalse(I18n.get("auth.password." + k).startsWith("!"), lang + " " + k);
            }
        }
        I18n.setLanguage("fr");
    }
}

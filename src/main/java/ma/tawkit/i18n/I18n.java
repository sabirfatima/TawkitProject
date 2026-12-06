package ma.tawkit.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

public final class I18n {

    private static final Set<String> SUPPORTED_LANGUAGES =
            Set.of("fr", "en", "ar");

    private static final Set<String> SUPPORTED_SECTIONS =
            Set.of("messages", "admin", "user");

    private static final Set<Runnable> LANGUAGE_CHANGE_LISTENERS =
            new CopyOnWriteArraySet<>();

    private static volatile String currentLanguage = "fr";

    private I18n() {}

    public static synchronized void setLanguage(String language) {
        if (language == null) {
            throw new IllegalArgumentException("Language cannot be null.");
        }

        String normalizedLanguage = language.toLowerCase(Locale.ROOT);

        if (!SUPPORTED_LANGUAGES.contains(normalizedLanguage)) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }

        if (currentLanguage.equals(normalizedLanguage)) {
            return;
        }

        currentLanguage = normalizedLanguage;
        notifyLanguageChangeListeners();
    }

    public static String get(String key) {
        return get("messages", key);
    }

    public static String get(String section, String key) {
        if (section == null || key == null) {
            throw new IllegalArgumentException("Section and key cannot be null.");
        }

        if (!SUPPORTED_SECTIONS.contains(section)) {
            throw new IllegalArgumentException("Unsupported section: " + section);
        }

        try {
            ResourceBundle bundle = loadBundle(section);
            return bundle.getString(key);
        } catch (MissingResourceException exception) {
            return "!" + key + "!";
        }
    }

    public static String getCurrentLanguage() {
        return currentLanguage;
    }

    public static boolean isRightToLeft() {
        return "ar".equals(currentLanguage);
    }

    public static boolean isSupportedLanguage(String language) {
        return language != null && SUPPORTED_LANGUAGES.contains(language.toLowerCase(Locale.ROOT));
    }

    public static void addLanguageChangeListener(Runnable listener) {
        if (listener != null) {
            LANGUAGE_CHANGE_LISTENERS.add(listener);
        }
    }

    public static void removeLanguageChangeListener(Runnable listener) {
        LANGUAGE_CHANGE_LISTENERS.remove(listener);
    }

    private static final ResourceBundle.Control UTF8_CONTROL = new ResourceBundle.Control() {
        @Override
        public List<String> getFormats(String baseName) {
            return Collections.singletonList("java.properties");
        }

        @Override
        public ResourceBundle newBundle(String baseName, Locale locale, String format,
                                        ClassLoader loader, boolean reload)
                throws IllegalAccessException, InstantiationException, IOException {
            String bundleName = toBundleName(baseName, locale);
            String resourceName = toResourceName(bundleName, "properties");
            try (InputStream stream = loader.getResourceAsStream(resourceName)) {
                if (stream != null) {
                    try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                        return new PropertyResourceBundle(reader);
                    }
                }
            }
            return null;
        }
    };

    private static ResourceBundle loadBundle(String section) {
        Locale locale = Locale.forLanguageTag(currentLanguage);
        return ResourceBundle.getBundle("i18n." + section, locale, UTF8_CONTROL);
    }

    private static void notifyLanguageChangeListeners() {
        for (Runnable listener : LANGUAGE_CHANGE_LISTENERS) {
            try {
                listener.run();
            } catch (RuntimeException exception) {
                System.err.println("Error updating component after language change: " + exception.getMessage());
            }
        }
    }
}
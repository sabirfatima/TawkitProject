
package ma.tawkit.utils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Locale;

public final class DateUtils {

    private DateUtils() {
        // Prevent instantiation
    }

    /**
     * Formats time using 12-hour or 24-hour format.
     */
    public static String formatTime(
            LocalTime time,
            boolean use24Hour,
            Locale locale
    ) {
        if (time == null || locale == null) {
            throw new IllegalArgumentException(
                    "Time and locale cannot be null."
            );
        }

        String pattern = use24Hour ? "HH:mm" : "h:mm a";

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern(pattern, locale);

        return time.format(formatter);
    }

    /**
     * Returns the localized name of a day.
     */
    public static String getDayName(
            LocalDate date,
            Locale locale
    ) {
        if (date == null || locale == null) {
            throw new IllegalArgumentException(
                    "Date and locale cannot be null."
            );
        }

        return date.getDayOfWeek().getDisplayName(
                TextStyle.FULL,
                locale
        );
    }

    /**
     * Formats a date according to the specified locale.
     */
    public static String formatDate(
            LocalDate date,
            Locale locale
    ) {
        if (date == null || locale == null) {
            throw new IllegalArgumentException(
                    "Date and locale cannot be null."
            );
        }

        DateTimeFormatter formatter =
                DateTimeFormatter
                        .ofLocalizedDate(FormatStyle.LONG)
                        .withLocale(locale);

        return date.format(formatter);
    }

    /**
     * Returns the current Gregorian date.
     */
    public static LocalDate today() {
        return LocalDate.now();
    }
}

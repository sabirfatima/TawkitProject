
package ma.tawkit.utils;
import java.time.chrono.HijrahChronology;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;

public final class HijriUtils {

    private HijriUtils() {
        // Prevent instantiation
    }

    /**
     * Converts a Gregorian date into a Hijri date.
     */
    public static HijrahDate toHijri(LocalDate gregorianDate) {
        if (gregorianDate == null) {
            throw new IllegalArgumentException(
                    "Gregorian date cannot be null."
            );
        }

        return HijrahDate.from(gregorianDate);
    }

    /**
     * Adjusts a Hijri date by a given number of days.
     * Supported adjustments: -2, -1, 0, 1, 2.
     */
    public static HijrahDate adjustDate(
            HijrahDate hijriDate,
            int adjustmentDays
    ) {
        if (hijriDate == null) {
            throw new IllegalArgumentException(
                    "Hijri date cannot be null."
            );
        }

        if (adjustmentDays < -2 || adjustmentDays > 2) {
            throw new IllegalArgumentException(
                    "Adjustment must be between -2 and +2 days."
            );
        }

        return hijriDate.plus(adjustmentDays, 
                java.time.temporal.ChronoUnit.DAYS);
    }

    /**
     * Returns today's Hijri date.
     */
    public static HijrahDate today() {
        return HijrahDate.now();
    }

    /**
     * Formats a Hijri date using the specified locale.
     */
    
public static String format(
        HijrahDate hijriDate,
        Locale locale
) {
    if (hijriDate == null || locale == null) {
        throw new IllegalArgumentException(
                "Date and locale cannot be null."
        );
    }

    DateTimeFormatter formatter =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                    .withLocale(locale)
                    .withChronology(HijrahChronology.INSTANCE);

    return formatter.format(hijriDate);
}

}


package ma.tawkit.utils;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class DateUtilsTest {

    @Test
    void shouldFormatTimeIn24HourFormat() {
        String result = DateUtils.formatTime(
                LocalTime.of(18, 30),
                true,
                Locale.FRENCH
        );

        assertEquals("18:30", result);
    }

    @Test
    void shouldFormatTimeIn12HourFormat() {
        String result = DateUtils.formatTime(
                LocalTime.of(18, 30),
                false,
                Locale.ENGLISH
        );

        assertEquals("6:30 PM", result);
    }

    @Test
    void shouldGetDayNameInFrench() {
        String result = DateUtils.getDayName(
                LocalDate.of(2026, 11, 11),
                Locale.FRENCH
        );

        assertEquals("mercredi", result);
    }

    @Test
    void shouldGetDayNameInEnglish() {
        String result = DateUtils.getDayName(
                LocalDate.of(2026, 11, 11),
                Locale.ENGLISH
        );

        assertEquals("Wednesday", result);
    }

    @Test
    void shouldGetDayNameInArabic() {
        String result = DateUtils.getDayName(
                LocalDate.of(2026, 11, 11),
                Locale.forLanguageTag("ar")
        );

        assertEquals("الأربعاء", result);
    }

    @Test
    void shouldFormatDateInFrench() {
        String result = DateUtils.formatDate(
                LocalDate.of(2026, 11, 11),
                Locale.FRENCH
        );

        assertEquals("11 novembre 2026", result);
    }

    @Test
    void shouldReturnToday() {
        assertEquals(LocalDate.now(), DateUtils.today());
    }
}


package ma.tawkit.utils;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class HijriUtilsTest {

    @Test
    void shouldConvertGregorianDateToHijri() {
        LocalDate date = LocalDate.of(2026, 11, 11);

        HijrahDate result = HijriUtils.toHijri(date);

        assertNotNull(result);
        assertEquals(HijrahDate.from(date), result);
    }

    @Test
    void shouldAdjustHijriDateByOneDay() {
        HijrahDate date =
                HijriUtils.toHijri(LocalDate.of(2026, 11, 11));

        HijrahDate result = HijriUtils.adjustDate(date, 1);

        assertEquals(
        date.plus(1, java.time.temporal.ChronoUnit.DAYS),
        result
);
    }

    @Test
    void shouldAdjustHijriDateByMinusOneDay() {
        HijrahDate date =
                HijriUtils.toHijri(LocalDate.of(2026, 11, 11));

        HijrahDate result = HijriUtils.adjustDate(date, -1);

        assertEquals(
        date.minus(1, java.time.temporal.ChronoUnit.DAYS),
        result
);
    }

    @Test
    void shouldRejectAdjustmentOutsideAllowedRange() {
        HijrahDate date = HijriUtils.today();

        assertThrows(
                IllegalArgumentException.class,
                () -> HijriUtils.adjustDate(date, 3)
        );
    }

    @Test
    void shouldFormatHijriDateInArabic() {
        HijrahDate date = HijriUtils.today();

        String result = HijriUtils.format(
                date, Locale.forLanguageTag("ar")
        );

        assertNotNull(result);
        assertFalse(result.isBlank());
    }
}

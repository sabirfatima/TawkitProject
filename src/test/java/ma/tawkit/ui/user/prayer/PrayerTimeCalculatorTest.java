package ma.tawkit.ui.user.prayer;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PrayerTimeCalculatorTest {

    @Test
    void shouldCalculateChronologicalPrayerTimesForFez() {
        LocalDate date = LocalDate.of(2026, 11, 23);
        // Coordinates for Fez: 34.0331 N, -5.0003 W, timezone Africa/Casablanca
        PrayerTimeCalculator.PrayerTimes times = PrayerTimeCalculator.calculate(
                date,
                34.0331,
                -5.0003,
                "Africa/Casablanca",
                19.0,
                17.0
        );

        assertNotNull(times);
        assertNotNull(times.fajr());
        assertNotNull(times.sunrise());
        assertNotNull(times.dhuhr());
        assertNotNull(times.asr());
        assertNotNull(times.maghrib());
        assertNotNull(times.isha());

        // Chronological order: Fajr < Sunrise < Dhuhr < Asr < Maghrib < Isha
        assertTrue(times.fajr().isBefore(times.sunrise()), "Fajr must be before Sunrise");
        assertTrue(times.sunrise().isBefore(times.dhuhr()), "Sunrise must be before Dhuhr");
        assertTrue(times.dhuhr().isBefore(times.asr()), "Dhuhr must be before Asr");
        assertTrue(times.asr().isBefore(times.maghrib()), "Asr must be before Maghrib");
        assertTrue(times.maghrib().isBefore(times.isha()), "Maghrib must be before Isha");
    }

    @Test
    void shouldCalculateForDifferentCalculationMethods() {
        LocalDate date = LocalDate.of(2026, 6, 15);
        // Mecca coordinates: 21.3891 N, 39.8579 E, timezone Asia/Riyadh
        PrayerTimeCalculator.PrayerTimes times = PrayerTimeCalculator.calculate(
                date,
                21.3891,
                39.8579,
                "Asia/Riyadh",
                18.5,
                19.0
        );

        assertNotNull(times);
        assertTrue(times.fajr().isBefore(times.sunrise()));
        assertTrue(times.maghrib().isBefore(times.isha()));
    }
}
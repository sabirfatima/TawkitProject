package ma.tawkit.ui.user.prayer;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Calculateur astronomique des horaires de prière basé sur les coordonnées géographiques
 * et les angles de méthode de calcul.
 */
public final class PrayerTimeCalculator {

    public record PrayerTimes(
            LocalTime fajr,
            LocalTime sunrise,
            LocalTime dhuhr,
            LocalTime asr,
            LocalTime maghrib,
            LocalTime isha
    ) {}

    private PrayerTimeCalculator() {}

    public static PrayerTimes calculate(
            LocalDate date,
            double latitude,
            double longitude,
            String timezoneId,
            double fajrAngle,
            double ishaAngle
    ) {
        ZoneId zone = (timezoneId != null && !timezoneId.isBlank())
                ? ZoneId.of(timezoneId)
                : ZoneId.systemDefault();

        ZonedDateTime zdt = date.atStartOfDay(zone);
        double timezoneOffset = zone.getRules().getOffset(zdt.toInstant()).getTotalSeconds() / 3600.0;

        int year = date.getYear();
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();

        if (month <= 2) {
            year -= 1;
            month += 12;
        }

        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        double jd = Math.floor(365.25 * (year + 4716))
                + Math.floor(30.6001 * (month + 1))
                + day + b - 1524.5;

        double d = jd - 2451545.0;

        // Mean solar longitude (deg)
        double q = fixAngle(280.459 + 0.98564736 * d);

        // Mean anomaly (rad)
        double g = Math.toRadians(fixAngle(357.529 + 0.98560028 * d));

        // Sun's ecliptic longitude (rad)
        double l = Math.toRadians(fixAngle(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)));

        // Obliquity of ecliptic (rad)
        double e = Math.toRadians(23.439 - 0.00000036 * d);

        // Right ascension (deg)
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l))) / 15.0;
        ra = fixHour(ra);

        // Sun's declination (rad)
        double delta = Math.asin(Math.sin(e) * Math.sin(l));

        // Equation of time (hours)
        double eqt = (q / 15.0) - ra;

        // Solar noon (hours)
        double noon = fixHour(12.0 + timezoneOffset - (longitude / 15.0) - eqt);

        // Sun altitude angle for sunrise/sunset (-0.833 deg)
        double latRad = Math.toRadians(latitude);
        double sunriseHourAngle = hourAngle(-0.8333, latRad, delta);

        double fajrHourAngle = hourAngle(-fajrAngle, latRad, delta);
        double ishaHourAngle = hourAngle(-ishaAngle, latRad, delta);

        // Asr angle (standard Shafi/Maliki: shadow length = object + noon shadow)
        double asrAltitude = Math.toDegrees(Math.atan(1.0 / (1.0 + Math.tan(Math.abs(latRad - delta)))));
        double asrHourAngle = hourAngle(asrAltitude, latRad, delta);

        LocalTime fajr = toLocalTime(noon - fajrHourAngle / 15.0);
        LocalTime sunrise = toLocalTime(noon - sunriseHourAngle / 15.0);
        LocalTime dhuhr = toLocalTime(noon);
        LocalTime asr = toLocalTime(noon + asrHourAngle / 15.0);
        LocalTime maghrib = toLocalTime(noon + sunriseHourAngle / 15.0);
        LocalTime isha = toLocalTime(noon + ishaHourAngle / 15.0);

        return new PrayerTimes(fajr, sunrise, dhuhr, asr, maghrib, isha);
    }

    private static double hourAngle(double altitude, double latRad, double deltaRad) {
        double altRad = Math.toRadians(altitude);
        double cosVal = (Math.sin(altRad) - Math.sin(latRad) * Math.sin(deltaRad))
                / (Math.cos(latRad) * Math.cos(deltaRad));

        if (cosVal > 1.0) cosVal = 1.0;
        if (cosVal < -1.0) cosVal = -1.0;

        return Math.toDegrees(Math.acos(cosVal));
    }

    private static LocalTime toLocalTime(double hourFraction) {
        double hours = fixHour(hourFraction);
        int h = (int) hours;
        double rem = (hours - h) * 60.0;
        int m = (int) Math.round(rem);
        if (m >= 60) {
            h = (h + 1) % 24;
            m = 0;
        }
        return LocalTime.of(h % 24, m);
    }

    private static double fixAngle(double a) {
        a = a - 360.0 * Math.floor(a / 360.0);
        return a < 0 ? a + 360.0 : a;
    }

    private static double fixHour(double a) {
        a = a - 24.0 * Math.floor(a / 24.0);
        return a < 0 ? a + 24.0 : a;
    }
}

package ma.tawkit.service;

import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator.PrayerTimes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Horaires de prière utilisés par tous les écrans. Source principale : l'API Aladhan
 * (voir PrayerApiService), avec la méthode du pays ou de la ville. Si l'API n'a pas encore répondu
 * (ou est injoignable), le calcul astronomique local prend le relais. Les corrections en minutes
 * de l'admin (optionnelles) s'ajoutent dans les deux cas.
 */
public final class PrayerScheduleService {

    /** Corrections en minutes, dans l'ordre fajr, sunrise, dhuhr, asr, maghrib, isha. */
    public record Adjustment(int fajr, int sunrise, int dhuhr, int asr, int maghrib, int isha) {
        public static final Adjustment NONE = new Adjustment(0, 0, 0, 0, 0, 0);
    }

    /** Horaires et origine : true = reçus de l'API, false = calcul local. */
    public record Result(PrayerTimes times, boolean fromApi) { }

    private record Settings(double fajrAngle, double ishaAngle, boolean ummAlQura,
                            Adjustment adjustment, long loadedAt) {}

    /** Les réglages de l'admin sont relus au plus tard après ce délai. */
    private static final long CACHE_MS = 15_000;
    private static final Map<String, Settings> CACHE = new ConcurrentHashMap<>();

    private PrayerScheduleService() { }

    public static PrayerTimes calculate(City city, LocalDate date) {
        return calculateDetailed(city, date, null).times();
    }

    /**
     * Horaires du jour avec leur origine. {@code adjustmentOverride} remplace les corrections
     * enregistrées (aperçu avant enregistrement) ; null = corrections enregistrées.
     */
    public static Result calculateDetailed(City city, LocalDate date, Adjustment adjustmentOverride) {
        Settings s = settings(city);
        Adjustment adjustment = adjustmentOverride != null ? adjustmentOverride : s.adjustment();
        PrayerTimes api = PrayerApiService.lookup(city, date);
        if (api != null) return new Result(shift(api, adjustment), true);
        return new Result(compute(city, date, s.fajrAngle(), s.ishaAngle(), s.ummAlQura(), adjustment), false);
    }

    private static Settings settings(City city) {
        String key = city.getId() + ":" + city.getMethodId();
        Settings s = CACHE.get(key);
        if (s == null || System.currentTimeMillis() - s.loadedAt() > CACHE_MS) {
            s = load(city, s);
            CACHE.put(key, s);
        }
        return s;
    }

    /** Aperçu pour l'écran admin, avant enregistrement. */
    public static PrayerTimes preview(City city, CalculationMethod method, Adjustment adjustment, LocalDate date) {
        double fajr = method != null && method.getFajrAngle() > 0 ? method.getFajrAngle() : 19.0;
        double isha = method != null && method.getIshaAngle() > 0 ? method.getIshaAngle() : 17.0;
        boolean umm = method != null && "UMM_AL_QURA".equals(method.getAdhanCode());
        return compute(city, date, umm ? 18.5 : fajr, isha, umm, adjustment);
    }

    private static PrayerTimes compute(City city, LocalDate date, double fajrAngle, double ishaAngle,
                                       boolean ummAlQura, Adjustment a) {
        PrayerTimes t = PrayerTimeCalculator.calculate(date, city.getLatitude(), city.getLongitude(),
                city.getTimezone(), fajrAngle, ishaAngle);
        // Umm al-Qura : Isha est fixée 90 minutes après Maghrib, et non par un angle
        var isha = ummAlQura ? t.maghrib().plusMinutes(90) : t.isha();
        return shift(new PrayerTimes(t.fajr(), t.sunrise(), t.dhuhr(), t.asr(), t.maghrib(), isha), a);
    }

    private static PrayerTimes shift(PrayerTimes t, Adjustment a) {
        return new PrayerTimes(
                t.fajr().plusMinutes(a.fajr()),
                t.sunrise().plusMinutes(a.sunrise()),
                t.dhuhr().plusMinutes(a.dhuhr()),
                t.asr().plusMinutes(a.asr()),
                t.maghrib().plusMinutes(a.maghrib()),
                t.isha().plusMinutes(a.isha()));
    }

    private static Settings load(City city, Settings previous) {
        double fajr = 19.0, isha = 17.0;
        boolean umm = false;
        Adjustment adjustment = previous != null ? previous.adjustment() : Adjustment.NONE;
        try {
            if (city.getMethodId() > 0) {
                CalculationMethod m = new CalculationMethodDao().findById(city.getMethodId());
                if (m != null) {
                    if (m.getFajrAngle() > 0) fajr = m.getFajrAngle();
                    if (m.getIshaAngle() > 0) isha = m.getIshaAngle();
                    if ("UMM_AL_QURA".equals(m.getAdhanCode())) { umm = true; fajr = 18.5; }
                }
            }
            adjustment = findAdjustment(city.getId());
        } catch (SQLException e) {
            System.err.println("PrayerScheduleService : " + e.getMessage());
            if (previous != null) {
                return new Settings(previous.fajrAngle(), previous.ishaAngle(), previous.ummAlQura(),
                        adjustment, System.currentTimeMillis());
            }
        }
        return new Settings(fajr, isha, umm, adjustment, System.currentTimeMillis());
    }

    public static Adjustment findAdjustment(int cityId) throws SQLException {
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM prayer_adjustment WHERE city_id = ?")) {
            ps.setInt(1, cityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Adjustment.NONE;
                return new Adjustment(rs.getInt("fajr"), rs.getInt("sunrise"), rs.getInt("dhuhr"),
                        rs.getInt("asr"), rs.getInt("maghrib"), rs.getInt("isha"));
            }
        }
    }

    /** Enregistre la méthode et les corrections de la ville dans une seule transaction. */
    public static void save(int cityId, int methodId, Adjustment a) throws SQLException {
        try (Connection c = DatabaseManager.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement city = c.prepareStatement("UPDATE city SET method_id = ? WHERE id = ?");
                 PreparedStatement adj = c.prepareStatement("""
                         INSERT INTO prayer_adjustment (city_id, fajr, sunrise, dhuhr, asr, maghrib, isha)
                         VALUES (?, ?, ?, ?, ?, ?, ?)
                         ON CONFLICT (city_id) DO UPDATE SET fajr = EXCLUDED.fajr, sunrise = EXCLUDED.sunrise,
                           dhuhr = EXCLUDED.dhuhr, asr = EXCLUDED.asr, maghrib = EXCLUDED.maghrib,
                           isha = EXCLUDED.isha
                         """)) {
                if (methodId > 0) city.setInt(1, methodId);
                else city.setNull(1, Types.INTEGER); // automatique : méthode du pays
                city.setInt(2, cityId);
                city.executeUpdate();
                int[] values = {cityId, a.fajr(), a.sunrise(), a.dhuhr(), a.asr(), a.maghrib(), a.isha()};
                for (int i = 0; i < values.length; i++) adj.setInt(i + 1, values[i]);
                adj.executeUpdate();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
        CACHE.clear();
        PrayerApiService.invalidateCity(cityId);
    }
}

package ma.tawkit.service;

import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;
import ma.tawkit.service.AladhanClient.DayTimes;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator.PrayerTimes;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Horaires de prière venant de l'API Aladhan, par ville (coordonnées et méthode du pays).
 * Les mois reçus sont gardés en mémoire et dans la table prayer_time_cache. Les écrans appellent
 * lookup() sans jamais attendre le réseau : si le mois manque, la récupération se fait en arrière-plan.
 */
public final class PrayerApiService {

    private record Key(int cityId, YearMonth month) { }

    private record MonthData(int methodId, Map<LocalDate, PrayerTimes> days, long loadedAt) { }

    private record Cached(String value, long at) { }

    /** Un mois déjà reçu est redemandé au bout d'une semaine. */
    private static final long STALE_MS = 7L * 24 * 3600 * 1000;
    /** Après un échec, on n'insiste pas avant ce délai. */
    private static final long RETRY_MS = 5L * 60 * 1000;
    private static final long LOOKUP_CACHE_MS = 60_000;

    private static final Map<Key, MonthData> MEMORY = new ConcurrentHashMap<>();
    private static final Map<Key, Long> LAST_ATTEMPT = new ConcurrentHashMap<>();
    private static final Set<Key> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final Map<Integer, Cached> ISO_BY_COUNTRY = new ConcurrentHashMap<>();
    private static final Map<Integer, Cached> CODE_BY_METHOD = new ConcurrentHashMap<>();
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tawkit-prayer-api");
        t.setDaemon(true);
        return t;
    });

    private static volatile long lastSuccessAt;
    private static volatile String lastError;
    private static volatile boolean databaseWarned;

    private PrayerApiService() { }

    // ---------------------------------------------------------------- lecture

    /** Horaires de l'API pour ce jour, ou null s'ils ne sont pas encore disponibles (récupération lancée). */
    public static PrayerTimes lookup(City city, LocalDate date) {
        if (city == null || date == null) return null;
        YearMonth month = YearMonth.from(date);
        int method = methodFor(city);
        MonthData data = month(city, month, method);
        PrayerTimes times = data.days().get(date);
        if (times == null || System.currentTimeMillis() - data.loadedAt() > STALE_MS) {
            requestSync(city, month, method);
        }
        if (date.getDayOfMonth() >= 25) { // prépare le mois suivant
            YearMonth next = month.plusMonths(1);
            if (month(city, next, method).days().isEmpty()) requestSync(city, next, method);
        }
        return times;
    }

    /** Identifiant de méthode Aladhan : choix explicite de la ville, sinon méthode du pays. */
    public static int methodFor(City city) {
        String iso = cached(ISO_BY_COUNTRY, city.getCountryId(), () -> {
            Country c = new CountryDao().findById(city.getCountryId());
            return c == null ? null : c.getIsoCode();
        });
        String code = city.getMethodId() > 0
                ? cached(CODE_BY_METHOD, city.getMethodId(), () -> {
                    CalculationMethod m = new CalculationMethodDao().findById(city.getMethodId());
                    return m == null ? null : m.getAdhanCode();
                })
                : null;
        return AladhanMethods.resolve(iso, code);
    }

    private interface Loader {
        String load() throws SQLException;
    }

    private static String cached(Map<Integer, Cached> cache, int id, Loader loader) {
        Cached c = cache.get(id);
        if (c != null && System.currentTimeMillis() - c.at() < LOOKUP_CACHE_MS) return c.value();
        String value = null;
        try {
            value = loader.load();
        } catch (SQLException e) {
            System.err.println("PrayerApiService : " + e.getMessage());
        }
        cache.put(id, new Cached(value, System.currentTimeMillis()));
        return value;
    }

    private static MonthData month(City city, YearMonth month, int method) {
        Key key = new Key(city.getId(), month);
        MonthData data = MEMORY.get(key);
        if (data != null && data.methodId() == method) return data;
        data = loadFromDatabase(city.getId(), month, method);
        MEMORY.put(key, data);
        return data;
    }

    // ------------------------------------------------------------ synchronisation

    /** Récupère un mois auprès de l'API (bloquant : à appeler hors du thread d'affichage). */
    public static int syncMonth(City city, YearMonth month) throws IOException {
        int method = methodFor(city);
        List<DayTimes> days;
        try {
            days = AladhanClient.fetchMonth(city.getLatitude(), city.getLongitude(), method,
                    city.getTimezone(), month);
        } catch (IOException e) {
            lastError = e.getMessage();
            throw e;
        }
        if (days.isEmpty()) {
            lastError = "L'API n'a renvoyé aucun horaire.";
            throw new IOException(lastError);
        }
        Map<LocalDate, PrayerTimes> map = new HashMap<>();
        for (DayTimes d : days) map.put(d.date(), d.times());
        long now = System.currentTimeMillis();
        MEMORY.put(new Key(city.getId(), month), new MonthData(method, map, now));
        lastSuccessAt = now;
        lastError = null;
        try {
            saveToDatabase(city.getId(), method, days);
        } catch (SQLException e) {
            warnDatabase(e);
        }
        return days.size();
    }

    private static void requestSync(City city, YearMonth month, int method) {
        Key key = new Key(city.getId(), month);
        long now = System.currentTimeMillis();
        Long last = LAST_ATTEMPT.get(key);
        if (last != null && now - last < RETRY_MS) return;
        if (!IN_FLIGHT.add(key)) return;
        LAST_ATTEMPT.put(key, now);
        POOL.execute(() -> {
            try {
                syncMonth(city, month);
            } catch (IOException e) {
                System.err.println("Horaires API (" + city.getNameFr() + ") : " + e.getMessage());
            } finally {
                IN_FLIGHT.remove(key);
                fireChanged();
            }
        });
    }

    /** À appeler quand l'admin change la méthode ou les coordonnées d'une ville. */
    public static void invalidateCity(int cityId) {
        MEMORY.keySet().removeIf(k -> k.cityId() == cityId);
        LAST_ATTEMPT.keySet().removeIf(k -> k.cityId() == cityId);
        CODE_BY_METHOD.clear();
        ISO_BY_COUNTRY.clear();
    }

    public static long lastSuccessAt() {
        return lastSuccessAt;
    }

    public static String lastError() {
        return lastError;
    }

    /** Prévenu (sur un thread secondaire) à chaque fin de récupération. */
    public static void addListener(Runnable r) {
        LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static void fireChanged() {
        for (Runnable r : LISTENERS) {
            try {
                r.run();
            } catch (RuntimeException e) {
                System.err.println("PrayerApiService : " + e.getMessage());
            }
        }
    }

    // ---------------------------------------------------------------- base de données

    private static MonthData loadFromDatabase(int cityId, YearMonth month, int method) {
        Map<LocalDate, PrayerTimes> days = new HashMap<>();
        long oldest = System.currentTimeMillis();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT day, fajr, sunrise, dhuhr, asr, maghrib, isha, fetched_at
                     FROM prayer_time_cache
                     WHERE city_id = ? AND method_id = ? AND day BETWEEN ? AND ?
                     """)) {
            ps.setInt(1, cityId);
            ps.setInt(2, method);
            ps.setDate(3, java.sql.Date.valueOf(month.atDay(1)));
            ps.setDate(4, java.sql.Date.valueOf(month.atEndOfMonth()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    days.put(rs.getDate("day").toLocalDate(), new PrayerTimes(
                            rs.getTime("fajr").toLocalTime(), rs.getTime("sunrise").toLocalTime(),
                            rs.getTime("dhuhr").toLocalTime(), rs.getTime("asr").toLocalTime(),
                            rs.getTime("maghrib").toLocalTime(), rs.getTime("isha").toLocalTime()));
                    oldest = Math.min(oldest, rs.getTimestamp("fetched_at").getTime());
                }
            }
        } catch (SQLException e) {
            warnDatabase(e);
            days.clear();
        }
        return new MonthData(method, days, oldest);
    }

    private static void saveToDatabase(int cityId, int method, List<DayTimes> days) throws SQLException {
        try (Connection c = DatabaseManager.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO prayer_time_cache (city_id, day, method_id, fajr, sunrise, dhuhr, asr, maghrib, isha, fetched_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, now())
                    ON CONFLICT (city_id, day) DO UPDATE SET method_id = EXCLUDED.method_id,
                      fajr = EXCLUDED.fajr, sunrise = EXCLUDED.sunrise, dhuhr = EXCLUDED.dhuhr,
                      asr = EXCLUDED.asr, maghrib = EXCLUDED.maghrib, isha = EXCLUDED.isha,
                      fetched_at = now()
                    """)) {
                for (DayTimes d : days) {
                    PrayerTimes t = d.times();
                    ps.setInt(1, cityId);
                    ps.setDate(2, java.sql.Date.valueOf(d.date()));
                    ps.setInt(3, method);
                    ps.setTime(4, Time.valueOf(t.fajr()));
                    ps.setTime(5, Time.valueOf(t.sunrise()));
                    ps.setTime(6, Time.valueOf(t.dhuhr()));
                    ps.setTime(7, Time.valueOf(t.asr()));
                    ps.setTime(8, Time.valueOf(t.maghrib()));
                    ps.setTime(9, Time.valueOf(t.isha()));
                    ps.addBatch();
                }
                ps.executeBatch();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private static void warnDatabase(SQLException e) {
        if (!databaseWarned) {
            databaseWarned = true;
            System.err.println("Cache des horaires indisponible (sql/admin_features.sql exécuté ?) : "
                    + e.getMessage() + " — les horaires restent gardés en mémoire.");
        }
    }
}

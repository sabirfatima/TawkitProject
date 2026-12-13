package ma.tawkit.service;

import ma.tawkit.ui.user.prayer.PrayerTimeCalculator.PrayerTimes;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client de l'API publique Aladhan (https://aladhan.com/prayer-times-api) :
 * horaires de prière d'un mois pour des coordonnées, et date hégirienne d'un jour ou d'un mois.
 * L'adresse de base peut être remplacée avec -Dtawkit.aladhan.url=... (tests).
 */
public final class AladhanClient {

    public record DayTimes(LocalDate date, PrayerTimes times) { }

    public record HijriDay(LocalDate gregorian, int day, int month, int year, String monthEn, String monthAr) {
        public String label() {
            return day + " " + monthEn + " " + year;
        }
    }

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private AladhanClient() { }

    private static String base() {
        return System.getProperty("tawkit.aladhan.url", "https://api.aladhan.com/v1");
    }

    /** Horaires de tous les jours du mois, à l'heure locale du fuseau donné. */
    public static List<DayTimes> fetchMonth(double latitude, double longitude, int method,
                                            String timezone, YearMonth month) throws IOException {
        StringBuilder url = new StringBuilder(base())
                .append("/calendar/").append(month.getYear()).append('/').append(month.getMonthValue())
                .append("?latitude=").append(String.format(Locale.ROOT, "%.6f", latitude))
                .append("&longitude=").append(String.format(Locale.ROOT, "%.6f", longitude))
                .append("&method=").append(method);
        if (timezone != null && !timezone.isBlank()) {
            url.append("&timezonestring=").append(URLEncoder.encode(timezone, StandardCharsets.UTF_8));
        }
        List<Object> data = list(get(url.toString()).get("data"), "data");
        List<DayTimes> days = new ArrayList<>();
        for (Object o : data) {
            Map<String, Object> day = map(o, "jour");
            Map<String, Object> timings = map(day.get("timings"), "timings");
            Map<String, Object> gregorian = map(map(day.get("date"), "date").get("gregorian"), "gregorian");
            LocalDate date = parseDate(str(gregorian.get("date")));
            days.add(new DayTimes(date, new PrayerTimes(
                    time(timings, "Fajr"), time(timings, "Sunrise"), time(timings, "Dhuhr"),
                    time(timings, "Asr"), time(timings, "Maghrib"), time(timings, "Isha"))));
        }
        return days;
    }

    /** Date hégirienne d'un jour grégorien. */
    public static HijriDay fetchHijriDay(LocalDate date) throws IOException {
        Map<String, Object> data = map(get(base() + "/gToH/" + DMY.format(date)).get("data"), "data");
        return hijri(data);
    }

    /** Dates hégiriennes de chaque jour d'un mois grégorien. */
    public static List<HijriDay> fetchHijriMonth(YearMonth month) throws IOException {
        List<Object> data = list(get(base() + "/gToHCalendar/" + month.getMonthValue() + "/" + month.getYear())
                .get("data"), "data");
        List<HijriDay> days = new ArrayList<>();
        for (Object o : data) days.add(hijri(map(o, "jour")));
        return days;
    }

    private static HijriDay hijri(Map<String, Object> entry) throws IOException {
        Map<String, Object> h = map(entry.get("hijri"), "hijri");
        Map<String, Object> g = map(entry.get("gregorian"), "gregorian");
        Map<String, Object> month = map(h.get("month"), "mois hégirien");
        return new HijriDay(parseDate(str(g.get("date"))), intOf(h.get("day")), intOf(month.get("number")),
                intOf(h.get("year")), str(month.get("en")), str(month.get("ar")));
    }

    private static Map<String, Object> get(String url) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header("User-Agent", "TawkitDesktop/1.0")
                .GET()
                .build();
        HttpResponse<String> response;
        try {
            response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Requête interrompue.", e);
        } catch (IOException e) {
            String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            throw new IOException("API Aladhan injoignable : vérifiez la connexion Internet (" + reason + ")", e);
        }
        if (response.statusCode() == 429) {
            throw new IOException("Trop de requêtes (429) : limite de l'API atteinte, réessayez plus tard.");
        }
        if (response.statusCode() != 200) {
            throw new IOException("API Aladhan : réponse HTTP " + response.statusCode());
        }
        Map<String, Object> root;
        try {
            root = map(MiniJson.parse(response.body()), "réponse");
        } catch (IllegalArgumentException e) {
            throw new IOException("Réponse de l'API illisible : " + e.getMessage(), e);
        }
        Object code = root.get("code");
        if (code != null && intOf(code) != 200) {
            throw new IOException("API Aladhan : " + str(root.get("status")) + " " + str(root.get("data")));
        }
        return root;
    }

    private static LocalTime time(Map<String, Object> timings, String key) throws IOException {
        String v = str(timings.get(key));
        if (v == null || v.length() < 5) throw new IOException("Horaire « " + key + " » absent de la réponse.");
        try {
            return LocalTime.parse(v.substring(0, 5)); // "05:21 (+01)" -> 05:21
        } catch (RuntimeException e) {
            throw new IOException("Horaire « " + key + " » illisible : " + v, e);
        }
    }

    private static LocalDate parseDate(String v) throws IOException {
        try {
            return LocalDate.parse(v, DMY);
        } catch (RuntimeException e) {
            throw new IOException("Date illisible dans la réponse : " + v, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o, String what) throws IOException {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IOException("Réponse inattendue de l'API (" + what + ").");
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o, String what) throws IOException {
        if (o instanceof List<?> l) return (List<Object>) l;
        throw new IOException("Réponse inattendue de l'API (" + what + ").");
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int intOf(Object o) throws IOException {
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            throw new IOException("Nombre attendu dans la réponse de l'API : " + o, e);
        }
    }
}

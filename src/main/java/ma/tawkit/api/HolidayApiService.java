
package ma.tawkit.api;
import ma.tawkit.model.Holiday;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HolidayApiService {

    public enum Source {
        ALL("Toutes les sources (Nager.Date + AlAdhan + Calendarific)"),
        NAGER("Nager.Date (Jours fériés officiels)"),
        ALADHAN("AlAdhan (Fêtes & dates islamiques)"),
        CALENDARIFIC("Calendarific (Événements nationaux / religieux / mondiaux)");

        private final String label;

        Source(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public List<Holiday> fetchHolidays(Source source, String countryCode, Integer countryId,
                                       int year, String calendarificApiKey) throws Exception {
        String code = (countryCode == null || countryCode.isBlank())
                ? "MA"
                : countryCode.trim().toUpperCase(Locale.ROOT);

        List<Holiday> results = new ArrayList<>();

        if (source == Source.ALL || source == Source.NAGER) {
            results.addAll(fetchFromNagerDate(year, code, countryId));
        }

        if (source == Source.ALL || source == Source.ALADHAN) {
            results.addAll(fetchFromAlAdhanIslamic(year, countryId));
        }

        if (source == Source.ALL || source == Source.CALENDARIFIC) {
            if (calendarificApiKey != null && !calendarificApiKey.isBlank()) {
                results.addAll(fetchFromCalendarific(calendarificApiKey.trim(), code, year, countryId));
            } else if (source == Source.CALENDARIFIC) {
                throw new IllegalArgumentException("Veuillez renseigner une clé API Calendarific.");
            }
        }

        return deduplicate(results);
    }

    // -------------------------------------------------------------------------
    // 1. NAGER.DATE (Jours fériés officiels)
    // -------------------------------------------------------------------------
    private List<Holiday> fetchFromNagerDate(int year, String countryCode, Integer countryId) throws Exception {
        String url = String.format("https://date.nager.at/api/v3/PublicHolidays/%d/%s", year, countryCode);
        String body = get(url);

        List<Holiday> list = new ArrayList<>();
        for (String obj : splitJsonObjects(body)) {
            String dateStr = extractString(obj, "date");
            String nameEn = extractString(obj, "name");
            String localName = extractString(obj, "localName");

            if (dateStr == null || (nameEn == null && localName == null)) {
                continue;
            }

            LocalDate date = LocalDate.parse(dateStr);
            Holiday h = new Holiday();
            h.setType("NATIONAL");
            h.setCountryId(countryId);
            h.setNameEn(firstNonEmpty(nameEn, localName));
            h.setNameFr(firstNonEmpty(localName, nameEn));
            h.setNameAr("");
            h.setGregDay(date.getDayOfMonth());
            h.setGregMonth(date.getMonthValue());
            list.add(h);
        }
        return list;
    }

    // -------------------------------------------------------------------------
    // 2. ALADHAN (Fêtes et dates du calendrier islamique sur l'année grégorienne)
    // -------------------------------------------------------------------------
    private List<Holiday> fetchFromAlAdhanIslamic(int gregYear, Integer countryId) throws Exception {
        List<Holiday> list = new ArrayList<>();

        for (int gMonth = 1; gMonth <= 12; gMonth++) {
            String url = String.format("https://api.aladhan.com/v1/gToHCalendar/%d/%d", gMonth, gregYear);
            String body = get(url);

            for (String dayObj : splitJsonObjects(body)) {
                List<String> holidaysArr = extractStringArray(dayObj, "holidays");
                if (holidaysArr.isEmpty()) {
                    continue;
                }

                String gDateStr = extractNestedString(dayObj, "gregorian", "date");
                String hDayStr = extractNestedString(dayObj, "hijri", "day");
                String hMonthNumStr = extractNestedString(dayObj, "hijri", "month", "number");

                Integer gDay = null;
                Integer gMonthVal = gMonth;
                if (gDateStr != null && gDateStr.matches("\\d{2}-\\d{2}-\\d{4}")) {
                    String[] parts = gDateStr.split("-");
                    gDay = parseIntSafe(parts[0]);
                    gMonthVal = parseIntSafe(parts[1]);
                }

                Integer hDay = parseIntSafe(hDayStr);
                Integer hMonth = parseIntSafe(hMonthNumStr);

                for (String holidayName : holidaysArr) {
                    if (holidayName == null || holidayName.isBlank()) {
                        continue;
                    }
                    Holiday h = new Holiday();
                    h.setType("ISLAMIC");
                    h.setCountryId(countryId);
                    h.setNameEn(holidayName.trim());
                    h.setNameFr(translateIslamicHolidayFr(holidayName.trim()));
                    h.setNameAr(translateIslamicHolidayAr(holidayName.trim()));
                    h.setHijriDay(hDay);
                    h.setHijriMonth(hMonth);
                    h.setGregDay(gDay);
                    h.setGregMonth(gMonthVal);
                    list.add(h);
                }
            }
        }
        return list;
    }

    // -------------------------------------------------------------------------
    // 3. CALENDARIFIC (Événements internationaux, religieux et nationaux)
    // -------------------------------------------------------------------------
    private List<Holiday> fetchFromCalendarific(String apiKey, String countryCode, int year, Integer countryId) throws Exception {
        String encodedKey = URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
        String url = String.format(
                "https://calendarific.com/api/v2/holidays?api_key=%s&country=%s&year=%d",
                encodedKey, countryCode, year
        );
        String body = get(url);

        List<Holiday> list = new ArrayList<>();
        for (String item : splitJsonObjects(body)) {
            String name = extractString(item, "name");
            String isoDate = extractNestedString(item, "date", "iso");
            if (name == null || isoDate == null || isoDate.length() < 10) {
                continue;
            }

            LocalDate date = LocalDate.parse(isoDate.substring(0, 10));
            String lowerItem = item.toLowerCase(Locale.ROOT);

            Holiday h = new Holiday();
            h.setType(lowerItem.contains("muslim") || lowerItem.contains("islamic") ? "ISLAMIC" : "NATIONAL");
            h.setCountryId(countryId);
            h.setNameEn(name);
            h.setNameFr(name);
            h.setNameAr("");
            h.setGregDay(date.getDayOfMonth());
            h.setGregMonth(date.getMonthValue());
            list.add(h);
        }
        return list;
    }

    // -------------------------------------------------------------------------
    // Requête HTTP GET
    // -------------------------------------------------------------------------
    private String get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header("User-Agent", "TawkitApp/1.0")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new RuntimeException("Erreur HTTP " + response.statusCode() + " sur " + url);
        }
        return response.body();
    }

    // -------------------------------------------------------------------------
    // Déduplication simple (type + nom EN/FR + jour/mois)
    // -------------------------------------------------------------------------
    private List<Holiday> deduplicate(List<Holiday> raw) {
        Map<String, Holiday> unique = new LinkedHashMap<>();
        for (Holiday h : raw) {
            String key = safe(h.getType()) + "|"
                    + safe(h.getNameEn()).toLowerCase(Locale.ROOT) + "|"
                    + safe(h.getNameFr()).toLowerCase(Locale.ROOT) + "|"
                    + h.getGregDay() + "/" + h.getGregMonth() + "|"
                    + h.getHijriDay() + "/" + h.getHijriMonth();
            unique.putIfAbsent(key, h);
        }
        return new ArrayList<>(unique.values());
    }

    // -------------------------------------------------------------------------
    // Helpers légers de parsing JSON (sans dépendance externe)
    // -------------------------------------------------------------------------
    private static List<String> splitJsonObjects(String json) {
        List<String> objects = new ArrayList<>();
        if (json == null) return objects;

        int depth = 0;
        int start = -1;
        boolean inString = false;
        boolean escaped = false;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) start = i;
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0 && start >= 0) {
                        objects.add(json.substring(start, i + 1));
                        start = -1;
                    }
                }
            }
        }
        return objects;
    }

    private static String extractString(String jsonObj, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(jsonObj);
        return m.find() ? unescapeJson(m.group(1)) : null;
    }

    private static String extractNestedString(String jsonObj, String... keys) {
        String current = jsonObj;
        for (int i = 0; i < keys.length - 1; i++) {
            int idx = current.indexOf("\"" + keys[i] + "\"");
            if (idx < 0) return null;
            int brace = current.indexOf('{', idx);
            if (brace < 0) return null;
            current = current.substring(brace);
        }
        return extractString(current, keys[keys.length - 1]);
    }

    private static List<String> extractStringArray(String jsonObj, String key) {
        List<String> out = new ArrayList<>();
        Pattern arrPattern = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL);
        Matcher arrMatcher = arrPattern.matcher(jsonObj);
        if (!arrMatcher.find()) return out;

        String inside = arrMatcher.group(1);
        Pattern itemPattern = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher itemMatcher = itemPattern.matcher(inside);
        while (itemMatcher.find()) {
            out.add(unescapeJson(itemMatcher.group(1)));
        }
        return out;
    }

    private static String unescapeJson(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                switch (next) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (i + 4 < s.length()) {
                            String hex = s.substring(i + 1, i + 5);
                            sb.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(next);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String translateIslamicHolidayFr(String en) {
        String l = en.toLowerCase(Locale.ROOT);
        if (l.contains("fitr")) return "Aïd al-Fitr";
        if (l.contains("adha")) return "Aïd al-Adha";
        if (l.contains("ashura")) return "Achoura";
        if (l.contains("mawlid") || l.contains("milad")) return "Mawlid Nabawi";
        if (l.contains("islamic new year") || l.contains("hijri")) return "Nouvel An hégirien";
        if (l.contains("isra") || l.contains("mi'raj")) return "Al-Isra wal-Mi'raj";
        return en;
    }

    private static String translateIslamicHolidayAr(String en) {
        String l = en.toLowerCase(Locale.ROOT);
        if (l.contains("fitr")) return "عيد الفطر";
        if (l.contains("adha")) return "عيد الأضحى";
        if (l.contains("ashura")) return "عاشوراء";
        if (l.contains("mawlid") || l.contains("milad")) return "المولد النبوي الشريف";
        if (l.contains("islamic new year") || l.contains("hijri")) return "رأس السنة الهجرية";
        if (l.contains("isra") || l.contains("mi'raj")) return "الإسراء والمعراج";
        return "";
    }

    private static Integer parseIntSafe(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String firstNonEmpty(String a, String b) {
        return (a != null && !a.isBlank()) ? a.trim() : (b != null ? b.trim() : "");
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
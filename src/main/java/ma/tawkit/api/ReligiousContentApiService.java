package ma.tawkit.api;

import ma.tawkit.service.MiniJson;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReligiousContentApiService {

    public static class SurahItem {
        public int number;
        public String nameAr;
        public String nameFr;
        public String nameEn;
        public int ayahCount;
        public String revelationType;
    }

    public static class HadithItem {
        public String collection;
        public int bookNumber;
        public int number;
        public String textAr;
        public String textFr;
        public String textEn;
        public String source;
    }

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // -------------------------------------------------------------------------
    // 1. ALQURAN CLOUD : Récupérer les 114 sourates
    // -------------------------------------------------------------------------
    public List<SurahItem> fetchSurahs() throws Exception {
        String body = get("https://api.alquran.cloud/v1/surah", null);
        List<SurahItem> list = new ArrayList<>();

        int dataIdx = body.indexOf("\"data\"");
        String arrayPart = (dataIdx >= 0) ? body.substring(dataIdx) : body;

        for (String obj : splitJsonObjects(arrayPart)) {
            Integer number = parseIntSafe(extractRawNumber(obj, "number"));
            String nameAr = extractString(obj, "name");
            String englishName = extractString(obj, "englishName");
            String englishTranslation = extractString(obj, "englishNameTranslation");
            Integer ayahs = parseIntSafe(extractRawNumber(obj, "numberOfAyahs"));
            String revelation = extractString(obj, "revelationType");

            if (number == null || number < 1 || number > 114 || ayahs == null) {
                continue;
            }

            SurahItem item = new SurahItem();
            item.number = number;
            item.nameAr = safe(nameAr);
            item.nameEn = firstNonEmpty(englishName, englishTranslation);
            item.nameFr = localizeSurahFr(number, englishName, englishTranslation);
            item.ayahCount = ayahs;
            item.revelationType = normalizeRevelation(revelation);
            list.add(item);
        }

        return list;
    }

    /** Texte de tout le Coran pour une édition AlQuran Cloud : numéro de sourate → versets dans l'ordre. */
    public Map<Integer, List<String>> fetchVerses(String edition) throws Exception {
        return parseVerses(get("https://api.alquran.cloud/v1/quran/" + edition, null));
    }

    /** Lit {"data":{"surahs":[{"number":1,"ayahs":[{"numberInSurah":1,"text":"..."}]}]}}. */
    public static Map<Integer, List<String>> parseVerses(String body) {
        Map<Integer, List<String>> verses = new LinkedHashMap<>();
        Map<?, ?> data = (Map<?, ?>) ((Map<?, ?>) MiniJson.parse(body)).get("data");
        for (Object s : (List<?>) data.get("surahs")) {
            Map<?, ?> surah = (Map<?, ?>) s;
            List<String> texts = new ArrayList<>();
            for (Object a : (List<?>) surah.get("ayahs")) {
                texts.add(String.valueOf(((Map<?, ?>) a).get("text")).replace("\uFEFF", "").strip());
            }
            verses.put(((Double) surah.get("number")).intValue(), texts);
        }
        return verses;
    }

    // -------------------------------------------------------------------------
    // 2. SUNNAH.COM API v1 : Récupérer les hadiths d'un recueil & chapitre
    // -------------------------------------------------------------------------
    public List<HadithItem> fetchHadithsFromSunnah(String apiKey, String collection,
                                                   int bookNumber, int limit) throws Exception {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Clé API Sunnah.com requise (header x-api-key).");
        }

        String col = (collection == null || collection.isBlank())
                ? "bukhari"
                : collection.trim().toLowerCase(Locale.ROOT);
        int safeLimit = Math.max(1, Math.min(limit, 50));

        String url = String.format(
                "https://api.sunnah.com/v1/collections/%s/books/%d/hadiths?page=1&limit=%d",
                URLEncoder.encode(col, StandardCharsets.UTF_8),
                bookNumber,
                safeLimit
        );

        String body = get(url, apiKey.trim());
        List<HadithItem> list = new ArrayList<>();

        for (String obj : splitJsonObjects(body)) {
            String hadithNumberStr = extractString(obj, "hadithNumber");
            if (hadithNumberStr == null) {
                hadithNumberStr = extractRawNumber(obj, "hadithNumber");
            }
            Integer num = parseIntSafe(extractDigits(hadithNumberStr));
            if (num == null) {
                continue;
            }

            String textAr = "";
            String textEn = "";
            for (String bodyObj : splitJsonObjects(obj)) {
                String lang = extractString(bodyObj, "lang");
                String text = extractString(bodyObj, "text");
                if (text == null || text.isBlank()) {
                    text = extractString(bodyObj, "body");
                }
                if (text != null && !text.isBlank()) {
                    String clean = stripHtml(text).trim();
                    if ("ar".equalsIgnoreCase(lang) && textAr.isEmpty()) {
                        textAr = clean;
                    } else if ("en".equalsIgnoreCase(lang) && textEn.isEmpty()) {
                        textEn = clean;
                    }
                }
            }

            if (textAr.isEmpty() && textEn.isEmpty()) {
                continue;
            }

            HadithItem item = new HadithItem();
            item.collection = col;
            item.bookNumber = bookNumber;
            item.number = num;
            item.textAr = textAr;
            item.textEn = textEn;
            item.textFr = "";
            item.source = "Sunnah.com - " + capitalize(col) + " (Livre " + bookNumber + ")";
            list.add(item);
        }

        return list;
    }

    private String get(String url, String sunnahApiKey) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Accept", "application/json")
                .header("User-Agent", "TawkitApp/1.0")
                .GET();

        if (sunnahApiKey != null && !sunnahApiKey.isBlank()) {
            builder.header("x-api-key", sunnahApiKey);
        }

        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new RuntimeException("Erreur HTTP " + response.statusCode() + " sur " + url);
        }
        return response.body();
    }

    private static String normalizeRevelation(String rev) {
        if (rev == null) return "MECCAN";
        String l = rev.trim().toLowerCase(Locale.ROOT);
        if (l.contains("medin")) return "MÉDINÉ";
        return "MECCAN";
    }

    private static String localizeSurahFr(int number, String enName, String enTrans) {
        return switch (number) {
            case 1 -> "Al-Fatiha (L'Ouverture)";
            case 2 -> "Al-Baqara (La Vache)";
            case 3 -> "Al-Imran (La Famille d'Imran)";
            case 4 -> "An-Nisa (Les Femmes)";
            case 5 -> "Al-Ma'ida (La Table servie)";
            case 18 -> "Al-Kahf (La Caverne)";
            case 36 -> "Ya-Sin";
            case 55 -> "Ar-Rahman (Le Tout Miséricordieux)";
            case 67 -> "Al-Mulk (La Royauté)";
            case 112 -> "Al-Ikhlas (Le Monothéisme pur)";
            case 113 -> "Al-Falaq (L'Aube naissante)";
            case 114 -> "An-Nas (Les Hommes)";
            default -> firstNonEmpty(enName, enTrans);
        };
    }

    private static String stripHtml(String s) {
        return s.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ");
    }

    private static String extractDigits(String s) {
        if (s == null) return null;
        Matcher m = Pattern.compile("\\d+").matcher(s);
        return m.find() ? m.group() : null;
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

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

    private static String extractRawNumber(String jsonObj, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+)");
        Matcher m = p.matcher(jsonObj);
        return m.find() ? m.group(1) : null;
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
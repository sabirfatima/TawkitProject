package ma.tawkit.ui.user.hadith;
// PEN-V3

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Explains a highlighted word or name in the language of the application (fr, en or ar).
 * 1. Wikipedia: who or what it is. Several answers are listed when a name is ambiguous.
 * 2. Wiktionary: dictionary definition of an ordinary word (fr or en).
 * Nothing is machine-translated.
 */
public final class DefinitionService {

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private static final Map<String, Result> RESULTS = new ConcurrentHashMap<>();
    private static final Pattern ARABIC_MARKS =
            Pattern.compile("[\\u0610-\\u061A\\u0640\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]");
    private static final String[] AR_PREFIXES = {"وال", "فال", "بال", "كال", "لل", "ال", "و", "ف", "ب", "ل"};
    private static final Pattern TEMPLATE = Pattern.compile("\\{\\{([^{}]*)\\}\\}");
    private static final int MAX_DEFINITIONS = 4;

    private DefinitionService() { }

    /** What to show in the box. */
    record Result(String html, String source) { }

    private static final int MAX_WORDS = 6;
    private static final int MAX_PEOPLE = 3;
    private static final String[] HONORIFICS = {
            "صلى الله عليه وسلم", "رضي الله عنهما", "رضي الله عنها", "رضي الله عنه", "عليه السلام"};

    /** Downloads one address; null means "not found". Replaced during tests. */
    interface Fetcher {
        String get(String url) throws Exception;
    }

    static Fetcher http = DefinitionService::download;

    /** One Wikipedia article. other = title of the same article in the application language. */
    record Page(String title, String extract, String other, boolean ambiguous, int rank) { }

    /** lang = language of the selection (ar/fr/en); ui = application language (fr/en/ar). */
    static Result explain(String selection, String lang, String ui) throws Exception {
        String query = cleanQuery(selection, lang);
        if (query.isEmpty()) return null;
        int words = query.split(" ").length;
        if (words > MAX_WORDS) {
            return new Result(box(tr(ui,
                    "Sélection trop longue. Surlignez un mot ou un nom (6 mots au maximum).",
                    "Selection too long. Highlight one word or one name (6 words at most).",
                    "التحديد طويل. ظلل كلمة أو اسما (6 كلمات على الأكثر)."), ui), "Tawkit");
        }

        String key = ui + "|" + lang + "|" + query;
        Result cached = RESULTS.get(key);
        if (cached != null) return cached;

        Result result = null;
        // 1. an article with exactly this title
        List<Page> exact = pages(lang, ui, "&titles=" + encode(query));
        boolean ambiguous = exact.stream().anyMatch(Page::ambiguous);
        exact.removeIf(Page::ambiguous);
        if (!exact.isEmpty()) result = wikipedia(exact.subList(0, 1), lang, ui);

        // 2. one ordinary word: the dictionary
        if (result == null && words == 1 && !ambiguous) result = dictionary(selection, lang, ui);

        // 3. articles whose title contains every selected word (names)
        if (result == null) {
            List<Page> found = pages(lang, ui,
                    "&generator=search&gsrnamespace=0&gsrlimit=8&gsrsearch=" + encode(query));
            found.removeIf(p -> p.ambiguous() || !matches(p.title(), query));
            if (!found.isEmpty()) {
                result = wikipedia(found.subList(0, Math.min(MAX_PEOPLE, found.size())), lang, ui);
            }
        }
        if (result == null && words == 1 && ambiguous) result = dictionary(selection, lang, ui);

        if (result != null) RESULTS.put(key, result);
        return result;
    }

    /** Removes vowels, punctuation and honorific formulas; puts Arabic names in their usual form. */
    static String cleanQuery(String selection, String lang) {
        String q = selection.strip();
        if (lang.equals("ar")) {
            q = ARABIC_MARKS.matcher(q).replaceAll("").replace('\u0671', '\u0627');
        }
        q = q.replaceAll("[^\\p{L}\\p{M}\\p{N}'’ -]", " ").replaceAll("\\s+", " ").strip();
        if (lang.equals("ar")) {
            String padded = " " + q + " ";
            for (String h : HONORIFICS) padded = padded.replace(" " + h + " ", " ");
            padded = padded.replace(" ابن ", " بن ").replace(" أبي ", " أبو ").replace(" أبا ", " أبو ");
            q = padded.replaceAll("\\s+", " ").strip();
            if (q.startsWith("بن ")) q = "ا" + q;          // a name starting with "Ibn"
        } else {
            q = q.replaceAll("^\\p{L}{1,2}['’]", "");           // l'islam -> islam
        }
        return q;
    }

    private static List<String> tokens(String s) {
        String plain = Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("[\\p{M}\u0640]", "")
                .replace('\u0671', '\u0627').replace('\u0649', '\u064A')
                .toLowerCase();
        List<String> list = new ArrayList<>();
        for (String t : plain.split("[^\\p{L}\\p{N}]+")) {
            if (t.isEmpty()) continue;
            if (t.equals("ابن")) t = "بن";
            if (t.startsWith("ال") && t.length() > 3 && !t.equals("الله")) t = t.substring(2);
            list.add(t);
        }
        return list;
    }

    /** True when the article title contains every word of the selection. */
    static boolean matches(String title, String query) {
        List<String> inTitle = tokens(title);
        List<String> wanted = tokens(query);
        return !wanted.isEmpty() && inTitle.containsAll(wanted);
    }

    private static List<Page> pages(String lang, String ui, String selector) throws Exception {
        String url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&format=json&formatversion=2"
                + "&redirects=1&prop=extracts%7Clanglinks%7Cpageprops&exintro=1&explaintext=1&exlimit=max"
                + "&ppprop=disambiguation&lllimit=max&lllang=" + ui + selector;
        return parsePages(http.get(url));
    }

    static List<Page> parsePages(String body) {
        List<Page> result = new ArrayList<>();
        if (body == null) return result;
        Map<?, ?> root = (Map<?, ?>) Json.parse(body);
        if (!(root.get("query") instanceof Map<?, ?> query)
                || !(query.get("pages") instanceof List<?> list)) {
            return result;
        }
        for (Object o : list) {
            Map<?, ?> p = (Map<?, ?>) o;
            if (p.containsKey("missing") || p.containsKey("invalid")) continue;
            String other = null;
            if (p.get("langlinks") instanceof List<?> links && !links.isEmpty()
                    && links.get(0) instanceof Map<?, ?> link) {
                other = String.valueOf(link.get("title"));
            }
            boolean ambiguous = p.get("pageprops") instanceof Map<?, ?> props
                    && props.containsKey("disambiguation");
            Object extract = p.get("extract");
            Object rank = p.get("index");
            result.add(new Page(String.valueOf(p.get("title")), extract == null ? "" : extract.toString(),
                    other, ambiguous, rank == null ? 0 : Integer.parseInt(rank.toString())));
        }
        result.sort(Comparator.comparingInt(Page::rank));       // search order
        return result;
    }

    /** Writes the articles in the application language, or says that only another language exists. */
    private static Result wikipedia(List<Page> pages, String lang, String ui) throws Exception {
        StringBuilder html = new StringBuilder();
        if (pages.size() > 1) {
            html.append(box("<i>" + tr(ui,
                    "Plusieurs réponses possibles : vérifiez de qui parle le hadith.",
                    "Several possible answers: check who the hadith is talking about.",
                    "عدة نتائج محتملة: تحقق من المقصود في الحديث.") + "</i>", ui));
        }
        int length = pages.size() > 1 ? 220 : 600;
        int shown = 0;
        for (Page page : pages) {
            String title = page.title();
            String text = page.extract();
            String language = lang;
            if (!lang.equals(ui) && page.other() != null) {
                List<Page> translated = parsePages(http.get("https://" + ui
                        + ".wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1"
                        + "&prop=extracts&exintro=1&explaintext=1&titles=" + encode(page.other())));
                if (!translated.isEmpty() && !translated.get(0).extract().isBlank()) {
                    title = translated.get(0).title();
                    text = translated.get(0).extract();
                    language = ui;
                }
            }
            if (text.isBlank()) continue;
            String note = language.equals(ui) ? "" : box("<i>" + tr(ui,
                    "Pas d'article en français : voici le texte original.",
                    "No English article: here is the original text.",
                    "لا توجد مقالة بالعربية: هذا هو النص الأصلي.") + "</i>", ui);
            html.append(note)
                .append(box("<b>" + escape(title) + "</b><br>" + escape(shorten(text, length)), language))
                .append("<br>");
            shown++;
        }
        return shown == 0 ? null : new Result(html.toString(), "Wikipedia (CC BY-SA)");
    }

    private static Result dictionary(String selection, String lang, String ui) throws Exception {
        if (ui.equals("ar")) return null;                       // no Arabic dictionary reader yet
        String definition = define(selection, lang, ui);
        return definition == null ? null : new Result(box(definition, ui), "Wiktionary (CC BY-SA)");
    }

    /** Cuts a long text at the end of a sentence or of a word. */
    static String shorten(String text, int max) {
        String t = text.replaceAll("\\s+", " ").strip();
        if (t.length() <= max) return t;
        String cut = t.substring(0, max);
        int sentence = cut.lastIndexOf(". ");
        if (sentence > max / 2) return cut.substring(0, sentence + 1);
        int space = cut.lastIndexOf(' ');
        return (space > 0 ? cut.substring(0, space) : cut) + "…";
    }

    private static String box(String content, String language) {
        return "<div" + (language.equals("ar") ? " dir='rtl' align='right'" : "") + ">" + content + "</div>";
    }

    private static String tr(String ui, String fr, String en, String ar) {
        return switch (ui) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Dictionary definition of one word. explainLang = fr (fr.wiktionary) or en (en.wiktionary). */
    static String define(String raw, String wordLang, String explainLang) throws Exception {
        for (String w : candidates(raw, wordLang)) {
            String result = explainLang.equals("fr") ? fetchFrench(w, wordLang) : fetchEnglish(w, wordLang);
            if (result != null) return result;
        }
        return null;
    }

    /** The spellings to try, from the most exact to the shortest. */
    static List<String> candidates(String raw, String wordLang) {
        String word = ARABIC_MARKS.matcher(raw).replaceAll("")
                .replace('\u0671', '\u0627')           // alef wasla -> alef
                .replaceAll("^.*['’]", "")             // l'homme -> homme
                .replaceAll("[^\\p{L}\\p{M}-]", "").trim();
        Set<String> list = new LinkedHashSet<>();
        if (word.isEmpty()) return new ArrayList<>();

        if (wordLang.equals("ar")) {
            list.add(word);
            for (String p : AR_PREFIXES) {
                if (word.startsWith(p) && word.length() > p.length() + 1) {
                    list.add(word.substring(p.length()));
                }
            }
        } else {
            list.add(word.toLowerCase());
            list.add(word);                            // proper nouns keep their capital
        }
        return new ArrayList<>(list);
    }

    private static String download(String url) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "TawkitSalat/1.0 (your-email@example.com)")
                .build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() == 404) return null;        // unknown word
        if (r.statusCode() != 200) throw new java.io.IOException("HTTP " + r.statusCode());
        return r.body();
    }

    private static String encode(String w) {
        return URLEncoder.encode(w, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String fetchFrench(String w, String wordLang) throws Exception {
        String body = http.get("https://fr.wiktionary.org/w/api.php?action=parse&prop=wikitext"
                + "&format=json&formatversion=2&page=" + encode(w));
        if (body == null) return null;
        Map<?, ?> root = (Map<?, ?>) Json.parse(body);
        if (!(root.get("parse") instanceof Map<?, ?> page)) return null;   // the page does not exist
        return parseFrench(String.valueOf(page.get("wikitext")), wordLang);
    }

    /** Reads the definition lines ("# ...") of one language section of a fr.wiktionary page. */
    static String parseFrench(String wikitext, String wordLang) {
        StringBuilder sb = new StringBuilder();
        boolean inLanguage = false;
        int n = 0;
        for (String line : wikitext.split("\\R")) {
            if (line.matches("^==\\s*\\{\\{langue\\|.*")) {
                inLanguage = line.matches("^==\\s*\\{\\{langue\\|" + Pattern.quote(wordLang) + "\\}\\}.*");
                continue;
            }
            if (!inLanguage || !line.startsWith("#")) continue;
            String rest = line.replaceFirst("^#+", "");
            if (rest.startsWith("*") || rest.startsWith(":")) continue;    // examples
            String def = clean(rest, wordLang);
            if (!def.matches(".*\\p{L}.*")) continue;
            sb.append("• ").append(def).append("<br>");
            if (++n >= MAX_DEFINITIONS) break;
        }
        return n == 0 ? null : sb.toString();
    }

    /** Removes the wiki markup from one definition. */
    private static String clean(String s, String wordLang) {
        s = s.replaceAll("<!--.*?-->", "")
             .replaceAll("<ref[^>]*/>", "")
             .replaceAll("<ref[^>]*>.*?</ref>", "")
             .replaceAll("<[^>]+>", "");
        Matcher m = TEMPLATE.matcher(s);
        while (m.find()) {
            s = s.substring(0, m.start()) + expand(m.group(1), wordLang) + s.substring(m.end());
            m = TEMPLATE.matcher(s);
        }
        s = s.replaceAll("\\[\\[(?:[^\\]|]*\\|)?([^\\]|]*)\\]\\]", "$1")
             .replace("'''", "").replace("''", "")
             .replaceAll("\\s+", " ").strip();
        return s.replace("&nbsp;", " ").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Keeps the useful part of a {{template}}: linked words, "plural of ...", subject labels. */
    private static String expand(String template, String wordLang) {
        List<String> parts = new ArrayList<>();
        for (String p : template.split("\\|")) {
            if (!p.contains("=")) parts.add(p.strip());
        }
        if (parts.isEmpty()) return "";
        String name = parts.get(0);
        if (parts.size() > 1) {
            if (name.equals("lien") || name.equals("l")) {
                return parts.get(1).equals(wordLang) && parts.size() > 2 ? parts.get(2) : parts.get(1);
            }
            if (name.equals("lexique")) return "(" + parts.get(1) + ")";
            if (name.endsWith(" de") || name.endsWith(" d’") || name.endsWith(" d'")) {
                return name + " " + parts.get(1);
            }
            if (parts.size() == 2 && parts.get(1).equals(wordLang)) return "(" + name + ")";
        }
        return "";
    }

    private static String fetchEnglish(String w, String wordLang) throws Exception {
        String body = http.get("https://en.wiktionary.org/api/rest_v1/page/definition/" + encode(w));
        if (body == null) return null;
        return parseEnglish(body, wordLang);
    }

    static String parseEnglish(String body, String wordLang) {
        Map<?, ?> root = (Map<?, ?>) Json.parse(body);
        if (!(root.get(wordLang) instanceof List<?> entries)) return null;

        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Object e : entries) {
            Map<?, ?> entry = (Map<?, ?>) e;
            StringBuilder part = new StringBuilder();
            if (entry.get("definitions") instanceof List<?> definitions) {
                for (Object d : definitions) {
                    Object raw = ((Map<?, ?>) d).get("definition");
                    if (raw == null) continue;
                    String def = raw.toString()
                            .replaceAll("(?s)<style[^>]*>.*?</style>", "")
                            .replaceAll("<[^>]+>", "").strip();
                    if (def.isEmpty()) continue;
                    part.append("• ").append(def).append("<br>");
                    if (++n >= MAX_DEFINITIONS) break;
                }
            }
            if (part.length() > 0) {
                Object speech = entry.get("partOfSpeech");
                sb.append("<i>").append(speech == null ? "" : speech).append("</i><br>").append(part);
            }
            if (n >= MAX_DEFINITIONS) break;
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** A very small JSON reader: objects become Map, arrays List, everything else String or null. */
    static final class Json {
        private final String s;
        private int i = 0;

        private Json(String s) {
            this.s = s;
        }

        static Object parse(String s) {
            return new Json(s).value();
        }

        private char next() {
            while (Character.isWhitespace(s.charAt(i))) i++;
            return s.charAt(i);
        }

        private void expect(char c) {
            if (next() != c) throw new IllegalArgumentException("JSON invalide");
            i++;
        }

        private Object value() {
            char c = next();
            if (c == '{') {
                i++;
                Map<String, Object> map = new LinkedHashMap<>();
                while (next() != '}') {
                    String key = string();
                    expect(':');
                    map.put(key, value());
                    if (next() != '}') expect(',');
                }
                i++;
                return map;
            }
            if (c == '[') {
                i++;
                List<Object> list = new ArrayList<>();
                while (next() != ']') {
                    list.add(value());
                    if (next() != ']') expect(',');
                }
                i++;
                return list;
            }
            if (c == '"') return string();
            int start = i;
            while (i < s.length() && ",}] \t\r\n".indexOf(s.charAt(i)) < 0) i++;
            String word = s.substring(start, i);
            if (word.isEmpty()) throw new IllegalArgumentException("JSON invalide");
            return word.equals("null") ? null : word;
        }

        private String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> sb.append(e);
                }
            }
        }
    }
}
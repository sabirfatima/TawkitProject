package ma.tawkit.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Petit lecteur JSON (objets, listes, textes, nombres, booléens) pour les réponses de l'API, sans bibliothèque externe. */
public final class MiniJson {

    private final String s;
    private int i;

    private MiniJson(String s) {
        this.s = s;
    }

    /** Objets : Map, listes : List, textes : String, nombres : Double, booléens : Boolean, null : null. */
    public static Object parse(String text) {
        MiniJson p = new MiniJson(text == null ? "" : text);
        Object v = p.value();
        p.skip();
        if (p.i != p.s.length()) throw p.error("texte inattendu après la fin du JSON");
        return v;
    }

    private Object value() {
        skip();
        if (i >= s.length()) throw error("fin inattendue");
        char c = s.charAt(i);
        return switch (c) {
            case '{' -> object();
            case '[' -> array();
            case '"' -> string();
            case 't' -> literal("true", Boolean.TRUE);
            case 'f' -> literal("false", Boolean.FALSE);
            case 'n' -> literal("null", null);
            default -> number();
        };
    }

    private Map<String, Object> object() {
        Map<String, Object> map = new LinkedHashMap<>();
        i++; // {
        skip();
        if (peek() == '}') {
            i++;
            return map;
        }
        while (true) {
            skip();
            if (peek() != '"') throw error("nom de champ attendu");
            String key = string();
            skip();
            expect(':');
            map.put(key, value());
            skip();
            char c = next();
            if (c == '}') return map;
            if (c != ',') throw error("',' ou '}' attendu");
        }
    }

    private List<Object> array() {
        List<Object> list = new ArrayList<>();
        i++; // [
        skip();
        if (peek() == ']') {
            i++;
            return list;
        }
        while (true) {
            list.add(value());
            skip();
            char c = next();
            if (c == ']') return list;
            if (c != ',') throw error("',' ou ']' attendu");
        }
    }

    private String string() {
        StringBuilder sb = new StringBuilder();
        i++; // guillemet ouvrant
        while (true) {
            if (i >= s.length()) throw error("texte non terminé");
            char c = s.charAt(i++);
            if (c == '"') return sb.toString();
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (i >= s.length()) throw error("échappement incomplet");
            char e = s.charAt(i++);
            switch (e) {
                case '"', '\\', '/' -> sb.append(e);
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    if (i + 4 > s.length()) throw error("séquence \\u incomplète");
                    try {
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    } catch (NumberFormatException ex) {
                        throw error("séquence \\u invalide");
                    }
                    i += 4;
                }
                default -> throw error("échappement inconnu \\" + e);
            }
        }
    }

    private Object number() {
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (start == i) throw error("valeur inattendue '" + s.charAt(i) + "'");
        try {
            return Double.parseDouble(s.substring(start, i));
        } catch (NumberFormatException e) {
            throw error("nombre invalide");
        }
    }

    private Object literal(String word, Object result) {
        if (!s.startsWith(word, i)) throw error("'" + word + "' attendu");
        i += word.length();
        return result;
    }

    private void skip() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private char peek() {
        return i < s.length() ? s.charAt(i) : '\0';
    }

    private char next() {
        if (i >= s.length()) throw error("fin inattendue");
        return s.charAt(i++);
    }

    private void expect(char c) {
        if (next() != c) throw error("'" + c + "' attendu");
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException("JSON invalide à la position " + i + " : " + message);
    }
}

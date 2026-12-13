package ma.tawkit.service;

import java.util.Map;

/**
 * Lie un pays (et la méthode choisie dans l'application) à l'identifiant de méthode de calcul
 * de l'API Aladhan (https://aladhan.com/prayer-times-api).
 */
public final class AladhanMethods {

    public static final int DEFAULT = 3; // Ligue islamique mondiale

    /** Méthode officielle ou la plus utilisée dans chaque pays (code ISO sur 2 lettres). */
    private static final Map<String, Integer> BY_COUNTRY = Map.ofEntries(
            Map.entry("MA", 21),  // Maroc : ministère des Habous
            Map.entry("DZ", 19),  // Algérie
            Map.entry("TN", 18),  // Tunisie
            Map.entry("EG", 5),   // Égypte
            Map.entry("SA", 4),   // Arabie saoudite : Umm al-Qura
            Map.entry("AE", 16),  // Émirats : Dubaï
            Map.entry("KW", 9),
            Map.entry("QA", 10),
            Map.entry("SG", 11),
            Map.entry("FR", 12),  // France : UOIF
            Map.entry("TR", 13),  // Turquie : Diyanet
            Map.entry("RU", 14),
            Map.entry("MY", 17),  // Malaisie : JAKIM
            Map.entry("ID", 20),  // Indonésie : Kemenag
            Map.entry("PT", 22),
            Map.entry("JO", 23),
            Map.entry("PK", 1),   // Pakistan : Karachi
            Map.entry("IN", 1),
            Map.entry("BD", 1),
            Map.entry("AF", 1),
            Map.entry("IR", 7),   // Iran : Téhéran
            Map.entry("US", 2),   // Amérique du Nord : ISNA
            Map.entry("CA", 2));

    /** Codes de la colonne calculation_method.adhan_code de la base. */
    private static final Map<String, Integer> BY_CODE = Map.of(
            "MUSLIM_WORLD_LEAGUE", 3,
            "EGYPTIAN", 5,
            "UMM_AL_QURA", 4,
            "KARACHI", 1,
            "NORTH_AMERICA", 2);

    private static final Map<Integer, String> NAMES = Map.ofEntries(
            Map.entry(0, "Chiite Ithna-Ashari"), Map.entry(1, "Karachi"),
            Map.entry(2, "Amérique du Nord (ISNA)"), Map.entry(3, "Ligue islamique mondiale"),
            Map.entry(4, "Umm al-Qura (La Mecque)"), Map.entry(5, "Égypte"),
            Map.entry(7, "Téhéran"), Map.entry(8, "Golfe"), Map.entry(9, "Koweït"),
            Map.entry(10, "Qatar"), Map.entry(11, "Singapour"), Map.entry(12, "France (UOIF)"),
            Map.entry(13, "Turquie (Diyanet)"), Map.entry(14, "Russie"),
            Map.entry(15, "Comité d'observation de la lune"), Map.entry(16, "Dubaï"),
            Map.entry(17, "Malaisie (JAKIM)"), Map.entry(18, "Tunisie"), Map.entry(19, "Algérie"),
            Map.entry(20, "Indonésie (Kemenag)"), Map.entry(21, "Maroc (Habous)"),
            Map.entry(22, "Portugal"), Map.entry(23, "Jordanie"));

    private AladhanMethods() { }

    /**
     * Méthode explicite de la ville si l'admin en a choisi une (hors « OTHER »),
     * sinon la méthode du pays, sinon la Ligue islamique mondiale.
     */
    public static int resolve(String isoCode, String adhanCode) {
        if (adhanCode != null) {
            Integer byCode = BY_CODE.get(adhanCode.trim().toUpperCase());
            if (byCode != null) return byCode;
        }
        if (isoCode != null) {
            Integer byCountry = BY_COUNTRY.get(isoCode.trim().toUpperCase());
            if (byCountry != null) return byCountry;
        }
        return DEFAULT;
    }

    public static String label(int aladhanId) {
        return NAMES.getOrDefault(aladhanId, "Méthode " + aladhanId);
    }
}

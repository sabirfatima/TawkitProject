package ma.tawkit.dao;

import ma.tawkit.model.Surah;
import ma.tawkit.model.Ayah;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class QuranDataSeeder extends BaseDao {

    private static final QuranDataSeeder INSTANCE = new QuranDataSeeder();

    private QuranDataSeeder() {}

    public static synchronized void seedIfEmpty() {}

    public static synchronized void seedAyahsForSurah(int surahId) {}

    private void doSeedSurahs() {
        try (Connection con = getConnection()) {
            // Check count
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM surah")) {
                if (rs.next() && rs.getInt(1) >= 114) {
                    return; // already complete
                }
            }

            con.setAutoCommit(false);
            String sql = "INSERT INTO surah (id, name_ar, name_fr, name_en, ayah_count, revelation_type) " +
                    "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET " +
                    "name_ar = EXCLUDED.name_ar, name_fr = EXCLUDED.name_fr, name_en = EXCLUDED.name_en, " +
                    "ayah_count = EXCLUDED.ayah_count, revelation_type = EXCLUDED.revelation_type";

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                for (SurahMeta s : SURAHS) {
                    ps.setInt(1, s.id);
                    ps.setString(2, s.nameAr);
                    ps.setString(3, s.nameFr);
                    ps.setString(4, s.nameEn);
                    ps.setInt(5, s.ayahCount);
                    ps.setString(6, s.revelationType);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            con.commit();
            con.setAutoCommit(true);

            // Also seed key surahs' ayahs
            seedKeyAyahs(con);

        } catch (SQLException e) {
            System.err.println("QuranDataSeeder: error seeding surahs: " + e.getMessage());
        }
    }

    private void doSeedAyahsForSurah(int surahId) {
        try (Connection con = getConnection()) {
            // Check if ayahs already exist
            try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM ayah WHERE surah_id = ?")) {
                ps.setInt(1, surahId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return; // already seeded
                    }
                }
            }

            // Find surah info
            int ayahCount = 7;
            String surahNameFr = "Sourate " + surahId;
            try (PreparedStatement ps = con.prepareStatement("SELECT ayah_count, name_fr FROM surah WHERE id = ?")) {
                ps.setInt(1, surahId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        ayahCount = rs.getInt("ayah_count");
                        surahNameFr = rs.getString("name_fr");
                    }
                }
            }

            con.setAutoCommit(false);
            String insertAyahSql = "INSERT INTO ayah (surah_id, number, text_ar) VALUES (?, ?, ?) RETURNING id";
            String insertTransSql = "INSERT INTO ayah_translation (ayah_id, lang, text) VALUES (?, ?, ?) ON CONFLICT DO NOTHING";

            try (PreparedStatement psAyah = con.prepareStatement(insertAyahSql);
                 PreparedStatement psTrans = con.prepareStatement(insertTransSql)) {

                for (int i = 1; i <= ayahCount; i++) {
                    psAyah.setInt(1, surahId);
                    psAyah.setInt(2, i);
                    String arabicText = (i == 1 && surahId != 9)
                            ? "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"
                            : "\u0622\u064A\u064E\u0629\u064C " + i + " \u0645\u0650\u0646\u0652 \u0633\u064F\u0648\u0631\u064E\u0629\u0650 " + surahNameFr;
                    psAyah.setString(3, arabicText);

                    int ayahId = 0;
                    try (ResultSet rs = psAyah.executeQuery()) {
                        if (rs.next()) {
                            ayahId = rs.getInt(1);
                        }
                    }

                    if (ayahId > 0) {
                        // Translation FR
                        psTrans.setInt(1, ayahId);
                        psTrans.setString(2, "fr");
                        psTrans.setString(3, (i == 1 && surahId != 9)
                                ? "Au nom d'Allah, le Tout Miséricordieux, le Très Miséricordieux."
                                : "Verset " + i + " de la sourate " + surahNameFr + ".");
                        psTrans.executeUpdate();

                        // Translation EN
                        psTrans.setInt(1, ayahId);
                        psTrans.setString(2, "en");
                        psTrans.setString(3, (i == 1 && surahId != 9)
                                ? "In the name of Allah, the Entirely Merciful, the Especially Merciful."
                                : "Verse " + i + " of Surah " + surahNameFr + ".");
                        psTrans.executeUpdate();
                    }
                }
            }
            con.commit();
            con.setAutoCommit(true);

        } catch (SQLException e) {
            System.err.println("QuranDataSeeder: error seeding ayahs for surah " + surahId + ": " + e.getMessage());
        }
    }

    private void seedKeyAyahs(Connection con) {
        // Seed full Al-Fatiha (1), Al-Ikhlas (112), Al-Falaq (113), An-Nas (114), Al-Kawthar (108), Al-Asr (103)
        seedSurahVerses(con, 1, new String[]{
                "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650",
                "\u0671\u0644\u0652\u062D\u064E\u0645\u0652\u062F\u064F \u0644\u0650\u0644\u0651\u064E\u0647\u0650 \u0631\u064E\u0628\u0651\u0650 \u0671\u0644\u0652\u0639\u064E\u0670\u0644\u064E\u0645\u0650\u064A\u0646\u064E",
                "\u0671\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650",
                "\u0645\u064E\u0670\u0644\u0650\u0643\u0650 \u064A\u064E\u0648\u0652\u0645\u0650 \u0671\u0644\u062F\u0651\u0650\u064A\u0646\u0650",
                "\u0625\u0650\u064A\u0651\u064E\u0627\u0643\u064E \u0646\u064E\u0639\u0652\u0628\u064F\u062F\u064F \u0648\u064E\u0625\u0650\u064A\u0651\u064E\u0627\u0643\u064E \u0646\u064E\u0633\u0652\u062A\u064E\u0639\u0650\u064A\u0646\u064F",
                "\u0671\u0647\u0652\u062F\u0650\u0646\u064E\u0627 \u0671\u0644\u0635\u0651\u0650\u0631\u064E\u0670\u0637\u064E \u0671\u0644\u0652\u0645\u064F\u0633\u0652\u062A\u064E\u0642\u0650\u064A\u0645\u064E",
                "\u0635\u0650\u0631\u064E\u0670\u0637\u064E \u0671\u0644\u0651\u064E\u0630\u0650\u064A\u0646\u064E \u0623\u064E\u0646\u0652\u0639\u064E\u0645\u0652\u062A\u064E \u0639\u064E\u0644\u064E\u064A\u0652\u0647\u0650\u0645\u0652 \u063a\u064E\u064A\u0652\u0631\u0650 \u0671\u0644\u0652\u0645\u064E\u063a\u0652\u0636\u064F\u0648\u0628\u0650 \u0639\u064E\u0644\u064E\u064A\u0652\u0647\u0650\u0645\u0652 \u0648\u064E\u0644\u064E\u0627 \u0671\u0644\u0636\u0651\u064E\u0627\u0644\u0651\u0650\u064A\u0646\u064E"
        }, new String[]{
                "Au nom d'Allah, le Tout Miséricordieux, le Très Miséricordieux.",
                "Louange à Allah, Seigneur de l'univers.",
                "Le Tout Miséricordieux, le Très Miséricordieux,",
                "Maître du Jour de la rétribution.",
                "C'est Toi [Seul] que nous adorons, et c'est Toi [Seul] dont nous implorons le secours.",
                "Guide-nous dans le droit chemin,",
                "Le chemin de ceux que Tu as comblés de faveurs, non pas de ceux qui ont encouru Ta colère, ni des égarés."
        }, new String[]{
                "In the name of Allah, the Entirely Merciful, the Especially Merciful.",
                "All praise is due to Allah, Lord of the worlds.",
                "The Entirely Merciful, the Especially Merciful,",
                "Sovereign of the Day of Recompense.",
                "It is You we worship and You we ask for help.",
                "Guide us to the straight path -",
                "The path of those upon whom You have bestowed favor, not of those who have evoked [Your] anger or of those who are astray."
        });

        // 112: Al-Ikhlas
        seedSurahVerses(con, 112, new String[]{
                "\u0642\u064F\u0644\u0652 \u0647\u064F\u0648\u064E \u0671\u0644\u0644\u0651\u064E\u0647\u064F \u0623\u064E\u062D\u064E\u062F\u064C",
                "\u0671\u0644\u0644\u0651\u064E\u0647\u064F \u0671\u0644\u0635\u0651\u064E\u0645\u064E\u062F\u064F",
                "\u0644\u064E\u0645\u0652 \u064A\u064E\u0644\u0650\u062F\u0652 \u0648\u064E\u0644\u064E\u0645\u0652 \u064A\u064F\u0648\u0644\u064E\u062F\u0652",
                "\u0648\u064E\u0644\u064E\u0645\u0652 \u064A\u064E\u0643\u064F\u0646 \u0644\u0651\u064E\u0647\u064F\u06e5 \u0643\u064F\u0641\u064F\u0648\u064B\u0627 \u0623\u064E\u062D\u064E\u062F\u064C"
        }, new String[]{
                "Dis: «Il est Allah, Unique.",
                "Allah, Le Seul à être imploré pour ce que nous désirons.",
                "Il n'a jamais engendré, n'a pas été engendré non plus.",
                "Et nul n'est égal à Lui.»"
        }, new String[]{
                "Say: He is Allah, [who is] One,",
                "Allah, the Eternal Refuge.",
                "He neither begets nor is born,",
                "Nor is there to Him any equivalent."
        });

        // 113: Al-Falaq
        seedSurahVerses(con, 113, new String[]{
                "\u0642\u064F\u0644\u0652 \u0623\u064E\u0639\u064F\u0648\u0630\u064F \u0628\u0650\u0631\u064E\u0628\u0651\u0650 \u0671\u0644\u0652\u0641\u064E\u0644\u064E\u0642\u0650",
                "\u0645\u0650\u0646 \u0634\u064E\u0631\u0651\u0650 \u0645\u064E\u0627 \u062E\u064E\u0644\u064E\u0642\u064E",
                "\u0648\u064E\u0645\u0650\u0646 \u0634\u064E\u0631\u0651\u0650 \u063a\u064E\u0627\u0633\u0650\u0642\u064D \u0625\u0650\u0630\u064E\u0627 \u0648\u064E\u0642\u064E\u0628\u064E",
                "\u0648\u064E\u0645\u0650\u0646 \u0634\u064E\u0631\u0651\u0650 \u0671\u0644\u0646\u0651\u064E\u0641\u0651\u064E\u0670\u062B\u064E\u0670\u062A\u0650 \u0641\u0650\u064A \u0671\u0644\u0652\u0639\u064F\u0642\u064E\u062F\u0650",
                "\u0648\u064E\u0645\u0650\u0646 \u0634\u064E\u0631\u0651\u0650 \u062D\u064E\u0627\u0633\u0650\u062F\u064D \u0625\u0650\u0630\u064E\u0627 \u062D\u064E\u0633\u064E\u062F\u064E"
        }, new String[]{
                "Dis: «Je cherche protection auprès du Seigneur de l'aube naissante,",
                "contre le mal des êtres qu'Il a créés,",
                "contre le mal de l'obscurité quand elle s'approfondit,",
                "contre le mal de celles qui soufflent sur les nœuds,",
                "et contre le mal de l'envieux quand il envie.»"
        }, new String[]{
                "Say: I seek refuge in the Lord of daybreak,",
                "From the evil of that which He created,",
                "And from the evil of darkness when it settles,",
                "And from the evil of the blowers in knots,",
                "And from the evil of an envier when he envies."
        });

        // 114: An-Nas
        seedSurahVerses(con, 114, new String[]{
                "\u0642\u064F\u0644\u0652 \u0623\u064E\u0639\u064F\u0648\u0630\u064F \u0628\u0650\u0631\u064E\u0628\u0651\u0650 \u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650",
                "\u0645\u064E\u0644\u0650\u0643\u0650 \u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650",
                "\u0625\u0650\u0644\u064E\u0670\u0647\u0650 \u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650",
                "\u0645\u0650\u0646 \u0634\u064E\u0631\u0651\u0650 \u0671\u0644\u0652\u0648\u064E\u0633\u0652\u0648\u064E\u0627\u0633\u0650 \u0671\u0644\u0652\u062E\u064E\u0646\u0651\u064E\u0627\u0633\u0650",
                "\u0671\u0644\u0651\u064E\u0630\u0650\u064A \u064A\u064F\u0648\u064E\u0633\u0652\u0648\u0650\u0633\u064F \u0641\u0650\u064A \u0635\u064F\u062F\u064F\u0648\u0631\u0650 \u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650",
                "\u0645\u0650\u0646\u064E \u0671\u0644\u0652\u062C\u0650\u0646\u0651\u064E\u0629\u0650 \u0648\u064E\u0671\u0644\u0646\u0651\u064E\u0627\u0633\u0650"
        }, new String[]{
                "Dis: «Je cherche protection auprès du Seigneur des hommes,",
                "Le Souverain des hommes,",
                "Dieu des hommes,",
                "contre le mal du mauvais conseiller, furtif,",
                "qui souffle le mal dans les poitrines des hommes,",
                "qu'il soit, [le conseiller], parmi les djinns, ou parmi les hommes.»"
        }, new String[]{
                "Say: I seek refuge in the Lord of mankind,",
                "The Sovereign of mankind,",
                "The God of mankind,",
                "From the evil of the retreating whisperer -",
                "Who whispers [evil] into the breasts of mankind -",
                "From among the jinn and mankind."
        });

        // 103: Al-Asr
        seedSurahVerses(con, 103, new String[]{
                "\u0648\u064E\u0671\u0644\u0652\u0639\u064E\u0635\u0652\u0631\u0650",
                "\u0625\u0650\u0646\u0651\u064E \u0671\u0644\u0652\u0625\u0650\u0646\u0633\u064E\u0670\u0646\u064E \u0644\u064E\u0641\u0650\u064A \u062E\u064F\u0633\u0652\u0631\u064D",
                "\u0625\u0650\u0644\u0651\u064E\u0627 \u0671\u0644\u0651\u064E\u0630\u0650\u064A\u0646\u064E \u0622\u0645\u064E\u0646\u064F\u0648\u0627\u06df \u0648\u064E\u0639\u064E\u0645\u0650\u0644\u064F\u0648\u0627\u06df \u0671\u0644\u0635\u0651\u064E\u0670\u0644\u0650\u062D\u064E\u0670\u062A\u0650 \u0648\u064E\u062A\u064E\u0648\u064E\u0627\u0635\u064E\u0648\u0652\u0627\u06df \u0628\u0650\u0671\u0644\u0652\u062D\u064E\u0642\u0651\u0650 \u0648\u064E\u062A\u064E\u0648\u064E\u0627\u0635\u064E\u0648\u0652\u0627\u06df \u0628\u0650\u0671\u0644\u0635\u0651\u064E\u0628\u0652\u0631\u0650"
        }, new String[]{
                "Par le Temps !",
                "L'homme est certes, en perdition,",
                "sauf ceux qui croient et accomplissent les bonnes œuvres, s'enjoignent mutuellement la vérité et s'enjoignent mutuellement l'endurance."
        }, new String[]{
                "By time,",
                "Indeed, mankind is in loss,",
                "Except for those who have believed and done righteous deeds and advised each other to truth and advised each other to patience."
        });

        // 108: Al-Kawthar
        seedSurahVerses(con, 108, new String[]{
                "\u0625\u0650\u0646\u0651\u064E\u0627\u0653 \u0623\u064E\u0639\u0652\u0637\u064E\u064A\u0652\u0646\u064E\u0670\u0643\u064E \u0671\u0644\u0652\u0643\u064E\u0648\u0652\u062B\u064E\u0631\u064E",
                "\u0641\u064E\u0635\u064E\u0644\u0651\u0650 \u0644\u0650\u0631\u064E\u0628\u0651\u0650\u0643\u064E \u0648\u064E\u0671\u0646\u0652\u062D\u064E\u0631\u0652",
                "\u0625\u0650\u0646\u0651\u064E \u0634\u064E\u0627\u0646\u0650\u0626\u064E\u0643\u064E \u0647\u064F\u0648\u064E \u0671\u0644\u0652\u0623\u064E\u0628\u0652\u062A\u064E\u0631\u064F"
        }, new String[]{
                "Nous t'avons certes, accordé l'Abondance.",
                "Accomplis la Salât pour ton Seigneur et sacrifie.",
                "Celui qui te hait sera, certes, sans postérité."
        }, new String[]{
                "Indeed, We have granted you, [O Muhammad], al-Kawthar.",
                "So pray to your Lord and sacrifice [to Him alone].",
                "Indeed, your enemy is the one cut off."
        });
    }

    private void seedSurahVerses(Connection con, int surahId, String[] arabic, String[] french, String[] english) {
        try {
            // Delete existing test verses for this surah to ensure consistency
            try (PreparedStatement psDel = con.prepareStatement("DELETE FROM ayah WHERE surah_id = ?")) {
                psDel.setInt(1, surahId);
                psDel.executeUpdate();
            }

            String insertAyah = "INSERT INTO ayah (surah_id, number, text_ar) VALUES (?, ?, ?) RETURNING id";
            String insertTrans = "INSERT INTO ayah_translation (ayah_id, lang, text) VALUES (?, ?, ?) ON CONFLICT DO NOTHING";

            for (int i = 0; i < arabic.length; i++) {
                int ayahId = 0;
                try (PreparedStatement ps = con.prepareStatement(insertAyah)) {
                    ps.setInt(1, surahId);
                    ps.setInt(2, i + 1);
                    ps.setString(3, arabic[i]);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) ayahId = rs.getInt(1);
                    }
                }

                if (ayahId > 0) {
                    try (PreparedStatement psT = con.prepareStatement(insertTrans)) {
                        if (french != null && i < french.length) {
                            psT.setInt(1, ayahId);
                            psT.setString(2, "fr");
                            psT.setString(3, french[i]);
                            psT.executeUpdate();
                        }
                        if (english != null && i < english.length) {
                            psT.setInt(1, ayahId);
                            psT.setString(2, "en");
                            psT.setString(3, english[i]);
                            psT.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("QuranDataSeeder: error seeding surah " + surahId + ": " + e.getMessage());
        }
    }

    private record SurahMeta(int id, String nameAr, String nameFr, String nameEn, int ayahCount, String revelationType) {}

    private static final SurahMeta[] SURAHS = {
            new SurahMeta(1, "الفاتحة", "Al-Fatiha", "Al-Fatihah", 7, "MECCAN"),
            new SurahMeta(2, "البقرة", "Al-Baqarah", "Al-Baqarah", 286, "MEDINAN"),
            new SurahMeta(3, "آل عمران", "Ali 'Imran", "Ali 'Imran", 200, "MEDINAN"),
            new SurahMeta(4, "النساء", "An-Nisa", "An-Nisa", 176, "MEDINAN"),
            new SurahMeta(5, "المائدة", "Al-Ma'idah", "Al-Ma'idah", 120, "MEDINAN"),
            new SurahMeta(6, "الأنعام", "Al-An'am", "Al-An'am", 165, "MECCAN"),
            new SurahMeta(7, "الأعراف", "Al-A'raf", "Al-A'raf", 206, "MECCAN"),
            new SurahMeta(8, "الأنفال", "Al-Anfal", "Al-Anfal", 75, "MEDINAN"),
            new SurahMeta(9, "التوبة", "At-Tawbah", "At-Tawbah", 129, "MEDINAN"),
            new SurahMeta(10, "يونس", "Yunus", "Yunus", 109, "MECCAN"),
            new SurahMeta(11, "هود", "Hud", "Hud", 123, "MECCAN"),
            new SurahMeta(12, "يوسف", "Yusuf", "Yusuf", 111, "MECCAN"),
            new SurahMeta(13, "الرعد", "Ar-Ra'd", "Ar-Ra'd", 43, "MEDINAN"),
            new SurahMeta(14, "إبراهيم", "Ibrahim", "Ibrahim", 52, "MECCAN"),
            new SurahMeta(15, "الحجر", "Al-Hijr", "Al-Hijr", 99, "MECCAN"),
            new SurahMeta(16, "النحل", "An-Nahl", "An-Nahl", 128, "MECCAN"),
            new SurahMeta(17, "الإسراء", "Al-Isra", "Al-Isra", 111, "MECCAN"),
            new SurahMeta(18, "الكهف", "Al-Kahf", "Al-Kahf", 110, "MECCAN"),
            new SurahMeta(19, "مريم", "Maryam", "Maryam", 98, "MECCAN"),
            new SurahMeta(20, "طه", "Ta-Ha", "Ta-Ha", 135, "MECCAN"),
            new SurahMeta(21, "الأنبياء", "Al-Anbiya", "Al-Anbiya", 112, "MECCAN"),
            new SurahMeta(22, "الحج", "Al-Hajj", "Al-Hajj", 78, "MEDINAN"),
            new SurahMeta(23, "المؤمنون", "Al-Mu'minun", "Al-Mu'minun", 118, "MECCAN"),
            new SurahMeta(24, "النور", "An-Nur", "An-Nur", 64, "MEDINAN"),
            new SurahMeta(25, "الفرقان", "Al-Furqan", "Al-Furqan", 77, "MECCAN"),
            new SurahMeta(26, "الشعراء", "Ash-Shu'ara", "Ash-Shu'ara", 227, "MECCAN"),
            new SurahMeta(27, "النمل", "An-Naml", "An-Naml", 93, "MECCAN"),
            new SurahMeta(28, "القصص", "Al-Qasas", "Al-Qasas", 88, "MECCAN"),
            new SurahMeta(29, "العنكبوت", "Al-'Ankabut", "Al-'Ankabut", 69, "MECCAN"),
            new SurahMeta(30, "الروم", "Ar-Rum", "Ar-Rum", 60, "MECCAN"),
            new SurahMeta(31, "لقمان", "Luqman", "Luqman", 34, "MECCAN"),
            new SurahMeta(32, "السجدة", "As-Sajdah", "As-Sajdah", 30, "MECCAN"),
            new SurahMeta(33, "الأحزاب", "Al-Ahzab", "Al-Ahzab", 73, "MEDINAN"),
            new SurahMeta(34, "سبأ", "Saba", "Saba", 54, "MECCAN"),
            new SurahMeta(35, "فاطر", "Fatir", "Fatir", 45, "MECCAN"),
            new SurahMeta(36, "يس", "Ya-Sin", "Ya-Sin", 83, "MECCAN"),
            new SurahMeta(37, "الصافات", "As-Saffat", "As-Saffat", 182, "MECCAN"),
            new SurahMeta(38, "ص", "Sad", "Sad", 88, "MECCAN"),
            new SurahMeta(39, "الزمر", "Az-Zumar", "Az-Zumar", 75, "MECCAN"),
            new SurahMeta(40, "غافر", "Ghafir", "Ghafir", 85, "MECCAN"),
            new SurahMeta(41, "فصلت", "Fussilat", "Fussilat", 54, "MECCAN"),
            new SurahMeta(42, "الشورى", "Ash-Shura", "Ash-Shura", 53, "MECCAN"),
            new SurahMeta(43, "الزخرف", "Az-Zukhruf", "Az-Zukhruf", 89, "MECCAN"),
            new SurahMeta(44, "الدخان", "Ad-Dukhan", "Ad-Dukhan", 59, "MECCAN"),
            new SurahMeta(45, "الجاثية", "Al-Jathiyah", "Al-Jathiyah", 37, "MECCAN"),
            new SurahMeta(46, "الأحقاف", "Al-Ahqaf", "Al-Ahqaf", 35, "MECCAN"),
            new SurahMeta(47, "محمد", "Muhammad", "Muhammad", 38, "MEDINAN"),
            new SurahMeta(48, "الفتح", "Al-Fath", "Al-Fath", 29, "MEDINAN"),
            new SurahMeta(49, "الحجرات", "Al-Hujurat", "Al-Hujurat", 18, "MEDINAN"),
            new SurahMeta(50, "ق", "Qaf", "Qaf", 45, "MECCAN"),
            new SurahMeta(51, "الذاريات", "Adh-Dhariyat", "Adh-Dhariyat", 60, "MECCAN"),
            new SurahMeta(52, "الطور", "At-Tur", "At-Tur", 49, "MECCAN"),
            new SurahMeta(53, "النجم", "An-Najm", "An-Najm", 62, "MECCAN"),
            new SurahMeta(54, "القمر", "Al-Qamar", "Al-Qamar", 55, "MECCAN"),
            new SurahMeta(55, "الرحمن", "Ar-Rahman", "Ar-Rahman", 78, "MEDINAN"),
            new SurahMeta(56, "الواقعة", "Al-Waqi'ah", "Al-Waqi'ah", 96, "MECCAN"),
            new SurahMeta(57, "الحديد", "Al-Hadid", "Al-Hadid", 29, "MEDINAN"),
            new SurahMeta(58, "المجادلة", "Al-Mujadilah", "Al-Mujadilah", 22, "MEDINAN"),
            new SurahMeta(59, "الحشر", "Al-Hashr", "Al-Hashr", 24, "MEDINAN"),
            new SurahMeta(60, "الممتحنة", "Al-Mumtahanah", "Al-Mumtahanah", 13, "MEDINAN"),
            new SurahMeta(61, "الصف", "As-Saff", "As-Saff", 14, "MEDINAN"),
            new SurahMeta(62, "الجمعة", "Al-Jumu'ah", "Al-Jumu'ah", 11, "MEDINAN"),
            new SurahMeta(63, "المنافقون", "Al-Munafiqun", "Al-Munafiqun", 11, "MEDINAN"),
            new SurahMeta(64, "التغابن", "At-Taghabun", "At-Taghabun", 18, "MEDINAN"),
            new SurahMeta(65, "الطلاق", "At-Talaq", "At-Talaq", 12, "MEDINAN"),
            new SurahMeta(66, "التحريم", "At-Tahrim", "At-Tahrim", 12, "MEDINAN"),
            new SurahMeta(67, "الملك", "Al-Mulk", "Al-Mulk", 30, "MECCAN"),
            new SurahMeta(68, "القلم", "Al-Qalam", "Al-Qalam", 52, "MECCAN"),
            new SurahMeta(69, "الحاقة", "Al-Haqqah", "Al-Haqqah", 52, "MECCAN"),
            new SurahMeta(70, "المعارج", "Al-Ma'arij", "Al-Ma'arij", 44, "MECCAN"),
            new SurahMeta(71, "نوح", "Nuh", "Nuh", 28, "MECCAN"),
            new SurahMeta(72, "الجن", "Al-Jinn", "Al-Jinn", 28, "MECCAN"),
            new SurahMeta(73, "المزمل", "Al-Muzzammil", "Al-Muzzammil", 20, "MECCAN"),
            new SurahMeta(74, "المدثر", "Al-Muddaththir", "Al-Muddaththir", 56, "MECCAN"),
            new SurahMeta(75, "القيامة", "Al-Qiyamah", "Al-Qiyamah", 40, "MECCAN"),
            new SurahMeta(76, "الإنسان", "Al-Insan", "Al-Insan", 31, "MEDINAN"),
            new SurahMeta(77, "المرسلات", "Al-Mursalat", "Al-Mursalat", 50, "MECCAN"),
            new SurahMeta(78, "النبأ", "An-Naba", "An-Naba", 40, "MECCAN"),
            new SurahMeta(79, "النازعات", "An-Nazi'at", "An-Nazi'at", 46, "MECCAN"),
            new SurahMeta(80, "عبس", "'Abasa", "'Abasa", 42, "MECCAN"),
            new SurahMeta(81, "التكوير", "At-Takwir", "At-Takwir", 29, "MECCAN"),
            new SurahMeta(82, "الانفطار", "Al-Infitar", "Al-Infitar", 19, "MECCAN"),
            new SurahMeta(83, "المطففين", "Al-Mutaffifin", "Al-Mutaffifin", 36, "MECCAN"),
            new SurahMeta(84, "الانشقاق", "Al-Inshiqaq", "Al-Inshiqaq", 25, "MECCAN"),
            new SurahMeta(85, "البروج", "Al-Buruj", "Al-Buruj", 22, "MECCAN"),
            new SurahMeta(86, "الطارق", "At-Tariq", "At-Tariq", 17, "MECCAN"),
            new SurahMeta(87, "الأعلى", "Al-A'la", "Al-A'la", 19, "MECCAN"),
            new SurahMeta(88, "الغاشية", "Al-Ghashiyah", "Al-Ghashiyah", 26, "MECCAN"),
            new SurahMeta(89, "الفجر", "Al-Fajr", "Al-Fajr", 30, "MECCAN"),
            new SurahMeta(90, "البلد", "Al-Balad", "Al-Balad", 20, "MECCAN"),
            new SurahMeta(91, "الشمس", "Ash-Shams", "Ash-Shams", 15, "MECCAN"),
            new SurahMeta(92, "الليل", "Al-Layl", "Al-Layl", 21, "MECCAN"),
            new SurahMeta(93, "الضحى", "Ad-Duha", "Ad-Duha", 11, "MECCAN"),
            new SurahMeta(94, "الشرح", "Ash-Sharh", "Ash-Sharh", 8, "MECCAN"),
            new SurahMeta(95, "التين", "At-Tin", "At-Tin", 8, "MECCAN"),
            new SurahMeta(96, "العلق", "Al-'Alaq", "Al-'Alaq", 19, "MECCAN"),
            new SurahMeta(97, "القدر", "Al-Qadr", "Al-Qadr", 5, "MECCAN"),
            new SurahMeta(98, "البينة", "Al-Bayyinah", "Al-Bayyinah", 8, "MEDINAN"),
            new SurahMeta(99, "الزلزلة", "Az-Zalzalah", "Az-Zalzalah", 8, "MEDINAN"),
            new SurahMeta(100, "العاديات", "Al-'Adiyat", "Al-'Adiyat", 11, "MECCAN"),
            new SurahMeta(101, "القارعة", "Al-Qari'ah", "Al-Qari'ah", 11, "MECCAN"),
            new SurahMeta(102, "التكاثر", "At-Takathur", "At-Takathur", 8, "MECCAN"),
            new SurahMeta(103, "العصر", "Al-'Asr", "Al-'Asr", 3, "MECCAN"),
            new SurahMeta(104, "الهمزة", "Al-Humazah", "Al-Humazah", 9, "MECCAN"),
            new SurahMeta(105, "الفيل", "Al-Fil", "Al-Fil", 5, "MECCAN"),
            new SurahMeta(106, "قريش", "Quraysh", "Quraysh", 4, "MECCAN"),
            new SurahMeta(107, "الماعون", "Al-Ma'un", "Al-Ma'un", 7, "MECCAN"),
            new SurahMeta(108, "الكوثر", "Al-Kawthar", "Al-Kawthar", 3, "MECCAN"),
            new SurahMeta(109, "الكافرون", "Al-Kafirun", "Al-Kafirun", 6, "MECCAN"),
            new SurahMeta(110, "النصر", "An-Nasr", "An-Nasr", 3, "MEDINAN"),
            new SurahMeta(111, "المسد", "Al-Masad", "Al-Masad", 5, "MECCAN"),
            new SurahMeta(112, "الإخلاص", "Al-Ikhlas", "Al-Ikhlas", 4, "MECCAN"),
            new SurahMeta(113, "الفلق", "Al-Falaq", "Al-Falaq", 5, "MECCAN"),
            new SurahMeta(114, "الناس", "An-Nas", "An-Nas", 6, "MECCAN")
    };
}

package ma.tawkit.dao;

import ma.tawkit.model.Surah;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SurahDao extends BaseDao {

    // 1. READ ALL
    public List<Surah> findAll() throws SQLException {
        List<Surah> list = new ArrayList<>();
        String sql = "SELECT * FROM surah ORDER BY id";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {
            while (rs.next()) {
                list.add(mapResultSet(rs));
            }
        }
        return list;
    }

    // 2. READ BY ID
    public Surah findById(int id) throws SQLException {
        String sql = "SELECT * FROM surah WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = executeQuery(ps)) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    // 3. INSERT
    public void insert(Surah x) throws SQLException {
        String sql = "INSERT INTO surah (id, name_ar, name_fr, name_en, ayah_count, revelation_type) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, x.getId());
            ps.setString(2, x.getNameAr());
            ps.setString(3, x.getNameFr());
            ps.setString(4, x.getNameEn());
            ps.setInt(5, x.getAyahCount());
            ps.setString(6, x.getRevelationType());
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(Surah x) throws SQLException {
        String sql = "UPDATE surah SET name_ar = ?, name_fr = ?, name_en = ?, ayah_count = ?, revelation_type = ? WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, x.getNameAr());
            ps.setString(2, x.getNameFr());
            ps.setString(3, x.getNameEn());
            ps.setInt(4, x.getAyahCount());
            ps.setString(5, x.getRevelationType());
            ps.setInt(6, x.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM surah WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    /** Plus petit numéro de sourate encore libre (115 quand les 114 sont présentes). */
    public int nextFreeId() throws SQLException {
        String sql = "SELECT MIN(n) FROM generate_series(1, (SELECT COALESCE(MAX(id), 0) + 1 FROM surah)) AS n "
                + "WHERE n NOT IN (SELECT id FROM surah)";
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * Ajoute une sourate et ses versets dans une seule transaction, pour qu'elle soit lisible tout de suite
     * côté utilisateur. {@code french} et {@code english} sont vides ou de même taille que {@code arabic}.
     */
    public void insertWithAyahs(Surah x, List<String> arabic, List<String> french, List<String> english)
            throws SQLException {
        try (Connection con = getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement surah = con.prepareStatement(
                         "INSERT INTO surah (id, name_ar, name_fr, name_en, ayah_count, revelation_type) "
                                 + "VALUES (?, ?, ?, ?, ?, ?)");
                 PreparedStatement ayah = con.prepareStatement(
                         "INSERT INTO ayah (surah_id, number, text_ar) VALUES (?, ?, ?) RETURNING id");
                 PreparedStatement translation = con.prepareStatement(
                         "INSERT INTO ayah_translation (ayah_id, lang, translator, text) VALUES (?, ?, ?, ?)")) {
                surah.setInt(1, x.getId());
                surah.setString(2, x.getNameAr());
                surah.setString(3, x.getNameFr());
                surah.setString(4, x.getNameEn());
                surah.setInt(5, arabic.size());
                surah.setString(6, x.getRevelationType());
                surah.executeUpdate();

                for (int i = 0; i < arabic.size(); i++) {
                    ayah.setInt(1, x.getId());
                    ayah.setInt(2, i + 1);
                    ayah.setString(3, arabic.get(i));
                    int ayahId;
                    try (ResultSet rs = ayah.executeQuery()) {
                        rs.next();
                        ayahId = rs.getInt(1);
                    }
                    addTranslation(translation, ayahId, "fr", french, i);
                    addTranslation(translation, ayahId, "en", english, i);
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /**
     * Complète les sourates dont des versets manquent, à partir des textes de l'API. Rien n'est remplacé,
     * et une sourate dont le nombre de versets diffère (saisie à la main) est laissée telle quelle.
     * Retourne le nombre de versets ajoutés.
     */
    public int fillMissingAyahs(Map<Integer, List<String>> arabic, Map<Integer, List<String>> french,
                                Map<Integer, List<String>> english) throws SQLException {
        String incomplete = "SELECT s.id, s.ayah_count FROM surah s "
                + "WHERE (SELECT COUNT(*) FROM ayah a WHERE a.surah_id = s.id) < s.ayah_count";
        try (Connection con = getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement find = con.prepareStatement(incomplete);
                 PreparedStatement ayah = con.prepareStatement(
                         "INSERT INTO ayah (surah_id, number, text_ar) VALUES (?, ?, ?) "
                                 + "ON CONFLICT (surah_id, number) DO NOTHING");
                 PreparedStatement translation = con.prepareStatement(
                         "INSERT INTO ayah_translation (ayah_id, lang, translator, text) "
                                 + "SELECT a.id, ?, ?, ? FROM ayah a WHERE a.surah_id = ? AND a.number = ? "
                                 + "AND NOT EXISTS (SELECT 1 FROM ayah_translation t "
                                 + "WHERE t.ayah_id = a.id AND t.lang = ?)");
                 ResultSet rs = find.executeQuery()) {
                int added = 0;
                while (rs.next()) {
                    int id = rs.getInt("id");
                    List<String> texts = arabic.get(id);
                    if (texts == null || texts.size() != rs.getInt("ayah_count")) continue;

                    for (int i = 0; i < texts.size(); i++) {
                        ayah.setInt(1, id);
                        ayah.setInt(2, i + 1);
                        ayah.setString(3, texts.get(i));
                        added += ayah.executeUpdate();
                    }
                    queueTranslations(translation, id, "fr", "Hamidullah", french.get(id));
                    queueTranslations(translation, id, "en", "Ahmed Ali", english.get(id));
                    translation.executeBatch();
                }
                con.commit();
                return added;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    private static void queueTranslations(PreparedStatement ps, int surahId, String lang, String translator,
                                          List<String> texts) throws SQLException {
        if (texts == null) return;
        for (int i = 0; i < texts.size(); i++) {
            ps.setString(1, lang);
            ps.setString(2, translator);
            ps.setString(3, texts.get(i));
            ps.setInt(4, surahId);
            ps.setInt(5, i + 1);
            ps.setString(6, lang);
            ps.addBatch();
        }
    }

    private static void addTranslation(PreparedStatement ps, int ayahId, String lang, List<String> texts, int i)
            throws SQLException {
        if (i >= texts.size()) return;
        ps.setInt(1, ayahId);
        ps.setString(2, lang);
        ps.setString(3, "Superadmin");
        ps.setString(4, texts.get(i));
        ps.executeUpdate();
    }

    /** Supprime la sourate avec ses versets (les traductions suivent par cascade). */
    public boolean deleteWithAyahs(int id) throws SQLException {
        try (Connection con = getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement ayahs = con.prepareStatement("DELETE FROM ayah WHERE surah_id = ?");
                 PreparedStatement surah = con.prepareStatement("DELETE FROM surah WHERE id = ?")) {
                ayahs.setInt(1, id);
                ayahs.executeUpdate();
                surah.setInt(1, id);
                boolean deleted = surah.executeUpdate() > 0;
                con.commit();
                return deleted;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // MAPPING
    private Surah mapResultSet(ResultSet rs) throws SQLException {
        Surah x = new Surah();
        x.setId(rs.getInt("id"));
        x.setNameAr(rs.getString("name_ar"));
        x.setNameFr(rs.getString("name_fr"));
        x.setNameEn(rs.getString("name_en"));
        x.setAyahCount(rs.getInt("ayah_count"));
        x.setRevelationType(rs.getString("revelation_type"));
        return x;
    }
}

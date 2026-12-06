package ma.tawkit.dao;

import ma.tawkit.model.Ayah;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AyahDao extends BaseDao {

    // 1. READ ALL
    public List<Ayah> findAll() throws SQLException {
        List<Ayah> list = new ArrayList<>();
        String sql = "SELECT * FROM ayah ORDER BY surah_id, number";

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
    public Ayah findById(int id) throws SQLException {
        String sql = "SELECT * FROM ayah WHERE id = ?";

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
    public void insert(Ayah x) throws SQLException {
        String sql = "INSERT INTO ayah (surah_id, number, text_ar) VALUES (?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, x.getSurahId());
            ps.setInt(2, x.getNumber());
            ps.setString(3, x.getTextAr());
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(Ayah x) throws SQLException {
        String sql = "UPDATE ayah SET surah_id = ?, number = ?, text_ar = ? WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, x.getSurahId());
            ps.setInt(2, x.getNumber());
            ps.setString(3, x.getTextAr());
            ps.setInt(4, x.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM ayah WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // Tous les versets d'une sourate, dans l'ordre
    public List<Ayah> findBySurah(int surahId) throws SQLException {
        List<Ayah> list = new ArrayList<>();
        String sql = "SELECT * FROM ayah WHERE surah_id = ? ORDER BY number";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, surahId);
            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(mapResultSet(rs));
                }
            }
        }

        if (list.isEmpty()) {
            QuranDataSeeder.seedAyahsForSurah(surahId);
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, surahId);
                try (ResultSet rs = executeQuery(ps)) {
                    while (rs.next()) {
                        list.add(mapResultSet(rs));
                    }
                }
            }
        }
        return list;
    }

    // Traduction d'un verset (null si absente)
    public String findTranslation(int ayahId, String lang) throws SQLException {
        String sql = "SELECT text FROM ayah_translation WHERE ayah_id = ? AND lang = ? LIMIT 1";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ayahId);
            ps.setString(2, lang);
            try (ResultSet rs = executeQuery(ps)) {
                return rs.next() ? rs.getString("text") : null;
            }
        }
    }

    // MAPPING
    private Ayah mapResultSet(ResultSet rs) throws SQLException {
        Ayah x = new Ayah();
        x.setId(rs.getInt("id"));
        x.setSurahId(rs.getInt("surah_id"));
        x.setNumber(rs.getInt("number"));
        x.setTextAr(rs.getString("text_ar"));
        return x;
    }
}

package ma.tawkit.dao;

import ma.tawkit.model.Surah;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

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

        if (list.size() < 114) {
            QuranDataSeeder.seedIfEmpty();
            list.clear();
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(mapResultSet(rs));
                }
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

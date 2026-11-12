package ma.tawkit.dao;

import ma.tawkit.model.Announcement;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class AnnouncementDao extends BaseDao {

    // 1. READ ALL
    public List<Announcement> findAll() throws SQLException {
        List<Announcement> list = new ArrayList<>();
        String sql = "SELECT * FROM announcement ORDER BY start_date DESC";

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
    public Announcement findById(int id) throws SQLException {
        String sql = "SELECT * FROM announcement WHERE id = ?";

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
    public void insert(Announcement x) throws SQLException {
        String sql = "INSERT INTO announcement (city_id, title_fr, title_ar, title_en, body_fr, body_ar, body_en, start_date, end_date, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, x.getCityId(), Types.INTEGER);
            ps.setString(2, x.getTitleFr());
            ps.setString(3, x.getTitleAr());
            ps.setString(4, x.getTitleEn());
            ps.setString(5, x.getBodyFr());
            ps.setString(6, x.getBodyAr());
            ps.setString(7, x.getBodyEn());
            ps.setObject(8, x.getStartDate());
            ps.setObject(9, x.getEndDate());
            ps.setObject(10, x.getCreatedBy(), Types.INTEGER);
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(Announcement x) throws SQLException {
        String sql = "UPDATE announcement SET city_id = ?, title_fr = ?, title_ar = ?, title_en = ?, body_fr = ?, body_ar = ?, body_en = ?, start_date = ?, end_date = ?, created_by = ? WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, x.getCityId(), Types.INTEGER);
            ps.setString(2, x.getTitleFr());
            ps.setString(3, x.getTitleAr());
            ps.setString(4, x.getTitleEn());
            ps.setString(5, x.getBodyFr());
            ps.setString(6, x.getBodyAr());
            ps.setString(7, x.getBodyEn());
            ps.setObject(8, x.getStartDate());
            ps.setObject(9, x.getEndDate());
            ps.setObject(10, x.getCreatedBy(), Types.INTEGER);
            ps.setInt(11, x.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM announcement WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // Annonces actives un jour donné, pour une ville (ou pour toutes les villes)
    public List<Announcement> findActive(LocalDate day, Integer cityId) throws SQLException {
        List<Announcement> list = new ArrayList<>();
        String sql = """
            SELECT * FROM announcement
            WHERE start_date <= ? AND end_date >= ?
              AND (city_id IS NULL OR city_id = ?)
            ORDER BY start_date DESC
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, day);
            ps.setObject(2, day);
            ps.setObject(3, cityId, Types.INTEGER);
            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(mapResultSet(rs));
                }
            }
        }
        return list;
    }

    // MAPPING
    private Announcement mapResultSet(ResultSet rs) throws SQLException {
        Announcement x = new Announcement();
        x.setId(rs.getInt("id"));
        x.setCityId((Integer) rs.getObject("city_id"));
        x.setTitleFr(rs.getString("title_fr"));
        x.setTitleAr(rs.getString("title_ar"));
        x.setTitleEn(rs.getString("title_en"));
        x.setBodyFr(rs.getString("body_fr"));
        x.setBodyAr(rs.getString("body_ar"));
        x.setBodyEn(rs.getString("body_en"));
        x.setStartDate(rs.getObject("start_date", LocalDate.class));
        x.setEndDate(rs.getObject("end_date", LocalDate.class));
        x.setCreatedBy((Integer) rs.getObject("created_by"));
        return x;
    }
}

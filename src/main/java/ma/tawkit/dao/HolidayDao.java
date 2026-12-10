package ma.tawkit.dao;

import ma.tawkit.model.Holiday;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HolidayDao extends BaseDao {

    public List<Holiday> findAll() throws SQLException {
        String sql = "SELECT id, type, country_id, name_fr, name_ar, name_en, " +
                     "hijri_day, hijri_month, greg_day, greg_month " +
                     "FROM holidays ORDER BY id";
        List<Holiday> list = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public Holiday findById(int id) throws SQLException {
        String sql = "SELECT id, type, country_id, name_fr, name_ar, name_en, " +
                     "hijri_day, hijri_month, greg_day, greg_month " +
                     "FROM holidays WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        }
        return null;
    }

    public void insert(Holiday h) throws SQLException {
        String sql = "INSERT INTO holidays (type, country_id, name_fr, name_ar, name_en, " +
                     "hijri_day, hijri_month, greg_day, greg_month) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindParams(ps, h);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    h.setId(keys.getInt(1));
                }
            }
        }
    }

    public void update(Holiday h) throws SQLException {
        String sql = "UPDATE holidays SET type = ?, country_id = ?, name_fr = ?, name_ar = ?, name_en = ?, " +
                     "hijri_day = ?, hijri_month = ?, greg_day = ?, greg_month = ? WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, h);
            ps.setInt(10, h.getId());
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM holidays WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private void bindParams(PreparedStatement ps, Holiday h) throws SQLException {
        ps.setString(1, h.getType());
        setNullableInt(ps, 2, h.getCountryId());
        ps.setString(3, h.getNameFr());
        ps.setString(4, h.getNameAr());
        ps.setString(5, h.getNameEn());
        setNullableInt(ps, 6, h.getHijriDay());
        setNullableInt(ps, 7, h.getHijriMonth());
        setNullableInt(ps, 8, h.getGregDay());
        setNullableInt(ps, 9, h.getGregMonth());
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private Integer getNullableInt(ResultSet rs, String col) throws SQLException {
        int val = rs.getInt(col);
        return rs.wasNull() ? null : val;
    }

    private Holiday map(ResultSet rs) throws SQLException {
        Holiday h = new Holiday();
        h.setId(rs.getInt("id"));
        h.setType(rs.getString("type"));
        h.setCountryId(getNullableInt(rs, "country_id"));
        h.setNameFr(rs.getString("name_fr"));
        h.setNameAr(rs.getString("name_ar"));
        h.setNameEn(rs.getString("name_en"));
        h.setHijriDay(getNullableInt(rs, "hijri_day"));
        h.setHijriMonth(getNullableInt(rs, "hijri_month"));
        h.setGregDay(getNullableInt(rs, "greg_day"));
        h.setGregMonth(getNullableInt(rs, "greg_month"));
        return h;
    }
}
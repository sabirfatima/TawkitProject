package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HolidayDao extends BaseDao {

    // 1. Récupérer tous les jours fériés
    public List<Holiday> findAll() throws SQLException {
        List<Holiday> holidays = new ArrayList<>();
        String sql = "SELECT * FROM holiday";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                holidays.add(mapResultSet(rs));
            }
        }
        return holidays;
    }

    // 2. Récupérer par ID
    public Holiday findById(int id) throws SQLException {
        String sql = "SELECT * FROM holiday WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    // 3. Ajouter
    public void insert(Holiday h) throws SQLException {
        String sql = """
            INSERT INTO holiday
            (type, country_id, hijri_month, hijri_day,
             greg_month, greg_day, name_fr, name_ar, name_en)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, h);
            ps.executeUpdate();
        }
    }

    // 4. Modifier
    public void update(Holiday h) throws SQLException {
        String sql = """
            UPDATE holiday SET
            type = ?, country_id = ?, hijri_month = ?, hijri_day = ?,
            greg_month = ?, greg_day = ?, name_fr = ?, name_ar = ?,
            name_en = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, h);
            ps.setInt(10, h.getId());
            ps.executeUpdate();
        }
    }

    // 5. Supprimer
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM holiday WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // Convertir une ligne SQL en objet Java
    private Holiday mapResultSet(ResultSet rs) throws SQLException {
        Holiday h = new Holiday();

        h.setId(rs.getInt("id"));
        h.setType(rs.getString("type"));
        h.setCountryId(getNullableInt(rs, "country_id"));
        h.setHijriMonth(getNullableInt(rs, "hijri_month"));
        h.setHijriDay(getNullableInt(rs, "hijri_day"));
        h.setGregMonth(getNullableInt(rs, "greg_month"));
        h.setGregDay(getNullableInt(rs, "greg_day"));
        h.setNameFr(rs.getString("name_fr"));
        h.setNameAr(rs.getString("name_ar"));
        h.setNameEn(rs.getString("name_en"));

        return h;
    }

    private void setParameters(PreparedStatement ps, Holiday h)
            throws SQLException {

        ps.setString(1, h.getType());
        setNullableInt(ps, 2, h.getCountryId());
        setNullableInt(ps, 3, h.getHijriMonth());
        setNullableInt(ps, 4, h.getHijriDay());
        setNullableInt(ps, 5, h.getGregMonth());
        setNullableInt(ps, 6, h.getGregDay());
        ps.setString(7, h.getNameFr());
        ps.setString(8, h.getNameAr());
        ps.setString(9, h.getNameEn());
    }

    private Integer getNullableInt(ResultSet rs, String column)
            throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value)
            throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }
}

package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CityDao extends BaseDao {

    // 1. READ ALL
    public List<City> findAll() throws SQLException {
        List<City> cities = new ArrayList<>();
        String sql = "SELECT * FROM city";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                cities.add(mapResultSet(rs));
            }
        }
        return cities;
    }

    // 2. READ BY ID
    public City findById(int id) throws SQLException {
        String sql = "SELECT * FROM city WHERE id = ?";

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
    public void insert(City c) throws SQLException {
        String sql = """
            INSERT INTO city
            (country_id, method_id, name_fr, name_ar, name_en,
             latitude, longitude, timezone)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, c);
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(City c) throws SQLException {
        String sql = """
            UPDATE city SET
            country_id = ?, method_id = ?, name_fr = ?, name_ar = ?,
            name_en = ?, latitude = ?, longitude = ?, timezone = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, c);
            ps.setInt(9, c.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM city WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // MAPPING
    private City mapResultSet(ResultSet rs) throws SQLException {
        City c = new City();

        c.setId(rs.getInt("id"));
        c.setCountryId(rs.getInt("country_id"));
        c.setMethodId(rs.getInt("method_id"));
        c.setNameFr(rs.getString("name_fr"));
        c.setNameAr(rs.getString("name_ar"));
        c.setNameEn(rs.getString("name_en"));
        c.setLatitude(rs.getDouble("latitude"));
        c.setLongitude(rs.getDouble("longitude"));
        c.setTimezone(rs.getString("timezone"));

        return c;
    }

    // PARAMETERS
    private void setParameters(PreparedStatement ps, City c)
            throws SQLException {

        ps.setInt(1, c.getCountryId());
        if (c.getMethodId() > 0) ps.setInt(2, c.getMethodId());
        else ps.setNull(2, Types.INTEGER);
        ps.setString(3, c.getNameFr());
        ps.setString(4, c.getNameAr());
        ps.setString(5, c.getNameEn());
        ps.setDouble(6, c.getLatitude());
        ps.setDouble(7, c.getLongitude());
        ps.setString(8, c.getTimezone());
    }

    // ANCIENNE MÉTHODE
    public void afficherVilles() {
        String sql = "SELECT name_fr FROM city";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                System.out.println(rs.getString("name_fr"));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

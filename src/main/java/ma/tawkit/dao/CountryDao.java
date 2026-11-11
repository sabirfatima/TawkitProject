package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CountryDao extends BaseDao {

    // READ ALL
    public List<Country> findAll() throws SQLException {
        List<Country> countries = new ArrayList<>();

        String sql = "SELECT * FROM country";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                countries.add(mapResultSet(rs));
            }
        }

        return countries;
    }

    // READ BY ID
    public Country findById(int id) throws SQLException {
        String sql = "SELECT * FROM country WHERE id = ?";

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

    // CREATE
    public void insert(Country c) throws SQLException {
        String sql = """
            INSERT INTO country (iso_code, name_fr, name_ar, name_en)
            VALUES (?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, c.getIsoCode());
            ps.setString(2, c.getNameFr());
            ps.setString(3, c.getNameAr());
            ps.setString(4, c.getNameEn());

            ps.executeUpdate();
        }
    }

    // UPDATE
    public void update(Country c) throws SQLException {
        String sql = """
            UPDATE country
            SET iso_code = ?, name_fr = ?, name_ar = ?, name_en = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, c.getIsoCode());
            ps.setString(2, c.getNameFr());
            ps.setString(3, c.getNameAr());
            ps.setString(4, c.getNameEn());
            ps.setInt(5, c.getId());

            ps.executeUpdate();
        }
    }

    // DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM country WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // MAPPING
    private Country mapResultSet(ResultSet rs) throws SQLException {
        Country c = new Country();

        c.setId(rs.getInt("id"));
        c.setIsoCode(rs.getString("iso_code"));
        c.setNameFr(rs.getString("name_fr"));
        c.setNameAr(rs.getString("name_ar"));
        c.setNameEn(rs.getString("name_en"));

        return c;
    }
}

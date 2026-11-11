package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CalculationMethodDao extends BaseDao {

    // 1. READ ALL
    public List<CalculationMethod> findAll() throws SQLException {
        List<CalculationMethod> methods = new ArrayList<>();
        String sql = "SELECT * FROM calculation_method";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                methods.add(mapResultSet(rs));
            }
        }
        return methods;
    }

    // 2. READ BY ID
    public CalculationMethod findById(int id) throws SQLException {
        String sql = "SELECT * FROM calculation_method WHERE id = ?";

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
    public void insert(CalculationMethod m) throws SQLException {
        String sql = """
            INSERT INTO calculation_method
            (name, adhan_code, fajr_angle, isha_angle)
            VALUES (?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, m);
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(CalculationMethod m) throws SQLException {
        String sql = """
            UPDATE calculation_method SET
            name = ?, adhan_code = ?, fajr_angle = ?, isha_angle = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, m);
            ps.setInt(5, m.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM calculation_method WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // MAPPING
    private CalculationMethod mapResultSet(ResultSet rs)
            throws SQLException {

        CalculationMethod m = new CalculationMethod();

        m.setId(rs.getInt("id"));
        m.setName(rs.getString("name"));
        m.setAdhanCode(rs.getString("adhan_code"));
        m.setFajrAngle(rs.getDouble("fajr_angle"));
        m.setIshaAngle(rs.getDouble("isha_angle"));

        return m;
    }

    // PARAMETERS
    private void setParameters(PreparedStatement ps, CalculationMethod m)
            throws SQLException {

        ps.setString(1, m.getName());
        ps.setString(2, m.getAdhanCode());
        ps.setDouble(3, m.getFajrAngle());
        ps.setDouble(4, m.getIshaAngle());
    }
}

package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ReciterDao extends BaseDao {

    // 1. READ ALL
    public List<Reciter> findAll() throws SQLException {
        List<Reciter> reciters = new ArrayList<>();
        String sql = "SELECT * FROM reciter";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                reciters.add(mapResultSet(rs));
            }
        }
        return reciters;
    }

    // 2. READ BY ID
    public Reciter findById(int id) throws SQLException {
        String sql = "SELECT * FROM reciter WHERE id = ?";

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
    public void insert(Reciter r) throws SQLException {
        String sql = """
            INSERT INTO reciter (name, audio_base_url, active)
            VALUES (?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, r);
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(Reciter r) throws SQLException {
        String sql = """
            UPDATE reciter
            SET name = ?, audio_base_url = ?, active = ?
            WHERE id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, r);
            ps.setInt(4, r.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM reciter WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // MAPPING
    private Reciter mapResultSet(ResultSet rs) throws SQLException {
        Reciter r = new Reciter();

        r.setId(rs.getInt("id"));
        r.setName(rs.getString("name"));
        r.setAudioBaseUrl(rs.getString("audio_base_url"));
        r.setActive(rs.getBoolean("active"));

        return r;
    }

    // PARAMETERS
    private void setParameters(PreparedStatement ps, Reciter r)
            throws SQLException {

        ps.setString(1, r.getName());
        ps.setString(2, r.getAudioBaseUrl());
        ps.setBoolean(3, r.isActive());
    }
}

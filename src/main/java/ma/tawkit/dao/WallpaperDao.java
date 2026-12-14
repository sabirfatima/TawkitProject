package ma.tawkit.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Fonds d'écran ajoutés par l'admin, stockés dans la base pour être visibles par tous les postes. */
public class WallpaperDao extends BaseDao {

    public record Entry(int id, String name, boolean approved) {}

    public List<Entry> findAll() throws SQLException {
        return find("SELECT id, name, approved FROM wallpaper ORDER BY id");
    }

    public List<Entry> findApproved() throws SQLException {
        return find("SELECT id, name, approved FROM wallpaper WHERE approved ORDER BY id");
    }

    /** Le dernier fond publié (approuvé), ou null s'il n'y en a aucun. */
    public Integer findLatestApprovedId() throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT MAX(id) FROM wallpaper WHERE approved");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            int id = rs.getInt(1);
            return rs.wasNull() ? null : id;
        }
    }

    private List<Entry> find(String sql) throws SQLException {
        List<Entry> list = new ArrayList<>();
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Entry(rs.getInt("id"), rs.getString("name"), rs.getBoolean("approved")));
            }
        }
        return list;
    }

    public byte[] loadImage(int id) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT image FROM wallpaper WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBytes(1) : null;
            }
        }
    }

    public void insert(String name, byte[] image, Integer createdBy, boolean approved) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO wallpaper (name, image, created_by, approved) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, name);
            ps.setBytes(2, image);
            if (createdBy == null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, createdBy);
            ps.setBoolean(4, approved);
            ps.executeUpdate();
        }
    }

    public void setApproved(int id, boolean approved) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE wallpaper SET approved = ? WHERE id = ?")) {
            ps.setBoolean(1, approved);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM wallpaper WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}

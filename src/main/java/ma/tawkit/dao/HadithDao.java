package ma.tawkit.dao;

import ma.tawkit.model.Hadith;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HadithDao extends BaseDao {

    // 1. READ ALL
    public List<Hadith> findAll() throws SQLException {
        List<Hadith> list = new ArrayList<>();
        String sql = "SELECT * FROM hadith ORDER BY id";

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
    public Hadith findById(int id) throws SQLException {
        String sql = "SELECT * FROM hadith WHERE id = ?";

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
    public void insert(Hadith x) throws SQLException {
        String sql = "INSERT INTO hadith (book_id, number, text_ar, text_fr, text_en, source) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, x.getBookId());
            ps.setObject(2, x.getNumber(), Types.INTEGER);
            ps.setString(3, x.getTextAr());
            ps.setString(4, x.getTextFr());
            ps.setString(5, x.getTextEn());
            ps.setString(6, x.getSource());
            executeUpdate(ps);
        }
    }

    // 4. UPDATE
    public void update(Hadith x) throws SQLException {
        String sql = "UPDATE hadith SET book_id = ?, number = ?, text_ar = ?, text_fr = ?, text_en = ?, source = ? WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, x.getBookId());
            ps.setObject(2, x.getNumber(), Types.INTEGER);
            ps.setString(3, x.getTextAr());
            ps.setString(4, x.getTextFr());
            ps.setString(5, x.getTextEn());
            ps.setString(6, x.getSource());
            ps.setInt(7, x.getId());
            executeUpdate(ps);
        }
    }

    // 5. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM hadith WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // Un hadith au hasard (citation du jour)
    public Hadith findRandom() throws SQLException {
        String sql = "SELECT * FROM hadith ORDER BY random() LIMIT 1";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {
            return rs.next() ? mapResultSet(rs) : null;
        }
    }

    /** Le dernier hadith ajouté : c'est ce qu'un utilisateur voit en premier après un ajout du superadmin. */
    public Hadith findLatest() throws SQLException {
        return findOne("SELECT * FROM hadith ORDER BY id DESC LIMIT 1");
    }

    /** Hadiths assez courts pour la carte d'accueil, avec au moins une traduction (française ou anglaise). */
    private static final String DASHBOARD_FILTER = """
            WHERE char_length(text_ar) <= 350
              AND (btrim(COALESCE(text_fr, '')) <> '' OR btrim(COALESCE(text_en, '')) <> '')
              AND char_length(COALESCE(text_fr, '')) <= 600
              AND char_length(COALESCE(text_en, '')) <= 600
            """;

    public Hadith findLatestForDashboard() throws SQLException {
        return findOne("SELECT * FROM hadith " + DASHBOARD_FILTER + " ORDER BY id DESC LIMIT 1");
    }

    public Hadith findRandomForDashboard() throws SQLException {
        return findOne("SELECT * FROM hadith " + DASHBOARD_FILTER + " ORDER BY random() LIMIT 1");
    }

    private Hadith findOne(String sql) throws SQLException {
        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {
            return rs.next() ? mapResultSet(rs) : null;
        }
    }

    // MAPPING
    private Hadith mapResultSet(ResultSet rs) throws SQLException {
        Hadith x = new Hadith();
        x.setId(rs.getInt("id"));
        x.setBookId(rs.getInt("book_id"));
        x.setNumber((Integer) rs.getObject("number"));
        x.setTextAr(rs.getString("text_ar"));
        x.setTextFr(rs.getString("text_fr"));
        x.setTextEn(rs.getString("text_en"));
        x.setSource(rs.getString("source"));
        return x;
    }
}

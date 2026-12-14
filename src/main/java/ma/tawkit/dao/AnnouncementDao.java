package ma.tawkit.dao;

import ma.tawkit.model.Announcement;
import ma.tawkit.api.HespressScraper;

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
        String sql = """
            INSERT INTO announcement (
                city_id, title_fr, title_ar, title_en,
                body_fr, body_ar, body_en,
                start_date, end_date, created_by
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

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

    // 4. INSERT MANUAL NATIONAL ANNOUNCEMENT
    public void insertManual(
            String titleFr,
            String titleAr,
            String titleEn,
            String bodyFr,
            String bodyAr,
            String bodyEn,
            LocalDate startDate,
            LocalDate endDate,
            Integer createdBy,
            String mediaUrl,
            String targetUrl
    ) throws SQLException {

        String image = (mediaUrl == null || mediaUrl.isBlank())
                ? null : mediaUrl.trim();

        String target = (targetUrl == null || targetUrl.isBlank())
                ? null : targetUrl.trim();

        String sql = """
            INSERT INTO announcement (
                city_id,
                title_fr, title_ar, title_en,
                body_fr, body_ar, body_en,
                start_date, end_date, created_by,
                media_type, media_url, target_url,
                source_type, status
            )
            VALUES (
                NULL, ?, ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?, ?, 'MANUAL', 'PENDING'
            )
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, titleFr);
            ps.setString(2, titleAr);
            ps.setString(3, titleEn);
            ps.setString(4, bodyFr);
            ps.setString(5, bodyAr);
            ps.setString(6, bodyEn);
            ps.setObject(7, startDate);
            ps.setObject(8, endDate);
            ps.setObject(9, createdBy, Types.INTEGER);
            ps.setString(10, image == null ? "TEXT" : "IMAGE");
            ps.setString(11, image);
            ps.setString(12, target);

            executeUpdate(ps);
        }
    }

    // 5. UPDATE
    public void update(Announcement x) throws SQLException {
        String sql = """
            UPDATE announcement SET
                city_id = ?, title_fr = ?, title_ar = ?, title_en = ?,
                body_fr = ?, body_ar = ?, body_en = ?,
                start_date = ?, end_date = ?, created_by = ?
            WHERE id = ?
            """;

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

    // 6. DELETE
    public void delete(int id) throws SQLException {
        String sql = "DELETE FROM announcement WHERE id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // 7. ACTIVE ANNOUNCEMENTS
    public List<Announcement> findActive(
            LocalDate day, Integer cityId) throws SQLException {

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

    // 8. CHECK HESPRESS DUPLICATE
    public boolean existsByTargetUrl(String targetUrl)
            throws SQLException {

        String sql = """
            SELECT 1 FROM announcement
            WHERE target_url = ?
            LIMIT 1
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, targetUrl);

            try (ResultSet rs = executeQuery(ps)) {
                return rs.next();
            }
        }
    }

    // 9. INSERT HESPRESS ARTICLE
    public boolean insertScraped(
            HespressScraper.ScrapedArticle article,
            Integer createdBy
    ) throws SQLException {

        if (article == null
                || article.articleUrl() == null
                || article.articleUrl().isBlank()) {
            return false;
        }

        if (existsByTargetUrl(article.articleUrl())) {
            return false;
        }

        LocalDate startDate = article.publishedDate() != null
                ? article.publishedDate()
                : LocalDate.now();

        String image = article.imageUrl();

        String sql = """
            INSERT INTO announcement (
                city_id, title_fr, body_fr,
                start_date, end_date, created_by,
                media_type, media_url, target_url,
                source_type, status
            )
            VALUES (
                NULL, ?, ?, ?, ?, ?,
                ?, ?, ?, 'EXTERNAL_HESPRESS', 'PENDING'
            )
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, article.title());
            ps.setString(2, article.description());
            ps.setObject(3, startDate);
            ps.setObject(4, startDate.plusDays(30));
            ps.setObject(5, createdBy, Types.INTEGER);

            ps.setString(6,
                    image == null || image.isBlank()
                            ? "TEXT" : "IMAGE");

            ps.setString(7, image);
            ps.setString(8, article.articleUrl());

            return executeUpdate(ps) > 0;
        }
    }

    // 10. DELETE NATIONAL ANNOUNCEMENT
    public void deleteNational(int id) throws SQLException {
        String sql = """
            DELETE FROM announcement
            WHERE id = ? AND city_id IS NULL
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            executeUpdate(ps);
        }
    }

    // 11. APPROVE NATIONAL ANNOUNCEMENT
    public boolean approveNational(int id, Integer approvedBy)
            throws SQLException {

        String sql = """
            UPDATE announcement
            SET status = 'APPROVED',
                approved_by = ?,
                approved_at = CURRENT_TIMESTAMP
            WHERE id = ?
              AND city_id IS NULL
              AND status = 'PENDING'
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setObject(1, approvedBy, Types.INTEGER);
            ps.setInt(2, id);

            return executeUpdate(ps) > 0;
        }
    }

    // 12. REJECT NATIONAL ANNOUNCEMENT
    public boolean rejectNational(int id) throws SQLException {

        String sql = """
            UPDATE announcement
            SET status = 'REJECTED'
            WHERE id = ?
              AND city_id IS NULL
              AND status = 'PENDING'
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            return executeUpdate(ps) > 0;
        }
    }

    // 13. ANNONCES PUBLIEES : bandeau de la page visiteur
    // Nationales, approuvées par le Super Admin et dans leur période de validité.
    public List<TickerItem> findPublished(LocalDate day) throws SQLException {
        String sql = """
            SELECT title_fr, title_ar, title_en,
                   body_fr, body_ar, body_en, target_url
            FROM announcement
            WHERE city_id IS NULL
              AND status = 'APPROVED'
              AND start_date <= ? AND end_date >= ?
            ORDER BY approved_at DESC NULLS LAST, id DESC
            LIMIT 20
            """;

        List<TickerItem> list = new ArrayList<>();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, day);
            ps.setObject(2, day);

            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(new TickerItem(
                            rs.getString("title_fr"),
                            rs.getString("title_ar"),
                            rs.getString("title_en"),
                            rs.getString("body_fr"),
                            rs.getString("body_ar"),
                            rs.getString("body_en"),
                            rs.getString("target_url")));
                }
            }
        }
        return list;
    }

    /** Une annonce telle qu'affichée dans le bandeau. */
    public record TickerItem(
            String titleFr, String titleAr, String titleEn,
            String bodyFr, String bodyAr, String bodyEn,
            String url
    ) {}

    // 14. MAPPING
    private Announcement mapResultSet(ResultSet rs)
            throws SQLException {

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
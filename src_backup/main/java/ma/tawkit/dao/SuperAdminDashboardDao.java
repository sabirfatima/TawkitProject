package ma.tawkit.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Statistiques nationales pour le tableau de bord du SUPER_ADMIN.
 * Tous les compteurs sont lus en UNE seule requête (un seul aller-retour SQL).
 */
public class SuperAdminDashboardDao extends BaseDao {

    /** Compteurs affichés sur les cartes. */
    public record Stats(
            int admins,
            int cities,
            int countries,
            int totalUsers,
            int activeUsers,
            int inactiveUsers,
            int lockedAccounts,
            int failedLogins24h,
            int activities24h) {
    }

    /** Une ligne du journal d'activité récente. */
    public record Activity(
            LocalDateTime date,
            String username,
            String action,
            String entity,
            String details) {
    }

    /** Connexions d'une journée (pour la courbe des 7 derniers jours). */
    public record DayCount(LocalDate day, int success, int failed) {
    }

    public Stats loadStats() throws SQLException {

        String sql = """
                SELECT
(SELECT COUNT(*) FROM app_user WHERE role = 'SUPER_ADMIN')     AS admins,
                  (SELECT COUNT(*) FROM city)                                    AS cities,
                  (SELECT COUNT(*) FROM country)                                 AS countries,
                  (SELECT COUNT(*) FROM app_user)                                AS total_users,
                  (SELECT COUNT(*) FROM app_user WHERE active = TRUE)            AS active_users,
                  (SELECT COUNT(*) FROM app_user WHERE active = FALSE)           AS inactive_users,
                  (SELECT COUNT(*) FROM app_user
                    WHERE locked_until IS NOT NULL AND locked_until > now())     AS locked_accounts,
                  (SELECT COUNT(*) FROM audit_log
                    WHERE action IN ('LOGIN_FAILED','LOGIN_BLOCKED','LOGIN_REFUSED')
                      AND created_at > now() - interval '24 hours')              AS failed_24h,
                  (SELECT COUNT(*) FROM audit_log
                    WHERE created_at > now() - interval '24 hours')              AS activities_24h
                """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            rs.next();

            return new Stats(
                    rs.getInt("admins"),
                    rs.getInt("cities"),
                    rs.getInt("countries"),
                    rs.getInt("total_users"),
                    rs.getInt("active_users"),
                    rs.getInt("inactive_users"),
                    rs.getInt("locked_accounts"),
                    rs.getInt("failed_24h"),
                    rs.getInt("activities_24h"));
        }
    }

    public List<Activity> findRecentActivity(int limit) throws SQLException {

        if (limit <= 0) {
            throw new IllegalArgumentException("La limite doit être positive.");
        }

        String sql = """
                SELECT a.created_at, u.username, a.action, a.entity, a.details
                FROM audit_log a
                LEFT JOIN app_user u ON u.id = a.user_id
                ORDER BY a.created_at DESC, a.id DESC
                LIMIT ?
                """;

        List<Activity> list = new ArrayList<>();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, limit);

            try (ResultSet rs = executeQuery(ps)) {
                while (rs.next()) {
                    list.add(new Activity(
                            rs.getObject("created_at", LocalDateTime.class),
                            rs.getString("username"),
                            rs.getString("action"),
                            rs.getString("entity"),
                            rs.getString("details")));
                }
            }
        }

        return list;
    }

    /** Connexions réussies / échouées pour chacun des 7 derniers jours (aujourd'hui inclus). */
    public List<DayCount> loginsLast7Days() throws SQLException {

        String sql = """
                SELECT (current_date - g) AS day,
                       COUNT(a.id) FILTER (WHERE a.action = 'LOGIN_OK') AS ok,
                       COUNT(a.id) FILTER (WHERE a.action IN
                           ('LOGIN_FAILED','LOGIN_BLOCKED','LOGIN_REFUSED')) AS ko
                FROM generate_series(0, 6) g
                LEFT JOIN audit_log a ON a.created_at::date = (current_date - g)
                GROUP BY g
                ORDER BY g DESC
                """;

        List<DayCount> list = new ArrayList<>();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                list.add(new DayCount(
                        rs.getObject("day", LocalDate.class),
                        rs.getInt("ok"),
                        rs.getInt("ko")));
            }
        }

        return list;
    }

    /** Nombre de comptes par rôle (SUPER_ADMIN, ADMIN, USER). */
    public Map<String, Integer> countByRole() throws SQLException {

        String sql = "SELECT role, COUNT(*) AS n FROM app_user GROUP BY role ORDER BY role";

        Map<String, Integer> map = new LinkedHashMap<>();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = executeQuery(ps)) {

            while (rs.next()) {
                map.put(rs.getString("role"), rs.getInt("n"));
            }
        }

        return map;
    }
}

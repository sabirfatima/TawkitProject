package ma.tawkit.auth;

import ma.tawkit.database.DatabaseManager;
import ma.tawkit.utils.ValidationUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

/**
 * Service gérant l'inscription sécurisée des utilisateurs (USER).
 * Assure la validation des entrées, l'application de la politique de mot de passe,
 * le hachage BCrypt et l'insertion transactionnelle du compte et de ses préférences par défaut.
 */
public class RegistrationService {

    private final AuditService auditService = new AuditService();

    public User register(String username, String email, String password, String confirmPassword, Integer cityId) {
        // 1. Validation de présence
        if (username == null || username.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isEmpty()
                || confirmPassword == null || confirmPassword.isEmpty()) {
            throw new RegistrationException("register.error.empty");
        }

        String cleanUsername = username.trim();
        String cleanEmail = email.trim();

        // 2. Validation des formats
        if (!ValidationUtils.isValidUsername(cleanUsername)) {
            throw new RegistrationException("register.error.username_invalid");
        }

        if (!ValidationUtils.isValidEmail(cleanEmail)) {
            throw new RegistrationException("register.error.email_invalid");
        }

        // 3. Concordance des mots de passe
        if (!password.equals(confirmPassword)) {
            throw new RegistrationException("register.error.password_mismatch");
        }

        // 4. Conformité à la politique de mot de passe
        List<String> policyErrors = PasswordPolicy.check(password);
        if (!policyErrors.isEmpty()) {
            throw new RegistrationException(policyErrors.get(0));
        }

        // 5. Vérification d'unicité (identifiant et email)
        if (existsByUsername(cleanUsername)) {
            throw new RegistrationException("register.error.username_exists");
        }

        if (existsByEmail(cleanEmail)) {
            throw new RegistrationException("register.error.email_exists");
        }

        // 6. Hachage sécurisé du mot de passe
        String passwordHash = PasswordHasher.hash(password);

        // 7. Insertion transactionnelle dans la base de données
        int newUserId;
        String insertUserSql = """
                INSERT INTO app_user (username, email, password_hash, role, city_id, active)
                VALUES (?, ?, ?, 'USER', ?, true)
                RETURNING id
                """;

        String insertPrefSql = """
                INSERT INTO user_preference
                (user_id, language, theme, time_format, notifications,
                 quote_mode, quote_duration_sec, reciter_id, play_mode,
                 volume, font_size, hijri_offset, last_surah, last_ayah)
                VALUES (?, 'fr', 'light', 24, true, 'RANDOM', 30, NULL, 'CONTINUOUS', 70, 18, 0, NULL, NULL)
                """;

        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Insertion app_user
                try (PreparedStatement psUser = conn.prepareStatement(insertUserSql)) {
                    psUser.setString(1, cleanUsername);
                    psUser.setString(2, cleanEmail);
                    psUser.setString(3, passwordHash);
                    if (cityId == null || cityId <= 0) {
                        psUser.setNull(4, Types.INTEGER);
                    } else {
                        psUser.setInt(4, cityId);
                    }
                    try (ResultSet rs = psUser.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Échec de la récupération de l'ID utilisateur généré");
                        }
                        newUserId = rs.getInt(1);
                    }
                }

                // Insertion user_preference par défaut
                try (PreparedStatement psPref = conn.prepareStatement(insertPrefSql)) {
                    psPref.setInt(1, newUserId);
                    psPref.executeUpdate();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                if ("23505".equals(e.getSQLState())) {
                    String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
                    if (msg.contains("username")) {
                        throw new RegistrationException("register.error.username_exists", e);
                    } else if (msg.contains("email")) {
                        throw new RegistrationException("register.error.email_exists", e);
                    }
                }
                throw new RegistrationException("register.error.generic", e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RegistrationException("register.error.generic", e);
        }

        // 8. Journalisation d'audit
        auditService.log(newUserId, "REGISTER_USER", "app_user", "Création de compte");

        Integer effectiveCityId = (cityId != null && cityId > 0) ? cityId : null;
        return new User(newUserId, cleanUsername, cleanEmail, Role.USER, effectiveCityId, true);
    }

    public boolean existsByUsername(String username) {
        if (username == null || username.isBlank()) return false;
        String sql = "SELECT 1 FROM app_user WHERE lower(username) = lower(?) LIMIT 1";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new AuthException("Erreur vérification nom d'utilisateur", e);
        }
    }

    public boolean existsByEmail(String email) {
        if (email == null || email.isBlank()) return false;
        String sql = "SELECT 1 FROM app_user WHERE lower(email) = lower(?) LIMIT 1";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new AuthException("Erreur vérification e-mail", e);
        }
    }
}
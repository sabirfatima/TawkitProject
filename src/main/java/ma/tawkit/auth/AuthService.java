package ma.tawkit.auth;

import java.sql.SQLException;
import java.util.Optional;

public class AuthService {
    public static final int MAX_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 5;

    private final UserDao userDao = new UserDao();
    private final AuditService audit = new AuditService();

    public Optional<User> authenticate(String usernameOrEmail, String password) {
        if (usernameOrEmail == null || usernameOrEmail.isBlank() || password == null || password.isEmpty()) {
            return Optional.empty();
        }
        String id = usernameOrEmail.trim();
        try {
            Optional<UserDao.LoginRow> found = userDao.findForLogin(id);

            if (found.isEmpty()) {
                PasswordHasher.burnTime(password);
                audit.log(null, "LOGIN_FAILED", "app_user", "identifiant inconnu");
                return Optional.empty();
            }

            UserDao.LoginRow row = found.get();
            User user = row.user();

            if (!user.active()) {
                PasswordHasher.burnTime(password);
                audit.log(user.id(), "LOGIN_REFUSED", "app_user", "compte désactivé");
                return Optional.empty();
            }
            if (row.locked()) {
                PasswordHasher.burnTime(password);
                audit.log(user.id(), "LOGIN_BLOCKED", "app_user", "compte verrouillé");
                return Optional.empty();
            }
            if (row.lockExpired()) {
                userDao.resetFailures(user.id());
            }

            if (PasswordHasher.verify(password, row.passwordHash())) {
                userDao.resetFailures(user.id());
                audit.log(user.id(), "LOGIN_OK", "app_user", null);
                return Optional.of(user);
            }

            userDao.registerFailure(user.id(), MAX_ATTEMPTS, LOCK_MINUTES);
            audit.log(user.id(), "LOGIN_FAILED", "app_user", "mauvais mot de passe");
            return Optional.empty();

        } catch (SQLException e) {
            throw new AuthException("Erreur base de données pendant la connexion", e);
        }
    }

    public int remainingLockMinutes(String usernameOrEmail) {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) return 0;
        try {
            return userDao.findForLogin(usernameOrEmail.trim()).map(UserDao.LoginRow::lockMinutesLeft).orElse(0);
        } catch (SQLException e) {
            throw new AuthException("Erreur base de données", e);
        }
    }

    public boolean changePassword(User user, String oldPassword, String newPassword) {
        try {
            UserDao.LoginRow row = userDao.findForLogin(user.username()).orElse(null);
            if (row == null || !PasswordHasher.verify(oldPassword, row.passwordHash())) return false;
            if (!PasswordPolicy.check(newPassword).isEmpty()) return false;
            userDao.updatePassword(user.id(), PasswordHasher.hash(newPassword));
            audit.log(user.id(), "PASSWORD_CHANGED", "app_user", null);
            return true;
        } catch (SQLException e) {
            throw new AuthException("Erreur base de données", e);
        }
    }
}
package ma.tawkit.auth;

import ma.tawkit.database.DatabaseManager;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.model.UserPreference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationServiceTest {

    private static RegistrationService registrationService;
    private static AuthService authService;

    @BeforeAll
    static void setUp() {
        registrationService = new RegistrationService();
        authService = new AuthService();
        cleanUpTestUsers();
    }

    @AfterAll
    static void tearDown() {
        cleanUpTestUsers();
    }

    private static void cleanUpTestUsers() {
        String sql = "DELETE FROM app_user WHERE username LIKE 'test_reg_%' OR email LIKE 'test_reg_%'";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Test
    void shouldRegisterValidUserAndCreateDefaultPreferences() throws SQLException {
        String username = "test_reg_valid";
        String email = "test_reg_valid@salat.local";
        String password = "StrongPassword2026";

        User user = registrationService.register(username, email, password, password, null);

        assertNotNull(user);
        assertTrue(user.id() > 0);
        assertEquals(username, user.username());
        assertEquals(email, user.email());
        assertEquals(Role.USER, user.role());
        assertTrue(user.active());

        // Verify stored in DB with BCrypt hash (not plaintext)
        String sql = "SELECT password_hash, role, active FROM app_user WHERE id = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, user.id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                String hash = rs.getString("password_hash");
                assertNotNull(hash);
                assertNotEquals(password, hash);
                assertTrue(hash.startsWith("$2a$12$"), "Hash should be BCrypt with cost 12");
                assertEquals("USER", rs.getString("role"));
                assertTrue(rs.getBoolean("active"));
            }
        }

        // Verify default user_preference created
        UserPreferenceDao prefDao = new UserPreferenceDao();
        UserPreference pref = prefDao.findById(user.id());
        assertNotNull(pref, "Default user_preference must be created");
        assertEquals("fr", pref.getLanguage());
        assertEquals("light", pref.getTheme());
        assertEquals(24, pref.getTimeFormat());
        assertTrue(pref.isNotifications());
        assertEquals("RANDOM", pref.getQuoteMode());
        assertEquals(30, pref.getQuoteDurationSec());
        assertEquals(70, pref.getVolume());
        assertEquals(18, pref.getFontSize());
        assertEquals(0, pref.getHijriOffset());
    }

    @Test
    void shouldRejectInvalidUsername() {
        // Too short (< 3 chars)
        RegistrationException ex1 = assertThrows(RegistrationException.class, () ->
                registrationService.register("ab", "ab@test.local", "ValidPass123", "ValidPass123", null));
        assertEquals("register.error.username_invalid", ex1.getI18nKey());

        // Invalid characters
        RegistrationException ex2 = assertThrows(RegistrationException.class, () ->
                registrationService.register("user@name", "user@test.local", "ValidPass123", "ValidPass123", null));
        assertEquals("register.error.username_invalid", ex2.getI18nKey());
    }

    @Test
    void shouldRejectInvalidEmail() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_inv_em", "not-an-email", "ValidPass123", "ValidPass123", null));
        assertEquals("register.error.email_invalid", ex.getI18nKey());
    }

    @Test
    void shouldRejectPasswordShorterThan8Characters() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_short", "short@test.local", "Pass1", "Pass1", null));
        assertEquals("auth.password.tooShort", ex.getI18nKey());
    }

    @Test
    void shouldRejectPasswordLongerThan72Characters() {
        String longPass = "A1" + "a".repeat(75);
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_long", "long@test.local", longPass, longPass, null));
        assertEquals("auth.password.tooLong", ex.getI18nKey());
    }

    @Test
    void shouldRejectPasswordWithoutLetter() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_nodig", "nodig@test.local", "1234567890", "1234567890", null));
        assertEquals("auth.password.needLetter", ex.getI18nKey());
    }

    @Test
    void shouldRejectPasswordWithoutDigit() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_nolet", "nolet@test.local", "abcdefghij", "abcdefghij", null));
        assertEquals("auth.password.needDigit", ex.getI18nKey());
    }

    @Test
    void shouldRejectCommonPassword() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_common", "common@test.local", "password1", "password1", null));
        assertEquals("auth.password.tooCommon", ex.getI18nKey());
    }

    @Test
    void shouldRejectPasswordConfirmationMismatch() {
        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register("test_reg_mismatch", "mis@test.local", "ValidPass123", "DifferentPass123", null));
        assertEquals("register.error.password_mismatch", ex.getI18nKey());
    }

    @Test
    void shouldRejectDuplicateUsername() {
        String username = "test_reg_dup_u";
        String email1 = "test_reg_dup1@salat.local";
        String email2 = "test_reg_dup2@salat.local";
        String pass = "ValidPass123";

        registrationService.register(username, email1, pass, pass, null);

        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register(username, email2, pass, pass, null));
        assertEquals("register.error.username_exists", ex.getI18nKey());

        // Case-insensitive check
        RegistrationException exUpper = assertThrows(RegistrationException.class, () ->
                registrationService.register(username.toUpperCase(), email2, pass, pass, null));
        assertEquals("register.error.username_exists", exUpper.getI18nKey());
    }

    @Test
    void shouldRejectDuplicateEmail() {
        String user1 = "test_reg_dup_e1";
        String user2 = "test_reg_dup_e2";
        String email = "test_reg_dup_email@salat.local";
        String pass = "ValidPass123";

        registrationService.register(user1, email, pass, pass, null);

        RegistrationException ex = assertThrows(RegistrationException.class, () ->
                registrationService.register(user2, email, pass, pass, null));
        assertEquals("register.error.email_exists", ex.getI18nKey());

        // Case-insensitive check
        RegistrationException exUpper = assertThrows(RegistrationException.class, () ->
                registrationService.register(user2, email.toUpperCase(), pass, pass, null));
        assertEquals("register.error.email_exists", exUpper.getI18nKey());
    }

    @Test
    void shouldAlwaysAssignRoleUser() {
        String username = "test_reg_role";
        String email = "test_reg_role@salat.local";
        String pass = "ValidPass123";

        User user = registrationService.register(username, email, pass, pass, null);
        assertEquals(Role.USER, user.role());
    }

    @Test
    void shouldAllowLoginAfterRegistration() {
        String username = "test_reg_auth";
        String email = "test_reg_auth@salat.local";
        String pass = "ValidPass123";

        User registered = registrationService.register(username, email, pass, pass, null);
        assertNotNull(registered);

        // Login using username
        Optional<User> loggedInByUsername = authService.authenticate(username, pass);
        assertTrue(loggedInByUsername.isPresent(), "User should be able to log in with username");
        assertEquals(registered.id(), loggedInByUsername.get().id());
        assertEquals(Role.USER, loggedInByUsername.get().role());

        // Login using email
        Optional<User> loggedInByEmail = authService.authenticate(email, pass);
        assertTrue(loggedInByEmail.isPresent(), "User should be able to log in with email");
        assertEquals(registered.id(), loggedInByEmail.get().id());
    }
}
package ma.tawkit.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecurityTest {

    @Test
    void hashIsVerifiedAndNotPlainText() {
        String hash = PasswordHasher.hash("Secret123");
        assertNotEquals("Secret123", hash);
        assertTrue(PasswordHasher.verify("Secret123", hash));
        assertFalse(PasswordHasher.verify("Autre123", hash));
    }

    @Test
    void verifyReturnsFalseOnMalformedHash() {
        assertFalse(PasswordHasher.verify("Secret123", "pas-un-hash"));
    }

    @Test
    void policyAcceptsStrongPassword() {
        assertTrue(PasswordPolicy.check("Tawkit2026x").isEmpty());
    }

    @Test
    void policyRejectsWeakPasswords() {
        assertTrue(PasswordPolicy.check("abc").contains("auth.password.tooShort"));
        assertTrue(PasswordPolicy.check("abcdefghij").contains("auth.password.needDigit"));
        assertTrue(PasswordPolicy.check("1234567890").contains("auth.password.needLetter"));
        assertTrue(PasswordPolicy.check("password1").contains("auth.password.tooCommon"));
        assertFalse(PasswordPolicy.check(null).isEmpty());
    }

    @Test
    void onlyAdminRolesAreAdmin() {
        assertTrue(Role.SUPER_ADMIN.isAdmin());
        assertTrue(Role.ADMIN.isAdmin());
        assertFalse(Role.USER.isAdmin());
    }

    @Test
    void sessionManagerTracksCurrentUser() {
        SessionManager.logout();
        assertFalse(SessionManager.isLoggedIn());

        SessionManager.setCurrentUser(new User(1, "admin", "a@b.c", Role.ADMIN, null, true));
        assertTrue(SessionManager.isLoggedIn());
        assertTrue(SessionManager.isAdmin());
        assertTrue(SessionManager.hasRole(Role.ADMIN, Role.SUPER_ADMIN));
        assertFalse(SessionManager.hasRole(Role.USER));

        SessionManager.logout();
        assertNull(SessionManager.getCurrentUser());
    }
}

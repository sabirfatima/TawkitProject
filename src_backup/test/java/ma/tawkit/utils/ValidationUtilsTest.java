
package ma.tawkit.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidationUtilsTest {

    @Test
    void shouldAcceptValidEmail() {
        assertTrue(ValidationUtils.isValidEmail("user@example.com"));
    }

    @Test
    void shouldRejectInvalidEmail() {
        assertFalse(ValidationUtils.isValidEmail("invalid-email"));
    }

    @Test
    void shouldRejectNullEmail() {
        assertFalse(ValidationUtils.isValidEmail(null));
    }

    @Test
    void shouldAcceptValidUsername() {
        assertTrue(ValidationUtils.isValidUsername("user_123"));
    }

    @Test
    void shouldRejectUsernameTooShort() {
        assertFalse(ValidationUtils.isValidUsername("ab"));
    }

    @Test
    void shouldRejectNullUsername() {
        assertFalse(ValidationUtils.isValidUsername(null));
    }

    @Test
    void shouldAcceptStrongPassword() {
        assertTrue(ValidationUtils.isStrongPassword("Tawkit@2026"));
    }

    @Test
    void shouldRejectWeakPassword() {
        assertFalse(ValidationUtils.isStrongPassword("password"));
    }

    @Test
    void shouldReturnCorrectPasswordStrength() {
        assertEquals(
                "WEAK",
                ValidationUtils.getPasswordStrength("abc")
        );

        assertEquals(
                "MEDIUM",
                ValidationUtils.getPasswordStrength("password123")
        );

        assertEquals(
                "STRONG",
                ValidationUtils.getPasswordStrength("Tawkit@2026")
        );
    }
}

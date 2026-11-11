
package ma.tawkit.utils;

import java.util.regex.Pattern;

public final class ValidationUtils {

    private ValidationUtils() {
        // Prevent instantiation
    }

    // Email format validation
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
            );

    // Username: 3 to 20 characters, letters, numbers and underscore
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9_]{3,20}$");

    /**
     * Checks whether an email address has a valid format.
     */
    public static boolean isValidEmail(String email) {
        return email != null &&
                EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Checks whether a username is valid.
     */
    public static boolean isValidUsername(String username) {
        return username != null &&
                USERNAME_PATTERN.matcher(username).matches();
    }

    /**
     * Checks whether a password meets all security requirements.
     * Minimum 8 characters, uppercase, lowercase, digit and special character.
     */
    public static boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }

        boolean hasUppercase = password.matches(".*[A-Z].*");
        boolean hasLowercase = password.matches(".*[a-z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        boolean hasSpecialCharacter =
                password.matches(".*[^A-Za-z0-9].*");

        return hasUppercase &&
                hasLowercase &&
                hasDigit &&
                hasSpecialCharacter;
    }

    /**
     * Returns the password strength level.
     */
    public static String getPasswordStrength(String password) {

        if (password == null || password.isEmpty()) {
            return "WEAK";
        }

        int score = 0;

        if (password.length() >= 8) score++;
        if (password.length() >= 12) score++;
        if (password.matches(".*[A-Z].*")) score++;
        if (password.matches(".*[a-z].*")) score++;
        if (password.matches(".*\\d.*")) score++;
        if (password.matches(".*[^A-Za-z0-9].*")) score++;

        if (score <= 2) {
            return "WEAK";
        } else if (score <= 4) {
            return "MEDIUM";
        } else {
            return "STRONG";
        }
    }
}

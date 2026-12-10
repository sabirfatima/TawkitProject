
package ma.tawkit.utils;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ValidationUtils {

    private ValidationUtils() {
        // Prevent instantiation
    }

    /** Longueur maximale de l'email (colonne app_user.email = VARCHAR(120)). */
    public static final int EMAIL_MAX_LENGTH = 120;

    /** Mot de passe : longueur imposée. Modifier ces 2 constantes suffit. */
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 8;

    // Partie locale : lettres/chiffres séparés par un seul . _ + ou -
    // (refuse « , ; .. » et un point/tiret au début ou à la fin)
    private static final Pattern EMAIL_LOCAL =
            Pattern.compile("^[A-Za-z0-9]+([._+-][A-Za-z0-9]+)*$");

    // Un label de domaine : lettres/chiffres/tirets, sans tiret au début ni à la fin
    private static final Pattern DOMAIN_LABEL =
            Pattern.compile("^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?$");

    // Extensions autorisées : tous les pays (ma, fr, de...) + les extensions courantes
    private static final Set<String> TLDS = new HashSet<>();

    static {
        for (String c : Locale.getISOCountries()) {
            TLDS.add(c.toLowerCase(Locale.ROOT));
        }
        for (String t : new String[]{
                "com", "net", "org", "edu", "gov", "info", "biz", "int", "mil",
                "io", "co", "me", "dev", "app", "tech", "online", "site", "xyz",
                "ai", "cloud", "pro", "name", "mobi", "club", "shop", "store",
                "email", "live", "school", "academy", "local"}) {
            TLDS.add(t);
        }
    }

    // Username: 3 to 20 characters, letters, numbers and underscore
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9_]{3,20}$");

    /**
     * Checks whether an email address has a valid format.
     */
    public static boolean isValidEmail(String email) {
        return email != null && emailError(email) == null;
    }

    /**
     * Valide strictement un email.
     * @return null si l'email est valide, sinon le message d'erreur à afficher.
     */
    public static String emailError(String raw) {

        if (raw == null || raw.isBlank()) {
            return "L'adresse email est obligatoire.";
        }

        String email = raw.trim();

        if (email.length() > EMAIL_MAX_LENGTH) {
            return "L'adresse email est trop longue (" + EMAIL_MAX_LENGTH + " caractères maximum).";
        }
        if (email.chars().anyMatch(Character::isWhitespace)) {
            return "L'adresse email ne doit pas contenir d'espace.";
        }

        int at = email.indexOf('@');
        if (at < 0) {
            return "L'adresse email doit contenir « @ » (ex. nom@gmail.com).";
        }
        if (at != email.lastIndexOf('@')) {
            return "L'adresse email ne doit contenir qu'un seul « @ ».";
        }

        String local = email.substring(0, at);
        String domain = email.substring(at + 1);

        if (local.isEmpty() || local.length() > 64 || !EMAIL_LOCAL.matcher(local).matches()) {
            return "La partie avant « @ » est invalide : lettres, chiffres et . _ - + seulement, "
                    + "sans virgule, point-virgule ni signes répétés.";
        }

        if (domain.isEmpty() || !domain.contains(".")) {
            return "Le domaine est invalide (ex. gmail.com).";
        }

        String[] labels = domain.split("\\.", -1);
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || !DOMAIN_LABEL.matcher(label).matches()) {
                return "Le domaine de l'email est invalide (ex. gmail.com).";
            }
        }

        String tld = labels[labels.length - 1].toLowerCase(Locale.ROOT);
        if (!tld.matches("[a-z]{2,24}") || !TLDS.contains(tld)) {
            return "L'extension « ." + tld + " » n'existe pas (ex. .com, .ma, .fr).";
        }

        return null;
    }

    /**
     * Valide le mot de passe d'un compte Super Admin.
     * @return null si accepté, sinon le message d'erreur à afficher.
     */
    public static String passwordError(String pw) {

        if (pw == null || pw.isEmpty()) {
            return "Le mot de passe est obligatoire.";
        }
        if (pw.chars().anyMatch(Character::isWhitespace)) {
            return "Le mot de passe ne doit pas contenir d'espace.";
        }
        if (pw.length() < PASSWORD_MIN_LENGTH || pw.length() > PASSWORD_MAX_LENGTH) {
            return PASSWORD_MIN_LENGTH == PASSWORD_MAX_LENGTH
                    ? "Le mot de passe doit contenir exactement " + PASSWORD_MAX_LENGTH + " caractères."
                    : "Le mot de passe doit contenir entre " + PASSWORD_MIN_LENGTH
                            + " et " + PASSWORD_MAX_LENGTH + " caractères.";
        }
        if (pw.chars().noneMatch(Character::isLetter)) {
            return "Le mot de passe doit contenir au moins une lettre.";
        }
        if (pw.chars().noneMatch(Character::isDigit)) {
            return "Le mot de passe doit contenir au moins un chiffre.";
        }
        return null;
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

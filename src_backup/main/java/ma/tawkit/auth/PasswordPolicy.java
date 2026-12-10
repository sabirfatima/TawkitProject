package ma.tawkit.auth;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class PasswordPolicy {
    private static final Set<String> COMMON = Set.of(
            "12345678", "123456789", "password", "password1", "azerty123", "qwerty123",
            "motdepasse", "admin123", "admin@123", "00000000", "11111111");

    private PasswordPolicy() {}

    /** Liste vide = mot de passe accepté. Sinon, des clés à traduire avec I18n. */
    public static List<String> check(String pw) {
        List<String> problems = new ArrayList<>();
        if (pw == null || pw.length() < 8) problems.add("auth.password.tooShort");
        if (pw != null && pw.length() > 72) problems.add("auth.password.tooLong");
        if (pw != null && pw.chars().noneMatch(Character::isLetter)) problems.add("auth.password.needLetter");
        if (pw != null && pw.chars().noneMatch(Character::isDigit)) problems.add("auth.password.needDigit");
        if (pw != null && COMMON.contains(pw.toLowerCase())) problems.add("auth.password.tooCommon");
        return problems;
    }
}
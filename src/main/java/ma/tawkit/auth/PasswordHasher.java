package ma.tawkit.auth;

import org.mindrot.jbcrypt.BCrypt;

public final class PasswordHasher {
    private static final int COST = 12;

    private PasswordHasher() {}

    private static final class Holder {
        static final String DUMMY = BCrypt.hashpw("mot-de-passe-factice", BCrypt.gensalt(COST));
    }

    public static String hash(String plain) {
        return BCrypt.hashpw(plain, BCrypt.gensalt(COST));
    }

    public static boolean verify(String plain, String hash) {
        try {
            return BCrypt.checkpw(plain, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static void burnTime(String plain) {
        BCrypt.checkpw(plain, Holder.DUMMY);
    }
}
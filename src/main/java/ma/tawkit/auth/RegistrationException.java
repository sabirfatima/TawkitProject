package ma.tawkit.auth;

public class RegistrationException extends RuntimeException {

    private final String i18nKey;

    public RegistrationException(String i18nKey) {
        super(i18nKey);
        this.i18nKey = i18nKey;
    }

    public RegistrationException(String i18nKey, Throwable cause) {
        super(i18nKey, cause);
        this.i18nKey = i18nKey;
    }

    public String getI18nKey() {
        return i18nKey;
    }
}
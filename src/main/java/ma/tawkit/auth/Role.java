package ma.tawkit.auth;

public enum Role {
    SUPER_ADMIN, USER;

    public boolean isAdmin() {
        return this == SUPER_ADMIN;
    }
}
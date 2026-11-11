package ma.tawkit.auth;

public record User(int id, String username, String email, Role role, Integer cityId, boolean active) {
}
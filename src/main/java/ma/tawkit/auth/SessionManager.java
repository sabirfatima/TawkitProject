package ma.tawkit.auth;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SessionManager {
    private static volatile User currentUser;
    private static final List<Consumer<User>> listeners = new CopyOnWriteArrayList<>();

    private SessionManager() {}

    public static void setCurrentUser(User user) {
        currentUser = user;
        listeners.forEach(l -> l.accept(user));
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    /** Visiteur : personne n'est connecté (accès limité à la page d'accueil). */
    public static boolean isGuest() {
        return currentUser == null;
    }

    public static boolean hasRole(Role... roles) {
        User u = currentUser;
        if (u == null) return false;
        for (Role r : roles) if (u.role() == r) return true;
        return false;
    }

    public static boolean isAdmin() {
        return currentUser != null && currentUser.role().isAdmin();
    }

    public static void logout() {
        setCurrentUser(null);
    }

    public static void addListener(Consumer<User> l) {
        listeners.add(l);
    }
}
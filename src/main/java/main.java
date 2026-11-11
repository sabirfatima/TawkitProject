import ma.tawkit.auth.AuthService;

public class Main {
    public static void main(String[] args) {
        var user = new AuthService().authenticate("admin", "Admin@123");
        System.out.println(user.isPresent() ? "Connecté : " + user.get() : "Refusé");
    }
}
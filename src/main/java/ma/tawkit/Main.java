<<<<<<<< HEAD:src/main/java/ma/tawkit/Main.java
package ma.tawkit;

import ma.tawkit.database.DatabaseConnection;
========
import ma.tawkit.auth.AuthService;
>>>>>>>> main:src/main/java/main.java

public class Main {

    public static void main(String[] args) {
        var user = new AuthService().authenticate("admin", "Admin@123");
        System.out.println(user.isPresent() ? "Connecté : " + user.get() : "Refusé");
    }
}
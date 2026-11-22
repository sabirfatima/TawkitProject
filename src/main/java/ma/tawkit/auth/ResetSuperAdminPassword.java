
package ma.tawkit.auth;

import java.io.Console;
import java.util.Arrays;
import java.util.Optional;

public class ResetSuperAdminPassword {

    public static void main(String[] args) throws Exception {

        Console console = System.console();

        if (console == null) {
            System.out.println("Veuillez lancer depuis CMD.");
            return;
        }

        UserDao dao = new UserDao();

        Optional<User> account = dao.findById(1);

        if (account.isEmpty() || account.get().role() != Role.SUPER_ADMIN) {
            System.out.println("Compte SUPER_ADMIN introuvable.");
            return;
        }

        char[] first = console.readPassword("Nouveau mot de passe : ");
        char[] second = console.readPassword("Confirmer le mot de passe : ");

        try {
            String password = new String(first);

            if (!password.equals(new String(second))) {
                System.out.println("Les mots de passe ne correspondent pas.");
                return;
            }

            if (!PasswordPolicy.check(password).isEmpty()) {
                System.out.println("Mot de passe invalide.");
                System.out.println("Minimum 8 caractères, une lettre et un chiffre.");
                return;
            }

            dao.updatePassword(1, PasswordHasher.hash(password));
            dao.resetFailures(1);

            System.out.println("Mot de passe SUPER_ADMIN modifié avec succès.");

        } finally {
            Arrays.fill(first, '\0');
            Arrays.fill(second, '\0');
        }
    }
}

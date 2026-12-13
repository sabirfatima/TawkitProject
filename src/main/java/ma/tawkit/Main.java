package ma.tawkit;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.ui.admin.AdminFrame;
import ma.tawkit.ui.login.LoginDialog;
import ma.tawkit.ui.superadmin.SuperAdminFrame;

import ma.tawkit.ui.user.UserFrame;

import javax.swing.*;
import java.util.Optional;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::start);
    }

    /**
     * Point d'entrée de l'application (et retour après une déconnexion) :
     * on ouvre toujours la page d'accueil en mode visiteur, sans connexion obligatoire.
     * Le bouton « Se connecter » du header ouvre ensuite la fenêtre de connexion.
     */
    public static void start() {
        SessionManager.logout();

        UserFrame[] holder = new UserFrame[1];
        holder[0] = UserFrame.guest(() -> requestLogin(holder[0]));
        holder[0].setVisible(true);
    }

    /** Ouvre la connexion au-dessus de la fenêtre visiteur ; si elle réussit, la remplace par l'espace du rôle. */
    private static void requestLogin(UserFrame guestFrame) {
        Optional<User> user = LoginDialog.showDialog(guestFrame);
        if (user.isEmpty()) {
            return;   // annulé : on reste en visiteur
        }
        guestFrame.dispose();
        openSpaceFor(user.get());
    }

    private static void openSpaceFor(User user) {
        switch (user.role()) {
            case SUPER_ADMIN -> new SuperAdminFrame().setVisible(true);
            case ADMIN -> new AdminFrame().setVisible(true);
            case USER -> new UserFrame().setVisible(true);
        }
    }
}

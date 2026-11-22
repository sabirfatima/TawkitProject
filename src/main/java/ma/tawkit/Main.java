
package ma.tawkit;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.User;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.ui.admin.AdminFrame;
import ma.tawkit.ui.home.HomePanel;
import ma.tawkit.ui.login.LoginDialog;
import ma.tawkit.ui.superadmin.SuperAdminFrame;

import javax.swing.*;
import java.util.Optional;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::start);
    }

    private static void start() {

        Optional<User> user = LoginDialog.showDialog(null);

        if (user.isEmpty()) {
            DatabaseManager.closePool();
            return;
        }

        User currentUser = user.get();

        if (currentUser.role() == Role.SUPER_ADMIN) {

            // Interface du SUPER_ADMIN
            new SuperAdminFrame().setVisible(true);

        } else if (currentUser.role() == Role.ADMIN) {

            // Interface ADMIN actuelle : inchangée
            new AdminFrame().setVisible(true);

        } else {

            // Interface utilisateur normale
            openHome();
        }
    }

    private static void openHome() {

        JFrame frame = new JFrame("Tawkit Salat");

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1000, 700);
        frame.setMinimumSize(new java.awt.Dimension(800, 600));
        frame.setLocationRelativeTo(null);

        HomePanel homePanel = new HomePanel(() -> {
            frame.dispose();
            SwingUtilities.invokeLater(Main::start);
        });

        frame.setContentPane(homePanel);
        frame.setVisible(true);
    }
}

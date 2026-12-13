
package ma.tawkit;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.User;
import ma.tawkit.database.DatabaseManager;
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

    public static void start() {

        Optional<User> user = LoginDialog.showDialog(null);

        if (user.isEmpty()) {
            DatabaseManager.closePool();
            return;
        }

        User currentUser = user.get();

        switch (currentUser.role()) {
            case SUPER_ADMIN -> new SuperAdminFrame().setVisible(true);
            case ADMIN -> new AdminFrame().setVisible(true);
            case USER -> new UserFrame().setVisible(true);
        }
    }
}

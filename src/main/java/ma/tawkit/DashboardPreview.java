package ma.tawkit;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.ui.user.UserFrame;

import javax.swing.SwingUtilities;

public final class DashboardPreview {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            User previewUser = new User(
                0,
                "preview",
                "preview@local",
                Role.USER,
                null,
                true
            );

            SessionManager.setCurrentUser(previewUser);

            UserFrame frame = new UserFrame(() -> System.exit(0));
            frame.setVisible(true);
        });
    }
}

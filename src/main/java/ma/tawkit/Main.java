
package ma.tawkit;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.UserPreference;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.admin.AdminFrame;
import ma.tawkit.ui.login.LoginDialog;
import ma.tawkit.ui.superadmin.SuperAdminFrame;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.UserFrame;

import javax.swing.*;
import java.sql.SQLException;
import java.util.Optional;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::start);
    }

    public static void start() {
        // Open the user interface directly without authentication.
        openUserFrame();
    }

    private static void restoreUserPreferences(User user) {
        if (user == null) {
            return;
        }

        try {
            UserPreference pref = new UserPreferenceDao().findById(user.id());

            if (pref == null) {
                return;
            }

            String language = pref.getLanguage();

            if (language != null &&
                    (language.equals("fr") ||
                     language.equals("en") ||
                     language.equals("ar"))) {
                I18n.setLanguage(language);
            }

            String theme = pref.getTheme();

            if ("dark".equalsIgnoreCase(theme)) {
                ThemeManager.setTheme(ThemeManager.Theme.DARK);
            } else if ("light".equalsIgnoreCase(theme)) {
                ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
            }

        } catch (SQLException e) {
            System.err.println(
                    "Impossible de charger les préférences utilisateur : "
                    + e.getMessage()
            );
        }
    }

    private static void openUserFrame() {
        new UserFrame(() -> {
            // Do not restart Main, because Main now opens the user
            // interface directly without a login dialog.
        }).setVisible(true);
    }
}

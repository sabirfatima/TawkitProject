package ma.tawkit;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BaseFrame;
import ma.tawkit.ui.home.HomePanel;
import ma.tawkit.ui.login.LoginDialog;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.SwingUtilities;
import java.util.Optional;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::start);
    }

    private static void start() {
        ThemeManager.setTheme(ThemeManager.Theme.LIGHT);
        I18n.setLanguage("fr");

        Optional<User> user = LoginDialog.showDialog(null);
        if (user.isEmpty()) {
            shutdown();
            return;
        }
        showHome();
    }

    private static void showHome() {
        BaseFrame frame = new BaseFrame(I18n.get("app.title"));
        frame.setDefaultCloseOperation(BaseFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                frame.dispose();
                shutdown();
            }
        });
        frame.setContentPane(new HomePanel(() -> {
            frame.dispose();
            start();   // retour à l'écran de connexion
        }));
        frame.setVisible(true);
    }

    private static void shutdown() {
        DatabaseManager.closePool();
        System.exit(0);
    }
}

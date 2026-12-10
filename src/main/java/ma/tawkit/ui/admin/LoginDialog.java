
package ma.tawkit.ui.admin;

import ma.tawkit.auth.AuthService;
import ma.tawkit.auth.Role;
import ma.tawkit.auth.User;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;

public class LoginDialog extends JDialog {

    private final AuthService authService = new AuthService();

    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);

    private User authenticatedUser;

    public LoginDialog() {
        setTitle("Tawkit - Connexion Admin");
        setModal(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(430, 350);
        setLocationRelativeTo(null);
        setResizable(false);

        initializeUI();
    }

    private void initializeUI() {

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(30, 35, 30, 35));
        mainPanel.setBackground(ThemeManager.getColor("background"));

        JLabel title = new JLabel("TAWKIT ADMIN");
        title.setFont(new Font("Arial", Font.BOLD, 24));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel("Connectez-vous à votre espace");
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel usernameLabel = new JLabel("Identifiant ou email");
        usernameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        usernameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35));
        usernameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel passwordLabel = new JLabel("Mot de passe");
        passwordLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        passwordField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35));
        passwordField.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton loginButton = new JButton("Se connecter");
        loginButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        loginButton.setBackground(ThemeManager.getColor("primary"));
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);

        loginButton.addActionListener(e -> login());

        getRootPane().setDefaultButton(loginButton);

        mainPanel.add(title);
        mainPanel.add(Box.createVerticalStrut(8));
        mainPanel.add(subtitle);
        mainPanel.add(Box.createVerticalStrut(25));

        mainPanel.add(usernameLabel);
        mainPanel.add(Box.createVerticalStrut(5));
        mainPanel.add(usernameField);

        mainPanel.add(Box.createVerticalStrut(15));

        mainPanel.add(passwordLabel);
        mainPanel.add(Box.createVerticalStrut(5));
        mainPanel.add(passwordField);

        mainPanel.add(Box.createVerticalStrut(25));
        mainPanel.add(loginButton);

        setContentPane(mainPanel);
    }

    private void login() {

        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez remplir tous les champs.",
                    "Champs obligatoires",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {
            var result = authService.authenticate(username, password);

            if (result.isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "Identifiant ou mot de passe incorrect.",
                        "Connexion refusée",
                        JOptionPane.ERROR_MESSAGE
                );
                passwordField.setText("");
                return;
            }

            User user = result.get();

            if (!user.role().isAdmin()) {
                JOptionPane.showMessageDialog(
                        this,
                        "Accès réservé aux administrateurs.",
                        "Accès interdit",
                        JOptionPane.ERROR_MESSAGE
                );
                passwordField.setText("");
                return;
            }

            authenticatedUser = user;
            dispose();

        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erreur pendant la connexion : " + ex.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public User showDialog() {
        setVisible(true);
        return authenticatedUser;
    }
}

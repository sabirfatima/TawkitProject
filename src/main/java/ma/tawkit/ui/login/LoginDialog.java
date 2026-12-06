package ma.tawkit.ui.login;

import ma.tawkit.auth.AuthException;
import ma.tawkit.auth.AuthService;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.util.Optional;

/**
 * Écran de connexion : identifiant, mot de passe, choix de langue et de thème.
 * Les messages d'erreur sont volontairement neutres (on ne révèle ni si le
 * compte existe, ni s'il est bloqué).
 */
public class LoginDialog extends JDialog {

    private record Lang(String code, String key) {
        @Override
        public String toString() {
            return I18n.get(key);
        }
    }

    private static final Lang[] LANGS = {
            new Lang("fr", "language.french"),
            new Lang("en", "language.english"),
            new Lang("ar", "language.arabic")
    };

    private final AuthService authService;
    private final BasePanel root = new BasePanel();

    private final JLabel titleLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel userLabel = new JLabel();
    private final JLabel passLabel = new JLabel();
    private final JLabel languageLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");
    private final JTextField userField = new JTextField(20);
    private final JPasswordField passField = new JPasswordField(20);
    private final JButton loginButton = new JButton();
    private final JButton exitButton = new JButton();
    private final JButton registerButton = new JButton();
    private final JButton themeButton = new JButton();
    private final JComboBox<Lang> languageBox = new JComboBox<>(LANGS);

    private final Runnable languageListener =
            () -> SwingUtilities.invokeLater(this::refreshTexts);

    private User authenticatedUser;
    private boolean updatingCombo = false;

    public LoginDialog(Frame owner) {
        this(owner, new AuthService());
    }

    public LoginDialog(Frame owner, AuthService authService) {
        super(owner, true);
        this.authService = authService;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        buildUi();
        refreshTexts();
        I18n.addLanguageChangeListener(languageListener);
        pack();
        setMinimumSize(new Dimension(440, getHeight()));
        setLocationRelativeTo(owner);
    }

    /** Affiche la boîte de dialogue (bloquante) et retourne l'utilisateur connecté, s'il y en a un. */
    public static Optional<User> showDialog(Frame owner) {
        LoginDialog dialog = new LoginDialog(owner);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.authenticatedUser);
    }

    public Optional<User> getAuthenticatedUser() {
        return Optional.ofNullable(authenticatedUser);
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        root.setLayout(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(20, 28, 20, 28));

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 22f));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(4, 0, 4, 0);

        int row = 0;
        c.gridy = row++; c.insets = new Insets(0, 0, 16, 0);
        root.add(titleLabel, c);

        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(userLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(userField, c);

        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(passLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(passField, c);

        messageLabel.setForeground(new Color(190, 50, 50));
        c.gridy = row++; root.add(messageLabel, c);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
        buttons.setOpaque(false);
        buttons.add(loginButton);
        buttons.add(exitButton);
        c.insets = new Insets(8, 0, 6, 0);
        c.gridy = row++; root.add(buttons, c);

        registerButton.setFocusPainted(false);
        registerButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.insets = new Insets(0, 0, 12, 0);
        c.gridy = row++; root.add(registerButton, c);

        JPanel options = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        options.setOpaque(false);
        options.add(languageLabel);
        options.add(languageBox);
        options.add(themeButton);
        c.insets = new Insets(0, 0, 0, 0);
        c.gridy = row; root.add(options, c);

        setContentPane(root);
        getRootPane().setDefaultButton(loginButton);

        loginButton.addActionListener(e -> doLogin());
        exitButton.addActionListener(e -> dispose());
        registerButton.addActionListener(e -> openRegister());
        themeButton.addActionListener(e -> {
            ThemeManager.toggleTheme();
            refreshTheme();
        });
        languageBox.addActionListener(e -> {
            if (updatingCombo) return;
            Lang selected = (Lang) languageBox.getSelectedItem();
            if (selected != null) I18n.setLanguage(selected.code());
        });
    }

    private void openRegister() {
        RegisterDialog dialog = new RegisterDialog(this);
        dialog.setVisible(true);
        dialog.getRegisteredUsername().ifPresent(username -> {
            userField.setText(username);
            passField.setText("");
            passField.requestFocusInWindow();
            messageLabel.setForeground(ThemeManager.getColor("primary"));
            messageLabel.setText(I18n.get("register.success"));
        });
    }

    /** Met à jour tous les textes et la direction (RTL pour l'arabe). */
    private void refreshTexts() {
        setTitle(I18n.get("app.title") + " - " + I18n.get("login.title"));
        titleLabel.setText(I18n.get("login.title"));
        userLabel.setText(I18n.get("login.username"));
        passLabel.setText(I18n.get("login.password"));
        loginButton.setText(I18n.get("login.button"));
        exitButton.setText(I18n.get("common.exit"));
        registerButton.setText(I18n.get("login.register"));
        languageLabel.setText(I18n.get("common.language"));
        themeButton.setText(I18n.get("common.theme") + " : "
                + I18n.get(ThemeManager.isDarkMode() ? "theme.dark" : "theme.light"));
        messageLabel.setText(" ");
        for (JButton b : new JButton[]{loginButton, exitButton, registerButton, themeButton}) ThemeManager.styleButton(b);

        updatingCombo = true;
        for (Lang l : LANGS) {
            if (l.code().equals(I18n.getCurrentLanguage())) languageBox.setSelectedItem(l);
        }
        languageBox.repaint();
        updatingCombo = false;

        ComponentOrientation o = I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;
        applyComponentOrientation(o);
        userField.setHorizontalAlignment(I18n.isRightToLeft() ? JTextField.RIGHT : JTextField.LEFT);
        passField.setHorizontalAlignment(I18n.isRightToLeft() ? JTextField.RIGHT : JTextField.LEFT);
        revalidate();
        repaint();
    }

    private void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this);
        root.refreshTheme();
        refreshTexts();
    }

    // --------------------------------------------------------------- Login

    private void doLogin() {
        String username = userField.getText().trim();
        char[] chars = passField.getPassword();
        String password = new String(chars);
        java.util.Arrays.fill(chars, '\0');

        if (username.isEmpty() || password.isEmpty()) {
            showError(I18n.get("login.empty"));
            return;
        }

        setBusy(true);
        messageLabel.setForeground(ThemeManager.getColor("text"));
        messageLabel.setText(I18n.get("login.progress"));

        new SwingWorker<Optional<User>, Void>() {
            @Override
            protected Optional<User> doInBackground() {
                return authService.authenticate(username, password);
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    Optional<User> result = get();
                    if (result.isPresent()) {
                        authenticatedUser = result.get();
                        SessionManager.setCurrentUser(authenticatedUser);
                        dispose();
                    } else {
                        passField.setText("");
                        showError(I18n.get("login.error"));
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    if (cause instanceof AuthException) {
                        showError(I18n.get("login.dberror"));
                    } else {
                        showError(I18n.get("login.error"));
                    }
                }
            }
        }.execute();
    }

    private void showError(String text) {
        messageLabel.setForeground(new Color(190, 50, 50));
        messageLabel.setText(text);
    }

    private void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        exitButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        userField.setEnabled(!busy);
        passField.setEnabled(!busy);
    }

    @Override
    public void dispose() {
        I18n.removeLanguageChangeListener(languageListener);
        super.dispose();
    }
}

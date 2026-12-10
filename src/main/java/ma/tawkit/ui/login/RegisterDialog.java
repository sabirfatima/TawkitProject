package ma.tawkit.ui.login;

import ma.tawkit.auth.RegistrationException;
import ma.tawkit.auth.RegistrationService;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CityDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.City;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Boîte de dialogue modale d'inscription pour la création d'un compte USER.
 */
public class RegisterDialog extends JDialog {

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

    private static class CityItem {
        private final City city;

        public CityItem(City city) {
            this.city = city;
        }

        public City getCity() {
            return city;
        }

        @Override
        public String toString() {
            if (city == null) {
                return I18n.get("register.no_city");
            }
            return switch (I18n.getCurrentLanguage()) {
                case "ar" -> (city.getNameAr() != null && !city.getNameAr().isBlank())
                        ? city.getNameAr() : city.getNameFr();
                case "en" -> (city.getNameEn() != null && !city.getNameEn().isBlank())
                        ? city.getNameEn() : city.getNameFr();
                default -> city.getNameFr();
            };
        }
    }

    private final RegistrationService registrationService;
    private final BasePanel root = new BasePanel();

    private final JLabel titleLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel userLabel = new JLabel();
    private final JLabel emailLabel = new JLabel();
    private final JLabel passLabel = new JLabel();
    private final JLabel confirmPassLabel = new JLabel();
    private final JLabel cityLabel = new JLabel();
    private final JLabel languageLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");

    private final JTextField userField = new JTextField(20);
    private final JTextField emailField = new JTextField(20);
    private final JPasswordField passField = new JPasswordField(20);
    private final JPasswordField confirmPassField = new JPasswordField(20);
    private final JComboBox<CityItem> cityComboBox = new JComboBox<>();

    private final JButton registerButton = new JButton();
    private final JButton cancelButton = new JButton();
    private final JButton themeButton = new JButton();
    private final JComboBox<Lang> languageBox = new JComboBox<>(LANGS);

    private final Runnable languageListener =
            () -> SwingUtilities.invokeLater(this::refreshTexts);

    private boolean updatingCombo = false;
    private Optional<String> registeredUsername = Optional.empty();

    public RegisterDialog(Dialog owner) {
        this(owner, new RegistrationService());
    }

    public RegisterDialog(Dialog owner, RegistrationService registrationService) {
        super(owner, true);
        this.registrationService = registrationService;
        initDialog(owner);
    }

    public RegisterDialog(Frame owner) {
        this(owner, new RegistrationService());
    }

    public RegisterDialog(Frame owner, RegistrationService registrationService) {
        super(owner, true);
        this.registrationService = registrationService;
        initDialog(owner);
    }

    private void initDialog(Window owner) {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        buildUi();
        loadCities();
        refreshTexts();
        I18n.addLanguageChangeListener(languageListener);
        pack();
        setMinimumSize(new Dimension(480, getHeight()));
        setLocationRelativeTo(owner);
    }

    public Optional<String> getRegisteredUsername() {
        return registeredUsername;
    }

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

        // Username
        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(userLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(userField, c);

        // Email
        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(emailLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(emailField, c);

        // Password
        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(passLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(passField, c);

        // Confirm Password
        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(confirmPassLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(confirmPassField, c);

        // City
        c.insets = new Insets(4, 0, 2, 0);
        c.gridy = row++; root.add(cityLabel, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.gridy = row++; root.add(cityComboBox, c);

        // Message
        messageLabel.setForeground(new Color(190, 50, 50));
        c.insets = new Insets(4, 0, 8, 0);
        c.gridy = row++; root.add(messageLabel, c);

        // Action Buttons
        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
        buttons.setOpaque(false);
        buttons.add(registerButton);
        buttons.add(cancelButton);
        c.insets = new Insets(8, 0, 12, 0);
        c.gridy = row++; root.add(buttons, c);

        // Options bar (Language & Theme)
        JPanel options = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        options.setOpaque(false);
        options.add(languageLabel);
        options.add(languageBox);
        options.add(themeButton);
        c.insets = new Insets(0, 0, 0, 0);
        c.gridy = row; root.add(options, c);

        setContentPane(root);
        getRootPane().setDefaultButton(registerButton);

        registerButton.addActionListener(e -> doRegister());
        cancelButton.addActionListener(e -> dispose());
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

    private void loadCities() {
        cityComboBox.removeAllItems();
        cityComboBox.addItem(new CityItem(null));
        try {
            List<City> cities = new CityDao().findAll();
            for (City city : cities) {
                cityComboBox.addItem(new CityItem(city));
            }
        } catch (SQLException e) {
            System.err.println("Impossible de charger les villes : " + e.getMessage());
        }
    }

    private void refreshTexts() {
        setTitle(I18n.get("app.title") + " - " + I18n.get("register.title"));
        titleLabel.setText(I18n.get("register.title"));
        userLabel.setText(I18n.get("register.username"));
        emailLabel.setText(I18n.get("register.email"));
        passLabel.setText(I18n.get("register.password"));
        confirmPassLabel.setText(I18n.get("register.confirm_password"));
        cityLabel.setText(I18n.get("register.city"));
        registerButton.setText(I18n.get("register.button"));
        cancelButton.setText(I18n.get("register.cancel"));
        languageLabel.setText(I18n.get("common.language"));
        themeButton.setText(I18n.get("common.theme") + " : "
                + I18n.get(ThemeManager.isDarkMode() ? "theme.dark" : "theme.light"));
        messageLabel.setText(" ");

        for (JButton b : new JButton[]{registerButton, cancelButton, themeButton}) {
            ThemeManager.styleButton(b);
        }

        updatingCombo = true;
        for (Lang l : LANGS) {
            if (l.code().equals(I18n.getCurrentLanguage())) {
                languageBox.setSelectedItem(l);
            }
        }
        languageBox.repaint();
        cityComboBox.repaint();
        updatingCombo = false;

        ComponentOrientation o = I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;
        applyComponentOrientation(o);

        int align = I18n.isRightToLeft() ? JTextField.RIGHT : JTextField.LEFT;
        userField.setHorizontalAlignment(align);
        emailField.setHorizontalAlignment(align);
        passField.setHorizontalAlignment(align);
        confirmPassField.setHorizontalAlignment(align);

        revalidate();
        repaint();
    }

    private void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this);
        root.refreshTheme();
        refreshTexts();
    }

    private void doRegister() {
        String username = userField.getText().trim();
        String email = emailField.getText().trim();

        char[] pChars = passField.getPassword();
        char[] cpChars = confirmPassField.getPassword();
        String password = new String(pChars);
        String confirmPassword = new String(cpChars);

        Arrays.fill(pChars, '\0');
        Arrays.fill(cpChars, '\0');

        CityItem selectedCityItem = (CityItem) cityComboBox.getSelectedItem();
        Integer cityId = (selectedCityItem != null && selectedCityItem.getCity() != null)
                ? selectedCityItem.getCity().getId()
                : null;

        setBusy(true);
        messageLabel.setForeground(ThemeManager.getColor("text"));
        messageLabel.setText(I18n.get("register.progress"));

        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() {
                return registrationService.register(username, email, password, confirmPassword, cityId);
            }

            @Override
            protected void done() {
                setBusy(false);
                passField.setText("");
                confirmPassField.setText("");
                try {
                    User user = get();
                    if (user != null) {
                        registeredUsername = Optional.of(user.username());
                        JOptionPane.showMessageDialog(
                                RegisterDialog.this,
                                I18n.get("register.success"),
                                I18n.get("register.title"),
                                JOptionPane.INFORMATION_MESSAGE
                        );
                        dispose();
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    if (cause instanceof RegistrationException re) {
                        showError(I18n.get(re.getI18nKey()));
                    } else {
                        showError(I18n.get("register.error.generic"));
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
        registerButton.setEnabled(!busy);
        cancelButton.setEnabled(!busy);
        userField.setEnabled(!busy);
        emailField.setEnabled(!busy);
        passField.setEnabled(!busy);
        confirmPassField.setEnabled(!busy);
        cityComboBox.setEnabled(!busy);
    }

    @Override
    public void dispose() {
        I18n.removeLanguageChangeListener(languageListener);
        super.dispose();
    }
}
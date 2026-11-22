
package ma.tawkit.ui.superadmin;

import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.City;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public class AdminManagementPanel extends JPanel {

    private final AppUserDao userDao = new AppUserDao();
    private final CityDao cityDao = new CityDao();

    private final Color background = ThemeManager.getColor("background");
    private final Color surface = ThemeManager.getColor("surface");
    private final Color textColor = ThemeManager.getColor("text");
    private final Color borderColor = ThemeManager.getColor("border");
    private final Color primary = ThemeManager.getColor("primary");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "ID", "Nom d'utilisateur", "Email",
                            "Ville", "Statut"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField(22);

    private List<AppUser> administrators;
    private List<City> cities;

    public AdminManagementPanel() {

        setLayout(new BorderLayout(0, 20));
        setBackground(background);
        setBorder(new EmptyBorder(10, 5, 10, 5));

        add(createHeader(), BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
        add(createActionsPanel(), BorderLayout.SOUTH);

        loadData();
    }

    // ================= HEADER =================

    private JPanel createHeader() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(background);

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setBackground(background);

        JLabel title = new JLabel("Gestion des administrateurs");
        title.setFont(new Font("Arial", Font.BOLD, 25));
        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Gérer les responsables et leur affectation territoriale."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));
        subtitle.setForeground(Color.GRAY);

        titles.add(title);
        titles.add(Box.createVerticalStrut(7));
        titles.add(subtitle);

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        searchPanel.setBackground(background);

        searchField.setPreferredSize(new Dimension(220, 35));
        searchField.setToolTipText("Rechercher par nom ou email");

        JButton searchButton = createButton("Rechercher", primary);
        searchButton.addActionListener(e -> filterTable());

        searchField.addActionListener(e -> filterTable());

        JButton refreshButton = createButton("Actualiser", new Color(90, 105, 125));
        refreshButton.addActionListener(e -> loadData());

        searchPanel.add(searchField);
        searchPanel.add(searchButton);
        searchPanel.add(refreshButton);

        panel.add(titles, BorderLayout.WEST);
        panel.add(searchPanel, BorderLayout.EAST);

        return panel;
    }

    // ================= TABLE =================

    private JPanel createTablePanel() {

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(surface);
        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(borderColor),
                        new EmptyBorder(10, 10, 10, 10)
                )
        );

        table.setRowHeight(35);
        table.setFont(new Font("Arial", Font.PLAIN, 13));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setBackground(surface);
        table.setForeground(textColor);
        table.setGridColor(borderColor);
        table.setSelectionBackground(new Color(215, 225, 245));
        table.setSelectionForeground(Color.BLACK);

        table.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 13)
        );
        table.getTableHeader().setBackground(
                new Color(235, 239, 247)
        );
        table.getTableHeader().setForeground(Color.DARK_GRAY);
        table.getTableHeader().setPreferredSize(new Dimension(0, 38));

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(surface);

        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    // ================= ACTIONS =================

    private JPanel createActionsPanel() {

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        panel.setBackground(background);

        JButton addButton = createButton(
                "+ Ajouter un administrateur",
                new Color(39, 145, 100)
        );

        JButton editButton = createButton(
                "Modifier",
                primary
        );

        JButton toggleButton = createButton(
                "Activer / Désactiver",
                new Color(195, 135, 55)
        );

        addButton.addActionListener(e -> addAdministrator());
        editButton.addActionListener(e -> editAdministrator());
        toggleButton.addActionListener(e -> toggleAdministrator());

        panel.add(addButton);
        panel.add(editButton);
        panel.add(toggleButton);

        return panel;
    }

    // ================= LOAD DATA =================

    private void loadData() {

        try {

            administrators = userDao.findAllAdmins();
            cities = cityDao.findAll();

            tableModel.setRowCount(0);

            for (AppUser admin : administrators) {

                String cityName = getCityName(admin.getCityId());

                tableModel.addRow(new Object[]{
                        admin.getId(),
                        admin.getUsername(),
                        admin.getEmail(),
                        cityName,
                        admin.isActive() ? "Actif" : "Inactif"
                });
            }

        } catch (SQLException e) {

            showError("Erreur lors du chargement : " + e.getMessage());
        }
    }

    private String getCityName(Integer cityId) {

        if (cityId == null) {
            return "Non affectée";
        }

        for (City city : cities) {
            if (city.getId() == cityId) {
                return city.getNameFr();
            }
        }

        return "Ville inconnue";
    }

    // ================= SEARCH =================

    private void filterTable() {

        String keyword = searchField.getText()
                .trim()
                .toLowerCase();

        tableModel.setRowCount(0);

        if (administrators == null) {
            return;
        }

        for (AppUser admin : administrators) {

            boolean matches =
                    admin.getUsername().toLowerCase().contains(keyword)
                    || admin.getEmail().toLowerCase().contains(keyword);

            if (matches) {

                tableModel.addRow(new Object[]{
                        admin.getId(),
                        admin.getUsername(),
                        admin.getEmail(),
                        getCityName(admin.getCityId()),
                        admin.isActive() ? "Actif" : "Inactif"
                });
            }
        }
    }

    // ================= ADD =================

    private void addAdministrator() {

        JTextField usernameField = new JTextField();
        JTextField emailField = new JTextField();
        JPasswordField passwordField = new JPasswordField();

        JComboBox<City> cityCombo = createCityCombo();

        JPanel form = createForm(
                new String[]{
                        "Nom d'utilisateur",
                        "Adresse email",
                        "Mot de passe",
                        "Ville"
                },
                new JComponent[]{
                        usernameField,
                        emailField,
                        passwordField,
                        cityCombo
                }
        );

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Ajouter un administrateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            showError("Tous les champs sont obligatoires.");
            return;
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            showError("Adresse email invalide.");
            return;
        }

        if (password.length() < 8
                || !password.matches(".*[A-Za-z].*")
                || !password.matches(".*\\d.*")) {
            showError(
                    "Le mot de passe doit contenir au moins 8 caractères, "
                            + "une lettre et un chiffre."
            );
            return;
        }

        try {

            AppUser admin = new AppUser();

            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPasswordHash(
                    ma.tawkit.auth.PasswordHasher.hash(password)
            );
            admin.setRole("ADMIN");

            City selectedCity = (City) cityCombo.getSelectedItem();

            admin.setCityId(
                    selectedCity == null ? null : selectedCity.getId()
            );

            userDao.insert(admin);

            JOptionPane.showMessageDialog(
                    this,
                    "Administrateur ajouté avec succès."
            );

            loadData();

        } catch (Exception e) {

            showError("Impossible d'ajouter l'administrateur : "
                    + e.getMessage());
        }
    }

    // ================= EDIT =================

    private void editAdministrator() {

        AppUser admin = getSelectedAdministrator();

        if (admin == null) {
            return;
        }

        JTextField usernameField = new JTextField(admin.getUsername());
        JTextField emailField = new JTextField(admin.getEmail());

        JComboBox<City> cityCombo = createCityCombo();

        selectCity(cityCombo, admin.getCityId());

        JPanel form = createForm(
                new String[]{
                        "Nom d'utilisateur",
                        "Adresse email",
                        "Ville"
                },
                new JComponent[]{
                        usernameField,
                        emailField,
                        cityCombo
                }
        );

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Modifier l'administrateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        if (usernameField.getText().isBlank()
                || emailField.getText().isBlank()) {
            showError("Le nom et l'email sont obligatoires.");
            return;
        }

        if (!emailField.getText().trim().matches(
                "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            showError("Adresse email invalide.");
            return;
        }

        try {

            admin.setUsername(usernameField.getText().trim());
            admin.setEmail(emailField.getText().trim());

            City selectedCity = (City) cityCombo.getSelectedItem();

            admin.setCityId(
                    selectedCity == null ? null : selectedCity.getId()
            );

            userDao.update(admin);

            JOptionPane.showMessageDialog(
                    this,
                    "Administrateur modifié avec succès."
            );

            loadData();

        } catch (SQLException e) {

            showError("Erreur de modification : " + e.getMessage());
        }
    }

    // ================= ACTIVATE / DEACTIVATE =================

    private void toggleAdministrator() {

        AppUser admin = getSelectedAdministrator();

        if (admin == null) {
            return;
        }

        String action = admin.isActive()
                ? "désactiver"
                : "activer";

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment " + action + " ce compte ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {

            admin.setActive(!admin.isActive());

            userDao.update(admin);

            JOptionPane.showMessageDialog(
                    this,
                    "Statut modifié avec succès."
            );

            loadData();

        } catch (SQLException e) {

            showError("Erreur : " + e.getMessage());
        }
    }

    // ================= HELPERS =================

    private AppUser getSelectedAdministrator() {

        int selectedRow = table.getSelectedRow();

        if (selectedRow == -1) {
            showError("Veuillez sélectionner un administrateur.");
            return null;
        }

        int id = (int) tableModel.getValueAt(selectedRow, 0);

        for (AppUser admin : administrators) {
            if (admin.getId() == id) {
                return admin;
            }
        }

        return null;
    }

    private JComboBox<City> createCityCombo() {

        JComboBox<City> combo = new JComboBox<>();

        for (City city : cities) {
            combo.addItem(new CityOption(city));
        }

        return combo;
    }

    private void selectCity(JComboBox<City> combo, Integer cityId) {

        if (cityId == null) {
            return;
        }

        for (int i = 0; i < combo.getItemCount(); i++) {

            City city = combo.getItemAt(i);

            if (city.getId() == cityId) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private JPanel createForm(String[] labels, JComponent[] fields) {

        JPanel panel = new JPanel(new GridLayout(labels.length, 2, 10, 12));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        for (int i = 0; i < labels.length; i++) {

            panel.add(new JLabel(labels[i]));
            panel.add(fields[i]);
        }

        return panel;
    }

    private JButton createButton(String title, Color color) {

        JButton button = new JButton(title);

        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setForeground(Color.WHITE);
        button.setBackground(color);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(10, 15, 10, 15));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        return button;
    }

    private void showError(String message) {

        JOptionPane.showMessageDialog(
                this,
                message,
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }

    // Classe pour afficher le nom de la ville dans la liste déroulante

    private static class CityOption extends City {

        private final City city;

        public CityOption(City city) {
            this.city = city;
        }

        @Override
        public String toString() {
            return city.getNameFr();
        }

        @Override
        public int getId() {
            return city.getId();
        }
    }
}

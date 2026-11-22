
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.City;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UserManagementPanel extends JPanel {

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
                            "Rôle", "Ville", "Statut"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField(25);

    private List<AppUser> allUsers = new ArrayList<>();
    private List<AppUser> displayedUsers = new ArrayList<>();

    public UserManagementPanel() {
        setLayout(new BorderLayout(0, 18));
        setBackground(background);

        createInterface();
        loadUsers();
    }

    // ================= INTERFACE =================

    private void createInterface() {
        add(createTopPanel(), BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
        add(createActionsPanel(), BorderLayout.SOUTH);
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 12));
        panel.setBackground(background);

        JPanel titlePanel = new JPanel();
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.Y_AXIS));
        titlePanel.setBackground(background);

        JLabel title = new JLabel("Gestion des utilisateurs");
        title.setFont(new Font("Arial", Font.BOLD, 25));
        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Consulter, rechercher et gérer les comptes de Tawkit."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));
        subtitle.setForeground(Color.GRAY);

        titlePanel.add(title);
        titlePanel.add(Box.createVerticalStrut(6));
        titlePanel.add(subtitle);

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
        searchPanel.setBackground(background);

        JLabel searchLabel = new JLabel("Recherche : ");
        searchLabel.setForeground(textColor);

        searchField.setPreferredSize(new Dimension(280, 34));
        searchField.setFont(new Font("Arial", Font.PLAIN, 13));

        searchPanel.add(searchLabel);
        searchPanel.add(searchField);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filterUsers();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filterUsers();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filterUsers();
            }
        });

        panel.add(titlePanel, BorderLayout.NORTH);
        panel.add(searchPanel, BorderLayout.SOUTH);

        return panel;
    }

    private JScrollPane createTablePanel() {
        table.setRowHeight(32);
        table.setFont(new Font("Arial", Font.PLAIN, 12));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);

        table.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 12)
        );
        table.getTableHeader().setBackground(surface);
        table.getTableHeader().setForeground(textColor);
        table.getTableHeader().setReorderingAllowed(false);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(
                BorderFactory.createLineBorder(borderColor)
        );
        scrollPane.getViewport().setBackground(surface);

        return scrollPane;
    }

    private JPanel createActionsPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        panel.setBackground(background);

        JButton refreshButton = createButton("Actualiser");
        JButton addButton = createButton("Ajouter utilisateur");
        JButton editButton = createButton("Modifier");
        JButton statusButton = createButton("Activer / Désactiver");

        addButton.setBackground(primary);
        addButton.setForeground(Color.WHITE);

        refreshButton.addActionListener(e -> loadUsers());
        addButton.addActionListener(e -> addUser());
        editButton.addActionListener(e -> editUser());
        statusButton.addActionListener(e -> toggleUserStatus());

        panel.add(refreshButton);
        panel.add(addButton);
        panel.add(editButton);
        panel.add(statusButton);

        return panel;
    }

    private JButton createButton(String text) {
        JButton button = new JButton(text);
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(new EmptyBorder(10, 14, 10, 14));
        return button;
    }

    // ================= CHARGEMENT =================

    private void loadUsers() {
        try {
            allUsers = userDao.findAll();
            filterUsers();
        } catch (SQLException e) {
            showError("Impossible de charger les utilisateurs.", e);
        }
    }

    private void filterUsers() {
        String keyword = searchField.getText()
                .trim()
                .toLowerCase();

        displayedUsers = new ArrayList<>();
        tableModel.setRowCount(0);

        for (AppUser user : allUsers) {
            String username = user.getUsername() == null
                    ? ""
                    : user.getUsername().toLowerCase();

            String email = user.getEmail() == null
                    ? ""
                    : user.getEmail().toLowerCase();

            if (username.contains(keyword) || email.contains(keyword)) {
                displayedUsers.add(user);

                tableModel.addRow(new Object[]{
                        user.getId(),
                        user.getUsername(),
                        user.getEmail(),
                        user.getRole(),
                        getCityName(user.getCityId()),
                        user.isActive() ? "Actif" : "Inactif"
                });
            }
        }
    }

    private String getCityName(Integer cityId) {
        if (cityId == null) {
            return "Non affectée";
        }

        try {
            for (City city : cityDao.findAll()) {
                if (city.getId() == cityId) {
                    return city.getNameFr();
                }
            }
        } catch (SQLException e) {
            return "Indisponible";
        }

        return "Inconnue";
    }

    // ================= AJOUT =================

    private void addUser() {
        JTextField usernameField = new JTextField(20);
        JTextField emailField = new JTextField(20);
        JPasswordField passwordField = new JPasswordField(20);
        JComboBox<CityChoice> cityCombo = createCityCombo();

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));

        form.add(new JLabel("Nom d'utilisateur :"));
        form.add(usernameField);

        form.add(new JLabel("Email :"));
        form.add(emailField);

        form.add(new JLabel("Mot de passe :"));
        form.add(passwordField);

        form.add(new JLabel("Ville :"));
        form.add(cityCombo);

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Ajouter un utilisateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            showMessage("Tous les champs obligatoires doivent être remplis.");
            return;
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            showMessage("Adresse email invalide.");
            return;
        }

        if (!isValidPassword(password)) {
            showMessage(
                    "Le mot de passe doit contenir au moins 8 caractères, "
                            + "une lettre et un chiffre."
            );
            return;
        }

        try {
            AppUser user = new AppUser();

            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash(PasswordHasher.hash(password));
            user.setRole("USER");

            CityChoice selected = (CityChoice) cityCombo.getSelectedItem();

            user.setCityId(
                    selected == null || selected.city == null
                            ? null
                            : selected.city.getId()
            );

            userDao.insert(user);

            showMessage("Utilisateur ajouté avec succès.");
            loadUsers();

        } catch (Exception e) {
            showError("Erreur lors de l'ajout de l'utilisateur.", e);
        }
    }

    // ================= MODIFICATION =================

    private void editUser() {
        AppUser user = getSelectedUser();

        if (user == null) {
            showMessage("Veuillez sélectionner un utilisateur.");
            return;
        }

        JTextField usernameField = new JTextField(user.getUsername(), 20);
        JTextField emailField = new JTextField(user.getEmail(), 20);
        JComboBox<CityChoice> cityCombo = createCityCombo();

        selectCity(cityCombo, user.getCityId());

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));

        form.add(new JLabel("Nom d'utilisateur :"));
        form.add(usernameField);

        form.add(new JLabel("Email :"));
        form.add(emailField);

        form.add(new JLabel("Ville :"));
        form.add(cityCombo);

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Modifier l'utilisateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();

        if (username.isEmpty() || email.isEmpty()) {
            showMessage("Le nom et l'email sont obligatoires.");
            return;
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            showMessage("Adresse email invalide.");
            return;
        }

        try {
            user.setUsername(username);
            user.setEmail(email);

            CityChoice selected = (CityChoice) cityCombo.getSelectedItem();

            user.setCityId(
                    selected == null || selected.city == null
                            ? null
                            : selected.city.getId()
            );

            userDao.update(user);

            showMessage("Utilisateur modifié avec succès.");
            loadUsers();

        } catch (SQLException e) {
            showError("Erreur lors de la modification.", e);
            loadUsers();
        }
    }

    // ================= ACTIVATION =================

    private void toggleUserStatus() {
        AppUser user = getSelectedUser();

        if (user == null) {
            showMessage("Veuillez sélectionner un utilisateur.");
            return;
        }

        boolean newStatus = !user.isActive();

        String message = newStatus
                ? "Voulez-vous activer ce compte ?"
                : "Voulez-vous désactiver ce compte ?";

        int choice = JOptionPane.showConfirmDialog(
                this,
                message,
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            user.setActive(newStatus);
            userDao.update(user);

            showMessage(
                    newStatus
                            ? "Compte activé."
                            : "Compte désactivé."
            );

            loadUsers();

        } catch (SQLException e) {
            showError("Impossible de modifier le statut.", e);
            loadUsers();
        }
    }

    // ================= OUTILS =================

    private AppUser getSelectedUser() {
        int selectedRow = table.getSelectedRow();

        if (selectedRow == -1) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedRow);

        if (modelRow < 0 || modelRow >= displayedUsers.size()) {
            return null;
        }

        return displayedUsers.get(modelRow);
    }

    private JComboBox<CityChoice> createCityCombo() {
        JComboBox<CityChoice> combo = new JComboBox<>();

        combo.addItem(new CityChoice(null));

        try {
            for (City city : cityDao.findAll()) {
                combo.addItem(new CityChoice(city));
            }
        } catch (SQLException e) {
            showError("Impossible de charger les villes.", e);
        }

        return combo;
    }

    private void selectCity(
            JComboBox<CityChoice> combo,
            Integer cityId
    ) {
        if (cityId == null) {
            combo.setSelectedIndex(0);
            return;
        }

        for (int i = 0; i < combo.getItemCount(); i++) {
            CityChoice choice = combo.getItemAt(i);

            if (choice.city != null && choice.city.getId() == cityId) {
                combo.setSelectedIndex(i);
                return;
            }
        }

        combo.setSelectedIndex(0);
    }

    private boolean isValidPassword(String password) {
        return password.length() >= 8
                && password.matches(".*[A-Za-z].*")
                && password.matches(".*[0-9].*");
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Gestion des utilisateurs",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void showError(String message, Exception e) {
        JOptionPane.showMessageDialog(
                this,
                message + "\n" + e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }

    // ================= CLASSE POUR LES VILLES =================

    private static class CityChoice {
        private final City city;

        private CityChoice(City city) {
            this.city = city;
        }

        @Override
        public String toString() {
            return city == null
                    ? "Non affectée"
                    : city.getNameFr();
        }
    }
}

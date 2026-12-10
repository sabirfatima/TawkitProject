
package ma.tawkit.ui.admin;

import ma.tawkit.dao.AppUserDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.auth.SessionManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UserManagementPanel extends JPanel {

    private static final int PAGE_SIZE = 10;

    private final AppUserDao userDao = new AppUserDao();

    private final List<AppUser> allUsers = new ArrayList<>();
    private final List<AppUser> filteredUsers = new ArrayList<>();

    private int currentPage = 0;

    private JTextField searchField;
    private JComboBox<String> roleFilter;
    private JComboBox<String> statusFilter;

    private JLabel resultLabel;
    private JLabel pageLabel;

    private JButton previousButton;
    private JButton nextButton;

    private JTable userTable;

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{
                            "ID", "Nom", "Email",
                            "Rôle", "Ville ID", "Statut"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    public UserManagementPanel() {

        setLayout(new BorderLayout(15, 15));
        setBackground(new Color(245, 247, 250));
        setBorder(new EmptyBorder(25, 30, 25, 30));

        createHeader();
        createFilters();
        createTable();
        createButtons();

        loadUsers();
    }

    // =========================
    // EN-TÊTE
    // =========================

    private void createHeader() {

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(new Color(245, 247, 250));

        JLabel title = new JLabel("Gestion des utilisateurs");
        title.setFont(new Font("Arial", Font.BOLD, 26));
        title.setForeground(new Color(35, 45, 60));

        JLabel subtitle = new JLabel(
                "Administration, recherche et suivi des comptes Tawkit."
        );

        subtitle.setFont(new Font("Arial", Font.PLAIN, 14));
        subtitle.setForeground(Color.GRAY);

        resultLabel = new JLabel("Chargement...");
        resultLabel.setFont(new Font("Arial", Font.BOLD, 13));
        resultLabel.setForeground(new Color(45, 110, 160));

        header.add(title);
        header.add(Box.createVerticalStrut(7));
        header.add(subtitle);
        header.add(Box.createVerticalStrut(12));
        header.add(resultLabel);

        JPanel container = new JPanel(new BorderLayout(0, 15));
        container.setBackground(new Color(245, 247, 250));

        container.add(header, BorderLayout.NORTH);
        container.add(createFilterPanel(), BorderLayout.SOUTH);

        add(container, BorderLayout.NORTH);
    }

    // =========================
    // FILTRES
    // =========================

    private void createFilters() {
        // La création réelle du panneau est effectuée
        // dans createFilterPanel().
    }

    private JPanel createFilterPanel() {

        JPanel panel = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 10, 5)
        );

        panel.setBackground(new Color(245, 247, 250));

        searchField = new JTextField(20);

        roleFilter = new JComboBox<>(
                new String[]{
                        "Tous les rôles",
                        "USER",
                        "ADMIN",
                        "SUPER_ADMIN"
                }
        );

        statusFilter = new JComboBox<>(
                new String[]{
                        "Tous les statuts",
                        "Actif",
                        "Inactif"
                }
        );

        JLabel searchLabel = new JLabel("Recherche :");
        JLabel roleLabel = new JLabel("Rôle :");
        JLabel statusLabel = new JLabel("Statut :");

        panel.add(searchLabel);
        panel.add(searchField);

        panel.add(roleLabel);
        panel.add(roleFilter);

        panel.add(statusLabel);
        panel.add(statusFilter);

        searchField.setToolTipText("Rechercher par nom ou email");

        searchField.getDocument().addDocumentListener(
                new DocumentListener() {

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        applyFilters();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        applyFilters();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        applyFilters();
                    }
                }
        );

        roleFilter.addActionListener(e -> applyFilters());
        statusFilter.addActionListener(e -> applyFilters());

        return panel;
    }

    // =========================
    // TABLEAU
    // =========================

    private void createTable() {

        userTable = new JTable(tableModel);

        userTable.setRowHeight(38);
        userTable.setFont(new Font("Arial", Font.PLAIN, 13));

        userTable.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        userTable.setShowGrid(true);
        userTable.setGridColor(new Color(230, 234, 240));

        userTable.setSelectionBackground(
                new Color(215, 230, 250)
        );

        userTable.setSelectionForeground(Color.BLACK);

        userTable.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 13)
        );

        userTable.getTableHeader().setBackground(
                new Color(230, 236, 244)
        );

        userTable.getTableHeader().setReorderingAllowed(false);

        JScrollPane scrollPane = new JScrollPane(userTable);

        scrollPane.setBorder(
                BorderFactory.createLineBorder(
                        new Color(220, 225, 232)
                )
        );

        add(scrollPane, BorderLayout.CENTER);
    }

    // =========================
    // BOUTONS ET PAGINATION
    // =========================

    private void createButtons() {

        JPanel mainPanel = new JPanel(new BorderLayout());

        mainPanel.setBackground(new Color(245, 247, 250));

        JPanel actionPanel = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 8, 8)
        );

        actionPanel.setBackground(new Color(245, 247, 250));

        JButton addButton = new JButton("+ Ajouter");
        JButton editButton = new JButton("Modifier");
        JButton deleteButton = new JButton("Supprimer");
        JButton statusButton = new JButton("Activer / Désactiver");
        JButton refreshButton = new JButton("Actualiser");

        addButton.addActionListener(e -> addUser());
        editButton.addActionListener(e -> editUser());
        deleteButton.addActionListener(e -> deleteUser());
        statusButton.addActionListener(e -> toggleStatus());
        refreshButton.addActionListener(e -> loadUsers());

        actionPanel.add(addButton);
        actionPanel.add(editButton);
        actionPanel.add(deleteButton);
        actionPanel.add(statusButton);
        actionPanel.add(refreshButton);

        JPanel paginationPanel = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 8)
        );

        paginationPanel.setBackground(new Color(245, 247, 250));

        previousButton = new JButton("Précédent");
        nextButton = new JButton("Suivant");

        pageLabel = new JLabel("Page 1 / 1");

        previousButton.addActionListener(e -> {
            if (currentPage > 0) {
                currentPage--;
                displayCurrentPage();
            }
        });

        nextButton.addActionListener(e -> {
            int totalPages = getTotalPages();

            if (currentPage < totalPages - 1) {
                currentPage++;
                displayCurrentPage();
            }
        });

        paginationPanel.add(previousButton);
        paginationPanel.add(pageLabel);
        paginationPanel.add(nextButton);

        mainPanel.add(actionPanel, BorderLayout.WEST);
        mainPanel.add(paginationPanel, BorderLayout.EAST);

        add(mainPanel, BorderLayout.SOUTH);
    }

    // =========================
    // CHARGEMENT DES UTILISATEURS
    // =========================

    private void loadUsers() {

        try {

            allUsers.clear();
            allUsers.addAll(userDao.findAll());

            applyFilters();

        } catch (SQLException e) {

            showError(
                    "Impossible de charger les utilisateurs.",
                    e
            );
        }
    }

    // =========================
    // APPLICATION DES FILTRES
    // =========================

    private void applyFilters() {

        filteredUsers.clear();

        String search = searchField.getText()
                .trim()
                .toLowerCase(Locale.ROOT);

        String selectedRole =
                (String) roleFilter.getSelectedItem();

        String selectedStatus =
                (String) statusFilter.getSelectedItem();

        for (AppUser user : allUsers) {

            boolean matchesSearch =
                    user.getUsername() != null
                    && user.getUsername()
                    .toLowerCase(Locale.ROOT)
                    .contains(search);

            boolean matchesEmail =
                    user.getEmail() != null
                    && user.getEmail()
                    .toLowerCase(Locale.ROOT)
                    .contains(search);

            boolean matchesRole =
                    "Tous les rôles".equals(selectedRole)
                    || selectedRole.equals(user.getRole());

            boolean matchesStatus =
                    "Tous les statuts".equals(selectedStatus)
                    || ("Actif".equals(selectedStatus)
                    && user.isActive())
                    || ("Inactif".equals(selectedStatus)
                    && !user.isActive());

            if ((search.isEmpty()
                    || matchesSearch
                    || matchesEmail)
                    && matchesRole
                    && matchesStatus) {

                filteredUsers.add(user);
            }
        }

        currentPage = 0;

        displayCurrentPage();
    }

    // =========================
    // AFFICHAGE DE LA PAGE
    // =========================

    private void displayCurrentPage() {

        tableModel.setRowCount(0);

        int start = currentPage * PAGE_SIZE;

        int end = Math.min(
                start + PAGE_SIZE,
                filteredUsers.size()
        );

        for (int i = start; i < end; i++) {

            AppUser user = filteredUsers.get(i);

            tableModel.addRow(new Object[]{
                    user.getId(),
                    user.getUsername(),
                    user.getEmail(),
                    user.getRole(),
                    user.getCityId() == null
                            ? "-"
                            : user.getCityId(),
                    user.isActive() ? "Actif" : "Inactif"
            });
        }

        int totalPages = getTotalPages();

        pageLabel.setText(
                "Page " + (currentPage + 1)
                + " / " + totalPages
        );

        previousButton.setEnabled(currentPage > 0);

        nextButton.setEnabled(
                currentPage < totalPages - 1
        );

        resultLabel.setText(
                filteredUsers.size()
                + " résultat(s) sur "
                + allUsers.size()
                + " utilisateur(s)"
        );
    }

    private int getTotalPages() {

        return Math.max(
                1,
                (int) Math.ceil(
                        (double) filteredUsers.size() / PAGE_SIZE
                )
        );
    }

    // =========================
    // AJOUT
    // =========================

    private void addUser() {

        AppUser user = showUserForm(null);

        if (user == null) {
            return;
        }

        try {

            userDao.insert(user);

            AdminAudit.log(
                    "CREATE",
                    "USER",
                    "Création de l'utilisateur : "
                            + user.getUsername()
            );

            loadUsers();

            JOptionPane.showMessageDialog(
                    this,
                    "Utilisateur ajouté avec succès."
            );

        } catch (SQLException e) {

            showError("Erreur lors de l'ajout.", e);
        }
    }

    // =========================
    // MODIFICATION
    // =========================

    private void editUser() {

        AppUser selected = getSelectedUser();

        if (selected == null) {
            return;
        }

        try {

            AppUser user = userDao.findById(selected.getId());

            if (user == null) {

                JOptionPane.showMessageDialog(
                        this,
                        "Utilisateur introuvable."
                );

                loadUsers();
                return;
            }

            AppUser updatedUser = showUserForm(user);

            if (updatedUser == null) {
                return;
            }

            userDao.update(updatedUser);

            AdminAudit.log(
                    "UPDATE",
                    "USER",
                    "Modification de l'utilisateur : "
                            + updatedUser.getUsername()
            );

            loadUsers();

            JOptionPane.showMessageDialog(
                    this,
                    "Utilisateur modifié avec succès."
            );

        } catch (SQLException e) {

            showError(
                    "Erreur lors de la modification.",
                    e
            );
        }
    }

    // =========================
    // SUPPRESSION
    // =========================

    private void deleteUser() {

        AppUser user = getSelectedUser();

        if (user == null) {
            return;
        }

        if (SessionManager.getCurrentUser() != null
                && SessionManager.getCurrentUser().id()
                == user.getId()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Vous ne pouvez pas supprimer votre propre compte."
            );

            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous supprimer "
                        + user.getUsername() + " ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {

            userDao.delete(user.getId());

            AdminAudit.log(
                    "DELETE",
                    "USER",
                    "Suppression de l'utilisateur : "
                            + user.getUsername()
            );

            loadUsers();

            JOptionPane.showMessageDialog(
                    this,
                    "Utilisateur supprimé."
            );

        } catch (SQLException e) {

            showError(
                    "Impossible de supprimer cet utilisateur.",
                    e
            );
        }
    }

    // =========================
    // ACTIVATION / DÉSACTIVATION
    // =========================

    private void toggleStatus() {

        AppUser user = getSelectedUser();

        if (user == null) {
            return;
        }

        if (SessionManager.getCurrentUser() != null
                && SessionManager.getCurrentUser().id()
                == user.getId()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Vous ne pouvez pas désactiver votre propre compte."
            );

            return;
        }

        boolean newStatus = !user.isActive();

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous "
                        + (newStatus ? "activer" : "désactiver")
                        + " le compte " + user.getUsername() + " ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {

            user.setActive(newStatus);

            userDao.update(user);

            AdminAudit.log(
                    newStatus ? "ACTIVATE" : "DEACTIVATE",
                    "USER",
                    (newStatus ? "Activation" : "Désactivation")
                            + " du compte : " + user.getUsername()
            );

            loadUsers();

        } catch (SQLException e) {

            showError(
                    "Erreur lors du changement de statut.",
                    e
            );
        }
    }

    // =========================
    // UTILISATEUR SÉLECTIONNÉ
    // =========================

    private AppUser getSelectedUser() {

        int row = userTable.getSelectedRow();

        if (row == -1) {

            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez sélectionner un utilisateur."
            );

            return null;
        }

        int id = (int) tableModel.getValueAt(row, 0);

        for (AppUser user : filteredUsers) {

            if (user.getId() == id) {
                return user;
            }
        }

        JOptionPane.showMessageDialog(
                this,
                "Utilisateur introuvable."
        );

        return null;
    }

    // =========================
    // FORMULAIRE UTILISATEUR
    // =========================

    private AppUser showUserForm(AppUser existingUser) {

        boolean isNew = existingUser == null;

        JTextField usernameField = new JTextField(
                isNew ? "" : existingUser.getUsername()
        );

        JTextField emailField = new JTextField(
                isNew ? "" : existingUser.getEmail()
        );

        JTextField cityField = new JTextField(
                isNew || existingUser.getCityId() == null
                        ? ""
                        : existingUser.getCityId().toString()
        );

        JPasswordField passwordField = new JPasswordField();

        String[] roles = {
                "USER",
                "ADMIN",
                "SUPER_ADMIN"
        };

        JComboBox<String> roleField =
                new JComboBox<>(roles);

        if (!isNew) {
            roleField.setSelectedItem(existingUser.getRole());
        }

        JPanel form = new JPanel(
                new GridLayout(0, 2, 10, 10)
        );

        form.setBorder(new EmptyBorder(10, 10, 10, 10));

        form.add(new JLabel("Nom d'utilisateur :"));
        form.add(usernameField);

        form.add(new JLabel("Email :"));
        form.add(emailField);

        if (isNew) {

            form.add(new JLabel("Mot de passe :"));
            form.add(passwordField);
        }

        form.add(new JLabel("Rôle :"));
        form.add(roleField);

        form.add(new JLabel("ID de la ville (facultatif) :"));
        form.add(cityField);

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                isNew
                        ? "Ajouter un utilisateur"
                        : "Modifier un utilisateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String cityText = cityField.getText().trim();

        if (username.isEmpty() || email.isEmpty()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Le nom et l'email sont obligatoires."
            );

            return null;
        }

        if (!email.matches(
                "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"
        )) {

            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez saisir une adresse email valide."
            );

            return null;
        }

        Integer cityId = null;

        if (!cityText.isEmpty()) {

            try {

                cityId = Integer.parseInt(cityText);

                if (cityId <= 0) {
                    throw new NumberFormatException();
                }

            } catch (NumberFormatException e) {

                JOptionPane.showMessageDialog(
                        this,
                        "L'ID de la ville doit être un nombre positif."
                );

                return null;
            }
        }

        AppUser user = isNew
                ? new AppUser()
                : existingUser;

        user.setUsername(username);
        user.setEmail(email);
        user.setRole((String) roleField.getSelectedItem());
        user.setCityId(cityId);

        if (isNew) {

            String password =
                    new String(passwordField.getPassword());

            if (password.length() < 8) {

                JOptionPane.showMessageDialog(
                        this,
                        "Le mot de passe doit contenir au moins 8 caractères."
                );

                return null;
            }

            user.setPasswordHash(
                    PasswordHasher.hash(password)
            );

            user.setActive(true);
        }

        return user;
    }

    // =========================
    // GESTION DES ERREURS
    // =========================

    private void showError(String message, Exception e) {

        e.printStackTrace();

        JOptionPane.showMessageDialog(
                this,
                message + "\n" + e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }
}

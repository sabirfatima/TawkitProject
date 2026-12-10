package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.AuditService;
import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.auth.PasswordPolicy;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Gestion des super administrateurs : comptes ayant un accès complet à Tawkit.
 */
public class AdminManagementPanel extends JPanel {

    private static final String EMAIL_REGEX =
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AppUserDao userDao = new AppUserDao();
    private final AuditService audit = new AuditService();

    private final Color background = ThemeManager.getColor("background");
    private final Color surface = ThemeManager.getColor("surface");
    private final Color textColor = ThemeManager.getColor("text");
    private final Color borderColor = ThemeManager.getColor("border");
    private final Color primary = ThemeManager.getColor("primary");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "ID", "Nom d'utilisateur", "Email",
                            "Créé le", "Statut"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }

                @Override
                public Class<?> getColumnClass(int columnIndex) {
                    return columnIndex == 0 ? Integer.class : String.class;
                }
            };

    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField(22);

    private JButton editButton;
    private JButton toggleButton;

    private List<AppUser> administrators;

    public AdminManagementPanel() {

        setLayout(new BorderLayout(0, 20));
        setBackground(background);
        setBorder(new EmptyBorder(10, 5, 10, 5));

        add(createHeader(), BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
        add(createActionsPanel(), BorderLayout.SOUTH);

        updateButtons();
        loadData();
    }

    // ================= HEADER =================

    private JPanel createHeader() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(background);

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setBackground(background);

        JLabel title = new JLabel("Gestion des super administrateurs");
        title.setFont(new Font("Arial", Font.BOLD, 25));
        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Gérer les comptes ayant un accès complet à Tawkit."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));
        subtitle.setForeground(Color.GRAY);

        titles.add(title);
        titles.add(Box.createVerticalStrut(7));
        titles.add(subtitle);

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        searchPanel.setBackground(background);

        searchField.setPreferredSize(new Dimension(240, 35));
        searchField.setToolTipText("Rechercher par nom ou email");

        // recherche en direct, sans bouton
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filterTable();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filterTable();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filterTable();
            }
        });

        JButton refreshButton = createButton("Actualiser", new Color(90, 105, 125));
        refreshButton.addActionListener(e -> loadData());

        searchPanel.add(searchField);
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
        table.setAutoCreateRowSorter(true);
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

        // largeurs des colonnes : ID étroit, email large
        table.getColumnModel().getColumn(0).setPreferredWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(320);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(110);

        // statut en couleur
        table.getColumnModel().getColumn(4).setCellRenderer(new StatusRenderer());

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });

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
                "+ Ajouter un super administrateur",
                new Color(39, 145, 100)
        );

        editButton = createButton("Modifier", primary);

        toggleButton = createButton(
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

    private void updateButtons() {

        boolean selected = table.getSelectedRow() != -1;

        if (editButton != null) {
            editButton.setEnabled(selected);
        }
        if (toggleButton != null) {
            toggleButton.setEnabled(selected);
        }
    }

    // ================= LOAD DATA =================

    private void loadData() {

        try {

            administrators = userDao.findAllAdmins();
            filterTable();

        } catch (SQLException e) {

            showError("Erreur lors du chargement : " + e.getMessage());
        }
    }

    private Object[] toRow(AppUser admin) {

        return new Object[]{
                admin.getId(),
                admin.getUsername(),
                admin.getEmail(),
                admin.getCreatedAt() == null
                        ? ""
                        : admin.getCreatedAt().format(DATE_FORMAT),
                statusOf(admin)
        };
    }

    private String statusOf(AppUser admin) {

        if (!admin.isActive()) {
            return "Inactif";
        }

        LocalDateTime lockedUntil = admin.getLockedUntil();

        if (lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now())) {
            return "Verrouillé";
        }

        return "Actif";
    }

    // ================= SEARCH =================

    private void filterTable() {

        if (administrators == null) {
            return;
        }

        String keyword = searchField.getText()
                .trim()
                .toLowerCase();

        tableModel.setRowCount(0);

        for (AppUser admin : administrators) {

            boolean matches =
                    admin.getUsername().toLowerCase().contains(keyword)
                    || admin.getEmail().toLowerCase().contains(keyword);

            if (matches) {
                tableModel.addRow(toRow(admin));
            }
        }

        updateButtons();
    }

    // ================= ADD =================

    private void addAdministrator() {

        JTextField usernameField = new JTextField();
        JTextField emailField = new JTextField();
        JPasswordField passwordField = new JPasswordField();

        JPanel form = createForm(
                new String[]{
                        "Nom d'utilisateur",
                        "Adresse email",
                        "Mot de passe"
                },
                new JComponent[]{
                        usernameField,
                        emailField,
                        passwordField
                }
        );

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Ajouter un super administrateur",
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

        if (!email.matches(EMAIL_REGEX)) {
            showError("Adresse email invalide.");
            return;
        }

        if (!PasswordPolicy.check(password).isEmpty()) {
            showError(
                    "Mot de passe refusé : il faut entre 8 et 72 caractères, "
                            + "au moins une lettre et un chiffre, "
                            + "et pas un mot de passe trop courant."
            );
            return;
        }

        try {

            AppUser admin = new AppUser();

            admin.setUsername(username);
            admin.setEmail(email);
            admin.setPasswordHash(PasswordHasher.hash(password));
            admin.setRole("SUPER_ADMIN");
            admin.setCityId(null);

            userDao.insert(admin);

            audit.logCurrentUser(
                    "SUPER_ADMIN_CREATED", "app_user", username
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Super administrateur ajouté avec succès."
            );

            loadData();

        } catch (Exception e) {

            showError("Impossible d'ajouter le super administrateur : "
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

        JPanel form = createForm(
                new String[]{
                        "Nom d'utilisateur",
                        "Adresse email"
                },
                new JComponent[]{
                        usernameField,
                        emailField
                }
        );

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Modifier le super administrateur",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();

        if (username.isBlank() || email.isBlank()) {
            showError("Le nom et l'email sont obligatoires.");
            return;
        }

        if (!email.matches(EMAIL_REGEX)) {
            showError("Adresse email invalide.");
            return;
        }

        try {

            admin.setUsername(username);
            admin.setEmail(email);

            userDao.update(admin);

            audit.logCurrentUser(
                    "SUPER_ADMIN_UPDATED", "app_user", username
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Super administrateur modifié avec succès."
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

        User me = SessionManager.getCurrentUser();

        if (admin.isActive() && me != null && me.id() == admin.getId()) {
            showError("Vous ne pouvez pas désactiver votre propre compte.");
            return;
        }

        String action = admin.isActive()
                ? "désactiver"
                : "activer";

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment " + action + " le compte « "
                        + admin.getUsername() + " » ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {

            admin.setActive(!admin.isActive());

            userDao.update(admin);

            audit.logCurrentUser(
                    admin.isActive()
                            ? "SUPER_ADMIN_ACTIVATED"
                            : "SUPER_ADMIN_DEACTIVATED",
                    "app_user",
                    admin.getUsername()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Statut modifié avec succès."
            );

            loadData();

        } catch (SQLException e) {

            showError("Erreur : " + e.getMessage());
            loadData();
        }
    }

    // ================= HELPERS =================

    private AppUser getSelectedAdministrator() {

        int viewRow = table.getSelectedRow();

        if (viewRow == -1) {
            showError("Veuillez sélectionner un super administrateur.");
            return null;
        }

        // le tableau est triable : on convertit l'index affiché en index du modèle
        int modelRow = table.convertRowIndexToModel(viewRow);
        int id = (int) tableModel.getValueAt(modelRow, 0);

        for (AppUser admin : administrators) {
            if (admin.getId() == id) {
                return admin;
            }
        }

        return null;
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

    // ================= RENDU DU STATUT =================

    private static final class StatusRenderer extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {

            Component c = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);

            setFont(new Font("Arial", Font.BOLD, 13));

            if (!isSelected) {
                String status = String.valueOf(value);

                switch (status) {
                    case "Actif" -> setForeground(new Color(46, 160, 100));
                    case "Inactif" -> setForeground(new Color(215, 75, 85));
                    case "Verrouillé" -> setForeground(new Color(215, 150, 40));
                    default -> { }
                }
            }

            return c;
        }
    }
}
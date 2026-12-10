
package ma.tawkit.ui.superadmin;

import ma.tawkit.dao.AppUserDao;
import ma.tawkit.model.AppUser;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class SecurityManagementPanel extends JPanel {

    private final AppUserDao userDao = new AppUserDao();

    private final JTextField searchField = new JTextField(18);

    private final JComboBox<String> filterCombo = new JComboBox<>(
            new String[]{
                    "Tous les comptes",
                    "Comptes actifs",
                    "Comptes désactivés",
                    "Comptes verrouillés",
                    "Tentatives échouées"
            }
    );

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{
                            "ID",
                            "Nom d'utilisateur",
                            "Email",
                            "Rôle",
                            "État",
                            "Tentatives échouées",
                            "Verrouillé jusqu'au",
                            "Créé le"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private List<AppUser> users;

    private final DateTimeFormatter formatter =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public SecurityManagementPanel() {

        setLayout(new BorderLayout(15, 15));
        setBackground(new Color(245, 247, 250));
        setBorder(new EmptyBorder(20, 20, 20, 20));

        initializeUI();
        loadUsers();
    }

    private void initializeUI() {

        // HEADER
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(new Color(245, 247, 250));

        JLabel title = new JLabel("Surveillance de la sécurité");
        title.setFont(new Font("Arial", Font.BOLD, 24));

        JLabel subtitle = new JLabel(
                "Surveillance des comptes et des tentatives de connexion."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));
        subtitle.setForeground(Color.GRAY);

        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(subtitle);

        add(header, BorderLayout.NORTH);

        // FILTRES
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        filters.setBackground(Color.WHITE);
        filters.setBorder(new EmptyBorder(5, 5, 5, 5));

        JButton searchButton = new JButton("Rechercher");
        JButton refreshButton = new JButton("Actualiser");

        filters.add(new JLabel("Recherche :"));
        filters.add(searchField);
        filters.add(searchButton);
        filters.add(new JLabel("Filtrer :"));
        filters.add(filterCombo);
        filters.add(refreshButton);

        // TABLEAU
        table.setRowHeight(32);
        table.setFont(new Font("Arial", Font.PLAIN, 12));
        table.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 12)
        );

        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 230))
        );

        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setBackground(new Color(245, 247, 250));
        center.add(filters, BorderLayout.NORTH);
        center.add(scrollPane, BorderLayout.CENTER);

        add(center, BorderLayout.CENTER);

        // ÉVÉNEMENTS
        searchButton.addActionListener(e -> applyFilters());

        searchField.addActionListener(e -> applyFilters());

        filterCombo.addActionListener(e -> applyFilters());

        refreshButton.addActionListener(e -> loadUsers());
    }

    private void loadUsers() {

        try {
            users = userDao.findAll();
            applyFilters();

        } catch (SQLException e) {

            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors du chargement des comptes :\n"
                            + e.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void applyFilters() {

        if (users == null) {
            return;
        }

        tableModel.setRowCount(0);

        String search = searchField.getText()
                .trim()
                .toLowerCase();

        String selectedFilter =
                (String) filterCombo.getSelectedItem();

        LocalDateTime now = LocalDateTime.now();

        for (AppUser user : users) {

            boolean matchesSearch =
                    user.getUsername().toLowerCase().contains(search)
                    || user.getEmail().toLowerCase().contains(search)
                    || user.getRole().toLowerCase().contains(search);

            if (!matchesSearch) {
                continue;
            }

            boolean locked =
                    user.getLockedUntil() != null
                    && user.getLockedUntil().isAfter(now);

            boolean matchesFilter = true;

            if ("Comptes actifs".equals(selectedFilter)) {
                matchesFilter = user.isActive();
            }

            else if ("Comptes désactivés".equals(selectedFilter)) {
                matchesFilter = !user.isActive();
            }

            else if ("Comptes verrouillés".equals(selectedFilter)) {
                matchesFilter = locked;
            }

            else if ("Tentatives échouées".equals(selectedFilter)) {
                matchesFilter = user.getFailedAttempts() > 0;
            }

            if (!matchesFilter) {
                continue;
            }

            String status;

            if (!user.isActive()) {
                status = "Désactivé";
            } else if (locked) {
                status = "Verrouillé";
            } else {
                status = "Actif";
            }

            String lockedUntil = user.getLockedUntil() == null
                    ? "-"
                    : user.getLockedUntil().format(formatter);

            String createdAt = user.getCreatedAt() == null
                    ? "-"
                    : user.getCreatedAt().format(formatter);

            tableModel.addRow(new Object[]{
                    user.getId(),
                    user.getUsername(),
                    user.getEmail(),
                    user.getRole(),
                    status,
                    user.getFailedAttempts(),
                    lockedUntil,
                    createdAt
            });
        }
    }
}

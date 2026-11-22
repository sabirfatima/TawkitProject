
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.ui.admin.SettingsManagementPanel;
import ma.tawkit.ui.base.BaseFrame;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class SuperAdminFrame extends BaseFrame {

    private final Color background = ThemeManager.getColor("background");
    private final Color surface = ThemeManager.getColor("surface");
    private final Color primary = ThemeManager.getColor("primary");
    private final Color textColor = ThemeManager.getColor("text");
    private final Color borderColor = ThemeManager.getColor("border");

    private final JPanel contentPanel = new JPanel(new BorderLayout());
    private JLabel pageLabel;

    public SuperAdminFrame() {
        super("Tawkit | Super Administration");

        if (!SessionManager.hasRole(Role.SUPER_ADMIN)) {
            throw new IllegalStateException("Accès réservé au SUPER_ADMIN.");
        }

        setSize(1350, 820);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);

        initializeUI();
    }

    private void initializeUI() {
        setLayout(new BorderLayout());

        add(createSidebar(), BorderLayout.WEST);

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(background);
        mainPanel.add(createHeader(), BorderLayout.NORTH);

        contentPanel.setBackground(background);
        contentPanel.setBorder(new EmptyBorder(25, 30, 25, 30));

        mainPanel.add(contentPanel, BorderLayout.CENTER);
        add(mainPanel, BorderLayout.CENTER);

        showDashboard();
    }

    // ================= SIDEBAR =================

    private JPanel createSidebar() {

        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(new Color(35, 48, 85));
        sidebar.setPreferredSize(new Dimension(260, 0));

        JPanel menuPanel = new JPanel();
        menuPanel.setLayout(new BoxLayout(menuPanel, BoxLayout.Y_AXIS));
        menuPanel.setBackground(new Color(35, 48, 85));
        menuPanel.setBorder(new EmptyBorder(25, 18, 20, 18));

        JLabel logo = new JLabel("☪ TAWKIT");
        logo.setFont(new Font("Arial", Font.BOLD, 25));
        logo.setForeground(Color.WHITE);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel("SUPER ADMINISTRATION");
        subtitle.setFont(new Font("Arial", Font.PLAIN, 10));
        subtitle.setForeground(new Color(190, 205, 235));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        menuPanel.add(logo);
        menuPanel.add(Box.createVerticalStrut(5));
        menuPanel.add(subtitle);
        menuPanel.add(Box.createVerticalStrut(40));

        addSectionLabel(menuPanel, "ADMINISTRATION NATIONALE");

        addMenuButton(menuPanel, "▣   Tableau de bord", this::showDashboard);
        addMenuButton(menuPanel, "♙   Administrateurs", this::showAdminManagement);
        addMenuButton(menuPanel, "♙   Utilisateurs", this::showUserManagement);
        addMenuButton(menuPanel, "⌖   Pays et villes", this::showCountryCityManagement);

        menuPanel.add(Box.createVerticalStrut(20));

        addSectionLabel(menuPanel, "GOUVERNANCE");

        addMenuButton(menuPanel, "⚑   Rôles et permissions",
                this::showRolePermissions);

        addMenuButton(menuPanel, "◷   Journal d'audit global",
                this::showAuditLog);

        addMenuButton(menuPanel, "♢   Sécurité",
                this::showSecurityManagement);

        addMenuButton(menuPanel, "⚙   Paramètres",
                this::showNationalSettings);

        menuPanel.add(Box.createVerticalStrut(20));

        addSectionLabel(menuPanel, "COLLABORATION");

        addMenuButton(menuPanel, "✉   Annonces nationales",
                this::showNationalAnnouncements);

        addMenuButton(menuPanel, "✉   Messagerie",
                this::showNationalMessaging);

        addMenuButton(menuPanel, "☷   Tâches",
                () -> showPage("Gestion des tâches"));

        addMenuButton(menuPanel, "▦   Réunions et décisions",
                () -> showPage("Réunions et décisions"));

        JScrollPane scrollPane = new JScrollPane(menuPanel);
        scrollPane.setBorder(null);
        scrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.getViewport().setBackground(new Color(35, 48, 85));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        sidebar.add(scrollPane, BorderLayout.CENTER);

        JButton logoutButton = new JButton("↪   Déconnexion");
        styleSidebarButton(logoutButton);
        logoutButton.setForeground(new Color(255, 195, 195));
        logoutButton.addActionListener(e -> logout());

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(new Color(35, 48, 85));
        footer.setBorder(new EmptyBorder(8, 18, 15, 18));
        footer.add(logoutButton, BorderLayout.CENTER);

        sidebar.add(footer, BorderLayout.SOUTH);

        return sidebar;
    }

    private void addSectionLabel(JPanel sidebar, String title) {
        JLabel label = new JLabel(title);
        label.setFont(new Font("Arial", Font.BOLD, 10));
        label.setForeground(new Color(170, 185, 220));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(label);
        sidebar.add(Box.createVerticalStrut(12));
    }

    private void addMenuButton(JPanel sidebar, String title, Runnable action) {
        JButton button = new JButton(title);
        styleSidebarButton(button);
        button.addActionListener(e -> action.run());

        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(6));
    }

    private void styleSidebarButton(JButton button) {
        button.setFont(new Font("Arial", Font.PLAIN, 13));
        button.setForeground(new Color(230, 235, 250));
        button.setBackground(new Color(35, 48, 85));
        button.setBorder(new EmptyBorder(12, 10, 12, 5));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45));
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    // ================= HEADER =================

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(surface);

        header.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, borderColor),
                        new EmptyBorder(15, 30, 15, 30)
                )
        );

        pageLabel = new JLabel("Tableau de bord");
        pageLabel.setFont(new Font("Arial", Font.BOLD, 17));
        pageLabel.setForeground(textColor);

        User user = SessionManager.getCurrentUser();
        String username = user != null
                ? user.username()
                : "Super administrateur";

        JLabel profile = new JLabel("★  " + username + "   ");
        profile.setFont(new Font("Arial", Font.BOLD, 13));
        profile.setForeground(primary);

        header.add(pageLabel, BorderLayout.WEST);
        header.add(profile, BorderLayout.EAST);

        return header;
    }

    // ================= DASHBOARD =================

    private void showDashboard() {
        contentPanel.removeAll();
        pageLabel.setText("Tableau de bord national");

        JPanel dashboard = new JPanel();
        dashboard.setLayout(new BoxLayout(dashboard, BoxLayout.Y_AXIS));
        dashboard.setBackground(background);

        User user = SessionManager.getCurrentUser();
        String username = user != null
                ? user.username()
                : "Super administrateur";

        JLabel title = new JLabel("Bienvenue, " + username + " !");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Vue globale de l'administration nationale de Tawkit."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 14));
        subtitle.setForeground(Color.GRAY);

        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        dashboard.add(title);
        dashboard.add(Box.createVerticalStrut(8));
        dashboard.add(subtitle);
        dashboard.add(Box.createVerticalStrut(30));

        JLabel statisticsTitle = new JLabel("Vue d'ensemble");
        statisticsTitle.setFont(new Font("Arial", Font.BOLD, 20));
        statisticsTitle.setForeground(textColor);
        statisticsTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        dashboard.add(statisticsTitle);
        dashboard.add(Box.createVerticalStrut(15));

        JPanel cards = new JPanel(new GridLayout(2, 3, 15, 15));
        cards.setBackground(background);
        cards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 270));

        cards.add(createStatCard("Administrateurs", "—",
                "Gestion des responsables", new Color(85, 105, 180)));
        cards.add(createStatCard("Villes couvertes", "—",
                "Organisation territoriale", new Color(42, 137, 145)));
        cards.add(createStatCard("Utilisateurs", "—",
                "Comptes de toute l'application", new Color(48, 112, 166)));
        cards.add(createStatCard("Comptes actifs", "—",
                "Comptes opérationnels", new Color(39, 145, 100)));
        cards.add(createStatCard("Alertes de sécurité", "—",
                "Surveillance nationale", new Color(195, 135, 55)));
        cards.add(createStatCard("Activités récentes", "—",
                "Suivi global des actions", new Color(168, 91, 125)));

        cards.setAlignmentX(Component.LEFT_ALIGNMENT);
        dashboard.add(cards);

        JScrollPane scrollPane = new JScrollPane(dashboard);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(background);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        contentPanel.add(scrollPane, BorderLayout.CENTER);
        refreshContent();
    }

    private JPanel createStatCard(
            String title, String value, String description, Color accent
    ) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(surface);

        card.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 4, 0, 0, accent),
                        BorderFactory.createCompoundBorder(
                                BorderFactory.createLineBorder(borderColor),
                                new EmptyBorder(15, 15, 15, 15)
                        )
                )
        );

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 13));
        titleLabel.setForeground(textColor);

        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(new Font("Arial", Font.BOLD, 28));
        valueLabel.setForeground(accent);

        JLabel descriptionLabel = new JLabel(description);
        descriptionLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        descriptionLabel.setForeground(Color.GRAY);

        card.add(titleLabel);
        card.add(Box.createVerticalStrut(12));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(descriptionLabel);

        return card;
    }

    // ================= MODULES =================

    private void showAdminManagement() {
        contentPanel.removeAll();
        pageLabel.setText("Gestion des administrateurs");
        contentPanel.add(new AdminManagementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showUserManagement() {
        contentPanel.removeAll();
        pageLabel.setText("Gestion globale des utilisateurs");
        contentPanel.add(new UserManagementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showCountryCityManagement() {
        contentPanel.removeAll();
        pageLabel.setText("Gestion des pays et des villes");
        contentPanel.add(new CountryCityManagementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showRolePermissions() {
        contentPanel.removeAll();
        pageLabel.setText("Rôles et permissions");
        contentPanel.add(new RolePermissionPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showAuditLog() {
        contentPanel.removeAll();
        pageLabel.setText("Journal d'audit global");
        contentPanel.add(new SuperAdminAuditLogPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showSecurityManagement() {
        contentPanel.removeAll();
        pageLabel.setText("Surveillance de la sécurité");
        contentPanel.add(new SecurityManagementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showNationalSettings() {
        contentPanel.removeAll();
        pageLabel.setText("Paramètres nationaux");
        contentPanel.add(new SettingsManagementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showNationalAnnouncements() {
        contentPanel.removeAll();
        pageLabel.setText("Annonces nationales");
        contentPanel.add(new NationalAnnouncementPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    private void showNationalMessaging() {
        contentPanel.removeAll();
        pageLabel.setText("Messagerie nationale");
        contentPanel.add(new NationalMessagingPanel(), BorderLayout.CENTER);
        refreshContent();
    }

    // ================= TACHES ET REUNIONS =================

    private void showPage(String pageName) {
        contentPanel.removeAll();
        pageLabel.setText(pageName);

        switch (pageName) {

            case "Gestion des tâches":
                contentPanel.add(
                        new TaskManagementPanel(),
                        BorderLayout.CENTER
                );
                break;

            case "Réunions et décisions":
                contentPanel.add(
                        new MeetingManagementPanel(),
                        BorderLayout.CENTER
                );
                break;

            default:
                JLabel error = new JLabel(
                        "Cette page n'existe pas.",
                        SwingConstants.CENTER
                );
                contentPanel.add(error, BorderLayout.CENTER);
                break;
        }

        refreshContent();
    }

    private void refreshContent() {
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    // ================= LOGOUT =================

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment vous déconnecter ?",
                "Déconnexion",
                JOptionPane.YES_NO_OPTION
        );

        if (choice == JOptionPane.YES_OPTION) {
            SessionManager.logout();
            dispose();
        }
    }
}

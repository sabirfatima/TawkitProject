
package ma.tawkit.ui.admin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.auth.Role;
import ma.tawkit.dao.DashboardDao;
import ma.tawkit.dao.AuditLogDao;
import ma.tawkit.model.AuditLog;
import ma.tawkit.ui.base.BaseFrame;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class AdminFrame extends BaseFrame {

    private final Color background =
            ThemeManager.getColor("background");

    private final Color surface =
            ThemeManager.getColor("surface");

    private final Color primary =
            ThemeManager.getColor("primary");

    private final Color textColor =
            ThemeManager.getColor("text");

    private final Color borderColor =
            ThemeManager.getColor("border");

    private final JPanel contentPanel =
            new JPanel(new BorderLayout());

    private final DashboardDao dashboardDao =
            new DashboardDao();

    private final AuditLogDao auditLogDao =
            new AuditLogDao();

    private JLabel pageLabel;

    public AdminFrame() {

        super("Tawkit | Administration");

        if (!SessionManager.isAdmin()) {
            throw new IllegalStateException(
                    "Accès réservé aux administrateurs."
            );
        }

        setSize(1250, 780);
        setMinimumSize(new Dimension(1000, 650));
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
        contentPanel.setBorder(
                new EmptyBorder(25, 30, 25, 30)
        );

        mainPanel.add(contentPanel, BorderLayout.CENTER);

        add(mainPanel, BorderLayout.CENTER);

        showDashboard();
    }

    // ================= SIDEBAR =================

    private JPanel createSidebar() {

        JPanel sidebar = new JPanel();

        sidebar.setLayout(
                new BoxLayout(sidebar, BoxLayout.Y_AXIS)
        );

        sidebar.setBackground(new Color(25, 65, 52));
        sidebar.setPreferredSize(new Dimension(245, 0));

        sidebar.setBorder(
                new EmptyBorder(25, 18, 20, 18)
        );

        JLabel logo = new JLabel("☪ TAWKIT");

        logo.setFont(new Font("Arial", Font.BOLD, 25));
        logo.setForeground(Color.WHITE);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel("ADMINISTRATION");

        subtitle.setFont(new Font("Arial", Font.PLAIN, 10));
        subtitle.setForeground(new Color(180, 210, 195));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(logo);
        sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(subtitle);
        sidebar.add(Box.createVerticalStrut(45));

        addSectionLabel(sidebar, "MENU PRINCIPAL");

        addMenuButton(sidebar, "▣   Tableau de bord",
                this::showDashboard);

        addMenuButton(sidebar, "♙   Utilisateurs",
                () -> showPage("Gestion des utilisateurs"));

        addMenuButton(sidebar, "⌖   Pays et villes",
                () -> showPage("Gestion des pays et villes"));

        addMenuButton(sidebar, "▦   Jours fériés",
                () -> showPage("Gestion des jours fériés"));

        addMenuButton(sidebar, "♫   Récitateurs",
                () -> showPage("Gestion des récitateurs"));

        addMenuButton(sidebar, "▧   Fonds d'écran",
                () -> showPage("Gestion des fonds d'écran"));

        addMenuButton(sidebar, "◷   Horaires de prière",
                () -> showPage("Gestion des horaires de prière"));

        addMenuButton(sidebar, "☾   Calendrier hégirien",
                () -> showPage("Gestion du calendrier hégirien"));

        addMenuButton(sidebar, "▤   Contenu religieux",
                () -> showPage("Gestion du contenu religieux"));

        addMenuButton(sidebar, "✉   Annonces",
                () -> showPage("Gestion des annonces"));

        sidebar.add(Box.createVerticalStrut(25));

        addSectionLabel(sidebar, "CONFIGURATION");

        addMenuButton(sidebar, "◷   Journal d'audit",
                () -> showPage("Journal d'audit"));

        if (isSuperAdmin()) {
            addMenuButton(sidebar, "⚙   Paramètres",
                    () -> showPage("Paramètres"));
        }

        sidebar.add(Box.createVerticalGlue());

        JButton logoutButton =
                new JButton("↪   Déconnexion");

        styleSidebarButton(logoutButton);

        logoutButton.setForeground(
                new Color(255, 190, 190)
        );

        logoutButton.addActionListener(e -> logout());

        sidebar.add(logoutButton);

        return sidebar;
    }

    private boolean isSuperAdmin() {
        return SessionManager.hasRole(Role.SUPER_ADMIN);
    }

    private void addSectionLabel(
            JPanel sidebar,
            String title
    ) {

        JLabel label = new JLabel(title);

        label.setFont(new Font("Arial", Font.BOLD, 11));
        label.setForeground(new Color(160, 190, 175));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(label);
        sidebar.add(Box.createVerticalStrut(12));
    }

    private void addMenuButton(
            JPanel sidebar,
            String title,
            Runnable action
    ) {

        JButton button = new JButton(title);

        styleSidebarButton(button);

        button.addActionListener(e -> action.run());

        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(6));
    }

    private void styleSidebarButton(JButton button) {

        button.setFont(new Font("Arial", Font.PLAIN, 14));
        button.setForeground(new Color(225, 240, 230));
        button.setBackground(new Color(25, 65, 52));

        button.setBorder(
                new EmptyBorder(12, 10, 12, 5)
        );

        button.setHorizontalAlignment(
                SwingConstants.LEFT
        );

        button.setAlignmentX(Component.LEFT_ALIGNMENT);

        button.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 45)
        );

        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );
    }

    // ================= HEADER =================

    private JPanel createHeader() {

        JPanel header = new JPanel(new BorderLayout());

        header.setBackground(surface);

        header.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(
                                0, 0, 1, 0, borderColor
                        ),
                        new EmptyBorder(15, 30, 15, 30)
                )
        );

        pageLabel = new JLabel("Tableau de bord");

        pageLabel.setFont(
                new Font("Arial", Font.BOLD, 17)
        );

        pageLabel.setForeground(textColor);

        User user = SessionManager.getCurrentUser();

        String username = user != null
                ? user.username()
                : "Administrateur";

        JLabel profile = new JLabel(
                "●  " + username + "   "
        );

        profile.setFont(
                new Font("Arial", Font.BOLD, 13)
        );

        profile.setForeground(primary);

        header.add(pageLabel, BorderLayout.WEST);
        header.add(profile, BorderLayout.EAST);

        return header;
    }

    // ================= DASHBOARD =================

    private void showDashboard() {

        contentPanel.removeAll();

        pageLabel.setText("Tableau de bord");

        JPanel dashboard = new JPanel();

        dashboard.setLayout(
                new BoxLayout(dashboard, BoxLayout.Y_AXIS)
        );

        dashboard.setBackground(background);

        User user = SessionManager.getCurrentUser();

        String username = user != null
                ? user.username()
                : "Administrateur";

        // Welcome section

        JPanel titlePanel =
                new JPanel(new BorderLayout());

        titlePanel.setBackground(background);
        titlePanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titleTexts = new JPanel();

        titleTexts.setLayout(
                new BoxLayout(titleTexts, BoxLayout.Y_AXIS)
        );

        titleTexts.setBackground(background);

        JLabel title = new JLabel(
                "Bonjour, " + username + " !"
        );

        title.setFont(
                new Font("Arial", Font.BOLD, 28)
        );

        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Voici un aperçu de votre application Tawkit."
        );

        subtitle.setFont(
                new Font("Arial", Font.PLAIN, 14)
        );

        subtitle.setForeground(Color.GRAY);

        titleTexts.add(title);
        titleTexts.add(Box.createVerticalStrut(8));
        titleTexts.add(subtitle);

        JButton refreshButton =
                new JButton("↻ Actualiser");

        refreshButton.setFocusPainted(false);

        refreshButton.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        refreshButton.addActionListener(
                e -> showDashboard()
        );

        titlePanel.add(titleTexts, BorderLayout.WEST);
        titlePanel.add(refreshButton, BorderLayout.EAST);

        dashboard.add(titlePanel);

        dashboard.add(Box.createVerticalStrut(25));

        // Statistics title

        JLabel statisticsTitle =
                new JLabel("Statistiques générales");

        statisticsTitle.setFont(
                new Font("Arial", Font.BOLD, 19)
        );

        statisticsTitle.setForeground(textColor);

        statisticsTitle.setAlignmentX(
                Component.LEFT_ALIGNMENT
        );

        dashboard.add(statisticsTitle);

        dashboard.add(Box.createVerticalStrut(15));

        // Eight statistics cards

        JPanel statistics = new JPanel(
                new GridLayout(2, 4, 15, 15)
        );

        statistics.setBackground(background);
        statistics.setAlignmentX(Component.LEFT_ALIGNMENT);

        statistics.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 300)
        );

        try {

            int users = dashboardDao.countUsers();
            int activeUsers = dashboardDao.countActiveUsers();
            int inactiveUsers = dashboardDao.countInactiveUsers();
            int admins = dashboardDao.countAdmins();
            int superAdmins = dashboardDao.countSuperAdmins();
            int cities = dashboardDao.countCities();
            int announcements = dashboardDao.countAnnouncements();
            int reciters = dashboardDao.countActiveReciters();

            statistics.add(createStatCard(
                    "Utilisateurs",
                    String.valueOf(users),
                    "Total des comptes",
                    new Color(48, 112, 166)
            ));

            statistics.add(createStatCard(
                    "Comptes actifs",
                    String.valueOf(activeUsers),
                    "Utilisateurs actifs",
                    new Color(39, 145, 100)
            ));

            statistics.add(createStatCard(
                    "Comptes inactifs",
                    String.valueOf(inactiveUsers),
                    "Utilisateurs désactivés",
                    new Color(195, 135, 55)
            ));

            statistics.add(createStatCard(
                    "Administrateurs",
                    String.valueOf(admins),
                    "Rôle ADMIN",
                    new Color(116, 92, 170)
            ));

            statistics.add(createStatCard(
                    "Super administrateurs",
                    String.valueOf(superAdmins),
                    "Rôle SUPER_ADMIN",
                    new Color(168, 91, 125)
            ));

            statistics.add(createStatCard(
                    "Villes",
                    String.valueOf(cities),
                    "Villes enregistrées",
                    new Color(42, 137, 145)
            ));

            statistics.add(createStatCard(
                    "Annonces",
                    String.valueOf(announcements),
                    "Annonces enregistrées",
                    new Color(180, 125, 65)
            ));

            statistics.add(createStatCard(
                    "Récitateurs actifs",
                    String.valueOf(reciters),
                    "Récitateurs disponibles",
                    new Color(78, 135, 90)
            ));

        } catch (SQLException e) {

            e.printStackTrace();

            JLabel error = new JLabel(
                    "Impossible de charger les statistiques."
            );

            error.setForeground(Color.RED);

            statistics.add(error);
        }

        dashboard.add(statistics);

        dashboard.add(Box.createVerticalStrut(30));

        // Activity and quick actions

        JPanel bottom = new JPanel(
                new GridLayout(1, 2, 18, 18)
        );

        bottom.setBackground(background);
        bottom.setAlignmentX(Component.LEFT_ALIGNMENT);

        bottom.add(createActivityPanel());
        bottom.add(createQuickActionsPanel());

        dashboard.add(bottom);

        // Scroll support

        JScrollPane scrollPane =
                new JScrollPane(dashboard);

        scrollPane.setBorder(null);
        scrollPane.setBackground(background);

        scrollPane.getViewport().setBackground(background);

        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        contentPanel.add(
                scrollPane,
                BorderLayout.CENTER
        );

        refreshContent();
    }

    // ================= STATISTIC CARD =================

    private JPanel createStatCard(
            String title,
            String value,
            String description,
            Color accent
    ) {

        JPanel card = new JPanel();

        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS)
        );

        card.setBackground(surface);

        card.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(
                                0, 4, 0, 0, accent
                        ),
                        BorderFactory.createCompoundBorder(
                                BorderFactory.createLineBorder(
                                        borderColor
                                ),
                                new EmptyBorder(15, 15, 15, 15)
                        )
                )
        );

        JLabel titleLabel = new JLabel(title);

        titleLabel.setFont(
                new Font("Arial", Font.BOLD, 13)
        );

        titleLabel.setForeground(textColor);

        JLabel valueLabel = new JLabel(value);

        valueLabel.setFont(
                new Font("Arial", Font.BOLD, 28)
        );

        valueLabel.setForeground(accent);

        JLabel descriptionLabel =
                new JLabel(description);

        descriptionLabel.setFont(
                new Font("Arial", Font.PLAIN, 11)
        );

        descriptionLabel.setForeground(Color.GRAY);

        card.add(titleLabel);
        card.add(Box.createVerticalStrut(12));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(descriptionLabel);

        return card;
    }

    // ================= RECENT ACTIVITIES =================

    private JPanel createActivityPanel() {

        JPanel panel = createWhitePanel();

        JLabel title = new JLabel("Activités récentes");

        title.setFont(
                new Font("Arial", Font.BOLD, 17)
        );

        title.setForeground(textColor);

        panel.add(title);
        panel.add(Box.createVerticalStrut(20));

        try {

            List<AuditLog> logs =
                    auditLogDao.findRecent(5);

            if (logs.isEmpty()) {

                panel.add(new JLabel(
                        "Aucune activité enregistrée."
                ));

            } else {

                DateTimeFormatter formatter =
                        DateTimeFormatter.ofPattern(
                                "dd/MM/yyyy HH:mm"
                        );

                for (AuditLog log : logs) {

                    String date = log.getCreatedAt() != null
                            ? log.getCreatedAt().format(formatter)
                            : "";

                    String action = log.getAction() != null
                            ? log.getAction()
                            : "";

                    String entity = log.getEntity() != null
                            ? log.getEntity()
                            : "";

                    JLabel activity = new JLabel(
                            action + " — " + entity
                                    + "   (" + date + ")"
                    );

                    activity.setFont(
                            new Font("Arial", Font.PLAIN, 12)
                    );

                    activity.setForeground(textColor);

                    panel.add(activity);

                    panel.add(
                            Box.createVerticalStrut(12)
                    );
                }
            }

        } catch (SQLException e) {

            panel.add(new JLabel(
                    "Impossible de charger les activités."
            ));

            e.printStackTrace();
        }

        return panel;
    }

    // ================= QUICK ACTIONS =================

    private JPanel createQuickActionsPanel() {

        JPanel panel = createWhitePanel();

        JLabel title = new JLabel("Actions rapides");

        title.setFont(
                new Font("Arial", Font.BOLD, 17)
        );

        title.setForeground(textColor);

        panel.add(title);
        panel.add(Box.createVerticalStrut(20));

        addQuickButton(
                panel,
                "+  Gérer les utilisateurs",
                "Gestion des utilisateurs"
        );

        addQuickButton(
                panel,
                "+  Ajouter une ville",
                "Gestion des pays et villes"
        );

        addQuickButton(
                panel,
                "+  Publier une annonce",
                "Gestion des annonces"
        );

        return panel;
    }

    private JPanel createWhitePanel() {

        JPanel panel = new JPanel();

        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS)
        );

        panel.setBackground(surface);

        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                borderColor
                        ),
                        new EmptyBorder(22, 22, 22, 22)
                )
        );

        return panel;
    }

    private void addQuickButton(
            JPanel panel,
            String text,
            String page
    ) {

        JButton button = new JButton(text);

        button.setFont(
                new Font("Arial", Font.PLAIN, 13)
        );

        button.setForeground(primary);
        button.setBackground(surface);

        button.setAlignmentX(Component.LEFT_ALIGNMENT);

        button.setFocusPainted(false);

        button.setCursor(
                Cursor.getPredefinedCursor(
                        Cursor.HAND_CURSOR
                )
        );

        button.addActionListener(
                e -> showPage(page)
        );

        panel.add(button);

        panel.add(Box.createVerticalStrut(10));
    }

    // ================= PAGE NAVIGATION =================

    private void showPage(String pageName) {

        if ("Paramètres".equals(pageName)
                && !isSuperAdmin()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Accès réservé au SUPER_ADMIN.",
                    "Accès refusé",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        contentPanel.removeAll();

        pageLabel.setText(pageName);

        switch (pageName) {

            case "Gestion des fonds d'écran":
                contentPanel.add(new WallpaperManagementPanel(), BorderLayout.CENTER);
                break;

            case "Gestion des horaires de prière":
                contentPanel.add(new PrayerScheduleManagementPanel(), BorderLayout.CENTER);
                break;

            case "Gestion du calendrier hégirien":
                contentPanel.add(new HijriManagementPanel(), BorderLayout.CENTER);
                break;

            case "Gestion des utilisateurs":

                contentPanel.add(
                        new UserManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Gestion des pays et villes":

                contentPanel.add(
                        new CountryManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Gestion des jours fériés":

                contentPanel.add(
                        new HolidayManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Gestion des récitateurs":

                contentPanel.add(
                        new ReciterManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Gestion du contenu religieux":

                contentPanel.add(
                        new ReligiousContentPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Gestion des annonces":

                contentPanel.add(
                        new AnnouncementManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Journal d'audit":

                contentPanel.add(
                        new AuditLogManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            case "Paramètres":

                contentPanel.add(
                        new SettingsManagementPanel(),
                        BorderLayout.CENTER
                );

                break;

            default:

                JPanel pagePanel = new JPanel();

                pagePanel.setLayout(
                        new BoxLayout(
                                pagePanel,
                                BoxLayout.Y_AXIS
                        )
                );

                pagePanel.setBackground(background);

                JLabel pageTitle = new JLabel(pageName);

                pageTitle.setFont(
                        new Font("Arial", Font.BOLD, 27)
                );

                pageTitle.setForeground(textColor);

                JLabel message = new JLabel(
                        "Cette page n'existe pas."
                );

                message.setFont(
                        new Font("Arial", Font.PLAIN, 14)
                );

                message.setForeground(Color.GRAY);

                pagePanel.add(pageTitle);

                pagePanel.add(
                        Box.createVerticalStrut(15)
                );

                pagePanel.add(message);

                contentPanel.add(
                        pagePanel,
                        BorderLayout.CENTER
                );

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
            SwingUtilities.invokeLater(ma.tawkit.Main::start);
        }
    }
}

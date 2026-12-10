package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.SuperAdminDashboardDao;
import ma.tawkit.dao.SuperAdminDashboardDao.Activity;
import ma.tawkit.dao.SuperAdminDashboardDao.DayCount;
import ma.tawkit.dao.SuperAdminDashboardDao.Stats;
import ma.tawkit.ui.theme.Icons;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tableau de bord national du SUPER_ADMIN (style Tawkit : bleu nuit, texte doré).
 * Les données sont chargées en arrière-plan (SwingWorker) : l'interface ne se fige pas.
 */
public class SuperAdminDashboardPanel extends JPanel {

    private static final int RECENT_LIMIT = 7;

    private final SuperAdminDashboardDao dao;

    private final StatCard adminsCard;
    private final StatCard citiesCard;
    private final StatCard usersCard;
    private final StatCard activeCard;
    private final StatCard securityCard;
    private final StatCard activityCard;

    private final MiniCharts.LineChart lineChart = new MiniCharts.LineChart();
    private final MiniCharts.Donut donut = new MiniCharts.Donut();

    private final JPanel activityList = new JPanel();
    private final JLabel updatedLabel = new JLabel(" ");
    private final JButton refreshButton = new RoundButton("Actualiser");

    private final Runnable onAdmins;
    private final Runnable onUsers;
    private final Runnable onCities;
    private final Runnable onSecurity;
    private final Runnable onAudit;
    private final Runnable onAnnouncements;

    private SwingWorker<Data, Void> worker;

    private record Data(Stats stats, List<Activity> activities, List<DayCount> days,
                        Map<String, Integer> roles) {
    }

    public SuperAdminDashboardPanel(
            Runnable onAdmins, Runnable onUsers, Runnable onCities,
            Runnable onSecurity, Runnable onAudit, Runnable onAnnouncements) {
        this(new SuperAdminDashboardDao(), onAdmins, onUsers, onCities, onSecurity, onAudit, onAnnouncements);
    }

    SuperAdminDashboardPanel(
            SuperAdminDashboardDao dao,
            Runnable onAdmins, Runnable onUsers, Runnable onCities,
            Runnable onSecurity, Runnable onAudit, Runnable onAnnouncements) {

        this.dao = dao;
        this.onAdmins = onAdmins;
        this.onUsers = onUsers;
        this.onCities = onCities;
        this.onSecurity = onSecurity;
        this.onAudit = onAudit;
        this.onAnnouncements = onAnnouncements;

        adminsCard = new StatCard("Super administrateurs", "Équipe nationale", Icons.Type.ADMINS, Skin.BLUE, onAdmins);
        citiesCard = new StatCard("Villes couvertes", "Organisation territoriale", Icons.Type.GLOBE, Skin.TEAL, onCities);
        usersCard = new StatCard("Utilisateurs", "Comptes de l'application", Icons.Type.USERS, new Color(70, 140, 220), onUsers);
        activeCard = new StatCard("Comptes actifs", "Comptes opérationnels", Icons.Type.ROLES, Skin.GREEN, onUsers);
        securityCard = new StatCard("Alertes de sécurité", "Surveillance nationale", Icons.Type.SECURITY, Skin.AMBER, onSecurity);
        activityCard = new StatCard("Activités (24 h)", "Suivi global des actions", Icons.Type.AUDIT, Skin.ROSE, onAudit);

        donut.setColor("SUPER_ADMIN", Skin.GOLD);
        donut.setColor("USER", Skin.GREEN);

        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(6, 6, 20, 14));

        content.add(buildHeader());
        content.add(Box.createVerticalStrut(18));
        content.add(buildCards());
        content.add(Box.createVerticalStrut(16));
        content.add(twoColumns(
                chartCard("Connexions · 7 derniers jours", lineChart),
                chartCard("Répartition des comptes", donut), 0.62, 250));
        content.add(Box.createVerticalStrut(16));
        content.add(twoColumns(buildActivityPanel(), buildQuickActions(), 0.62, 395));

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        refresh();
    }

    // ================= CONSTRUCTION =================

    private JPanel buildHeader() {

        User user = SessionManager.getCurrentUser();
        String username = user != null ? user.username() : "Super administrateur";

        int hour = LocalDateTime.now().getHour();
        String greeting = hour < 12 ? "Bonjour" : hour < 18 ? "Bon après-midi" : "Bonsoir";

        JLabel title = new JLabel(greeting + ", " + username);
        title.setFont(Skin.font(Font.BOLD, 28));
        title.setForeground(Skin.GOLD);

        String today = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH));
        JLabel subtitle = new JLabel("Vue globale de l'administration nationale — " + today);
        subtitle.setFont(Skin.font(Font.PLAIN, 14));
        subtitle.setForeground(Skin.MUTED);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(title);
        texts.add(Box.createVerticalStrut(6));
        texts.add(subtitle);

        stylePrimaryButton(refreshButton);
        refreshButton.setIcon(Icons.icon(Icons.Type.REFRESH, 16, Color.WHITE));
        refreshButton.setIconTextGap(8);
        refreshButton.addActionListener(e -> refresh());

        updatedLabel.setFont(Skin.font(Font.PLAIN, 11));
        updatedLabel.setForeground(Skin.MUTED);

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setOpaque(false);
        refreshButton.setAlignmentX(Component.RIGHT_ALIGNMENT);
        updatedLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);
        right.add(refreshButton);
        right.add(Box.createVerticalStrut(6));
        right.add(updatedLabel);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(texts, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        return header;
    }

    private JPanel buildCards() {
        JPanel grid = new JPanel(new GridLayout(2, 3, 14, 14));
        grid.setOpaque(false);
        grid.add(adminsCard);
        grid.add(citiesCard);
        grid.add(usersCard);
        grid.add(activeCard);
        grid.add(securityCard);
        grid.add(activityCard);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 290));
        grid.setPreferredSize(new Dimension(600, 290));
        return grid;
    }

    private JPanel twoColumns(JComponent left, JComponent right, double leftWeight, int height) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;

        c.gridx = 0;
        c.weightx = leftWeight;
        c.insets = new Insets(0, 0, 0, 14);
        row.add(left, c);

        c.gridx = 1;
        c.weightx = 1 - leftWeight;
        c.insets = new Insets(0, 0, 0, 0);
        row.add(right, c);

        row.setPreferredSize(new Dimension(600, height));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return row;
    }

    private JPanel chartCard(String title, JComponent chart) {
        Skin.Card card = new Skin.Card(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(16, 18, 14, 18));

        JLabel t = new JLabel(title);
        t.setFont(Skin.font(Font.BOLD, 15));
        t.setForeground(Skin.GOLD);
        card.add(t, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActivityPanel() {

        Skin.Card panel = new Skin.Card(new BorderLayout(0, 12));
        panel.setBorder(new EmptyBorder(16, 18, 14, 18));

        JLabel title = new JLabel("Activité récente");
        title.setFont(Skin.font(Font.BOLD, 15));
        title.setForeground(Skin.GOLD);

        JButton all = linkButton("Tout voir →", onAudit);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.WEST);
        top.add(all, BorderLayout.EAST);

        activityList.setLayout(new BoxLayout(activityList, BoxLayout.Y_AXIS));
        activityList.setOpaque(false);
        activityList.add(infoLabel("Chargement…"));

        panel.add(top, BorderLayout.NORTH);
        panel.add(activityList, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildQuickActions() {

        Skin.Card panel = new Skin.Card();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(16, 18, 14, 18));

        JLabel title = new JLabel("Actions rapides");
        title.setFont(Skin.font(Font.BOLD, 15));
        title.setForeground(Skin.GOLD);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(title);
        panel.add(Box.createVerticalStrut(14));

        addQuick(panel, "Gérer les super administrateurs", Icons.Type.ADMINS, onAdmins);
        addQuick(panel, "Gérer les utilisateurs", Icons.Type.USERS, onUsers);
        addQuick(panel, "Pays et villes", Icons.Type.GLOBE, onCities);
        addQuick(panel, "Surveillance de la sécurité", Icons.Type.SECURITY, onSecurity);
        addQuick(panel, "Journal d'audit global", Icons.Type.AUDIT, onAudit);
        addQuick(panel, "Publier une annonce nationale", Icons.Type.ANNOUNCE, onAnnouncements);
        return panel;
    }

    private void addQuick(JPanel panel, String text, Icons.Type icon, Runnable action) {
        JButton b = new RoundButton(text);
        stylePrimaryButton(b);
        b.setIcon(Icons.icon(icon, 16, Color.WHITE));
        b.setIconTextGap(10);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        b.addActionListener(e -> action.run());
        panel.add(b);
        panel.add(Box.createVerticalStrut(9));
    }

    // ================= CHARGEMENT ASYNCHRONE =================

    private void refresh() {

        if (worker != null && !worker.isDone()) {
            return;
        }

        refreshButton.setEnabled(false);
        updatedLabel.setText("Chargement…");

        worker = new SwingWorker<>() {
            @Override
            protected Data doInBackground() throws Exception {
                return new Data(
                        dao.loadStats(),
                        dao.findRecentActivity(RECENT_LIMIT),
                        dao.loginsLast7Days(),
                        dao.countByRole());
            }

            @Override
            protected void done() {
                refreshButton.setEnabled(true);
                try {
                    Data data = get();
                    applyStats(data.stats());
                    applyActivities(data.activities());
                    applyCharts(data.days(), data.roles());
                    updatedLabel.setText("Mis à jour à "
                            + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
                } catch (Exception ex) {
                    showError(ex);
                }
            }
        };
        worker.execute();
    }

    private void applyStats(Stats s) {
        adminsCard.set(String.valueOf(s.admins()), "Équipe nationale");
        citiesCard.set(String.valueOf(s.cities()), "Dans " + s.countries() + " pays");
        usersCard.set(String.valueOf(s.totalUsers()), s.inactiveUsers() + " compte(s) désactivé(s)");

        int pct = s.totalUsers() == 0 ? 0 : Math.round(100f * s.activeUsers() / s.totalUsers());
        activeCard.set(String.valueOf(s.activeUsers()), pct + " % des comptes");

        securityCard.set(String.valueOf(s.lockedAccounts()),
                "verrouillé(s) · " + s.failedLogins24h() + " échec(s) / 24 h");
        securityCard.setAccent(s.lockedAccounts() > 0 || s.failedLogins24h() >= 10 ? Skin.DANGER : Skin.AMBER);

        activityCard.set(String.valueOf(s.activities24h()), "action(s) enregistrée(s)");
    }

    private void applyCharts(List<DayCount> days, Map<String, Integer> roles) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH);
        List<String> labels = new ArrayList<>();
        int[] ok = new int[days.size()];
        int[] ko = new int[days.size()];
        for (int i = 0; i < days.size(); i++) {
            labels.add(days.get(i).day().format(f));
            ok[i] = days.get(i).success();
            ko[i] = days.get(i).failed();
        }
        lineChart.setData(labels, ok, ko);
        donut.setData(roles);
    }

    private void applyActivities(List<Activity> activities) {

        activityList.removeAll();

        if (activities.isEmpty()) {
            activityList.add(infoLabel("Aucune activité enregistrée."));
        }

        for (Activity a : activities) {
            activityList.add(activityRow(a));
            activityList.add(Box.createVerticalStrut(9));
        }

        activityList.revalidate();
        activityList.repaint();
    }

    private void showError(Exception ex) {

        StatCard[] cards = {adminsCard, citiesCard, usersCard, activeCard, securityCard, activityCard};
        for (StatCard c : cards) {
            c.set("!", "Données indisponibles");
        }

        activityList.removeAll();
        activityList.add(infoLabel("Impossible de charger les données : " + rootMessage(ex)));
        activityList.revalidate();
        activityList.repaint();

        updatedLabel.setText("Échec du chargement");
    }

    private static String rootMessage(Throwable t) {
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    // ================= LIGNE D'ACTIVITÉ =================

    private JPanel activityRow(Activity a) {

        Color dot = switch (a.action() == null ? "" : a.action()) {
            case "LOGIN_FAILED", "LOGIN_BLOCKED", "LOGIN_REFUSED", "SUPER_ADMIN_DEACTIVATED" -> Skin.DANGER;
            case "LOGIN_OK" -> Skin.GREEN;
            default -> Skin.BLUE_HOVER;
        };

        JLabel bullet = new JLabel("●");
        bullet.setForeground(dot);
        bullet.setFont(Skin.font(Font.PLAIN, 12));

        String who = a.username() != null ? a.username() : "système / inconnu";
        String entity = a.entity() != null && !a.entity().isBlank() ? " — " + entityLabel(a.entity()) : "";

        JLabel main = new JLabel(actionLabel(a.action()) + entity);
        main.setFont(Skin.font(Font.BOLD, 12));
        main.setForeground(Skin.TEXT);

        String detail = who + (a.details() != null && !a.details().isBlank() ? " · " + a.details() : "");
        JLabel sub = new JLabel(detail);
        sub.setFont(Skin.font(Font.PLAIN, 11));
        sub.setForeground(Skin.MUTED);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(main);
        texts.add(sub);

        JLabel time = new JLabel(timeAgo(a.date()));
        time.setFont(Skin.font(Font.PLAIN, 11));
        time.setForeground(Skin.MUTED);

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.add(bullet, BorderLayout.WEST);
        row.add(texts, BorderLayout.CENTER);
        row.add(time, BorderLayout.EAST);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        return row;
    }

    private static String actionLabel(String action) {
        if (action == null) return "Action";
        return switch (action) {
            case "LOGIN_OK" -> "Connexion réussie";
            case "LOGIN_FAILED" -> "Échec de connexion";
            case "LOGIN_BLOCKED" -> "Compte verrouillé";
            case "LOGIN_REFUSED" -> "Compte désactivé";
            case "PASSWORD_CHANGED" -> "Mot de passe modifié";
            case "SUPER_ADMIN_CREATED" -> "Super administrateur créé";
            case "SUPER_ADMIN_UPDATED" -> "Super administrateur modifié";
            case "SUPER_ADMIN_ACTIVATED" -> "Super administrateur activé";
            case "SUPER_ADMIN_DEACTIVATED" -> "Super administrateur désactivé";
            default -> action;
        };
    }

    private static String entityLabel(String entity) {
        return switch (entity) {
            case "app_user" -> "compte utilisateur";
            case "city" -> "ville";
            case "country" -> "pays";
            case "announcement" -> "annonce";
            default -> entity;
        };
    }

    private static String timeAgo(LocalDateTime date) {
        if (date == null) return "";
        long min = Math.max(0, Duration.between(date, LocalDateTime.now()).toMinutes());
        if (min < 1) return "à l'instant";
        if (min < 60) return "il y a " + min + " min";
        long h = min / 60;
        if (h < 24) return "il y a " + h + " h";
        long d = h / 24;
        if (d < 7) return "il y a " + d + " j";
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    // ================= OUTILS DE STYLE =================

    private JLabel infoLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Skin.font(Font.PLAIN, 12));
        l.setForeground(Skin.MUTED);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void stylePrimaryButton(JButton b) {
        b.setBackground(Skin.BLUE);
        b.setForeground(Color.WHITE);
        b.setFont(Skin.font(Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setBorder(new EmptyBorder(10, 14, 10, 14));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                b.setBackground(Skin.BLUE_HOVER);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setBackground(Skin.BLUE);
            }
        });
    }

    private JButton linkButton(String text, Runnable action) {
        JButton b = new JButton(text);
        b.setFont(Skin.font(Font.BOLD, 12));
        b.setForeground(Skin.GOLD);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }


    // ================= BOUTON ARRONDI =================

    private static final class RoundButton extends JButton {

        RoundButton(String text) {
            super(text);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ================= CARTE STATISTIQUE =================

    private static final class StatCard extends Skin.Card {

        private final JLabel valueLabel = new JLabel("…");
        private final JLabel descLabel;
        private final Icons.Type icon;
        private Color accent;
        private boolean hover;

        StatCard(String title, String description, Icons.Type icon, Color accent, Runnable onClick) {

            super(new BorderLayout());
            this.icon = icon;
            this.accent = accent;

            setBorder(new EmptyBorder(16, 22, 14, 18));

            JLabel titleLabel = new JLabel(title);
            titleLabel.setFont(Skin.font(Font.BOLD, 13));
            titleLabel.setForeground(Skin.TEXT);

            valueLabel.setFont(Skin.font(Font.BOLD, 32));
            valueLabel.setForeground(Skin.TEXT);

            descLabel = new JLabel(description);
            descLabel.setFont(Skin.font(Font.PLAIN, 11));
            descLabel.setForeground(Skin.MUTED);

            JPanel texts = new JPanel();
            texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
            texts.setOpaque(false);
            titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            valueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            descLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            texts.add(titleLabel);
            texts.add(Box.createVerticalStrut(8));
            texts.add(valueLabel);
            texts.add(Box.createVerticalStrut(6));
            texts.add(descLabel);
            add(texts, BorderLayout.CENTER);

            if (onClick != null) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText("Ouvrir « " + title + " »");
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        onClick.run();
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }
                });
            }
        }

        void set(String value, String description) {
            valueLabel.setText(value);
            descLabel.setText(description);
        }

        void setAccent(Color color) {
            this.accent = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // barre d'accent à gauche
            g2.setColor(accent);
            g2.fillRoundRect(0, 14, 4, getHeight() - 28, 4, 4);

            // pastille d'icône à droite
            int box = 40;
            int bx = getWidth() - box - 16;
            int by = 16;
            g2.setColor(Skin.alpha(accent, hover ? 70 : 45));
            g2.fillRoundRect(bx, by, box, box, 12, 12);
            Icons.paint(g2, icon, bx + 9, by + 9, 22, accent);

            if (hover) {
                g2.setColor(Skin.alpha(accent, 160));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
            }
            g2.dispose();
        }
    }
}
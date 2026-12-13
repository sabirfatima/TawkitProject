package ma.tawkit.ui.superadmin;


import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.SuperAdminDashboardDao;
import ma.tawkit.ui.admin.HijriManagementPanel;
import ma.tawkit.ui.admin.HolidayManagementPanel;
import ma.tawkit.ui.admin.PrayerScheduleManagementPanel;
import ma.tawkit.ui.admin.WallpaperManagementPanel;
import ma.tawkit.ui.admin.ReciterManagementPanel;
import ma.tawkit.ui.admin.ReligiousContentPanel;
import ma.tawkit.ui.admin.SettingsManagementPanel;
import ma.tawkit.ui.base.BaseFrame;
import ma.tawkit.ui.theme.Icons;
import ma.tawkit.ui.theme.Skin;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Fenêtre principale du SUPER_ADMIN, au style de l'application Tawkit :
 * fond bleu nuit, texte doré, barre du haut arrondie, menu repliable.
 *
 * - Déconnexion propre : fermeture de la session.
 * - Expiration de session après INACTIVITY_MINUTES minutes sans activité.
 */
public class SuperAdminFrame extends BaseFrame {

    private static final int INACTIVITY_MINUTES = 15;
    private static final int SIDEBAR_WIDTH = 272;
    private static final int SIDEBAR_COLLAPSED = 84;

    private final SuperAdminDashboardDao dao;

    private final JPanel contentPanel = new JPanel(new BorderLayout());
    private JLabel pageLabel;
    private Skin.Card sidebar;
    private JLabel chipName;
    private final JPanel chipAvatarHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));

    private final Map<String, NavButton> navButtons = new HashMap<>();
    private final List<NavButton> allNav = new ArrayList<>();
    private final List<JComponent> expandedOnly = new ArrayList<>();
    private NavButton activeNav;
    private boolean collapsed;

    private Timer inactivityTimer;
    private Timer badgeTimer;
    private AWTEventListener activityListener;
    private volatile long lastActivity = System.currentTimeMillis();

    public SuperAdminFrame() {
        this(new SuperAdminDashboardDao());
    }

    SuperAdminFrame(SuperAdminDashboardDao dao) {
        super(prepareSkin());

        if (!SessionManager.hasRole(Role.SUPER_ADMIN)) {
            Skin.deactivate();
            throw new IllegalStateException("Accès réservé au SUPER_ADMIN.");
        }

        this.dao = dao;

        setSize(1350, 820);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);

        initializeUI();
        startTimers();
    }

    /** Active le style Tawkit AVANT la création des composants. */
    private static String prepareSkin() {
        Skin.activate();
        return "Tawkit | Super Administration";
    }

    // =====================================================================
    //  INTERFACE
    // =====================================================================

    private void initializeUI() {

        Backdrop root = new Backdrop(new BorderLayout());
        setContentPane(root);

        root.add(createHeader(), BorderLayout.NORTH);
        root.add(createSidebar(), BorderLayout.WEST);

        contentPanel.setOpaque(false);
        contentPanel.setBorder(new EmptyBorder(0, 0, 12, 12));
        root.add(contentPanel, BorderLayout.CENTER);

        showDashboard();
    }

    private JComponent createHeader() {

        Skin.Card bar = new Skin.Card(new BorderLayout(), new Color(15, 24, 44, 238), Skin.BORDER, 24);
        bar.setBorder(new EmptyBorder(9, 14, 9, 14));

        // ----- gauche -----
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        left.setOpaque(false);

        SquareButton menu = new SquareButton(Icons.Type.MENU, Skin.BLUE, "Réduire / agrandir le menu");
        menu.addActionListener(e -> toggleSidebar());

        JLabel brand = new JLabel("TAWKIT  SUPER ADMIN");
        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.TRACKING, 0.12);
        brand.setFont(Skin.font(Font.BOLD, 18).deriveFont(attrs));
        brand.setForeground(Skin.GOLD);

        JPanel divider = new JPanel();
        divider.setBackground(Skin.BORDER);
        divider.setPreferredSize(new Dimension(1, 30));

        pageLabel = new JLabel("Tableau de bord national");
        pageLabel.setFont(Skin.font(Font.BOLD, 15));
        pageLabel.setForeground(Skin.TEXT);

        left.add(menu);
        left.add(brand);
        left.add(divider);
        left.add(pageLabel);

        // ----- droite -----
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);

        JLabel hijri = new JLabel(hijriText());
        hijri.setFont(Skin.font(Font.BOLD, 13));
        hijri.setForeground(Skin.TEXT);

        JLabel greg = new JLabel(LocalDate.now().format(
                DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)));
        greg.setFont(Skin.font(Font.PLAIN, 11));
        greg.setForeground(Skin.MUTED);

        JPanel dates = new JPanel();
        dates.setLayout(new BoxLayout(dates, BoxLayout.Y_AXIS));
        dates.setOpaque(false);
        hijri.setAlignmentX(Component.RIGHT_ALIGNMENT);
        greg.setAlignmentX(Component.RIGHT_ALIGNMENT);
        dates.add(hijri);
        dates.add(greg);

        SquareButton settings = new SquareButton(Icons.Type.SETTINGS, Skin.BLUE, "Paramètres");
        settings.addActionListener(e -> showNationalSettings());

        SquareButton logout = new SquareButton(Icons.Type.LOGOUT, new Color(196, 70, 60), "Se déconnecter");
        logout.addActionListener(e -> logout());

        right.add(dates);
        right.add(settings);
        right.add(logout);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(12, 12, 10, 12));
        wrapper.add(bar, BorderLayout.CENTER);
        return wrapper;
    }

    private static String hijriText() {
        try {
            return HijriUtils.format(HijriUtils.adjustDate(HijriUtils.today(), ma.tawkit.service.HijriSettings.offset()), Locale.FRENCH);
        } catch (Exception e) {
            return "";
        }
    }

    private JComponent createSidebar() {

        sidebar = new Skin.Card(new BorderLayout(), new Color(15, 24, 44, 242), Skin.BORDER, 24);
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 100));
        sidebar.setBorder(new EmptyBorder(16, 12, 12, 12));

        // ----- marque -----
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.add(new LogoMark());

        JLabel title = new JLabel("TAWKIT");
        title.setFont(Skin.font(Font.BOLD, 20));
        title.setForeground(Skin.GOLD);
        JLabel sub = new JLabel("SUPER ADMINISTRATION");
        sub.setFont(Skin.font(Font.PLAIN, 10));
        sub.setForeground(Skin.MUTED);

        JPanel brandTexts = new JPanel();
        brandTexts.setLayout(new BoxLayout(brandTexts, BoxLayout.Y_AXIS));
        brandTexts.setOpaque(false);
        brandTexts.add(title);
        brandTexts.add(sub);
        brand.add(brandTexts);
        expandedOnly.add(brandTexts);
        brand.setBorder(new EmptyBorder(0, 2, 14, 0));

        // ----- menu -----
        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setOpaque(false);

        section(menu, "ADMINISTRATION NATIONALE");
        nav(menu, "dashboard", Icons.Type.DASHBOARD, "Tableau de bord", this::showDashboard);
        nav(menu, "admins", Icons.Type.ADMINS, "Administrateurs", this::showAdminManagement);
        nav(menu, "users", Icons.Type.USERS, "Utilisateurs", this::showUserManagement);
        nav(menu, "cities", Icons.Type.GLOBE, "Pays et villes", this::showCountryCityManagement);

        section(menu, "CONTENU RELIGIEUX");
        nav(menu, "holidays", Icons.Type.HOLIDAY, "Jours fériés", this::showHolidays);
        nav(menu, "reciters", Icons.Type.RECITER, "Récitateurs", this::showReciters);
        nav(menu, "content", Icons.Type.BOOK, "Contenu religieux", this::showReligiousContent);
        nav(menu, "wallpapers", Icons.Type.DASHBOARD, "Fonds d'écran", () ->
                show("wallpapers", "Fonds d'écran", WallpaperManagementPanel::new));
        nav(menu, "prayer", Icons.Type.HOLIDAY, "Horaires de prière", () ->
                show("prayer", "Horaires de prière", PrayerScheduleManagementPanel::new));
        nav(menu, "hijri", Icons.Type.HOLIDAY, "Calendrier hégirien", () ->
                show("hijri", "Calendrier hégirien", HijriManagementPanel::new));

        section(menu, "COMMUNICATION");
        nav(menu, "announcements", Icons.Type.ANNOUNCE, "Annonces nationales", this::showNationalAnnouncements);
        nav(menu, "notifications", Icons.Type.MAIL, "Centre de notifications", this::showNotificationCenter);

        section(menu, "GOUVERNANCE");
        nav(menu, "audit", Icons.Type.AUDIT, "Journal d'audit global", this::showAuditLog);
        nav(menu, "settings", Icons.Type.SETTINGS, "Paramètres", this::showNationalSettings);

        JScrollPane scroll = new JScrollPane(menu,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        Skin.thinScrollBars(scroll);

        sidebar.add(brand, BorderLayout.NORTH);
        sidebar.add(scroll, BorderLayout.CENTER);
        sidebar.add(createUserChip(), BorderLayout.SOUTH);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(0, 12, 12, 0));
        wrapper.add(sidebar, BorderLayout.CENTER);
        return wrapper;
    }

    private JComponent createUserChip() {

        User user = SessionManager.getCurrentUser();
        String name = user != null ? user.username() : "admin";

        JPanel chip = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        chip.setOpaque(false);
        chip.setBorder(new EmptyBorder(10, 2, 0, 0));
        chipAvatarHolder.setOpaque(false);
        chipAvatarHolder.add(new Avatar(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase()));
        chip.add(chipAvatarHolder);

        JLabel n = new JLabel(name);
        chipName = n;
        n.setFont(Skin.font(Font.BOLD, 13));
        n.setForeground(Skin.TEXT);
        JLabel r = new JLabel("Super administrateur");
        r.setFont(Skin.font(Font.PLAIN, 11));
        r.setForeground(Skin.MUTED);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(n);
        texts.add(r);
        chip.add(texts);
        expandedOnly.add(texts);

        // Clic sur le profil : ouvre « Mon profil »
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.setToolTipText("Mon profil");
        chip.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                SuperAdminProfileDialog.open(SuperAdminFrame.this, SuperAdminFrame.this::refreshUserChip);
            }
        });

        // Met à jour le nom affiché dès que la session change (profil, modification de son propre compte)
        SessionManager.addListener(u -> SwingUtilities.invokeLater(this::refreshUserChip));
        return chip;
    }

    private void refreshUserChip() {
        User u = SessionManager.getCurrentUser();
        if (u == null || chipName == null || !isDisplayable()) return;
        chipName.setText(u.username());
        chipAvatarHolder.removeAll();
        chipAvatarHolder.add(new Avatar(u.username().isEmpty() ? "?" : u.username().substring(0, 1).toUpperCase()));
        chipAvatarHolder.revalidate();
        chipAvatarHolder.repaint();
    }

    private void section(JPanel menu, String text) {
        JLabel l = new JLabel(text);
        l.setFont(Skin.font(Font.BOLD, 10));
        l.setForeground(Skin.MUTED);
        l.setBorder(new EmptyBorder(14, 8, 6, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        menu.add(l);
        expandedOnly.add(l);
    }

    private void nav(JPanel menu, String key, Icons.Type icon, String label, Runnable action) {
        NavButton b = new NavButton(icon, label, action);
        navButtons.put(key, b);
        allNav.add(b);
        menu.add(b);
        menu.add(Box.createVerticalStrut(3));
    }

    private void toggleSidebar() {
        collapsed = !collapsed;
        sidebar.setPreferredSize(new Dimension(collapsed ? SIDEBAR_COLLAPSED : SIDEBAR_WIDTH, 100));
        for (JComponent c : expandedOnly) c.setVisible(!collapsed);
        for (NavButton b : allNav) b.setCollapsed(collapsed);
        sidebar.getParent().revalidate();
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private void setActive(String key) {
        NavButton b = navButtons.get(key);
        if (activeNav != null) activeNav.setActive(false);
        activeNav = b;
        if (b != null) b.setActive(true);
    }

    // =====================================================================
    //  MODULES
    // =====================================================================

    private void show(String key, String title, Supplier<JComponent> factory) {

        contentPanel.removeAll();
        pageLabel.setText(title);
        setActive(key);

        JComponent panel;
        try {
            panel = factory.get();
        } catch (RuntimeException ex) {
            JLabel error = new JLabel("Impossible d'ouvrir cette page : " + ex.getMessage(),
                    SwingConstants.CENTER);
            error.setForeground(Skin.DANGER);
            panel = error;
        }

        JComponent page = panel;

        if (!"dashboard".equals(key)) {
            Skin.Card frame = new Skin.Card(new BorderLayout(),
                    new Color(11, 18, 32, 240), Skin.BORDER, 20);
            frame.setBorder(new EmptyBorder(14, 16, 14, 16));
            frame.add(panel, BorderLayout.CENTER);
            page = frame;
        }

        contentPanel.add(page, BorderLayout.CENTER);
        Skin.restyle(page);
        refreshContent();
    }

    private void showDashboard() {
        show("dashboard", "Tableau de bord national",
                () -> new SuperAdminDashboardPanel(
                        dao,
                        this::showAdminManagement,
                        this::showUserManagement,
                        this::showCountryCityManagement,
                        this::showSecurityManagement,
                        this::showAuditLog,
                        this::showNationalAnnouncements));
    }

    private void showAdminManagement() {
        show("admins", "Gestion des super administrateurs", SuperAdminManagementPanel::new);
    }

    private void showUserManagement() {
        show("users", "Gestion des utilisateurs", UserManagementPanel::new);
    }

    private void showCountryCityManagement() {
        show("cities", "Pays et villes", CountryCityManagementPanel::new);
    }

    private void showAuditLog() {
        show("audit", "Journal d'audit global", SuperAdminAuditLogPanel::new);
    }

    private void showSecurityManagement() {
        show("security", "Sécurité", SecurityManagementPanel::new);
    }

    private void showNationalSettings() {
        show("settings", "Paramètres nationaux", SettingsManagementPanel::new);
    }

    private void showHolidays() {
        show("holidays", "Jours fériés", HolidayManagementPanel::new);
    }

    private void showReciters() {
        show("reciters", "Récitateurs", ReciterManagementPanel::new);
    }

    private void showReligiousContent() {
        show("content", "Contenu religieux", ReligiousContentPanel::new);
    }

    private void showNationalAnnouncements() {
        show("announcements", "Annonces nationales", NationalAnnouncementPanel::new);
    }

    private void showNotificationCenter() {
        show("notifications", "Centre de notifications", NotificationCenterPanel::new);
    }

    private void refreshContent() {
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    // =====================================================================
    //  SESSION : badges, inactivité, déconnexion
    // =====================================================================

    private void startTimers() {

        activityListener = event -> lastActivity = System.currentTimeMillis();
        Toolkit.getDefaultToolkit().addAWTEventListener(activityListener,
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);

        inactivityTimer = new Timer(30_000, e -> {
            long idle = System.currentTimeMillis() - lastActivity;
            if (idle >= INACTIVITY_MINUTES * 60_000L) {
                stopTimers();
                JOptionPane.showMessageDialog(this,
                        "Votre session a expiré après " + INACTIVITY_MINUTES
                                + " minutes d'inactivité.\nVeuillez vous reconnecter.",
                        "Session expirée", JOptionPane.INFORMATION_MESSAGE);
                performLogout();
            }
        });
        inactivityTimer.start();

        badgeTimer = new Timer(60_000, e -> refreshBadges());
        badgeTimer.setInitialDelay(1_500);
        badgeTimer.start();
    }

    private void stopTimers() {
        if (inactivityTimer != null) inactivityTimer.stop();
        if (badgeTimer != null) badgeTimer.stop();
        if (activityListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(activityListener);
            activityListener = null;
        }
    }

    private void refreshBadges() {
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return dao.loadStats().lockedAccounts();
            }

            @Override
            protected void done() {
                try {
                    NavButton b = navButtons.get("security");
                    if (b != null) b.setBadge(get());
                } catch (Exception ignored) {
                    // base indisponible : on garde l'ancien badge
                }
            }
        }.execute();
    }

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment vous déconnecter ?",
                "Déconnexion",
                JOptionPane.YES_NO_OPTION
        );

        if (choice == JOptionPane.YES_OPTION) {
            performLogout();
        }
    }

    /** Ferme la session proprement. */
    private void performLogout() {
        stopTimers();
        SessionManager.logout();
        dispose();
        SwingUtilities.invokeLater(ma.tawkit.Main::start);
    }

    @Override
    public void dispose() {
        stopTimers();
        Skin.deactivate();
        super.dispose();
    }

    // =====================================================================
    //  COMPOSANTS GRAPHIQUES
    // =====================================================================

    /** Fond dégradé bleu nuit avec une discrète silhouette de mosquée. */
    private static final class Backdrop extends JPanel {

        Backdrop(LayoutManager layout) {
            super(layout);
            setOpaque(true);
            setBackground(Skin.BG);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            g2.setPaint(new GradientPaint(0, 0, Skin.BG_TOP, 0, h, Skin.BG_BOTTOM));
            g2.fillRect(0, 0, w, h);

            // lueur chaude à l'horizon
            g2.setPaint(new RadialGradientPaint(
                    new Point(w * 3 / 5, h + 40), Math.max(w, h) * 0.55f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(150, 105, 70, 90), new Color(150, 105, 70, 0)}));
            g2.fillRect(0, 0, w, h);

            // silhouette de mosquée
            g2.setColor(new Color(5, 8, 16, 215));
            int mx = (int) (w * 0.72);
            int base = h;
            g2.fillRect(mx - 170, base - 80, 340, 80);
            g2.fill(new Ellipse2D.Double(mx - 80, base - 170, 160, 200));
            g2.fill(new Ellipse2D.Double(mx - 170, base - 125, 84, 110));
            g2.fill(new Ellipse2D.Double(mx + 86, base - 125, 84, 110));
            g2.fillRect(mx - 1, base - 196, 3, 30);
            minaret(g2, mx - 235, base, 20, 250);
            minaret(g2, mx + 215, base, 20, 250);
            g2.dispose();
        }

        private void minaret(Graphics2D g2, int x, int base, int w, int height) {
            g2.fillRect(x, base - height, w, height);
            g2.fillRect(x - 5, base - height + 38, w + 10, 6);
            int[] xs = {x - 3, x + w / 2, x + w + 3};
            int[] ys = {base - height, base - height - 42, base - height};
            g2.fillPolygon(xs, ys, 3);
        }
    }

    /** Bouton carré arrondi avec icône (barre du haut). */
    private static final class SquareButton extends JButton {

        private final Icons.Type icon;
        private final Color base;
        private boolean hover;

        SquareButton(Icons.Type icon, Color base, String tooltip) {
            this.icon = icon;
            this.base = base;
            setToolTipText(tooltip);
            setPreferredSize(new Dimension(40, 40));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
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

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = hover ? new Color(
                    Math.min(255, base.getRed() + 22),
                    Math.min(255, base.getGreen() + 22),
                    Math.min(255, base.getBlue() + 22)) : base;
            g2.setColor(c);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            Icons.paint(g2, icon, (getWidth() - 20) / 2, (getHeight() - 20) / 2, 20, Color.WHITE);
            g2.dispose();
        }
    }

    /** Pastille bleue avec un croissant blanc. */
    private static final class LogoMark extends JComponent {

        LogoMark() {
            setPreferredSize(new Dimension(40, 40));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Skin.BLUE);
            g2.fillRoundRect(0, 0, 40, 40, 14, 14);
            Area moon = new Area(new Ellipse2D.Double(10, 9, 21, 21));
            moon.subtract(new Area(new Ellipse2D.Double(16, 5, 21, 21)));
            g2.setColor(Color.WHITE);
            g2.fill(moon);
            g2.dispose();
        }
    }

    /** Cercle doré avec l'initiale de l'utilisateur. */
    private static final class Avatar extends JComponent {

        private final String letter;

        Avatar(String letter) {
            this.letter = letter;
            setPreferredSize(new Dimension(38, 38));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Skin.GOLD);
            g2.fillOval(0, 0, 37, 37);
            g2.setColor(new Color(40, 30, 10));
            g2.setFont(Skin.font(Font.BOLD, 16));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(letter, (38 - fm.stringWidth(letter)) / 2, (38 + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    /** Bouton du menu : icône dessinée, libellé, surbrillance, badge. */
    private static final class NavButton extends JButton {

        private final Icons.Type icon;
        private final String label;
        private boolean active;
        private boolean hover;
        private boolean collapsed;
        private int badge;

        NavButton(Icons.Type icon, String label, Runnable action) {
            this.icon = icon;
            this.label = label;
            setForeground(Skin.TEXT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(10, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            getAccessibleContext().setAccessibleName(label);
            addActionListener(e -> action.run());
            addMouseListener(new MouseAdapter() {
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

        void setActive(boolean v) {
            active = v;
            repaint();
        }

        void setCollapsed(boolean v) {
            collapsed = v;
            setToolTipText(v ? label : null);
            repaint();
        }

        void setBadge(int n) {
            badge = Math.max(0, n);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            if (active) {
                g2.setColor(Skin.BLUE);
                g2.fillRoundRect(0, 1, w, h - 2, 16, 16);
            } else if (hover) {
                g2.setColor(new Color(255, 255, 255, 22));
                g2.fillRoundRect(0, 1, w, h - 2, 16, 16);
            }

            Color fg = active ? Color.WHITE : hover ? Skin.TEXT : new Color(196, 206, 228);
            int ix = collapsed ? (w - 20) / 2 : 16;
            Icons.paint(g2, icon, ix, (h - 20) / 2, 20, fg);

            if (!collapsed) {
                g2.setColor(fg);
                g2.setFont(Skin.font(active ? Font.BOLD : Font.PLAIN, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(label, 48, (h + fm.getAscent() - fm.getDescent()) / 2);

                if (badge > 0) {
                    String t = badge > 99 ? "99+" : String.valueOf(badge);
                    g2.setFont(Skin.font(Font.BOLD, 11));
                    fm = g2.getFontMetrics();
                    int bw = Math.max(20, fm.stringWidth(t) + 12);
                    int bx = w - bw - 12;
                    g2.setColor(Skin.DANGER);
                    g2.fillRoundRect(bx, (h - 20) / 2, bw, 20, 20, 20);
                    g2.setColor(Color.WHITE);
                    g2.drawString(t, bx + (bw - fm.stringWidth(t)) / 2,
                            (h + fm.getAscent() - fm.getDescent()) / 2);
                }
            } else if (badge > 0) {
                g2.setColor(Skin.DANGER);
                g2.fillOval(ix + 15, (h - 20) / 2 - 2, 10, 10);
            }
            g2.dispose();
        }
    }
}
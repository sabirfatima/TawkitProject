package ma.tawkit.ui.user;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BaseFrame;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.audio.AdhanService;
import ma.tawkit.ui.user.audio.AdminSettings;
import ma.tawkit.ui.user.qibla.QiblaPanel;
import ma.tawkit.ui.user.calendar.CalendarPanel;
import ma.tawkit.ui.user.dashboard.DashboardPanel;
import ma.tawkit.ui.user.hadith.HadithPanel;
import ma.tawkit.ui.user.prayer.PrayerTimesPanel;
import ma.tawkit.ui.user.quran.QuranPanel;
import ma.tawkit.ui.user.settings.UserSettingsPanel;
import ma.tawkit.ui.user.tasbih.TasbihPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class UserFrame extends BaseFrame {

    private static final Color GOLD_ACCENT  = new Color(201, 168, 76);
    // Solid colour (no alpha): a translucent colour on an opaque Swing component leaves ghost traces.
    private static final Color DRAWER_BG    = new Color(13, 40, 28);
    private static final Color TRANSPARENT  = new Color(0, 0, 0, 0);
    private static final int   DRAWER_WIDTH = 340;
    private static final int   TOPBAR_HEIGHT = 46;
    private static final int   MAX_OVERLAY_ALPHA = 130;
    /** Opacity (0-255) of the veil laid over the wallpaper so texts stay readable. Lower = more visible wallpaper. */
    private static final int   WALLPAPER_VEIL_ALPHA_LIGHT = 150;
    private static final int   WALLPAPER_VEIL_ALPHA_DARK  = 95;   // dark theme: a lighter veil, otherwise every wallpaper looks black

    private final JLayeredPane layeredPane = new JLayeredPane();

    // Common wallpaper: painted ONCE here, behind every page (pages must be non-opaque).
    private final JPanel contentPanel = new JPanel(new BorderLayout()) {
        private BufferedImage cache;
        private String cacheId;
        private int cacheW, cacheH;

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            String id = WallpaperManager.getSelectedId();
            if (cache == null || w != cacheW || h != cacheH || !id.equals(cacheId)) {
                cache = WallpaperManager.render(id, w, h);
                cacheW = w;
                cacheH = h;
                cacheId = id;
            }
            g.drawImage(cache, 0, 0, null);

            // Veil in the theme colour: keeps texts readable (the image underneath is fully opaque, so no ghost traces)
            Color bg = ThemeManager.getColor("background");
            int veil = ThemeManager.isDarkMode() ? WALLPAPER_VEIL_ALPHA_DARK : WALLPAPER_VEIL_ALPHA_LIGHT;
            g.setColor(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), veil));
            g.fillRect(0, 0, w, h);
        }
    };
    private final JPanel drawerPanel = new JPanel();
    private final JButton hamburgerBtn;
    private final JButton logoutButton = new JButton();

    // Top bar shown above every page except the dashboard (the hamburger lives here, so it never covers a title)
    private final JPanel topBar = new JPanel(new BorderLayout(10, 0));
    private final JLabel topBarTitle = new JLabel();

    // Dark layer behind the drawer. Painted by hand so the transparency never leaves ghost traces.
    private int overlayAlpha = 0;
    private final JPanel overlayBackdrop = new JPanel() {
        @Override
        protected void paintComponent(Graphics g) {
            if (overlayAlpha <= 0) return;
            g.setColor(new Color(0, 0, 0, overlayAlpha));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    };

    private boolean drawerOpen = false;
    private double drawerProgress = 0.0;   // 0 = fully hidden, 1 = fully visible
    private Timer drawerTimer;

    private final Runnable onLogout;
    /** Non-null = mode visiteur (non connecté) : page d'accueil seule, bouton « Se connecter » dans le header. */
    private final Runnable onLoginRequest;
    private final AdhanService adhanService = new AdhanService(this);
    private final Runnable languageListener = () -> SwingUtilities.invokeLater(this::refreshTexts);
    private final Runnable wallpaperListener = () -> SwingUtilities.invokeLater(contentPanel::repaint);
    private String currentPage = "";
    private Component currentComponent;

    private final List<DrawerNavItem> drawerItems = new ArrayList<>();

    public UserFrame() {
        this(() -> SwingUtilities.invokeLater(ma.tawkit.Main::start));
    }

    public UserFrame(Runnable onLogout) {
        this(onLogout, null);
    }

    /**
     * Fenêtre visiteur : uniquement la première page (dashboard), sans menu latéral,
     * sans tasbih, sans chatbot ni paramètres. {@code onLoginRequest} est appelé par le bouton « Se connecter ».
     */
    public static UserFrame guest(Runnable onLoginRequest) {
        return new UserFrame(null, java.util.Objects.requireNonNull(onLoginRequest));
    }

    private UserFrame(Runnable onLogout, Runnable onLoginRequest) {
        super("Tawkit Salat");
        this.onLogout = onLogout;
        this.onLoginRequest = onLoginRequest;

        setSize(1240, 780);
        setMinimumSize(new Dimension(960, 620));
        setLocationRelativeTo(null);

        hamburgerBtn = createHamburgerButton();

        initializeUI();
        refreshTexts();
        I18n.addLanguageChangeListener(languageListener);
        WallpaperManager.addChangeListener(wallpaperListener);

        // Adhan et chatbot tafsir (arabe si l'app est en droite-a-gauche, sinon francais) : réservés aux connectés
        if (!isGuest()) {
            adhanService.start();
            installChatbot(() -> I18n.isRightToLeft() ? "ar" : "fr");
        }
    }

    // ------------------------------------------------------------------ hamburger + top bar

    private JButton createHamburgerButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isRollover()) {
                    g2.setColor(new Color(255, 255, 255, 40));
                    g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
                }
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                int w = 16;
                g2.drawLine(cx - w / 2, cy - 6, cx + w / 2, cy - 6);
                g2.drawLine(cx - w / 2, cy,     cx + w / 2, cy);
                g2.drawLine(cx - w / 2, cy + 6, cx + w / 2, cy + 6);
                g2.dispose();
            }
        };
        btn.setPreferredSize(new Dimension(36, 34));
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setRolloverEnabled(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setToolTipText("Menu");
        btn.addActionListener(e -> toggleDrawer());
        return btn;
    }

    private void buildTopBar() {
        topBar.setOpaque(true);
        topBar.setBackground(ThemeManager.getColor("primary"));
        topBar.setBorder(new EmptyBorder(6, 12, 6, 12));
        topBar.setPreferredSize(new Dimension(100, TOPBAR_HEIGHT));

        topBarTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        topBarTitle.setForeground(Color.WHITE);

        topBar.add(hamburgerBtn, BorderLayout.LINE_START);
        topBar.add(topBarTitle, BorderLayout.CENTER);
        topBar.add(new NotificationBell(), BorderLayout.LINE_END);
    }

    // ------------------------------------------------------------------ layout

    private void initializeUI() {
        contentPanel.setBackground(ThemeManager.getColor("background"));
        contentPanel.setOpaque(true);

        overlayBackdrop.setOpaque(false);
        overlayBackdrop.setVisible(false);
        overlayBackdrop.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { closeDrawer(); }
        });

        setContentPane(layeredPane);
        layeredPane.setLayout(null);
        layeredPane.add(contentPanel,    Integer.valueOf(0));

        // Visiteur : pas de menu latéral ni de barre du haut (une seule page)
        if (!isGuest()) {
            buildTopBar();
            buildDrawer();
            layeredPane.add(overlayBackdrop, Integer.valueOf(1));
            layeredPane.add(drawerPanel,     Integer.valueOf(2));
        }

        layeredPane.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                layoutLayers();
            }
        });

        // Escape closes the menu
        KeyStroke esc = KeyStroke.getKeyStroke("ESCAPE");
        layeredPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(esc, "closeDrawer");
        layeredPane.getActionMap().put("closeDrawer", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { closeDrawer(); }
        });

        navigateTo("dashboard");
    }

    private boolean isGuest() {
        return onLoginRequest != null;
    }

    private boolean isRtl() {
        return I18n.isRightToLeft();
    }

    /** Places content, backdrop and drawer according to the window size, the drawer progress and the text direction. */
    private void layoutLayers() {
        int w = layeredPane.getWidth();
        int h = layeredPane.getHeight();
        contentPanel.setBounds(0, 0, w, h);
        overlayBackdrop.setBounds(0, 0, w, h);

        int visible = (int) Math.round(DRAWER_WIDTH * drawerProgress);
        int x = isRtl() ? w - visible : visible - DRAWER_WIDTH;
        drawerPanel.setBounds(x, 0, DRAWER_WIDTH, h);

        overlayAlpha = (int) Math.round(MAX_OVERLAY_ALPHA * drawerProgress);
        overlayBackdrop.setVisible(drawerProgress > 0.0);
        overlayBackdrop.repaint();
    }

    // ------------------------------------------------------------------ drawer

    private void buildDrawer() {
        drawerPanel.setLayout(new BorderLayout());
        drawerPanel.setBackground(DRAWER_BG);
        drawerPanel.setOpaque(true);
        // swallow clicks so nothing happens behind the drawer
        drawerPanel.addMouseListener(new MouseAdapter() { });

        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);
        inner.setBorder(new EmptyBorder(24, 18, 20, 18));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(304, 56));
        header.setMinimumSize(new Dimension(0, 56));
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setBorder(new EmptyBorder(0, 0, 10, 0));

        JPanel titleStack = new JPanel();
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
        titleStack.setOpaque(false);

        JLabel logo = new JLabel("TAWKIT SALAT");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 20));
        logo.setForeground(GOLD_ACCENT);

        JLabel subtitle = new JLabel("ESPACE UTILISATEUR");
        subtitle.setFont(new Font("Segoe UI", Font.BOLD, 10));
        subtitle.setForeground(new Color(175, 205, 190));

        titleStack.add(logo);
        titleStack.add(Box.createVerticalStrut(2));
        titleStack.add(subtitle);
        header.add(titleStack, BorderLayout.CENTER);

        // Vector close button
        JButton closeBtn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isRollover()) {
                    g2.setColor(new Color(255, 255, 255, 35));
                    g2.fillOval(4, 4, getWidth() - 8, getHeight() - 8);
                }
                g2.setColor(getModel().isRollover() ? Color.WHITE : new Color(200, 220, 210));
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int pad = 12;
                g2.drawLine(pad, pad, getWidth() - pad, getHeight() - pad);
                g2.drawLine(getWidth() - pad, pad, pad, getHeight() - pad);
                g2.dispose();
            }
        };
        closeBtn.setPreferredSize(new Dimension(36, 36));
        closeBtn.setMinimumSize(new Dimension(36, 36));
        closeBtn.setMaximumSize(new Dimension(36, 36));
        closeBtn.setOpaque(false);
        closeBtn.setContentAreaFilled(false);
        closeBtn.setBorderPainted(false);
        closeBtn.setFocusPainted(false);
        closeBtn.setRolloverEnabled(true);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.setToolTipText("Fermer le menu");
        closeBtn.addActionListener(e -> closeDrawer());

        JPanel closeHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        closeHolder.setOpaque(false);
        closeHolder.setPreferredSize(new Dimension(40, 40));
        closeHolder.setMaximumSize(new Dimension(40, 40));
        closeHolder.add(closeBtn);
        header.add(closeHolder, BorderLayout.LINE_END);

        inner.add(header);

        JSeparator sep = new JSeparator();
        sep.setForeground(new Color(201, 168, 76, 120));
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        inner.add(sep);
        inner.add(Box.createVerticalStrut(18));

        // Navigation entries with custom vector icons
        addDrawerItem(inner, "dashboard", DrawerIconType.DASHBOARD, "user.dashboard");
        addDrawerItem(inner, "prayer",    DrawerIconType.PRAYER,    "user.prayer_times");
        addDrawerItem(inner, "quran",     DrawerIconType.QURAN,     "user.quran");
        addDrawerItem(inner, "hadith",    DrawerIconType.HADITH,    "user.hadith");
        addDrawerItem(inner, "calendar",  DrawerIconType.CALENDAR,  "user.calendar");
        addDrawerItem(inner, "tasbih",    DrawerIconType.TASBIH,    "user.tasbih");
        if (AdminSettings.isEnabled("module_qibla")) {
            addDrawerItem(inner, "qibla", DrawerIconType.QIBLA, "user.qibla");
        }
        addDrawerItem(inner, "settings",  DrawerIconType.SETTINGS,  "user.preferences");

        inner.add(Box.createVerticalGlue());

        logoutButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        logoutButton.setForeground(Color.WHITE);
        logoutButton.setBackground(new Color(190, 50, 50));   // solid colour
        logoutButton.setOpaque(true);
        logoutButton.setBorderPainted(false);
        logoutButton.setFocusPainted(false);
        logoutButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoutButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        logoutButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoutButton.setBorder(new EmptyBorder(10, 14, 10, 14));
        logoutButton.addActionListener(e -> logout());
        inner.add(logoutButton);

        // BoxLayout (Y axis) misplaces everything when children have different alignments
        // (separator, struts and glue default to CENTER, items to LEFT): force one alignment for all.
        for (Component c : inner.getComponents()) {
            if (c instanceof JComponent jc) jc.setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        drawerPanel.add(inner, BorderLayout.CENTER);
        drawerPanel.setBounds(-DRAWER_WIDTH, 0, DRAWER_WIDTH, 800);
    }

    public enum DrawerIconType {
        DASHBOARD, PRAYER, QURAN, HADITH, CALENDAR, TASBIH, SETTINGS, QIBLA
    }

    private static class DrawerIconComponent extends JComponent {
        private final DrawerIconType type;
        private Color iconColor = GOLD_ACCENT;

        DrawerIconComponent(DrawerIconType type) {
            this.type = type;
            setPreferredSize(new Dimension(24, 24));
            setMinimumSize(new Dimension(24, 24));
            setMaximumSize(new Dimension(24, 24));
            setOpaque(false);
        }

        void setIconColor(Color color) {
            this.iconColor = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(iconColor);

            switch (type) {
                case DASHBOARD -> {
                    // 4-tile grid
                    int s = 8;
                    g2.fillRect(3, 3, s, s);
                    g2.fillRect(13, 3, s, s);
                    g2.fillRect(3, 13, s, s);
                    g2.fillRect(13, 13, s, s);
                }
                case PRAYER -> {
                    // Mosque dome and arch
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawRect(3, 10, 18, 11);
                    g2.drawArc(7, 12, 10, 9, 0, 180);
                    g2.drawArc(5, 4, 14, 12, 0, 180);
                    g2.drawLine(12, 1, 12, 5);
                }
                case QURAN -> {
                    // Open book
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawLine(12, 6, 12, 19);
                    g2.drawArc(2, 6, 10, 5, 0, 180);
                    g2.drawLine(2, 8, 2, 19);
                    g2.drawArc(2, 17, 10, 4, 180, 180);
                    g2.drawArc(12, 6, 10, 5, 0, 180);
                    g2.drawLine(22, 8, 22, 19);
                    g2.drawArc(12, 17, 10, 4, 180, 180);
                }
                case HADITH -> {
                    // 8-point star
                    g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = 12, cy = 12;
                    int r1 = 9, r2 = 5;
                    int[] xPoints = new int[16];
                    int[] yPoints = new int[16];
                    for (int i = 0; i < 16; i++) {
                        double angle = i * Math.PI / 8;
                        double r = (i % 2 == 0) ? r1 : r2;
                        xPoints[i] = (int) Math.round(cx + r * Math.cos(angle));
                        yPoints[i] = (int) Math.round(cy + r * Math.sin(angle));
                    }
                    g2.drawPolygon(xPoints, yPoints, 16);
                    g2.fillOval(cx - 2, cy - 2, 4, 4);
                }
                case CALENDAR -> {
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.drawRoundRect(3, 4, 18, 17, 4, 4);
                    g2.drawLine(3, 9, 21, 9);
                    g2.drawLine(7, 2, 7, 5);
                    g2.drawLine(17, 2, 17, 5);
                    g2.fillRect(7, 12, 2, 2);
                    g2.fillRect(11, 12, 2, 2);
                    g2.fillRect(15, 12, 2, 2);
                    g2.fillRect(7, 15, 2, 2);
                    g2.fillRect(11, 15, 2, 2);
                    g2.fillRect(15, 15, 2, 2);
                }
                case TASBIH -> {
                    // Prayer beads loop with tassel
                    g2.setStroke(new BasicStroke(1.5f));
                    int cx = 12, cy = 11;
                    int radius = 7;
                    for (int i = 0; i < 9; i++) {
                        double angle = i * (2 * Math.PI / 9);
                        int bx = (int) (cx + radius * Math.cos(angle));
                        int by = (int) (cy + radius * Math.sin(angle));
                        g2.fillOval(bx - 2, by - 2, 4, 4);
                    }
                    g2.drawLine(cx, cy + radius + 1, cx, 22);
                    g2.drawLine(cx - 2, 22, cx + 2, 22);
                }
                case QIBLA -> {
                    // Compass
                    g2.setStroke(new BasicStroke(1.8f));
                    g2.drawOval(3, 3, 18, 18);
                    g2.fillPolygon(new int[]{12, 15, 9}, new int[]{5, 13, 13}, 3);
                    g2.drawPolygon(new int[]{15, 12, 9}, new int[]{13, 19, 13}, 3);
                }
                case SETTINGS -> {
                    // Gear
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int cx = 12, cy = 12;
                    g2.drawOval(cx - 4, cy - 4, 8, 8);
                    for (int i = 0; i < 6; i++) {
                        double angle = i * Math.PI / 3;
                        int x1 = (int) (cx + 5 * Math.cos(angle));
                        int y1 = (int) (cy + 5 * Math.sin(angle));
                        int x2 = (int) (cx + 9 * Math.cos(angle));
                        int y2 = (int) (cy + 9 * Math.sin(angle));
                        g2.drawLine(x1, y1, x2, y2);
                    }
                }
            }

            g2.dispose();
        }
    }

    private static class DrawerNavItem extends JPanel {
        final String pageId;
        final DrawerIconComponent iconComp;
        final JLabel textLabel;
        boolean selected = false;

        DrawerNavItem(String pageId, DrawerIconType iconType, String labelText) {
            this.pageId = pageId;
            setLayout(new BorderLayout(14, 0));
            // Not opaque: the background (which may be translucent) is painted by hand below
            setOpaque(false);
            setBackground(TRANSPARENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            setPreferredSize(new Dimension(304, 46));
            setMinimumSize(new Dimension(0, 46));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setBorder(new EmptyBorder(10, 14, 10, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            iconComp = new DrawerIconComponent(iconType);

            textLabel = new JLabel(labelText);
            textLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            textLabel.setForeground(new Color(230, 240, 235));

            add(iconComp, BorderLayout.LINE_START);
            add(textLabel, BorderLayout.CENTER);

            MouseAdapter hover = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) {
                    if (!selected) {
                        setBackground(new Color(255, 255, 255, 22));
                        textLabel.setForeground(Color.WHITE);
                        iconComp.setIconColor(new Color(235, 205, 115));
                    }
                }

                @Override public void mouseExited(MouseEvent e) {
                    Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), DrawerNavItem.this);
                    if (!DrawerNavItem.this.contains(p) && !selected) {
                        setBackground(TRANSPARENT);
                        textLabel.setForeground(new Color(230, 240, 235));
                        iconComp.setIconColor(GOLD_ACCENT);
                    }
                }
            };
            addMouseListener(hover);
            iconComp.addMouseListener(hover);
            textLabel.addMouseListener(hover);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Color bg = getBackground();
            if (bg != null && bg.getAlpha() > 0) {
                g.setColor(bg);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            super.paintComponent(g);
        }

        void setSelected(boolean sel) {
            this.selected = sel;
            if (sel) {
                setBackground(new Color(201, 168, 76, 55));
                textLabel.setForeground(new Color(255, 235, 160));
                textLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
                iconComp.setIconColor(new Color(255, 235, 160));
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 4, 0, 0, GOLD_ACCENT),
                        new EmptyBorder(10, 10, 10, 14)
                ));
            } else {
                setBackground(TRANSPARENT);
                textLabel.setForeground(new Color(230, 240, 235));
                textLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                iconComp.setIconColor(GOLD_ACCENT);
                setBorder(new EmptyBorder(10, 14, 10, 14));
            }
            repaint();
        }
    }

    private void addDrawerItem(JPanel parent, String pageId, DrawerIconType iconType, String i18nKey) {
        String label = I18n.get("user", i18nKey);
        DrawerNavItem item = new DrawerNavItem(pageId, iconType, label);

        MouseAdapter navigationClick = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    navigateTo(pageId);
                    closeDrawer();
                }
            }
        };

        item.addMouseListener(navigationClick);
        item.iconComp.addMouseListener(navigationClick);
        item.textLabel.addMouseListener(navigationClick);

        Cursor hand = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        item.iconComp.setCursor(hand);
        item.textLabel.setCursor(hand);

        drawerItems.add(item);
        parent.add(item);
        parent.add(Box.createVerticalStrut(4));
    }

    // ------------------------------------------------------------------ navigation

    private static String titleKeyOf(String pageId) {
        return switch (pageId) {
            case "prayer"   -> "user.prayer_times";
            case "quran"    -> "user.quran";
            case "hadith"   -> "user.hadith";
            case "calendar" -> "user.calendar";
            case "tasbih"   -> "user.tasbih";
            case "settings" -> "user.preferences";
            case "qibla"    -> "user.qibla";
            default         -> "user.dashboard";
        };
    }

    public void navigateTo(String pageId) {
        // Visiteur : la page d'accueil est la seule accessible
        if (isGuest()) {
            pageId = "dashboard";
        }
        // Same page: nothing to rebuild (keeps the Tasbih counter, scroll position, ...)
        if (pageId.equals(currentPage) && currentComponent != null) {
            return;
        }
        this.currentPage = pageId;
        contentPanel.removeAll();

        Component nextPanel = switch (pageId) {
            case "dashboard" -> newDashboard();
            case "prayer"    -> new PrayerTimesPanel();
            case "quran"     -> new QuranPanel();
            case "hadith"    -> new HadithPanel();
            case "calendar"  -> new CalendarPanel();
            case "tasbih"    -> new TasbihPanel(this::navigateTo);
            case "settings"  -> new UserSettingsPanel();
            case "qibla"     -> new QiblaPanel();
            default          -> newDashboard();
        };

        // Pages are transparent so the common wallpaper (painted by contentPanel) shows through
        if (nextPanel instanceof JComponent page) {
            page.setOpaque(false);
        }

        this.currentComponent = nextPanel;

        // Dashboard has its own menu button; every other page gets the top bar
        if (!"dashboard".equals(pageId)) {
            topBarTitle.setText(I18n.get("user", titleKeyOf(pageId)));
            contentPanel.add(topBar, BorderLayout.NORTH);
        }
        contentPanel.add(nextPanel, BorderLayout.CENTER);

        for (DrawerNavItem item : drawerItems) {
            item.setSelected(item.pageId.equals(pageId));
        }

        applyOrientationToContent();
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private DashboardPanel newDashboard() {
        if (isGuest()) {
            // Toute carte cliquable (Coran, hadith, prières...) renvoie vers la connexion
            return new DashboardPanel(null, page -> onLoginRequest.run(), null, onLoginRequest);
        }
        return new DashboardPanel(this::logout, this::navigateTo, this::toggleDrawer);
    }

    private void applyOrientationToContent() {
        ComponentOrientation orientation = isRtl()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;
        contentPanel.applyComponentOrientation(orientation);
    }

    // ------------------------------------------------------------------ drawer animation
    public void toggleDrawer() {
        if (isGuest()) return;
        if (drawerOpen) closeDrawer(); else openDrawer();
    }

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        animateDrawerTo(1.0);
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        animateDrawerTo(0.0);
    }

    private void animateDrawerTo(double target) {
        if (drawerTimer != null) drawerTimer.stop();
        drawerTimer = new Timer(10, e -> {
            double diff = target - drawerProgress;
            double step = Math.max(0.04, Math.abs(diff) * 0.35);
            if (Math.abs(diff) <= step) {
                drawerProgress = target;
                ((Timer) e.getSource()).stop();
            } else {
                drawerProgress += Math.signum(diff) * step;
            }
            layoutLayers();
        });
        drawerTimer.start();
    }

    // ------------------------------------------------------------------ logout / texts / theme

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                I18n.get("user", "user.logout.confirm"),
                I18n.get("user", "user.logout.title"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (choice == JOptionPane.YES_OPTION) {
            SessionManager.logout();
            dispose();
            if (onLogout != null) onLogout.run();
        }
    }

    private void refreshTexts() {
        setTitle(I18n.get("app.title") + " - " + I18n.get("user", "user.title"));
        logoutButton.setText("\u21AA  " + I18n.get("user", "user.logout"));

        for (DrawerNavItem item : drawerItems) {
            item.textLabel.setText(I18n.get("user", titleKeyOf(item.pageId)));
        }
        topBarTitle.setText(I18n.get("user", titleKeyOf(currentPage)));

        ComponentOrientation orientation = isRtl()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;
        applyComponentOrientation(orientation);

        contentPanel.setBackground(ThemeManager.getColor("background"));
        topBar.setBackground(ThemeManager.getColor("primary"));
        if (currentComponent instanceof BasePanel bp) bp.refreshTheme();
        layoutLayers();   // drawer side depends on the text direction
        onChatbotLanguageChanged();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        contentPanel.setBackground(ThemeManager.getColor("background"));
        topBar.setBackground(ThemeManager.getColor("primary"));
        if (currentComponent instanceof BasePanel bp) bp.refreshTheme();
        repaint();
    }

    @Override
    public void dispose() {
        if (!isGuest()) adhanService.stop();
        if (drawerTimer != null) drawerTimer.stop();
        I18n.removeLanguageChangeListener(languageListener);
        WallpaperManager.removeChangeListener(wallpaperListener);
        super.dispose();
    }
}
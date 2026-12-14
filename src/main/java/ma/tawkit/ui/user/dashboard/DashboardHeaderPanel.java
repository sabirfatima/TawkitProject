package ma.tawkit.ui.user.dashboard;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.City;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.utils.CityUtils;
import ma.tawkit.utils.DateUtils;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.util.Locale;
import java.util.function.Consumer;

public class DashboardHeaderPanel extends BasePanel {

    // Le header est toujours sombre : couleurs fixes lisibles sur ce fond.
    private static final Color BRAND_COLOR = new Color(240, 205, 130);
    private static final Color TEXT_COLOR = new Color(240, 244, 238);
    private static final Color MUTED_COLOR = new Color(190, 205, 195);
    private static final Color BADGE_BG = new Color(26, 68, 148, 220);
    private static final Color BADGE_BORDER = new Color(220, 200, 150, 110);

    private final Consumer<String> pageNavigator;
    private final Runnable onToggleDrawer;
    /** Non-null = visiteur : pas de menu ni de paramètres, un bouton « Se connecter » à la place. */
    private final Runnable onLoginRequest;

    private final JButton hamburgerBtn;
    private final JButton loginBtn = new JButton();
    private final JLabel brandLabel = new JLabel("TAWKIT SALAT");
    private final JSeparator vSep = new JSeparator(SwingConstants.VERTICAL);
    private final JLabel greetingLabel = new JLabel();
    private final JLabel cityBadge = new JLabel();
    private final JLabel gregorianDateLabel = new JLabel();
    private final JLabel hijriDateLabel = new JLabel();
    private final JButton themeToggleBtn = new JButton();
    private final JButton settingsShortcutBtn = new JButton("\u2699");
    private JPanel dateBox;

    private City currentCity;
    private int hijriOffset = 0;

    // Met à jour la salutation et les dates (changement de période ou de jour).
    private final Timer refreshTimer = new Timer(60_000, e -> refreshTexts());

    public DashboardHeaderPanel(Consumer<String> pageNavigator) {
        this(pageNavigator, null);
    }

    public DashboardHeaderPanel(
            Consumer<String> pageNavigator,
            Runnable onToggleDrawer
    ) {
        this(pageNavigator, onToggleDrawer, null);
    }

    public DashboardHeaderPanel(
            Consumer<String> pageNavigator,
            Runnable onToggleDrawer,
            Runnable onLoginRequest
    ) {
        this.pageNavigator = pageNavigator;
        this.onToggleDrawer = onToggleDrawer;
        this.onLoginRequest = onLoginRequest;

        setLayout(new BorderLayout(16, 8));
        setOpaque(false);
        setBorder(new EmptyBorder(12, 20, 12, 20));

        hamburgerBtn = createHamburgerButton();

        loadData();
        buildUI();
        refreshTexts();

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updateResponsiveLayout();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        int x = 5;
        int y = 3;
        int width = getWidth() - 10;
        int height = getHeight() - 6;

        if (width > 0 && height > 0) {
            RoundRectangle2D panelShape = new RoundRectangle2D.Double(
                    x, y, width, height, 22, 22
            );

            // Translucent frosted glass effect (blurred look, not black)
            g2.setColor(new Color(20, 45, 60, 95));
            g2.fill(panelShape);

            g2.setStroke(new BasicStroke(1.2f));
            g2.setColor(new Color(255, 255, 255, 38));
            g2.draw(panelShape);
        }

        g2.dispose();
    }

    private JButton createHamburgerButton() {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(BADGE_BG);
                g2.fill(new RoundRectangle2D.Double(
                        1, 1, getWidth() - 2, getHeight() - 2, 8, 8
                ));

                g2.setColor(new Color(100, 175, 255));
                g2.setStroke(new BasicStroke(
                        2.2f,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                ));

                int cx = getWidth() / 2;
                int w = 15;

                g2.drawLine(cx - w / 2, 10, cx + w / 2, 10);
                g2.drawLine(cx - w / 2, 16, cx + w / 2, 16);
                g2.drawLine(cx - w / 2, 22, cx + w / 2, 22);

                g2.dispose();
            }
        };

        btn.setPreferredSize(new Dimension(34, 34));
        btn.setMaximumSize(new Dimension(34, 34));
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setToolTipText("Menu");

        btn.addActionListener(e -> {
            if (onToggleDrawer != null) {
                onToggleDrawer.run();
            }
        });

        return btn;
    }

    private boolean isGuest() {
        return onLoginRequest != null;
    }

    private void loadData() {
        User user = SessionManager.getCurrentUser();

        try {
            if (user != null && user.cityId() != null) {
                currentCity = new CityDao().findById(user.cityId());
            }

            if (currentCity == null) {
                var cities = new CityDao().findAll();
                if (!cities.isEmpty()) {
                    currentCity = cities.get(0);
                }
            }

            if (user != null) {
                UserPreference pref =
                        new UserPreferenceDao().findById(user.id());

                if (pref != null) {
                    hijriOffset = pref.getHijriOffset();
                }
            }
        } catch (SQLException e) {
            System.err.println(
                    "DashboardHeaderPanel: Erreur chargement : "
                            + e.getMessage()
            );
        }

                if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }

        // Le réglage fait dans Paramètres prime sur la base
        hijriOffset = ma.tawkit.service.HijriSettings.offset();
    }

    /** Fuseau de la ville ; repli sur le fuseau du PC si absent ou invalide. */
    private ZoneId getCityZone() {
        try {
            if (currentCity != null
                    && currentCity.getTimezone() != null
                    && !currentCity.getTimezone().isBlank()) {
                return ZoneId.of(currentCity.getTimezone());
            }
        } catch (Exception ignored) {
        }
        return ZoneId.systemDefault();
    }

    private void buildUI() {
        JPanel leftPanel =
                new JPanel(new FlowLayout(FlowLayout.LEADING, 12, 0));
        leftPanel.setOpaque(false);

        if (!isGuest()) {
            leftPanel.add(hamburgerBtn);
        }

        brandLabel.setFont(new Font("SansSerif", Font.BOLD, 17));
        leftPanel.add(brandLabel);

        vSep.setPreferredSize(new Dimension(2, 26));
        leftPanel.add(vSep);

        greetingLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        leftPanel.add(greetingLabel);

        JPanel rightPanel =
                new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        rightPanel.setOpaque(false);

        cityBadge.setFont(new Font("SansSerif", Font.BOLD, 12));
        cityBadge.setOpaque(true);

        // La ville se change dans les paramètres : réservé aux utilisateurs connectés
        if (!isGuest()) {
            cityBadge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            cityBadge.setToolTipText("Cliquez pour modifier votre ville");
            cityBadge.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (pageNavigator != null) {
                        pageNavigator.accept("settings");
                    }
                }
            });
        }

        dateBox = new JPanel();
        dateBox.setLayout(new BoxLayout(dateBox, BoxLayout.Y_AXIS));
        dateBox.setOpaque(false);

        hijriDateLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        gregorianDateLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));

        dateBox.add(hijriDateLabel);
        dateBox.add(Box.createVerticalStrut(1));
        dateBox.add(gregorianDateLabel);

        themeToggleBtn.setFont(new Font("SansSerif", Font.PLAIN, 13));
        themeToggleBtn.setFocusPainted(false);
        themeToggleBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        themeToggleBtn.setPreferredSize(new Dimension(34, 34));
        themeToggleBtn.setToolTipText("Th\u00e8me");

        themeToggleBtn.addActionListener(e -> {
            ThemeManager.toggleTheme();
            Window window = SwingUtilities.getWindowAncestor(this);
            if (window != null) {
                window.repaint();
            }
        });

        settingsShortcutBtn.setFont(new Font("SansSerif", Font.PLAIN, 14));
        settingsShortcutBtn.setFocusPainted(false);
        settingsShortcutBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        settingsShortcutBtn.setPreferredSize(new Dimension(34, 34));
        settingsShortcutBtn.setToolTipText("Param\u00e8tres");

        settingsShortcutBtn.addActionListener(e -> {
            if (pageNavigator != null) {
                pageNavigator.accept("settings");
            }
        });

        rightPanel.add(cityBadge);
        rightPanel.add(dateBox);
        rightPanel.add(themeToggleBtn);
        if (isGuest()) {
            loginBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
            loginBtn.setFocusPainted(false);
            loginBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            loginBtn.setPreferredSize(new Dimension(130, 34));
            loginBtn.addActionListener(e -> onLoginRequest.run());
            rightPanel.add(loginBtn);
        } else {
            rightPanel.add(new ma.tawkit.ui.user.NotificationBell());
            rightPanel.add(settingsShortcutBtn);
        }

        add(leftPanel, BorderLayout.LINE_START);
        add(rightPanel, BorderLayout.LINE_END);
    }

    /** Masque les éléments secondaires quand la fenêtre est étroite. */
    private void updateResponsiveLayout() {
        int w = getWidth();
        boolean showGreeting = w >= 900;
        boolean showDates = w >= 700;

        boolean changed = false;

        if (greetingLabel.isVisible() != showGreeting) {
            greetingLabel.setVisible(showGreeting);
            vSep.setVisible(showGreeting);
            changed = true;
        }

        if (dateBox != null && dateBox.isVisible() != showDates) {
            dateBox.setVisible(showDates);
            changed = true;
        }

        if (changed) {
            revalidate();
            repaint();
        }
    }

    private Locale locale() {
        return Locale.forLanguageTag(I18n.getCurrentLanguage());
    }

    public void refreshTexts() {
        ZoneId zone = getCityZone();

        User u = SessionManager.getCurrentUser();
        String username = (u != null) ? u.username() : "";

        int hour = LocalTime.now(zone).getHour();

        String greetingKey = (hour >= 4 && hour < 12)
                ? "user.dashboard.greeting.morning"
                : (hour >= 12 && hour < 18)
                ? "user.dashboard.greeting.afternoon"
                : "user.dashboard.greeting.evening";

        greetingLabel.setText(
                I18n.get("user", greetingKey)
                        + (!username.isBlank() ? ", " + username : "")
        );

        String cityName = "Casablanca";

        if (currentCity != null) {
            cityName = switch (I18n.getCurrentLanguage()) {
                case "ar" ->
                        (currentCity.getNameAr() != null
                                && !currentCity.getNameAr().isBlank())
                                ? currentCity.getNameAr()
                                : currentCity.getNameFr();

                case "en" ->
                        (currentCity.getNameEn() != null
                                && !currentCity.getNameEn().isBlank())
                                ? currentCity.getNameEn()
                                : currentCity.getNameFr();

                default -> currentCity.getNameFr();
            };
        }

        // \u25C9 = localisation, \u263E = lune
        cityBadge.setText("\u25C9 " + cityName);

        LocalDate today = LocalDate.now(zone);
        Locale loc = locale();

        gregorianDateLabel.setText(
                DateUtils.formatDate(today, loc)
        );

        try {
            hijriOffset = ma.tawkit.service.HijriSettings.offset();
            HijrahDate hDate = HijriUtils.toHijri(today);

            if (hijriOffset >= -2 && hijriOffset <= 2 && hijriOffset != 0) {
                hDate = HijriUtils.adjustDate(hDate, hijriOffset);
            }

            hijriDateLabel.setText(
                    "\u263E " + HijriUtils.format(hDate, loc)
            );
        } catch (Exception e) {
            hijriDateLabel.setText("\u263E " + today);
        }

        themeToggleBtn.setText(
                ThemeManager.isDarkMode() ? "\u2600" : "\u263E"
        );

        refreshColors();
    }

    private void refreshColors() {
        brandLabel.setForeground(BRAND_COLOR);
        greetingLabel.setForeground(TEXT_COLOR);
        hijriDateLabel.setForeground(TEXT_COLOR);
        gregorianDateLabel.setForeground(MUTED_COLOR);

        cityBadge.setForeground(BRAND_COLOR);
        cityBadge.setBackground(BADGE_BG);
        cityBadge.setBorder(new EmptyBorder(5, 12, 5, 12));

        styleHeaderButton(themeToggleBtn);
        styleHeaderButton(settingsShortcutBtn);

        if (isGuest()) {
            styleHeaderButton(loginBtn);
            loginBtn.setForeground(BRAND_COLOR);
            loginBtn.setText(I18n.get("login.button"));
        }
    }

    private void styleHeaderButton(JButton btn) {
        btn.setBackground(BADGE_BG);
        btn.setForeground(new Color(100, 175, 255));
        btn.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        btn.setBorderPainted(false);
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        refreshTexts();
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        refreshTimer.start();
    }

    @Override
    public void removeNotify() {
        refreshTimer.stop();
        super.removeNotify();
    }
}
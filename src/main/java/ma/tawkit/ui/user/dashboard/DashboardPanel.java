package ma.tawkit.ui.user.dashboard;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.home.HomePanel;
import ma.tawkit.ui.user.WallpaperManager;
import ma.tawkit.ui.user.UserSettings;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.function.Consumer;

public class DashboardPanel extends BasePanel {

    private final Runnable onLogout;
    private final Consumer<String> pageNavigator;
    private final Runnable onToggleDrawer;
    /** Non-null = mode visiteur : pas de tasbih, header avec bouton « Se connecter ». */
    private final Runnable onLoginRequest;
    private final Runnable languageListener =
            () -> SwingUtilities.invokeLater(this::refreshTexts);
    private final Runnable wallpaperListener =
            () -> SwingUtilities.invokeLater(this::repaint);

    private HomePanel legacyHomePanel;

    private DashboardHeaderPanel headerPanel;
    private HeroBannerPanel heroBanner;
    private PrayerTimesBarPanel prayerBar;
    private QuranHighlightCard quranCard;
    private TasbihCard tasbihCard;
    private HadithHighlightCard hadithCard;

    private PrayerAlertPanel prayerAlert;
    private JPanel heroSwitcher;

    private static final int ALERT_SECONDS = 300;
    // Mode test : -Dtawkit.alertTest=true  (option : -Dtawkit.alertTest.seconds=70)
    private static final boolean ALERT_TEST = Boolean.getBoolean("tawkit.alertTest");
    private static final int ALERT_TEST_SECONDS =
            Integer.getInteger("tawkit.alertTest.seconds", 300);

        // Secondes pendant lesquelles « C'est l'heure de la prière » reste affiché
    // avant le retour à l'affichage normal (mets 0 pour un retour immédiat)
    private static final int TIME_HOLD_SECONDS = 10;

    // static : l'état de l'alerte est gardé quand on quitte puis revient sur le dashboard
    private static LocalDateTime alertTarget;     // prière en alerte
    private static LocalDateTime dismissedTarget; // prière masquée avec le bouton ×
    private static LocalDateTime testTarget;      // prière simulée du mode test (créée une seule fois)
    private static String alertKey = "fajr";
    private static String alertName = "Fajr";
    private boolean alertVisible = false;

    private final Timer alertTimer = new Timer(1000, e -> checkPrayerAlert());

    // Fond d'écran : image mise en cache pour ne pas la redessiner à chaque affichage
    private BufferedImage wallpaperCache;
    private String wallpaperCacheId;
    private int wallpaperCacheW;
    private int wallpaperCacheH;

    public DashboardPanel(Runnable onLogout) {
        this(onLogout, null, null);
    }

    public DashboardPanel(Runnable onLogout, Consumer<String> pageNavigator) {
        this(onLogout, pageNavigator, null);
    }

    public DashboardPanel(
            Runnable onLogout,
            Consumer<String> pageNavigator,
            Runnable onToggleDrawer
    ) {
        this(onLogout, pageNavigator, onToggleDrawer, null);
    }

    public DashboardPanel(
            Runnable onLogout,
            Consumer<String> pageNavigator,
            Runnable onToggleDrawer,
            Runnable onLoginRequest
    ) {
        this.onLogout = onLogout;
        this.pageNavigator = pageNavigator;
        this.onToggleDrawer = onToggleDrawer;
        this.onLoginRequest = onLoginRequest;

        setLayout(new BorderLayout(0, 0));
        setOpaque(false);

        buildDashboard();
        refreshTexts();
    }

    /** Appelée quand l'utilisateur change de fond : on vide le cache et on redessine. */
    public void reloadWallpaper() {
        wallpaperCache = null;
        repaint();
    }

    private void buildDashboard() {
        headerPanel = new DashboardHeaderPanel(pageNavigator, onToggleDrawer, onLoginRequest);
        headerPanel.setBorder(new EmptyBorder(8, 18, 8, 18));
        add(headerPanel, BorderLayout.NORTH);

        // Zone centrale : GridBagLayout, l'espace libre est réparti par poids.
        JPanel mainArea = new JPanel(new GridBagLayout());
        mainArea.setOpaque(false);
        mainArea.setBorder(new EmptyBorder(0, 20, 0, 12));

        heroBanner = new HeroBannerPanel();
        quranCard = new QuranHighlightCard(pageNavigator);
        hadithCard = new HadithHighlightCard(pageNavigator);

        JComponent rightColumn;
        if (onLoginRequest == null) {
            tasbihCard = new TasbihCard();
            tasbihCard.setPreferredSize(new Dimension(200, 250));
            tasbihCard.setMinimumSize(new Dimension(170, 210));
            rightColumn = tasbihCard;
        } else {
            // Visiteur : pas de tasbih. Un espace vide garde la colonne centrale centrée.
            JPanel rightSpacer = new JPanel();
            rightSpacer.setOpaque(false);
            rightSpacer.setPreferredSize(new Dimension(200, 1));
            rightSpacer.setMinimumSize(new Dimension(170, 1));
            rightColumn = rightSpacer;
        }

        // Invisible spacer on the left (col 0) — balances the tasbih on the right (col 2)
        // so the central column (col 1: clock, countdown, Quran, Hadith) is centered.
        JPanel leftSpacer = new JPanel();
        leftSpacer.setOpaque(false);
        leftSpacer.setPreferredSize(new Dimension(200, 1));
        leftSpacer.setMinimumSize(new Dimension(170, 1));
        GridBagConstraints spacerGbc = new GridBagConstraints();
        spacerGbc.gridx = 0;
        spacerGbc.gridy = 0;
        spacerGbc.gridheight = 3;
        spacerGbc.weightx = 0.0;
        spacerGbc.weighty = 1.0;
        spacerGbc.fill = GridBagConstraints.VERTICAL;
        spacerGbc.insets = new Insets(0, 0, 4, 10);
        mainArea.add(leftSpacer, spacerGbc);

        // Colonne centrale (col 1) : Hero / alerte, Coran, Hadith
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 4, 10);

        // Hero : horloge, prochaine prière et compte à rebours
        // (remplacé par l'alerte pendant les 5 dernières minutes)
        prayerAlert = new PrayerAlertPanel();
        prayerAlert.setOnDismiss(() -> {
            dismissedTarget = alertTarget;
            checkPrayerAlert();
        });

        heroSwitcher = new JPanel(new CardLayout());
        heroSwitcher.setOpaque(false);
        heroSwitcher.add(heroBanner, "hero");
        heroSwitcher.add(prayerAlert, "alert");

        gbc.gridy = 0;
        gbc.weighty = 0.26;
        mainArea.add(heroSwitcher, gbc);

        // Coran : espace pour le texte arabe et la traduction
        gbc.gridy = 1;
        gbc.weighty = 0.37;
        mainArea.add(quranCard, gbc);

        // Hadith : le reste
        gbc.gridy = 2;
        gbc.weighty = 0.37;
        mainArea.add(hadithCard, gbc);

        // Tasbih : colonne de droite (col 2), sur les trois lignes
        GridBagConstraints tasbihGbc = new GridBagConstraints();
        tasbihGbc.gridx = 2;
        tasbihGbc.gridy = 0;
        tasbihGbc.gridheight = 3;
        tasbihGbc.weightx = 0.0;
        tasbihGbc.weighty = 1.0;
        tasbihGbc.fill = GridBagConstraints.BOTH;
        tasbihGbc.insets = new Insets(0, 0, 4, 0);
        mainArea.add(rightColumn, tasbihGbc);

        add(mainArea, BorderLayout.CENTER);

        prayerBar = new PrayerTimesBarPanel(pageNavigator);
        prayerBar.setBorder(new EmptyBorder(2, 16, 5, 16));
        prayerBar.setPreferredSize(new Dimension(100, 135));
        prayerBar.setMinimumSize(new Dimension(100, 120));

        if (onLoginRequest == null) {
            add(prayerBar, BorderLayout.SOUTH);
        } else {
            // Visiteur : les horaires de prière, puis le bandeau des annonces tout en bas
            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.add(prayerBar, BorderLayout.CENTER);
            bottom.add(new AnnouncementTicker(), BorderLayout.SOUTH);
            add(bottom, BorderLayout.SOUTH);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();

        int width = getWidth();
        int height = getHeight();

        if (width > 0 && height > 0) {
            // Même fond que les autres pages : celui choisi dans Paramètres
            String id = WallpaperManager.getSelectedId();

            if (wallpaperCache == null
                    || width != wallpaperCacheW
                    || height != wallpaperCacheH
                    || !id.equals(wallpaperCacheId)) {
                wallpaperCache = WallpaperManager.render(id, width, height);
                wallpaperCacheW = width;
                wallpaperCacheH = height;
                wallpaperCacheId = id;
            }

            g2.drawImage(wallpaperCache, 0, 0, null);
        } else {
            g2.setColor(new Color(12, 38, 29));
            g2.fillRect(0, 0, width, height);
        }

        // Voile sombre : garde les textes blancs et or lisibles sur n'importe quel fond
        g2.setColor(new Color(5, 24, 20, 175));
        g2.fillRect(0, 0, width, height);
        g2.dispose();
    }

    /** Appelée chaque seconde : choisit entre la carte Hero et l'alerte. */
    private void checkPrayerAlert() {
        if (heroBanner == null || prayerAlert == null || heroSwitcher == null) return;

        // Alerte désactivée dans Paramètres : on garde la carte normale
        if (!UserSettings.isAlertEnabled(true)) {
            alertTarget = null;
            if (alertVisible) {
                alertVisible = false;
                ((CardLayout) heroSwitcher.getLayout()).show(heroSwitcher, "hero");
            }
            return;
        }

        ZoneId zone = heroBanner.getCityZoneId();
        LocalDateTime now = LocalDateTime.now(zone);

        LocalDateTime next;
        String key;
        String name;

        if (ALERT_TEST) {
            if (testTarget == null) testTarget = now.plusSeconds(ALERT_TEST_SECONDS);
            next = testTarget;
            key = "asr";
            name = "Asr";
        } else {
            next = heroBanner.getNextPrayerDateTime();
            key = heroBanner.getNextPrayerKey();
            name = heroBanner.getNextPrayerName();
        }

        // Entrée dans les 5 dernières minutes : on mémorise la prière.
        if (next != null) {
            long rem = Duration.between(now, next).getSeconds();
            if (rem > 0 && rem <= ALERT_SECONDS) {
                alertTarget = next;
                alertKey = key;
                alertName = name;
            }
        }

        // L'alerte reste affichée jusqu'à 60 s après l'heure de la prière.
        boolean show = false;
        if (alertTarget != null) {
            long since = Duration.between(alertTarget, now).getSeconds();
              if (since >= TIME_HOLD_SECONDS) {
                alertTarget = null;
            } else {
                show = !alertTarget.equals(dismissedTarget);
            }
        }

        if (show) {
            prayerAlert.setPrayer(alertKey, alertName, alertTarget,
                    zone, heroBanner.isUse24h());
        }

        if (show != alertVisible) {
            alertVisible = show;
            ((CardLayout) heroSwitcher.getLayout())
                    .show(heroSwitcher, show ? "alert" : "hero");
        }
    }

    public HomePanel getHomePanel() {
        if (legacyHomePanel == null) {
            legacyHomePanel = new HomePanel(onLogout);
        }
        return legacyHomePanel;
    }

    public void refreshTexts() {
        if (headerPanel != null) headerPanel.refreshTexts();
        if (heroBanner != null) heroBanner.refreshTexts();
        if (prayerAlert != null) prayerAlert.refreshTexts();
        if (prayerBar != null) prayerBar.refreshTexts();
        if (quranCard != null) quranCard.refreshTexts();
        if (tasbihCard != null) tasbihCard.refreshTexts();
        if (hadithCard != null) hadithCard.refreshTexts();

        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();

        if (headerPanel != null) headerPanel.refreshTheme();
        if (heroBanner != null) heroBanner.refreshTheme();
        if (prayerAlert != null) prayerAlert.refreshTheme();
        if (prayerBar != null) prayerBar.refreshTheme();
        if (quranCard != null) quranCard.refreshTheme();
        if (tasbihCard != null) tasbihCard.refreshTheme();
        if (hadithCard != null) hadithCard.refreshTheme();

        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        I18n.addLanguageChangeListener(languageListener);
        WallpaperManager.addChangeListener(wallpaperListener);
        refreshTexts();
        checkPrayerAlert();
        alertTimer.start();
    }

    @Override
    public void removeNotify() {
        alertTimer.stop();
        I18n.removeLanguageChangeListener(languageListener);
        WallpaperManager.removeChangeListener(wallpaperListener);
        super.removeNotify();
    }
}
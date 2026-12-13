package ma.tawkit.ui.user.settings;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.City;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.UserFrame;
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.ui.user.WallpaperManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.SQLException;
import java.util.List;

public class UserSettingsPanel extends BasePanel {

    private final JLabel headerTitle = new JLabel();

    // Account info components
    private final JPanel accountCard = new JPanel();
    private final JLabel accountTitle = new JLabel();
    private final JLabel usernameLabel = new JLabel();
    private final JLabel emailLabel = new JLabel();
    private final JLabel roleLabel = new JLabel();

    // Preferences form components
    private final JPanel prefsCard = new JPanel();
    private final JLabel prefsTitle = new JLabel();

    private final JLabel langLabel = new JLabel();
    private final JComboBox<String> langCombo = new JComboBox<>(new String[]{"fr", "en", "ar"});

    private final JLabel themeLabel = new JLabel();
    private final JComboBox<String> themeCombo = new JComboBox<>(new String[]{"light", "dark"});

    private final JLabel timeFormatLabel = new JLabel();
    private final JComboBox<String> timeFormatCombo = new JComboBox<>(new String[]{"24h", "12h"});

    private final JLabel cityLabel = new JLabel();
    private final JComboBox<CityItem> cityCombo = new JComboBox<>();

    private final JLabel hijriOffsetLabel = new JLabel();
    private final JSpinner hijriOffsetSpinner = new JSpinner(new SpinnerNumberModel(0, -2, 2, 1));

    private final JLabel quoteModeLabel = new JLabel();
    private final JComboBox<String> quoteModeCombo = new JComboBox<>(new String[]{"RANDOM", "SEQUENTIAL"});

    // Durée d'affichage du hadith (secondes)
    private final JLabel quoteSecondsLabel = new JLabel();
    private final JComboBox<String> quoteSecondsCombo = new JComboBox<>(new String[]{"10", "15", "30", "60"});

    // Alerte des 5 minutes avant la prière
    private final JLabel alertLabel = new JLabel();
    private final JCheckBox alertCheck = new JCheckBox();

    // Wallpaper
    private final JLabel wallpaperLabel = new JLabel();
    private final JPanel wallpaperGrid = new JPanel(new GridLayout(0, 3, 10, 10));
    private final JButton wallpaperChooseButton = new JButton();
    private final Runnable wallpaperListener = () -> SwingUtilities.invokeLater(wallpaperGrid::repaint);
    private final Runnable languageListener = () -> SwingUtilities.invokeLater(this::onLanguageChanged);

    private final JButton saveButton = new JButton();
    private final JLabel statusLabel = new JLabel(" ");

    private final CityDao cityDao = new CityDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();
    private final AppUserDao appUserDao = new AppUserDao();

    private boolean updatingFields = false;

    private record CityItem(City city) {
        @Override
        public String toString() {
            if (city == null) return "-";
            return switch (I18n.getCurrentLanguage()) {
                case "ar" -> (city.getNameAr() != null && !city.getNameAr().isBlank()) ? city.getNameAr() : city.getNameFr();
                case "en" -> (city.getNameEn() != null && !city.getNameEn().isBlank()) ? city.getNameEn() : city.getNameFr();
                default -> city.getNameFr();
            };
        }
    }

    /** Shows a readable name for a combo value without changing the value itself. */
    private static class NameRenderer extends DefaultListCellRenderer {
        private final java.util.function.Function<String, String> namer;

        NameRenderer(java.util.function.Function<String, String> namer) {
            this.namer = namer;
        }

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            Object shown = value == null ? null : namer.apply(value.toString());
            return super.getListCellRendererComponent(list, shown, index, isSelected, cellHasFocus);
        }
    }

    private void installComboNames() {
        langCombo.setRenderer(new NameRenderer(v -> switch (v) {
            case "fr" -> "Français";
            case "en" -> "English";
            case "ar" -> "العربية";
            default -> v;
        }));
        themeCombo.setRenderer(new NameRenderer(v -> switch (v) {
            case "light" -> tr("Clair", "Light", "فاتح");
            case "dark" -> tr("Sombre", "Dark", "داكن");
            default -> v;
        }));
        timeFormatCombo.setRenderer(new NameRenderer(v -> switch (v) {
            case "24h" -> "24 h";
            case "12h" -> "12 h";
            default -> v;
        }));
        quoteModeCombo.setRenderer(new NameRenderer(v -> switch (v) {
            case "RANDOM" -> tr("Aléatoire", "Random", "عشوائي");
            case "SEQUENTIAL" -> tr("Dans l'ordre du Coran", "In Quran order",
                    "حسب ترتيب المصحف");
            default -> v;
        }));
        quoteSecondsCombo.setRenderer(new NameRenderer(v -> v + " " + tr("s", "s", "ث")));
    }

    public UserSettingsPanel() {
        installComboNames();
        setLayout(new BorderLayout(0, 20));
        setBorder(new EmptyBorder(25, 30, 25, 30));

        // Top Header
        headerTitle.setFont(new Font("SansSerif", Font.BOLD, 24));
        headerTitle.setForeground(ThemeManager.getColor("text"));

        // Center: two cards in a box layout
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setOpaque(false);

        buildAccountCard();
        centerPanel.add(accountCard);
        centerPanel.add(Box.createVerticalStrut(20));

        buildPrefsCard();
        centerPanel.add(prefsCard);
        centerPanel.add(Box.createVerticalStrut(20));
        centerPanel.add(new ma.tawkit.ui.user.audio.AudioSettingsCard());

        JScrollPane scrollPane = new JScrollPane(centerPanel);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);

        loadUserData();
        refreshTexts();
        installLiveListeners();
    }

    /** Chaque réglage s'applique dès qu'on le change ; « Enregistrer » le copie ensuite dans la base. */
    private void installLiveListeners() {
        langCombo.addActionListener(e -> {
            if (updatingFields) return;
            String lang = (String) langCombo.getSelectedItem();
            if (lang != null && !lang.equalsIgnoreCase(I18n.getCurrentLanguage())) {
                I18n.setLanguage(lang);   // prévient languageListener, qui rafraîchit la page
            }
        });

        themeCombo.addActionListener(e -> {
            if (updatingFields) return;
            applyTheme((String) themeCombo.getSelectedItem());
        });

        timeFormatCombo.addActionListener(e -> {
            if (updatingFields) return;
            UserSettings.setTimeFormat("12h".equals(timeFormatCombo.getSelectedItem()) ? 12 : 24);
        });

        hijriOffsetSpinner.addChangeListener(e -> {
            if (updatingFields) return;
            UserSettings.setHijriOffset((Integer) hijriOffsetSpinner.getValue());
        });

        quoteSecondsCombo.addActionListener(e -> {
            if (updatingFields) return;
            UserSettings.setQuoteSeconds(selectedQuoteSeconds());
        });

        alertCheck.addActionListener(e -> {
            if (updatingFields) return;
            UserSettings.setAlertEnabled(alertCheck.isSelected());
        });

        cityCombo.addActionListener(e -> {
            if (updatingFields) return;
            applyCityNow();
        });
    }

    /** Applique la ville choisie tout de suite (session). « Enregistrer » la copie ensuite dans la base. */
    private void applyCityNow() {
        User user = SessionManager.getCurrentUser();
        CityItem item = (CityItem) cityCombo.getSelectedItem();
        if (user == null || item == null || item.city() == null) return;

        int newCityId = item.city().getId();
        if (user.cityId() != null && user.cityId() == newCityId) return;

        SessionManager.setCurrentUser(new User(
                user.id(), user.username(), user.email(), user.role(), newCityId, user.active()
        ));
    }

    private void buildAccountCard() {
        accountCard.setLayout(new GridLayout(4, 1, 6, 8));
        accountCard.setBackground(ThemeManager.getColor("surface"));
        accountCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(18, 20, 18, 20)
        ));

        accountTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        accountTitle.setForeground(ThemeManager.getColor("primary"));
        accountCard.add(accountTitle);

        for (JLabel l : new JLabel[]{usernameLabel, emailLabel, roleLabel}) {
            l.setFont(new Font("SansSerif", Font.PLAIN, 14));
            l.setForeground(ThemeManager.getColor("text"));
            accountCard.add(l);
        }
    }

    private void buildPrefsCard() {
        prefsCard.setLayout(new GridBagLayout());
        prefsCard.setBackground(ThemeManager.getColor("surface"));
        prefsCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(20, 20, 20, 20)
        ));

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(8, 6, 8, 6);

        // Section Title
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        prefsTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        prefsTitle.setForeground(ThemeManager.getColor("primary"));
        prefsCard.add(prefsTitle, c);

        c.gridwidth = 1;
        int row = 1;

        // Language
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(langLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(langCombo, c);

        // Theme
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(themeLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(themeCombo, c);

        // Time Format
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(timeFormatLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(timeFormatCombo, c);

        // Default City
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(cityLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(cityCombo, c);

        // Hijri Offset
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(hijriOffsetLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(hijriOffsetSpinner, c);

        // Quote Mode (Quran)
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(quoteModeLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(quoteModeCombo, c);

        // Hadith display time
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(quoteSecondsLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(quoteSecondsCombo, c);

        // 5-minute prayer alert
        alertCheck.setOpaque(false);
        alertCheck.setFocusPainted(false);
        c.gridx = 0; c.gridy = row; c.weightx = 0.3;
        prefsCard.add(alertLabel, c);
        c.gridx = 1; c.gridy = row++; c.weightx = 0.7;
        prefsCard.add(alertCheck, c);

        // Give wallpaper previews the full card width instead of squeezing them into the form column.
        wallpaperLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        wallpaperGrid.setOpaque(false);
        wallpaperGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        rebuildWallpaperGrid();

        wallpaperChooseButton.setFocusPainted(false);
        wallpaperChooseButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        wallpaperChooseButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        ThemeManager.styleButton(wallpaperChooseButton);
        wallpaperChooseButton.addActionListener(e -> chooseWallpaperFromDevice());

        JPanel wallpaperBox = new JPanel();
        wallpaperBox.setLayout(new BoxLayout(wallpaperBox, BoxLayout.Y_AXIS));
        wallpaperBox.setOpaque(false);
        wallpaperBox.add(wallpaperLabel);
        wallpaperBox.add(Box.createVerticalStrut(8));
        wallpaperBox.add(wallpaperGrid);
        wallpaperBox.add(Box.createVerticalStrut(10));
        wallpaperBox.add(wallpaperChooseButton);

        c.gridx = 0; c.gridy = row++; c.gridwidth = 2; c.weightx = 1.0;
        prefsCard.add(wallpaperBox, c);
        c.gridwidth = 1;

        // Save Button & Status
        c.gridx = 0; c.gridy = row; c.gridwidth = 2;
        c.insets = new Insets(16, 6, 6, 6);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 0));
        btnRow.setOpaque(false);
        saveButton.setFocusPainted(false);
        saveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemeManager.styleButton(saveButton);
        saveButton.addActionListener(e -> savePreferences());
        btnRow.add(saveButton);

        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        btnRow.add(statusLabel);

        prefsCard.add(btnRow, c);
    }

    // ------------------------------------------------------------------ data

    private void loadUserData() {
        updatingFields = true;

        // Valeurs de la base, ou valeurs par défaut si le compte n'a pas de préférences
        int dbTimeFormat = 24;
        int dbHijri = 0;
        int dbQuoteSeconds = 15;
        boolean dbNotifications = true;

        User user = SessionManager.getCurrentUser();
        if (user != null) {
            usernameLabel.setText(tr("Nom d'utilisateur", "Username", "اسم المستخدم") + " : " + user.username());
            emailLabel.setText(I18n.get("login.email") + " : " + user.email());
            roleLabel.setText(I18n.get("home.role") + " : " + user.role());

            try {
                // Load cities
                List<City> cities = cityDao.findAll();
                cityCombo.removeAllItems();
                CityItem userCityItem = null;
                for (City city : cities) {
                    CityItem item = new CityItem(city);
                    cityCombo.addItem(item);
                    if (user.cityId() != null && user.cityId() == city.getId()) {
                        userCityItem = item;
                    }
                }
                if (userCityItem != null) {
                    cityCombo.setSelectedItem(userCityItem);
                }

                // Load existing user preferences
                UserPreference pref = prefDao.findById(user.id());
                if (pref != null) {
                    dbTimeFormat = pref.getTimeFormat() == 12 ? 12 : 24;
                    dbHijri = pref.getHijriOffset();
                    dbNotifications = pref.isNotifications();
                    if (pref.getQuoteDurationSec() > 0) {
                        dbQuoteSeconds = pref.getQuoteDurationSec();
                    }
                    if (pref.getQuoteMode() != null && !pref.getQuoteMode().isBlank()) {
                        quoteModeCombo.setSelectedItem(pref.getQuoteMode().toUpperCase());
                    } else {
                        quoteModeCombo.setSelectedItem("RANDOM");
                    }
                } else {
                    quoteModeCombo.setSelectedItem("RANDOM");
                }
            } catch (SQLException e) {
                System.err.println("Erreur chargement paramètres : " + e.getMessage());
            }
        }

        // Ce qui est réellement actif sur cet appareil prime sur la base
        langCombo.setSelectedItem(I18n.getCurrentLanguage());
        themeCombo.setSelectedItem(ThemeManager.isDarkMode() ? "dark" : "light");
        timeFormatCombo.setSelectedItem(UserSettings.getTimeFormat(dbTimeFormat) == 12 ? "12h" : "24h");
        hijriOffsetSpinner.setValue(ma.tawkit.service.HijriSettings.offset());
        hijriOffsetSpinner.setEnabled(false); // réglé par l'administrateur

        String seconds = String.valueOf(UserSettings.getQuoteSeconds(dbQuoteSeconds));
        quoteSecondsCombo.setSelectedItem(seconds);
        if (quoteSecondsCombo.getSelectedItem() == null || !seconds.equals(quoteSecondsCombo.getSelectedItem())) {
            quoteSecondsCombo.setSelectedItem("15");
        }

        alertCheck.setSelected(UserSettings.isAlertEnabled(dbNotifications));

        updatingFields = false;
    }

    private int selectedQuoteSeconds() {
        try {
            return Integer.parseInt((String) quoteSecondsCombo.getSelectedItem());
        } catch (Exception e) {
            return 15;
        }
    }

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private void showStatus(String text, Color color) {
        statusLabel.setForeground(color);
        statusLabel.setText(text);
    }

    // ------------------------------------------------------------------ apply on screen

    /** Applique le thème partout : ThemeManager, puis rafraîchissement de la fenêtre et de la page ouverte. */
    private void applyTheme(String selectedTheme) {
        boolean wantDark = "dark".equalsIgnoreCase(selectedTheme);
        if (ThemeManager.isDarkMode() != wantDark) {
            ThemeManager.setTheme(wantDark ? ThemeManager.Theme.DARK : ThemeManager.Theme.LIGHT);
        }
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof UserFrame userFrame) {
            userFrame.refreshTheme();
        } else if (window != null) {
            window.repaint();
        }
    }

    /** Rafraîchit les textes et le sens de lecture de cette page après un changement de langue. */
    private void onLanguageChanged() {
        refreshTexts();
        applyComponentOrientation(I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT);
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------------ wallpaper

    private void rebuildWallpaperGrid() {
        wallpaperGrid.removeAll();
        for (WallpaperManager.Option option : WallpaperManager.options()) {
            wallpaperGrid.add(new WallpaperThumb(option));
        }
        String customId = WallpaperManager.getCustomId();
        if (customId != null) {
            wallpaperGrid.add(new WallpaperThumb(new WallpaperManager.Option(
                    customId, "Mon image", "My image", "صورتي")));
        }
        wallpaperGrid.revalidate();
        wallpaperGrid.repaint();
    }

    private void chooseWallpaperFromDevice() {
                JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(tr("Choisir une image de fond",
                "Choose a background image", "اختر صورة الخلفية"));

        // S'ouvre dans Téléchargements, là où vont les images téléchargées
        File downloads = new File(System.getProperty("user.home"), "Downloads");
        if (downloads.isDirectory()) {
            chooser.setCurrentDirectory(downloads);
        }

        // Le menu « Fichiers de type » permet aussi de voir tous les fichiers
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.setFileFilter(new FileNameExtensionFilter(
                tr("Images (JPG, PNG, GIF, BMP)", "Images (JPG, PNG, GIF, BMP)", "صور (JPG, PNG, GIF, BMP)"),
                "jpg", "jpeg", "jfif", "png", "gif", "bmp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (WallpaperManager.selectCustom(file)) {
            rebuildWallpaperGrid();
            showStatus(tr("Fond d'écran appliqué.", "Wallpaper applied.", "تم تطبيق الخلفية."),
                    ThemeManager.getColor("primary"));
        } else {
            showStatus(tr("Format non pris en charge (utilisez JPG ou PNG) ou image de plus de 20 Mo.",
                            "Unsupported format (use JPG or PNG) or image over 20 MB.",
                            "صيغة غير مدعومة (استخدم JPG أو PNG) أو صورة أكبر من 20 ميغابايت."),
                    Color.RED);
    }
    }

    // ------------------------------------------------------------------ save

    /**
     * Applique d'abord tout sur cet appareil, PUIS essaie de l'enregistrer dans la base.
     * Un problème de base (compte absent, mode aperçu) ne bloque donc rien à l'écran.
     */
    private void savePreferences() {
        User user = SessionManager.getCurrentUser();
        if (user == null) return;

        String selectedLang = (String) langCombo.getSelectedItem();
        String selectedTheme = (String) themeCombo.getSelectedItem();
        int timeFormat = "12h".equals(timeFormatCombo.getSelectedItem()) ? 12 : 24;
        int offset = (Integer) hijriOffsetSpinner.getValue();
        int quoteSeconds = selectedQuoteSeconds();
        boolean alertOn = alertCheck.isSelected();
        String selectedQuoteMode = (String) quoteModeCombo.getSelectedItem();
        if (selectedQuoteMode == null || selectedQuoteMode.isBlank()) {
            selectedQuoteMode = "RANDOM";
        }

        // 1) Sur cet appareil (toujours)
        UserSettings.setTimeFormat(timeFormat);
        UserSettings.setHijriOffset(offset);
        UserSettings.setQuoteSeconds(quoteSeconds);
        UserSettings.setAlertEnabled(alertOn);

        applyCityNow();   // met la session à jour avec la ville choisie
        user = SessionManager.getCurrentUser();
        if (user == null) return;

        CityItem selectedCityItem = (CityItem) cityCombo.getSelectedItem();
        Integer newCityId = (selectedCityItem != null && selectedCityItem.city() != null)
                ? selectedCityItem.city().getId() : user.cityId();

        applyTheme(selectedTheme);

        if (selectedLang != null && !selectedLang.equalsIgnoreCase(I18n.getCurrentLanguage())) {
            I18n.setLanguage(selectedLang);
        }

        // 2) Dans la base
        boolean stored = false;
        boolean userMissing = false;
        String dbError = null;
        try {
            AppUser appUser = appUserDao.findById(user.id());
            if (appUser == null) {
                userMissing = true;   // utilisateur d'aperçu : rien à enregistrer
            } else {
                if (newCityId != null) {
                    appUser.setCityId(newCityId);
                    appUserDao.update(appUser);
                }

                UserPreference p = prefDao.findById(user.id());
                if (p == null) {
                    p = new UserPreference();
                    p.setUserId(user.id());
                    p.setLanguage(selectedLang);
                    p.setTheme(selectedTheme);
                    p.setTimeFormat(timeFormat);
                    p.setHijriOffset(offset);
                    p.setNotifications(alertOn);
                    p.setQuoteMode(selectedQuoteMode);
                    p.setQuoteDurationSec(quoteSeconds);
                    p.setPlayMode("CONTINUOUS");
                    p.setVolume(70);
                    p.setFontSize(18);
                    prefDao.insert(p);
                } else {
                    p.setLanguage(selectedLang);
                    p.setTheme(selectedTheme);
                    p.setTimeFormat(timeFormat);
                    p.setHijriOffset(offset);
                    p.setNotifications(alertOn);
                    p.setQuoteMode(selectedQuoteMode);
                    p.setQuoteDurationSec(quoteSeconds);
                    prefDao.update(p);
                }
                stored = true;
            }
        } catch (SQLException e) {
            dbError = e.getMessage();
            System.err.println("Erreur enregistrement préférences : " + e.getMessage());
        }

        // 3) Message court
        statusLabel.setToolTipText(dbError);
        if (stored) {
            showStatus(I18n.get("user", "user.settings.saved"), ThemeManager.getColor("primary"));
        } else if (userMissing) {
            showStatus(tr(
                    "Appliqué sur cet appareil (compte absent de la base : mode aperçu).",
                    "Applied on this device (account not in the database: preview mode).",
                    "تم التطبيق على هذا الجهاز (الحساب غير موجود في القاعدة: وضع المعاينة)."),
                    new Color(214, 137, 16));
        } else {
            showStatus(tr(
                    "Appliqué, mais erreur d'enregistrement (survolez pour le détail).",
                    "Applied, but saving failed (hover for details).",
                    "تم التطبيق لكن فشل الحفظ."),
                    Color.RED);
        }
    }

    // ------------------------------------------------------------------ texts and theme

    public void refreshTexts() {
        headerTitle.setText(I18n.get("user", "user.settings.title"));
        accountTitle.setText(I18n.get("user", "user.settings.account"));
        prefsTitle.setText(I18n.get("user", "user.preferences"));

        langLabel.setText(I18n.get("user", "user.settings.language") + " :");
        themeLabel.setText(I18n.get("user", "user.settings.theme") + " :");
        timeFormatLabel.setText(I18n.get("user", "user.settings.time_format") + " :");
        cityLabel.setText(I18n.get("user", "user.settings.city") + " :");
        hijriOffsetLabel.setText(I18n.get("user", "user.settings.hijri_offset") + " :");
        quoteModeLabel.setText(tr("Affichage Coran :", "Quran Display :", "عرض القرآن :"));
        quoteSecondsLabel.setText(tr("Durée du hadith (secondes) :",
                "Hadith display time (seconds) :", "مدة عرض الحديث (بالثواني) :"));
        alertLabel.setText(tr("Alerte avant la prière :", "Prayer alert :", "التنبيه قبل الصلاة :"));
        alertCheck.setText(tr("Afficher le compte à rebours 5 min avant chaque prière",
                "Show the 5-minute countdown before each prayer",
                "إظهار العدّ التنازلي قبل كل صلاة بخمس دقائق"));
        wallpaperLabel.setText(tr("Fond d'écran :", "Wallpaper :", "خلفية الشاشة :"));
        wallpaperChooseButton.setText(tr("Choisir une image depuis mon PC…",
                "Choose an image from my computer…", "اختيار صورة من جهازي…"));

        saveButton.setText(I18n.get("user", "user.settings.save"));
        ThemeManager.styleButton(saveButton);
        ThemeManager.styleButton(wallpaperChooseButton);

        User user = SessionManager.getCurrentUser();
        if (user != null) {
            usernameLabel.setText(tr("Nom d'utilisateur", "Username", "اسم المستخدم") + " : " + user.username());
            emailLabel.setText(I18n.get("login.email") + " : " + user.email());
            roleLabel.setText(I18n.get("home.role") + " : " + user.role());
        }

        cityCombo.repaint();
        langCombo.repaint();
        themeCombo.repaint();
        timeFormatCombo.repaint();
        quoteModeCombo.repaint();
        quoteSecondsCombo.repaint();
        wallpaperGrid.repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        headerTitle.setForeground(ThemeManager.getColor("text"));
        accountCard.setBackground(ThemeManager.getColor("surface"));
        accountCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(18, 20, 18, 20)
        ));
        prefsCard.setBackground(ThemeManager.getColor("surface"));
        prefsCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(20, 20, 20, 20)
        ));
        accountTitle.setForeground(ThemeManager.getColor("primary"));
        prefsTitle.setForeground(ThemeManager.getColor("primary"));
        for (JLabel l : new JLabel[]{usernameLabel, emailLabel, roleLabel, langLabel, themeLabel,
                timeFormatLabel, cityLabel, hijriOffsetLabel, quoteModeLabel, quoteSecondsLabel,
                alertLabel, wallpaperLabel}) {
            l.setForeground(ThemeManager.getColor("text"));
        }
        alertCheck.setForeground(ThemeManager.getColor("text"));
        ThemeManager.styleButton(saveButton);
        ThemeManager.styleButton(wallpaperChooseButton);
        wallpaperGrid.repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        WallpaperManager.addChangeListener(wallpaperListener);
        I18n.addLanguageChangeListener(languageListener);
    }

    @Override
    public void removeNotify() {
        WallpaperManager.removeChangeListener(wallpaperListener);
        I18n.removeLanguageChangeListener(languageListener);
        super.removeNotify();
    }

    // ------------------------------------------------------------------ wallpaper previews

    /** One clickable preview. Drawn by hand; the selected one gets a thick border and a check mark. */
    private class WallpaperThumb extends JComponent {
        // Same values as UserFrame.WALLPAPER_VEIL_ALPHA_*, so the preview looks like the real result
        private static final int PREVIEW_VEIL_ALPHA_LIGHT = 150;
        private static final int PREVIEW_VEIL_ALPHA_DARK = 95;
        private static final int W = 150, H = 92, ARC = 14;

        private final WallpaperManager.Option option;
        private final BufferedImage image;

        WallpaperThumb(WallpaperManager.Option option) {
            this.option = option;
            this.image = WallpaperManager.render(option.id(), W, H);
            setPreferredSize(new Dimension(W, H));
            setMinimumSize(new Dimension(W, H));
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        WallpaperManager.select(option.id());
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            boolean selected = option.id().equals(WallpaperManager.getSelectedId());
            Color primary = ThemeManager.getColor("primary");

            Shape shape = new RoundRectangle2D.Double(0, 0, w, h, ARC, ARC);
            g2.setClip(shape);
            g2.drawImage(image, 0, 0, w, h, null);

            Color bg = ThemeManager.getColor("background");
            int veil = ThemeManager.isDarkMode() ? PREVIEW_VEIL_ALPHA_DARK : PREVIEW_VEIL_ALPHA_LIGHT;
            g2.setColor(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), veil));
            g2.fillRect(0, 0, w, h);

            // name strip at the bottom
            g2.setColor(new Color(0, 0, 0, 150));
            g2.fillRect(0, h - 24, w, 24);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            String label = option.label();
            g2.drawString(label, Math.max(6, (w - fm.stringWidth(label)) / 2), h - 8);
            g2.setClip(null);

            // border
            g2.setStroke(new BasicStroke(selected ? 3f : 1f));
            g2.setColor(selected ? primary : ThemeManager.getColor("border"));
            if (selected) {
                g2.draw(new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, ARC, ARC));
                // check mark in a small disc, top corner
                int d = 22;
                int x = w - d - 6;
                int y = 6;
                g2.setColor(primary);
                g2.fillOval(x, y, d, d);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 6, y + 11, x + 10, y + 15);
                g2.drawLine(x + 10, y + 15, x + 17, y + 7);
            } else {
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, ARC, ARC));
            }
            g2.dispose();
        }
    }
}
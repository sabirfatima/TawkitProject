package ma.tawkit.ui.home;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.City;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.utils.DateUtils;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;

/** Écran d'accueil : utilisateur, ville, dates grégorienne et hégirienne, langue, thème. */
public class HomePanel extends BasePanel {

    private final JLabel welcomeLabel = new JLabel();
    private final JLabel roleLabel = new JLabel();
    private final JLabel cityLabel = new JLabel();
    private final JLabel dateLabel = new JLabel();
    private final JLabel hijriLabel = new JLabel();
    private final JLabel timeLabel = new JLabel();
    private final JComboBox<String> languageBox = new JComboBox<>(new String[]{"fr", "en", "ar"});
    private final JButton themeButton = new JButton();
    private final JButton logoutButton = new JButton();
    private final Runnable onLogout;

    private City city;
    private int hijriOffset = 0;
    private boolean use24h = true;
    private boolean updatingCombo = false;
    private final Timer clock = new Timer(1000, e -> refreshTime());
    private final Runnable languageListener = () -> SwingUtilities.invokeLater(this::refreshTexts);

    public HomePanel(Runnable onLogout) {
        this.onLogout = onLogout;
        loadUserData();
        buildUi();
        refreshTexts();
    }

    private void loadUserData() {
        User user = SessionManager.getCurrentUser();
        if (user == null) return;
        try {
            if (user.cityId() != null) city = new CityDao().findById(user.cityId());
            UserPreference p = new UserPreferenceDao().findById(user.id());
            if (p != null) {
                hijriOffset = p.getHijriOffset();
                use24h = p.getTimeFormat() != 12;
            }
        } catch (SQLException e) {
            System.err.println("Chargement des données utilisateur impossible : " + e.getMessage());
        }
    }

    private void buildUi() {
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(30, 40, 30, 40));

        welcomeLabel.setFont(welcomeLabel.getFont().deriveFont(Font.BOLD, 28f));
        timeLabel.setFont(timeLabel.getFont().deriveFont(Font.BOLD, 44f));
        for (JLabel l : new JLabel[]{dateLabel, hijriLabel, cityLabel, roleLabel}) {
            l.setFont(l.getFont().deriveFont(18f));
        }

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 0, 6, 0);
        c.anchor = GridBagConstraints.LINE_START;

        int row = 0;
        for (JComponent comp : new JComponent[]{welcomeLabel, roleLabel, cityLabel, dateLabel, hijriLabel, timeLabel}) {
            c.gridy = row++;
            add(comp, c);
        }

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 0));
        bar.setOpaque(false);
        bar.add(languageBox);
        bar.add(themeButton);
        bar.add(logoutButton);
        c.gridy = row++;
        c.insets = new Insets(24, 0, 0, 0);
        add(bar, c);

        c.gridy = row;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        add(Box.createVerticalGlue(), c);

        languageBox.addActionListener(e -> {
            if (!updatingCombo) I18n.setLanguage((String) languageBox.getSelectedItem());
        });
        themeButton.addActionListener(e -> {
            ThemeManager.toggleTheme();
            SwingUtilities.updateComponentTreeUI(SwingUtilities.getWindowAncestor(this));
            refreshTheme();
            refreshTexts();
        });
        logoutButton.addActionListener(e -> {
            SessionManager.logout();
            if (onLogout != null) onLogout.run();
        });
    }

    @Override
    public void addNotify() {
        super.addNotify();
        I18n.addLanguageChangeListener(languageListener);
        clock.start();
        refreshTexts();
    }

    @Override
    public void removeNotify() {
        clock.stop();
        I18n.removeLanguageChangeListener(languageListener);
        super.removeNotify();
    }

    private Locale locale() {
        return Locale.forLanguageTag(I18n.getCurrentLanguage());
    }

    private String cityName() {
        if (city == null) return "-";
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> city.getNameAr() != null ? city.getNameAr() : city.getNameFr();
            case "en" -> city.getNameEn() != null ? city.getNameEn() : city.getNameFr();
            default -> city.getNameFr();
        };
    }

    private void refreshTexts() {
        User u = SessionManager.getCurrentUser();
        LocalDate today = DateUtils.today();
        Locale loc = locale();

        welcomeLabel.setText(I18n.get("home.welcome") + (u != null ? " " + u.username() : ""));
        roleLabel.setText(I18n.get("home.role") + " : " + (u != null ? u.role() : "-"));
        cityLabel.setText(I18n.get("home.city") + " : " + cityName());
        dateLabel.setText(I18n.get("home.date") + " : " + DateUtils.getDayName(today, loc)
                + " " + DateUtils.formatDate(today, loc));
        hijriLabel.setText(I18n.get("home.hijri") + " : "
                + HijriUtils.format(HijriUtils.adjustDate(HijriUtils.toHijri(today), ma.tawkit.service.HijriSettings.offset()), loc));
        themeButton.setText(I18n.get("common.theme") + " : "
                + I18n.get(ThemeManager.isDarkMode() ? "theme.dark" : "theme.light"));
        logoutButton.setText(I18n.get("home.logout"));
        ThemeManager.styleButton(themeButton);
        ThemeManager.styleButton(logoutButton);

        updatingCombo = true;
        languageBox.setSelectedItem(I18n.getCurrentLanguage());
        updatingCombo = false;

        refreshTime();
        applyComponentOrientation(I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT);
        revalidate();
        repaint();
    }

    private void refreshTime() {
        timeLabel.setText(DateUtils.formatTime(LocalTime.now(), use24h, locale()));
    }
}

package ma.tawkit.ui.user.dashboard;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator;
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.utils.CityUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class HeroBannerPanel extends BasePanel {

    private final JLabel clockLabel = new JLabel("--:--:--", SwingConstants.CENTER);
    private final JLabel countdownTitle = new JLabel("", SwingConstants.CENTER);
    private final JLabel countdownLabel = new JLabel("00:00:00", SwingConstants.CENTER);

    private City currentCity;
    private boolean use24h = true;
    private LocalDateTime nextPrayerDateTime;
    private String nextPrayerName = "";
    private String nextPrayerKey = "fajr";

    private final Timer clockTimer = new Timer(1000, e -> updateClock());

    public HeroBannerPanel() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        setBorder(new EmptyBorder(1, 10, 2, 10));

        setPreferredSize(new Dimension(950, 120));
        setMinimumSize(new Dimension(350, 105));

        loadData();
        buildUI();
        calculateNextPrayer();
        updateClock();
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
                UserPreference pref = new UserPreferenceDao().findById(user.id());
                if (pref != null) {
                    use24h = UserSettings.getTimeFormat(pref.getTimeFormat()) != 12;
                }
            }
        } catch (SQLException e) {
            System.err.println("HeroBannerPanel: " + e.getMessage());
        }

               if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }

        // Le réglage fait dans Paramètres prime sur la base
        use24h = UserSettings.getTimeFormat(use24h ? 24 : 12) != 12;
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
        clockLabel.setFont(new Font("Monospaced", Font.BOLD, 46));
        clockLabel.setForeground(new Color(255, 225, 145));
        clockLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        countdownTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        countdownTitle.setForeground(new Color(235, 240, 230));
        countdownTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        countdownTitle.setText("Prochaine pri\u00e8re");

        countdownLabel.setFont(new Font("Monospaced", Font.BOLD, 18));
        countdownLabel.setForeground(new Color(245, 218, 150));
        countdownLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        add(clockLabel);
        add(Box.createVerticalStrut(2));
        add(countdownTitle);
        add(Box.createVerticalStrut(2));
        add(countdownLabel);
    }

    private void calculateNextPrayer() {
        if (currentCity == null) return;

        double fajrAngle = 19.0;
        double ishaAngle = 17.0;

        if (currentCity.getMethodId() > 0) {
            try {
                CalculationMethod method =
                        new CalculationMethodDao().findById(currentCity.getMethodId());

                if (method != null) {
                    if (method.getFajrAngle() > 0) {
                        fajrAngle = method.getFajrAngle();
                    }
                    if (method.getIshaAngle() > 0) {
                        ishaAngle = method.getIshaAngle();
                    }
                }
            } catch (SQLException ignored) {
            }
        }

        ZoneId zone = getCityZone();
        LocalDate today = LocalDate.now(zone);
        LocalTime now = LocalTime.now(zone);

        PrayerTimeCalculator.PrayerTimes times =
                PrayerTimeCalculator.calculate(
                        today,
                        currentCity.getLatitude(),
                        currentCity.getLongitude(),
                        currentCity.getTimezone(),
                        fajrAngle,
                        ishaAngle
                );

        String[] keys = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        String[] names = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
        LocalTime[] prayerTimes = {
                times.fajr(), times.dhuhr(), times.asr(),
                times.maghrib(), times.isha()
        };

        nextPrayerDateTime = null;

        for (int i = 0; i < prayerTimes.length; i++) {
            if (now.isBefore(prayerTimes[i])) {
                nextPrayerDateTime = today.atTime(prayerTimes[i]);
                nextPrayerName = names[i];
                nextPrayerKey = keys[i];
                break;
            }
        }

        if (nextPrayerDateTime == null) {
            LocalDate tomorrow = today.plusDays(1);

            PrayerTimeCalculator.PrayerTimes tomorrowTimes =
                    PrayerTimeCalculator.calculate(
                            tomorrow,
                            currentCity.getLatitude(),
                            currentCity.getLongitude(),
                            currentCity.getTimezone(),
                            fajrAngle,
                            ishaAngle
                    );

            nextPrayerDateTime = tomorrow.atTime(tomorrowTimes.fajr());
            nextPrayerName = names[0];
            nextPrayerKey = keys[0];
        }

        updateTitle();
        updateCountdown();
    }

    private void updateTitle() {
        String base = ma.tawkit.i18n.I18n.get("user", "user.dashboard.countdown.title");
        if (base == null || base.isBlank() || base.contains("!") || base.contains("\uFFFD")) {
            base = "Prochaine pri\u00e8re";
        }
        String pName = (nextPrayerKey != null)
                ? ma.tawkit.i18n.I18n.get("user", "user.prayer." + nextPrayerKey)
                : nextPrayerName;
        if (pName == null || pName.isBlank() || pName.startsWith("user.prayer.") || pName.contains("\uFFFD")) {
            pName = nextPrayerName;
        }

        String timeStr = "";
        if (nextPrayerDateTime != null) {
            String pattern = use24h ? "HH:mm" : "hh:mm a";
            timeStr = " (" + nextPrayerDateTime.format(DateTimeFormatter.ofPattern(pattern)) + ")";
        }

        if (pName != null && !pName.isBlank()) {
            countdownTitle.setText(base + " : " + pName + timeStr);
        } else {
            countdownTitle.setText(base);
        }
    }

    private void updateClock() {
        LocalTime now = LocalTime.now(getCityZone());

        String pattern = use24h ? "HH:mm:ss" : "hh:mm:ss a";

        clockLabel.setText(
                now.format(DateTimeFormatter.ofPattern(
                        pattern,
                        Locale.forLanguageTag(
                                ma.tawkit.i18n.I18n.getCurrentLanguage()
                        )
                ))
        );

        updateCountdown();
    }

    private void updateCountdown() {
        if (nextPrayerDateTime == null) return;

        LocalDateTime now = LocalDateTime.now(getCityZone());

        if (!now.isBefore(nextPrayerDateTime)) {
            calculateNextPrayer();
            return;
        }

        Duration remaining = Duration.between(now, nextPrayerDateTime);

        long seconds = remaining.getSeconds();
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        countdownLabel.setText(
                String.format("%02d:%02d:%02d", hours, minutes, secs)
        );
    }

    // --- Lecture seule pour l'alerte "prière imminente" ---
    public LocalDateTime getNextPrayerDateTime() { return nextPrayerDateTime; }
    public String getNextPrayerKey() { return nextPrayerKey; }
    public String getNextPrayerName() { return nextPrayerName; }
    public ZoneId getCityZoneId() { return getCityZone(); }
    public boolean isUse24h() { return use24h; }

    public void refreshTexts() {
        calculateNextPrayer();
        updateClock();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        clockLabel.setForeground(new Color(255, 225, 145));
        countdownTitle.setForeground(Color.WHITE);
        countdownLabel.setForeground(new Color(245, 218, 150));
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        clockTimer.start();
    }

    @Override
    public void removeNotify() {
        clockTimer.stop();
        super.removeNotify();
    }
}
package ma.tawkit.ui.user.dashboard;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator;
import ma.tawkit.utils.CityUtils;
import ma.tawkit.utils.DateUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;

public class NextPrayerCountdownCard extends BasePanel {

    private final JLabel headerTag =
            new JLabel("● PROCHAINE PRIÈRE");

    private final JLabel prayerNameLabel =
            new JLabel("---", SwingConstants.CENTER);

    private final JLabel prayerTimeBadge =
            new JLabel("--:--", SwingConstants.CENTER);

    private final JLabel countdownTitle =
            new JLabel("TEMPS RESTANT", SwingConstants.CENTER);

    private final JLabel countdownLabel =
            new JLabel("00:00:00", SwingConstants.CENTER);

    private final CityDao cityDao = new CityDao();
    private final CalculationMethodDao methodDao = new CalculationMethodDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();

    private City currentCity;
    private boolean use24h = true;

    private String nextPrayerKey = "fajr";
    private LocalDateTime nextPrayerDateTime;

    private final Timer secondTimer =
            new Timer(1000, e -> updateCountdown());

    public NextPrayerCountdownCard() {
        setLayout(new BorderLayout(12, 10));

        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(
                        ThemeManager.getColor("border"), 1, true
                ),
                new EmptyBorder(16, 20, 16, 20)
        ));

        setBackground(ThemeManager.getColor("surface"));
        setPreferredSize(new Dimension(340, 180));
        setMinimumSize(new Dimension(280, 170));

        loadData();
        buildUI();
        calculateNextPrayer();
        refreshTexts();
    }

    private ZoneId getCityZone() {
        if (currentCity != null
                && currentCity.getTimezone() != null
                && !currentCity.getTimezone().isBlank()) {
            try {
                return ZoneId.of(currentCity.getTimezone());
            } catch (DateTimeException ignored) {
                // Fuseau invalide : utiliser celui de l'ordinateur.
            }
        }

        return ZoneId.systemDefault();
    }

    private void loadData() {
        User user = SessionManager.getCurrentUser();

        try {
            if (user != null && user.cityId() != null) {
                currentCity = cityDao.findById(user.cityId());
            }

            if (currentCity == null) {
                var cities = cityDao.findAll();

                if (!cities.isEmpty()) {
                    currentCity = cities.get(0);
                }
            }

            if (user != null) {
                UserPreference preference = prefDao.findById(user.id());

                if (preference != null) {
                    use24h = preference.getTimeFormat() != 12;
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "NextPrayerCountdownCard: Erreur chargement : "
                            + e.getMessage()
            );
        }

        if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }
    }

    private void buildUI() {
        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);

        headerTag.setFont(new Font("SansSerif", Font.BOLD, 12));
        headerTag.setForeground(ThemeManager.getColor("primary"));

        topRow.add(headerTag, BorderLayout.LINE_START);

        prayerTimeBadge.setFont(
                new Font("SansSerif", Font.BOLD, 14)
        );

        prayerTimeBadge.setForeground(Color.WHITE);
        prayerTimeBadge.setBackground(ThemeManager.getColor("primary"));
        prayerTimeBadge.setOpaque(true);
        prayerTimeBadge.setBorder(
                new EmptyBorder(3, 10, 3, 10)
        );

        topRow.add(prayerTimeBadge, BorderLayout.LINE_END);

        add(topRow, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(
                new BoxLayout(centerPanel, BoxLayout.Y_AXIS)
        );
        centerPanel.setOpaque(false);

        prayerNameLabel.setFont(
                new Font("SansSerif", Font.BOLD, 26)
        );
        prayerNameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        centerPanel.add(Box.createVerticalStrut(4));
        centerPanel.add(prayerNameLabel);
        centerPanel.add(Box.createVerticalStrut(6));

        JPanel countdownBox = new JPanel();
        countdownBox.setLayout(
                new BoxLayout(countdownBox, BoxLayout.Y_AXIS)
        );
        countdownBox.setOpaque(true);

        countdownBox.setBackground(
                ThemeManager.isDarkMode()
                        ? new Color(28, 48, 38)
                        : new Color(242, 246, 243)
        );

        countdownBox.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                ThemeManager.getColor("border"), 1, true
                        ),
                        new EmptyBorder(6, 14, 6, 14)
                )
        );

        countdownBox.setAlignmentX(Component.CENTER_ALIGNMENT);

        countdownTitle.setFont(
                new Font("SansSerif", Font.BOLD, 10)
        );
        countdownTitle.setForeground(Color.GRAY);
        countdownTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        countdownLabel.setFont(
                new Font("Monospaced", Font.BOLD, 26)
        );
        countdownLabel.setForeground(
                ThemeManager.getColor("primary")
        );
        countdownLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        countdownBox.add(countdownTitle);
        countdownBox.add(Box.createVerticalStrut(2));
        countdownBox.add(countdownLabel);

        centerPanel.add(countdownBox);

        add(centerPanel, BorderLayout.CENTER);
    }

    public void calculateNextPrayer() {
        if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }

        ZoneId zone = getCityZone();

        double fajrAngle = 19.0;
        double ishaAngle = 17.0;

        if (currentCity.getMethodId() > 0) {
            try {
                CalculationMethod method =
                        methodDao.findById(currentCity.getMethodId());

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

        LocalDate today = LocalDate.now(zone);
        LocalTime now = LocalTime.now(zone);

        PrayerTimeCalculator.PrayerTimes todayTimes =
                PrayerTimeCalculator.calculate(
                        today,
                        currentCity.getLatitude(),
                        currentCity.getLongitude(),
                        zone.getId(),
                        fajrAngle,
                        ishaAngle
                );

        if (now.isBefore(todayTimes.fajr())) {
            nextPrayerKey = "fajr";
            nextPrayerDateTime =
                    today.atTime(todayTimes.fajr());

        } else if (now.isBefore(todayTimes.dhuhr())) {
            nextPrayerKey = "dhuhr";
            nextPrayerDateTime =
                    today.atTime(todayTimes.dhuhr());

        } else if (now.isBefore(todayTimes.asr())) {
            nextPrayerKey = "asr";
            nextPrayerDateTime =
                    today.atTime(todayTimes.asr());

        } else if (now.isBefore(todayTimes.maghrib())) {
            nextPrayerKey = "maghrib";
            nextPrayerDateTime =
                    today.atTime(todayTimes.maghrib());

        } else if (now.isBefore(todayTimes.isha())) {
            nextPrayerKey = "isha";
            nextPrayerDateTime =
                    today.atTime(todayTimes.isha());

        } else {
            LocalDate tomorrow = today.plusDays(1);

            PrayerTimeCalculator.PrayerTimes tomorrowTimes =
                    PrayerTimeCalculator.calculate(
                            tomorrow,
                            currentCity.getLatitude(),
                            currentCity.getLongitude(),
                            zone.getId(),
                            fajrAngle,
                            ishaAngle
                    );

            nextPrayerKey = "fajr";
            nextPrayerDateTime =
                    tomorrow.atTime(tomorrowTimes.fajr());
        }

        updateLabels();
        updateCountdown();
    }

    private void updateLabels() {
        if (nextPrayerDateTime == null) {
            return;
        }

        Locale locale =
                Locale.forLanguageTag(I18n.getCurrentLanguage());

        String prayerName =
                I18n.get("user", "user.prayer." + nextPrayerKey);

        prayerNameLabel.setText(prayerName);

        String formattedTime = DateUtils.formatTime(
                nextPrayerDateTime.toLocalTime(),
                use24h,
                locale
        );

        prayerTimeBadge.setText(formattedTime);

        headerTag.setText(
                "● " + I18n.get(
                        "user",
                        "user.dashboard.countdown.title"
                ).toUpperCase(locale)
        );

        countdownTitle.setText(
                I18n.get(
                        "user",
                        "user.dashboard.countdown.in"
                ).toUpperCase(locale)
        );
    }

    private void updateCountdown() {
        if (nextPrayerDateTime == null) {
            return;
        }

        LocalDateTime now =
                LocalDateTime.now(getCityZone());

        if (!now.isBefore(nextPrayerDateTime)) {
            calculateNextPrayer();
            return;
        }

        Duration remaining =
                Duration.between(now, nextPrayerDateTime);

        long totalSeconds =
                Math.max(0, remaining.getSeconds());

        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        countdownLabel.setText(
                String.format(
                        Locale.ROOT,
                        "%02d:%02d:%02d",
                        hours,
                        minutes,
                        seconds
                )
        );
    }

    public String getNextPrayerKey() {
        return nextPrayerKey;
    }

    public void refreshTexts() {
        calculateNextPrayer();
        updateLabels();
        refreshColors();
    }

    private void refreshColors() {
        Color surface = ThemeManager.getColor("surface");
        Color primary = ThemeManager.getColor("primary");
        Color text = ThemeManager.getColor("text");
        Color border = ThemeManager.getColor("border");

        setBackground(surface);

        setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                border, 1, true
                        ),
                        new EmptyBorder(16, 20, 16, 20)
                )
        );

        headerTag.setForeground(primary);
        prayerNameLabel.setForeground(text);
        prayerTimeBadge.setBackground(primary);
        countdownLabel.setForeground(primary);
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        refreshColors();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        secondTimer.start();
    }

    @Override
    public void removeNotify() {
        secondTimer.stop();
        super.removeNotify();
    }
}
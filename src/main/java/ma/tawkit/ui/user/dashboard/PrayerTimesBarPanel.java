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
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator;
import ma.tawkit.utils.CityUtils;
import ma.tawkit.utils.DateUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class PrayerTimesBarPanel extends BasePanel {

    private final JPanel cardsRow = new JPanel(new GridLayout(1, 6, 8, 0));
    private final List<PrayerStationCard> stationCards = new ArrayList<>();

    private final CityDao cityDao = new CityDao();
    private final CalculationMethodDao methodDao = new CalculationMethodDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();

    private City currentCity;
    private boolean use24h = true;
        // Met à jour "À venir" / "Passée" et le changement de jour sans relancer l'application.
    private final Timer refreshTimer = new Timer(30_000, e -> refreshTexts());
    private final Consumer<String> pageNavigator;

    private static class PrayerStationCard extends JPanel {
        private final String prayerKey;
        private final JLabel iconLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel nameLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel timeLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel badgeLabel = new JLabel("", SwingConstants.CENTER);

        private boolean isNext;
        private boolean isPassed;

        PrayerStationCard(String prayerKey, String prayerIcon, Consumer<String> navigator) {
            this.prayerKey = prayerKey;

            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
            setBorder(new EmptyBorder(5, 2, 5, 2));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            iconLabel.setText(prayerIcon);
            iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 22));
            iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
                        // Marge au-dessus : les symboles dépassent un peu de la hauteur calculée
            iconLabel.setBorder(new EmptyBorder(6, 0, 0, 0));

            nameLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
            nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            timeLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
            timeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            badgeLabel.setFont(new Font("SansSerif", Font.BOLD, 10));
            badgeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

            add(iconLabel);
            add(Box.createVerticalStrut(3));
            add(nameLabel);
            add(Box.createVerticalStrut(3));
            add(timeLabel);
            add(Box.createVerticalStrut(2));
            add(badgeLabel);

            if (navigator != null) {
                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        navigator.accept("prayer");
                    }
                });
            }
        }

        void updateData(String name, String time, boolean next, boolean passed) {
            isNext = next;
            isPassed = passed;

            nameLabel.setText(name);
            timeLabel.setText(time);

            if (isNext) {
                badgeLabel.setText(I18n.get("user", "user.dashboard.badge.upcoming"));
                badgeLabel.setVisible(true);
            } else if (isPassed) {
                badgeLabel.setText(I18n.get("user", "user.dashboard.badge.passed"));
                badgeLabel.setVisible(true);
            } else {
                badgeLabel.setText(" ");
                badgeLabel.setVisible(false);
            }

            updateColors();
        }

        void updateColors() {
            if (isNext) {
                iconLabel.setForeground(new Color(255, 225, 145));
                nameLabel.setForeground(new Color(255, 235, 180));
                timeLabel.setForeground(new Color(255, 220, 125));
                badgeLabel.setForeground(new Color(255, 225, 145));
            } else if (isPassed) {
                iconLabel.setForeground(new Color(190, 195, 185));
                nameLabel.setForeground(new Color(190, 195, 185));
                timeLabel.setForeground(new Color(190, 195, 185));
                badgeLabel.setForeground(new Color(190, 195, 185));
            } else {
                iconLabel.setForeground(Color.WHITE);
                nameLabel.setForeground(Color.WHITE);
                timeLabel.setForeground(new Color(235, 240, 230));
                badgeLabel.setForeground(Color.WHITE);
            }
        }
    }

    public PrayerTimesBarPanel(Consumer<String> pageNavigator) {
        this.pageNavigator = pageNavigator;

        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(5, 5, 5, 5));

        cardsRow.setOpaque(false);

        String[][] prayers = {
                {"fajr", "🌙"},
                {"sunrise", "🌅"},
                {"dhuhr", "☀"},
                {"asr", "🌤"},
                {"maghrib", "🌇"},
                {"isha", "🌌"}
        };

        for (String[] prayer : prayers) {
            PrayerStationCard card =
                    new PrayerStationCard(prayer[0], prayer[1], pageNavigator);
            stationCards.add(card);
            cardsRow.add(card);
        }

        add(cardsRow, BorderLayout.CENTER);

        loadData();
        refreshTexts();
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
            System.err.println("PrayerTimesBarPanel: Erreur chargement : " + e.getMessage());
        }

        if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }

        // Le réglage fait dans Paramètres prime sur la base (comme dans HeroBannerPanel)
        use24h = UserSettings.getTimeFormat(use24h ? 24 : 12) != 12;
    }

    public void refreshTexts() {
        if (currentCity == null) {
            currentCity = CityUtils.getDefaultCity();
        }

        double fajrAngle = 19.0;
        double ishaAngle = 17.0;

        if (currentCity.getMethodId() > 0) {
            try {
                CalculationMethod method = methodDao.findById(currentCity.getMethodId());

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

                ZoneId cityZone;

        try {
            cityZone = ZoneId.of(currentCity.getTimezone());
        } catch (Exception e) {
            cityZone = ZoneId.systemDefault();
        }

        LocalDate today = LocalDate.now(cityZone);
        LocalTime now = LocalTime.now(cityZone);
        Locale locale = Locale.forLanguageTag(I18n.getCurrentLanguage());

        PrayerTimeCalculator.PrayerTimes times = PrayerTimeCalculator.calculate(
                today,
                currentCity.getLatitude(),
                currentCity.getLongitude(),
                currentCity.getTimezone(),
                fajrAngle,
                ishaAngle
        );

        String nextKey;

        if (now.isBefore(times.fajr())) nextKey = "fajr";
        else if (now.isBefore(times.dhuhr())) nextKey = "dhuhr";
        else if (now.isBefore(times.asr())) nextKey = "asr";
        else if (now.isBefore(times.maghrib())) nextKey = "maghrib";
        else if (now.isBefore(times.isha())) nextKey = "isha";
        else nextKey = "fajr";

        for (PrayerStationCard card : stationCards) {
            LocalTime prayerTime = switch (card.prayerKey) {
                case "fajr" -> times.fajr();
                case "sunrise" -> times.sunrise();
                case "dhuhr" -> times.dhuhr();
                case "asr" -> times.asr();
                case "maghrib" -> times.maghrib();
                case "isha" -> times.isha();
                default -> LocalTime.MIDNIGHT;
            };

            boolean next = card.prayerKey.equals(nextKey);
            boolean passed = !next
                    && now.isAfter(prayerTime)
                    && !(now.isAfter(times.isha()) && card.prayerKey.equals("fajr"));

            String name = I18n.get("user", "user.prayer." + card.prayerKey);
            String formattedTime = DateUtils.formatTime(prayerTime, use24h, locale);

            card.updateData(name, formattedTime, next, passed);
        }

        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();

        for (PrayerStationCard card : stationCards) {
            card.updateColors();
            card.repaint();
        }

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
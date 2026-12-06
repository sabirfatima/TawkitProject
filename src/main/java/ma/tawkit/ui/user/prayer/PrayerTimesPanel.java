package ma.tawkit.ui.user.prayer;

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
import ma.tawkit.utils.DateUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Prayer times page: today's six times with a live countdown, day navigation,
 * city selection and the table of the whole month.
 * Keyboard: left/right arrows change the day, Home goes back to today.
 * All dates and times use the time zone of the selected CITY, never the PC clock zone.
 */
public class PrayerTimesPanel extends BasePanel {

    private static final String[] KEYS = {"fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"};

    private final JLabel dateLabel = new JLabel("", SwingConstants.CENTER);
    private final JButton prevBtn = new JButton();
    private final JButton nextBtn = new JButton();
    private final JButton todayBtn = new JButton();
    private final JLabel cityLabel = new JLabel();
    private final JComboBox<CityItem> cityComboBox = new JComboBox<>();
    private final JLabel nextPrayerBanner = new JLabel(" ");
    private final JProgressBar nextProgress = new JProgressBar(0, 1000);
    private final JPanel cardsGrid = new JPanel(new GridLayout(1, 6, 12, 0));

    private final DefaultTableModel tableModel = new DefaultTableModel() {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable monthTable = new JTable(tableModel);
    private final JScrollPane tableScroll = new JScrollPane(monthTable);

    private final CityDao cityDao = new CityDao();
    private final CalculationMethodDao methodDao = new CalculationMethodDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();

    private City currentCity;
    private ZoneId zone = ZoneId.systemDefault();
    private double fajrAngle = 19.0;
    private double ishaAngle = 17.0;
    private boolean use24h = true;
    private boolean updatingCombo = false;
    private String loadError = null;   // reason shown on screen when no city could be loaded

    private LocalDate selectedDate;   // null = follow today (in the city's zone)
    private LocalDate lastToday;
    private int tableRowOfShownDay = -1;

    private final List<PrayerCard> cardList = new ArrayList<>();
    private Timer ticker;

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

    // ------------------------------------------------------------------ one prayer card

    private static class PrayerCard extends JPanel {
        static final int PAST = 0, NEXT = 1, NORMAL = 2;

        private final JLabel nameLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel timeLabel = new JLabel("", SwingConstants.CENTER);
        private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);
        private final String prayerKey;
        private int state = NORMAL;

        PrayerCard(String prayerKey) {
            this.prayerKey = prayerKey;
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(true);

            nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            nameLabel.setFont(new Font("SansSerif", Font.BOLD, 15));

            timeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            timeLabel.setFont(new Font("SansSerif", Font.BOLD, 24));

            statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

            add(nameLabel);
            add(Box.createVerticalStrut(8));
            add(timeLabel);
            add(Box.createVerticalStrut(6));
            add(statusLabel);
        }

        void setPrayer(String name, String time, int state, String statusText) {
            this.state = state;
            nameLabel.setText(name);
            timeLabel.setText(time);
            statusLabel.setText(statusText.isEmpty() ? " " : statusText);
            updateColors();
        }

        void updateColors() {
            Color surface = ThemeManager.getColor("surface");
            Color primary = ThemeManager.getColor("primary");
            Color text = ThemeManager.getColor("text");
            Color dim = new Color(text.getRed(), text.getGreen(), text.getBlue(), 190);

            if (state == NEXT) {
                setBackground(primary);
                nameLabel.setForeground(Color.WHITE);
                timeLabel.setForeground(Color.WHITE);
                statusLabel.setForeground(Color.WHITE);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(primary, 2, true),
                        new EmptyBorder(16, 8, 16, 8)));
            } else {
                setBackground(surface);
                boolean past = state == PAST;
                nameLabel.setForeground(past ? dim : text);
                timeLabel.setForeground(past ? dim : primary);
                statusLabel.setForeground(dim);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                        new EmptyBorder(16, 8, 16, 8)));
            }
        }
    }

    // ------------------------------------------------------------------ construction

    public PrayerTimesPanel() {
        buildUI();
        loadData();
        refreshTexts();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 30, 20, 30));

        // Row 1: day navigation (start) + city (end)
        styleNavButton(prevBtn);
        styleNavButton(nextBtn);
        prevBtn.addActionListener(e -> shiftDay(-1));
        nextBtn.addActionListener(e -> shiftDay(1));

        todayBtn.setFocusPainted(false);
        todayBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        todayBtn.addActionListener(e -> {
            selectedDate = null;
            refreshAll();
        });

        dateLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        dateLabel.setPreferredSize(new Dimension(330, 34));

        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        navPanel.setOpaque(false);
        navPanel.add(prevBtn);
        navPanel.add(dateLabel);
        navPanel.add(nextBtn);
        navPanel.add(todayBtn);

        JPanel citySelectPanel = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        citySelectPanel.setOpaque(false);
        cityLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        citySelectPanel.add(cityLabel);
        citySelectPanel.add(cityComboBox);

        JPanel topRow = new JPanel(new BorderLayout(15, 0));
        topRow.setOpaque(false);
        topRow.add(navPanel, BorderLayout.LINE_START);
        topRow.add(citySelectPanel, BorderLayout.LINE_END);

        // Row 2: next prayer + countdown
        nextPrayerBanner.setFont(new Font("SansSerif", Font.BOLD, 20));
        nextPrayerBanner.setBorder(new EmptyBorder(2, 0, 2, 0));

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        header.add(topRow, BorderLayout.NORTH);
        nextProgress.setBorderPainted(false);
        nextProgress.setPreferredSize(new Dimension(10, 6));

        JPanel nextPanel = new JPanel(new BorderLayout(0, 6));
        nextPanel.setOpaque(false);
        nextPanel.add(nextPrayerBanner, BorderLayout.NORTH);
        nextPanel.add(nextProgress, BorderLayout.SOUTH);
        header.add(nextPanel, BorderLayout.SOUTH);

        // Cards
        cardsGrid.setOpaque(false);
        for (String k : KEYS) {
            PrayerCard card = new PrayerCard(k);
            cardList.add(card);
            cardsGrid.add(card);
        }

        // Month table
        monthTable.setRowHeight(26);
        monthTable.setFont(new Font("SansSerif", Font.PLAIN, 13));
        monthTable.setShowGrid(false);
        monthTable.setIntercellSpacing(new Dimension(0, 0));
        monthTable.setFocusable(false);
        monthTable.setRowSelectionAllowed(false);
        monthTable.getTableHeader().setReorderingAllowed(false);
        monthTable.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 13));
        monthTable.setDefaultRenderer(Object.class, new DayRowRenderer());

        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(cardsGrid, BorderLayout.NORTH);
        center.add(tableScroll, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        cityComboBox.addActionListener(e -> {
            if (updatingCombo) return;
            CityItem item = (CityItem) cityComboBox.getSelectedItem();
            if (item != null && item.city() != null) {
                setCity(item.city());
                refreshAll();
            }
        });

        bindKey("LEFT", "prayerLeft", () -> shiftDay(I18n.isRightToLeft() ? 1 : -1));
        bindKey("RIGHT", "prayerRight", () -> shiftDay(I18n.isRightToLeft() ? -1 : 1));
        bindKey("HOME", "prayerToday", () -> {
            selectedDate = null;
            refreshAll();
        });

        applyTableColors();
    }

    private void bindKey(String key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    private void styleNavButton(JButton b) {
        b.setFocusPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 16));
        b.setMargin(new Insets(2, 10, 2, 10));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** Renders the row of the displayed day in the primary colour. */
    private class DayRowRenderer extends DefaultTableCellRenderer {
        DayRowRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            boolean shown = row == tableRowOfShownDay;
            if (shown) {
                setBackground(ThemeManager.getColor("primary"));
                setForeground(Color.WHITE);
                setFont(getFont().deriveFont(Font.BOLD));
            } else {
                setBackground(row % 2 == 0 ? ThemeManager.getColor("surface") : ThemeManager.getColor("background"));
                setForeground(ThemeManager.getColor("text"));
                setFont(getFont().deriveFont(Font.PLAIN));
            }
            return this;
        }
    }

    // ------------------------------------------------------------------ data

    private void loadData() {
        User user = SessionManager.getCurrentUser();
        try {
            List<City> cities = cityDao.findAll();
            updatingCombo = true;
            cityComboBox.removeAllItems();
            City selected = null;
            for (City c : cities) {
                CityItem ci = new CityItem(c);
                cityComboBox.addItem(ci);
                if (user != null && user.cityId() != null && user.cityId().intValue() == c.getId()) {
                    selected = c;
                    cityComboBox.setSelectedItem(ci);
                }
            }
            if (selected == null && !cities.isEmpty()) {
                selected = cities.get(0);
                cityComboBox.setSelectedIndex(0);
            }
            updatingCombo = false;
            if (selected != null) {
                setCity(selected);
            } else {
                loadError = "Aucune ville trouvée dans la base (table city vide ?)";
                System.err.println("PrayerTimesPanel : " + loadError);
            }

            if (user != null) {
                UserPreference p = prefDao.findById(user.id());
                if (p != null) {
                    use24h = p.getTimeFormat() != 12;
                }
            }
        } catch (SQLException e) {
            updatingCombo = false;
            loadError = "Erreur base de données : " + e.getMessage();
            System.err.println("Erreur chargement villes prière : " + e.getMessage());
            e.printStackTrace();
        } catch (RuntimeException e) {
            updatingCombo = false;
            loadError = "Erreur : " + e;
            System.err.println("Erreur inattendue prière : " + e);
            e.printStackTrace();
        }
    }

    /** Stores the city, its time zone and its calculation angles. */
    private void setCity(City city) {
        currentCity = city;

        try {
            zone = ZoneId.of(city.getTimezone());
        } catch (Exception e) {
            zone = ZoneId.systemDefault();
        }

        fajrAngle = 19.0;
        ishaAngle = 17.0;
        if (city.getMethodId() > 0) {
            try {
                CalculationMethod m = methodDao.findById(city.getMethodId());
                if (m != null) {
                    if (m.getFajrAngle() > 0) fajrAngle = m.getFajrAngle();
                    if (m.getIshaAngle() > 0) ishaAngle = m.getIshaAngle();
                }
            } catch (SQLException e) {
                System.err.println("Erreur méthode de calcul : " + e.getMessage());
            }
        }
    }

    private PrayerTimeCalculator.PrayerTimes timesFor(LocalDate date) {
        return PrayerTimeCalculator.calculate(
                date,
                currentCity.getLatitude(),
                currentCity.getLongitude(),
                currentCity.getTimezone(),
                fajrAngle,
                ishaAngle);
    }

    private static LocalTime timeOf(PrayerTimeCalculator.PrayerTimes t, String key) {
        LocalTime time = switch (key) {
            case "fajr" -> t.fajr();
            case "sunrise" -> t.sunrise();
            case "dhuhr" -> t.dhuhr();
            case "asr" -> t.asr();
            case "maghrib" -> t.maghrib();
            case "isha" -> t.isha();
            default -> LocalTime.MIDNIGHT;
        };
        // The screen shows hours and minutes: the countdown must use the same value.
        return time.truncatedTo(ChronoUnit.MINUTES);
    }

    // ------------------------------------------------------------------ helpers

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private Locale locale() {
        return Locale.forLanguageTag(I18n.getCurrentLanguage());
    }

    private LocalDate todayInCity() {
        return LocalDate.now(zone);
    }

    private LocalDate shownDate() {
        return selectedDate != null ? selectedDate : todayInCity();
    }

    private void shiftDay(int delta) {
        if (currentCity == null) return;
        LocalDate target = shownDate().plusDays(delta);
        selectedDate = target.equals(todayInCity()) ? null : target;
        refreshAll();
    }

    // ------------------------------------------------------------------ display

    /** Everything: date label, cards, banner and month table. */
    private void refreshAll() {
        if (currentCity == null) {
            // Never stay blank silently: show why on screen.
            nextPrayerBanner.setForeground(new Color(192, 57, 43));
            nextPrayerBanner.setText(loadError != null ? loadError : "Aucune ville sélectionnée");
            todayBtn.setVisible(false);
            nextProgress.setVisible(false);
            return;
        }
        nextPrayerBanner.setForeground(ThemeManager.getColor("primary"));
        lastToday = todayInCity();
        refreshDateLabel();
        refreshCards();
        fillMonthTable();
    }

    private void refreshDateLabel() {
        String s = shownDate().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale()));
        if (!s.isEmpty()) s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        dateLabel.setText(s);
        todayBtn.setVisible(selectedDate != null);
    }

    /** One prayer on the time line. */
    private record Event(String key, LocalDateTime at) { }

    /** Cards + countdown. Cheap, called twice a second. */
    private void refreshCards() {
        if (currentCity == null) return;

        ZonedDateTime now = ZonedDateTime.now(zone).truncatedTo(ChronoUnit.SECONDS);
        LocalDate today = now.toLocalDate();
        LocalTime nowTime = now.toLocalTime();
        LocalDate shown = shownDate();
        boolean isToday = shown.equals(today);
        Locale loc = locale();

        PrayerTimeCalculator.PrayerTimes times = timesFor(shown);
        String nextKeyToday = null;     // next prayer, only if it is today

        // Banner and progress bar
        nextProgress.setVisible(isToday);
        if (!isToday) {
            nextPrayerBanner.setText(" ");
        } else {
            // yesterday's Isha, today's prayers (sunrise is not a prayer), tomorrow's Fajr
            List<Event> events = new ArrayList<>();
            events.add(event(today.minusDays(1), timesFor(today.minusDays(1)), "isha"));
            for (String k : KEYS) {
                if (!k.equals("sunrise")) events.add(event(today, times, k));
            }
            events.add(event(today.plusDays(1), timesFor(today.plusDays(1)), "fajr"));

            int i = 1;
            while (i < events.size() - 1 && !events.get(i).at().atZone(zone).isAfter(now)) i++;
            Event previous = events.get(i - 1);
            Event next = events.get(i);

            boolean tomorrow = next.at().toLocalDate().isAfter(today);
            if (!tomorrow) nextKeyToday = next.key();

            Duration left = Duration.between(now, next.at().atZone(zone));
            if (left.isNegative()) left = Duration.ZERO;
            String countdown = String.format("%02d:%02d:%02d",
                    left.toHours(), left.toMinutesPart(), left.toSecondsPart());
            String when = (tomorrow ? tr("demain ", "tomorrow ", "غدًا ") : "")
                    + DateUtils.formatTime(next.at().toLocalTime(), use24h, loc);
            nextPrayerBanner.setText(I18n.get("user", "user.prayer.next") + " : "
                    + I18n.get("user", "user.prayer." + next.key())
                    + " (" + when + ")   -   " + tr("dans ", "in ", "بعد ") + countdown);

            long total = Duration.between(previous.at().atZone(zone), next.at().atZone(zone)).toSeconds();
            long done = total - left.toSeconds();
            nextProgress.setValue(total > 0 ? (int) Math.max(0, Math.min(1000, done * 1000 / total)) : 0);
        }

        // Cards
        for (PrayerCard card : cardList) {
            LocalTime time = timeOf(times, card.prayerKey);
            int state = PrayerCard.NORMAL;
            String status = "";
            if (isToday) {
                if (card.prayerKey.equals(nextKeyToday)) {
                    state = PrayerCard.NEXT;
                    status = tr("À venir", "Upcoming", "القادمة");
                } else if (!nowTime.isBefore(time)) {
                    state = PrayerCard.PAST;
                    status = tr("Passée", "Passed", "مضت");
                }
            }
            card.setPrayer(
                    I18n.get("user", "user.prayer." + card.prayerKey),
                    DateUtils.formatTime(time, use24h, loc),
                    state, status);
        }
    }

    private Event event(LocalDate date, PrayerTimeCalculator.PrayerTimes t, String key) {
        return new Event(key, date.atTime(timeOf(t, key)));
    }

    private void fillMonthTable() {
        if (currentCity == null) return;

        LocalDate shown = shownDate();
        Locale loc = locale();

        String[] cols = new String[KEYS.length + 1];
        cols[0] = tr("Jour", "Day", "اليوم");
        for (int i = 0; i < KEYS.length; i++) {
            cols[i + 1] = I18n.get("user", "user.prayer." + KEYS[i]);
        }
        tableModel.setColumnIdentifiers(cols);
        tableModel.setRowCount(0);

        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("EEE d", loc);
        int days = shown.lengthOfMonth();
        tableRowOfShownDay = shown.getDayOfMonth() - 1;
        for (int day = 1; day <= days; day++) {
            LocalDate d = shown.withDayOfMonth(day);
            PrayerTimeCalculator.PrayerTimes t = timesFor(d);
            Object[] row = new Object[KEYS.length + 1];
            row[0] = d.format(dayFmt);
            for (int i = 0; i < KEYS.length; i++) {
                row[i + 1] = DateUtils.formatTime(timeOf(t, KEYS[i]), use24h, loc);
            }
            tableModel.addRow(row);
        }

        SwingUtilities.invokeLater(() ->
                monthTable.scrollRectToVisible(monthTable.getCellRect(Math.max(0, tableRowOfShownDay), 0, true)));
        monthTable.repaint();
    }

    private void tick() {
        if (currentCity == null) return;
        LocalDate today = todayInCity();
        if (today.equals(selectedDate)) selectedDate = null;
        if (lastToday == null || !today.equals(lastToday)) {
            refreshAll();          // midnight in the city's zone
        } else {
            refreshCards();
        }
    }

    // ------------------------------------------------------------------ texts / theme / lifecycle

    public void refreshTexts() {
        cityLabel.setText(I18n.get("user", "user.prayer.city") + " :");
        todayBtn.setText(tr("Aujourd'hui", "Today", "اليوم"));
        boolean rtl = I18n.isRightToLeft();
        prevBtn.setText(rtl ? "›" : "‹");
        nextBtn.setText(rtl ? "‹" : "›");

        updatingCombo = true;
        cityComboBox.repaint();
        updatingCombo = false;

        applyTableColors();
        refreshAll();
    }

    private void applyTableColors() {
        Color text = ThemeManager.getColor("text");
        Color primary = ThemeManager.getColor("primary");
        dateLabel.setForeground(text);
        cityLabel.setForeground(text);
        nextPrayerBanner.setForeground(primary);
        nextProgress.setForeground(primary);
        nextProgress.setBackground(ThemeManager.getColor("border"));

        monthTable.setBackground(ThemeManager.getColor("surface"));
        monthTable.getTableHeader().setBackground(primary);
        monthTable.getTableHeader().setForeground(Color.WHITE);
        tableScroll.getViewport().setBackground(ThemeManager.getColor("surface"));
        tableScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1));
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        applyTableColors();
        for (PrayerCard card : cardList) {
            card.updateColors();
        }
        monthTable.repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (ticker == null) {
            ticker = new Timer(500, e -> tick());
        }
        ticker.start();
    }

    @Override
    public void removeNotify() {
        if (ticker != null) ticker.stop();
        super.removeNotify();
    }
}
package ma.tawkit.ui.user.calendar;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Holiday;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.calendar.CalendarEventStore.CalendarEvent;
import ma.tawkit.utils.DateUtils;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.chrono.HijrahDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Calendar page.
 * - Month grid (Gregorian + Hijri day), coloured markers for public holidays, Islamic events and personal events.
 * - Click a day to see its details; double-click (or the + button) to add a personal event.
 * - Right panel: selected day, Ramadan countdown and everything happening this month.
 * Holidays come from the holiday table (managed by the admin); personal events from CalendarEventStore.
 */
public class CalendarPanel extends BasePanel {

    private static final Color NATIONAL_COLOR = new Color(220, 140, 20);
    private static final Color ISLAMIC_COLOR = new Color(30, 150, 110);
    private static final Color[] EVENT_COLORS = {
            new Color(52, 120, 200), new Color(140, 90, 190), new Color(200, 70, 70),
            new Color(0, 150, 160), new Color(210, 100, 150)
    };
    private static final int SIDE_WIDTH = 330;

    /** One line shown for a day: a holiday, an Islamic event or a personal event. */
    private record Item(String kind, String name, String detail, Color color, CalendarEvent event) { }

    private final JLabel monthLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel hijriRangeLabel = new JLabel("", SwingConstants.CENTER);
    private final JButton prevButton = new JButton("◀");
    private final JButton nextButton = new JButton("▶");
    private final JButton todayButton = new JButton();
    private final JButton addButton = new JButton();

    private final List<JLabel> dowLabels = new ArrayList<>();
    private final JPanel dowRow = new JPanel(new GridLayout(1, 7, 6, 6));
    private final JPanel calendarGrid = new JPanel(new GridLayout(6, 7, 6, 6));
    private final JPanel sidePanel = new JPanel();

    private final javax.swing.Timer holidayTimer = new javax.swing.Timer(30_000, e -> reloadHolidays());
    private final UserPreferenceDao prefDao = new UserPreferenceDao();
    private final CalendarEventStore store;

    private final Map<LocalDate, List<Item>> monthItems = new TreeMap<>();
    private List<Holiday> holidays = new ArrayList<>();
    private int hijriOffset = 0;

    private LocalDate today;
    private YearMonth currentYearMonth;
    private LocalDate selectedDate;

    private String ramadanText = "";
    private LocalDate ramadanComputedFor;

    public CalendarPanel() {
        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(18, 28, 20, 28));

        User user = SessionManager.getCurrentUser();
        store = new CalendarEventStore(user == null ? "guest" : String.valueOf(user.id()));

        today = DateUtils.today();
        currentYearMonth = YearMonth.from(today);
        selectedDate = today;

        loadUserOffset();
        loadHolidays();

        buildUI();

        refreshTexts();
    }

    private JScrollPane sideScrollRef;

    private void buildUI() {
        // ---- top bar: [<][>]   month + Hijri range   [Today][+ Event]
        for (JButton b : new JButton[]{prevButton, nextButton, todayButton, addButton}) {
            b.setFocusPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        prevButton.addActionListener(e -> goToMonth(currentYearMonth.minusMonths(1)));
        nextButton.addActionListener(e -> goToMonth(currentYearMonth.plusMonths(1)));
        todayButton.addActionListener(e -> {
            today = DateUtils.today();
            currentYearMonth = YearMonth.from(today);
            selectedDate = today;
            rebuildCalendar();
        });
        addButton.addActionListener(e -> openEventDialog(null, selectedDate));

        JPanel leftNav = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        leftNav.setOpaque(false);
        leftNav.add(prevButton);
        leftNav.add(nextButton);

        JPanel rightNav = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        rightNav.setOpaque(false);
        rightNav.add(todayButton);
        rightNav.add(addButton);

        monthLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
        hijriRangeLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        JPanel titleStack = new JPanel();
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
        titleStack.setOpaque(false);
        monthLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        hijriRangeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        titleStack.add(monthLabel);
        titleStack.add(hijriRangeLabel);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.add(leftNav, BorderLayout.LINE_START);
        top.add(titleStack, BorderLayout.CENTER);
        top.add(rightNav, BorderLayout.LINE_END);
        add(top, BorderLayout.NORTH);

        // ---- grid
        dowRow.setOpaque(false);
        for (int i = 0; i < 7; i++) {
            JLabel l = new JLabel("", SwingConstants.CENTER);
            l.setFont(new Font("SansSerif", Font.BOLD, 13));
            dowLabels.add(l);
            dowRow.add(l);
        }
        calendarGrid.setOpaque(false);

        JPanel gridBox = new JPanel(new BorderLayout(0, 6));
        gridBox.setOpaque(false);
        gridBox.add(dowRow, BorderLayout.NORTH);
        gridBox.add(calendarGrid, BorderLayout.CENTER);

        // ---- side panel
        sidePanel.setLayout(new BoxLayout(sidePanel, BoxLayout.Y_AXIS));
        sidePanel.setOpaque(true);
        sidePanel.setBorder(new EmptyBorder(16, 16, 16, 16));

        sideScrollRef = new JScrollPane(sidePanel);
        sideScrollRef.setPreferredSize(new Dimension(SIDE_WIDTH, 0));
        sideScrollRef.setMinimumSize(new Dimension(240, 0));
        sideScrollRef.getVerticalScrollBar().setUnitIncrement(16);
        sideScrollRef.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JPanel center = new JPanel(new BorderLayout(16, 0));
        center.setOpaque(false);
        center.add(gridBox, BorderLayout.CENTER);
        center.add(sideScrollRef, BorderLayout.LINE_END);
        add(center, BorderLayout.CENTER);
    }

    // ------------------------------------------------------------------ data

    private void loadUserOffset() {
        User user = SessionManager.getCurrentUser();
        if (user != null) {
            try {
                UserPreference p = prefDao.findById(user.id());
                if (p != null) hijriOffset = p.getHijriOffset();
            } catch (SQLException ignored) { }
        }
    }

    /** Relit la base et ne redessine que si la liste des jours fériés a changé. */
    private void reloadHolidays() {
        String before = signature();
        loadHolidays();
        if (!before.equals(signature())) rebuildCalendar();
    }

    private String signature() {
        StringBuilder s = new StringBuilder();
        for (Holiday h : holidays) {
            s.append(h.getId()).append('|').append(h.getType()).append('|')
             .append(h.getNameFr()).append('|').append(h.getNameAr()).append('|').append(h.getNameEn()).append('|')
             .append(h.getHijriMonth()).append('/').append(h.getHijriDay()).append('|')
             .append(h.getGregMonth()).append('/').append(h.getGregDay()).append(';');
        }
        return s.toString();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        holidayTimer.start();
    }

    @Override
    public void removeNotify() {
        holidayTimer.stop();
        super.removeNotify();
    }

    private void loadHolidays() {
        try {
            User user = SessionManager.getCurrentUser();
            holidays = new ma.tawkit.dao.UserNotificationDao()
                    .findHolidays(user == null ? null : user.cityId());
        } catch (SQLException e) {
            holidays = new ArrayList<>();
        }
    }

    private HijrahDate hijriOf(LocalDate d) {
        return HijriUtils.adjustDate(HijriUtils.toHijri(d), ma.tawkit.service.HijriSettings.offset());
    }

    private boolean matches(Holiday h, LocalDate g, HijrahDate hj) {
        if ("ISLAMIC".equalsIgnoreCase(h.getType())) {
            return h.getHijriMonth() != null && h.getHijriDay() != null
                    && h.getHijriMonth().intValue() == hj.get(ChronoField.MONTH_OF_YEAR)
                    && h.getHijriDay().intValue() == hj.get(ChronoField.DAY_OF_MONTH);
        }
        return h.getGregMonth() != null && h.getGregDay() != null
                && h.getGregMonth().intValue() == g.getMonthValue()
                && h.getGregDay().intValue() == g.getDayOfMonth();
    }

    private List<Item> itemsFor(LocalDate date, HijrahDate hijri) {
        List<Item> list = new ArrayList<>();
        for (Holiday h : holidays) {
            if (!matches(h, date, hijri)) continue;
            boolean islamic = "ISLAMIC".equalsIgnoreCase(h.getType());
            list.add(new Item(islamic ? "ISLAMIC" : "NATIONAL", holidayName(h),
                    islamic ? tr("Événement islamique", "Islamic event", "مناسبة إسلامية")
                            : tr("Jour férié", "Public holiday", "عطلة رسمية"),
                    islamic ? ISLAMIC_COLOR : NATIONAL_COLOR, null));
        }
        for (CalendarEvent e : store.on(date)) {
            list.add(new Item("EVENT", e.title(), eventDetail(e), eventColor(e), e));
        }
        return list;
    }

    private String eventDetail(CalendarEvent e) {
        String when = e.time() == null
                ? tr("Toute la journée", "All day", "طوال اليوم")
                : e.time().format(DateTimeFormatter.ofPattern("HH:mm"));
        if (CalendarEventStore.REPEAT_NONE.equals(e.repeat())) return when;
        return when + "  ·  " + repeatName(e.repeat());
    }

    private static Color eventColor(CalendarEvent e) {
        int i = e.color();
        return EVENT_COLORS[(i >= 0 && i < EVENT_COLORS.length) ? i : 0];
    }

    private String holidayName(Holiday h) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> (h.getNameAr() != null && !h.getNameAr().isBlank()) ? h.getNameAr() : h.getNameFr();
            case "en" -> (h.getNameEn() != null && !h.getNameEn().isBlank()) ? h.getNameEn() : h.getNameFr();
            default -> h.getNameFr();
        };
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

    private static String capitalize(String s) {
        return (s == null || s.isEmpty()) ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Label text that wraps inside the side panel. */
    private static String wrap(String s) {
        return "<html><div style='width:200px'>" + esc(s).replace("\n", "<br>") + "</div></html>";
    }

    private static Color blend(Color base, Color over, float amount) {
        return new Color(
                Math.round(base.getRed() + (over.getRed() - base.getRed()) * amount),
                Math.round(base.getGreen() + (over.getGreen() - base.getGreen()) * amount),
                Math.round(base.getBlue() + (over.getBlue() - base.getBlue()) * amount));
    }

    private String repeatName(String repeat) {
        return switch (repeat == null ? "NONE" : repeat) {
            case CalendarEventStore.REPEAT_MONTHLY -> tr("Chaque mois", "Every month", "كل شهر");
            case CalendarEventStore.REPEAT_YEARLY -> tr("Chaque année", "Every year", "كل سنة");
            default -> tr("Une seule fois", "Once", "مرة واحدة");
        };
    }

    private String colorName(int i) {
        return switch (i) {
            case 1 -> tr("Violet", "Purple", "بنفسجي");
            case 2 -> tr("Rouge", "Red", "أحمر");
            case 3 -> tr("Turquoise", "Teal", "فيروزي");
            case 4 -> tr("Rose", "Pink", "وردي");
            default -> tr("Bleu", "Blue", "أزرق");
        };
    }

    private void goToMonth(YearMonth ym) {
        today = DateUtils.today();
        currentYearMonth = ym;
        selectedDate = ym.equals(YearMonth.from(today)) ? today : ym.atDay(1);
        rebuildCalendar();
    }

    private void selectDate(LocalDate d) {
        selectedDate = d;
        rebuildCalendar();
    }

    // ------------------------------------------------------------------ one day cell

    private class DayCell extends JPanel {
        private final LocalDate date;
        private final int hijriDay;
        private final List<Item> items;

        DayCell(LocalDate date, int hijriDay, List<Item> items) {
            this.date = date;
            this.hijriDay = hijriDay;
            this.items = items;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            if (!items.isEmpty()) {
                StringBuilder tip = new StringBuilder("<html>");
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0) tip.append("<br>");
                    tip.append("&#8226; ").append(esc(items.get(i).name()));
                }
                setToolTipText(tip.append("</html>").toString());
            }

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return;
                    if (e.getClickCount() >= 2) {
                        selectedDate = date;
                        openEventDialog(null, date);
                    } else {
                        selectDate(date);
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            boolean isToday = date.equals(today);
            boolean selected = date.equals(selectedDate);

            Color surface = ThemeManager.getColor("surface");
            Color primary = ThemeManager.getColor("primary");
            Color text = ThemeManager.getColor("text");

            RoundRectangle2D shape = new RoundRectangle2D.Double(1, 1, w - 3, h - 3, 12, 12);
            g2.setColor(selected ? blend(surface, primary, 0.16f) : surface);
            g2.fill(shape);
            g2.setStroke(new BasicStroke(isToday || selected ? 2.2f : 1f));
            g2.setColor(isToday ? primary : selected ? blend(primary, surface, 0.35f) : ThemeManager.getColor("border"));
            g2.draw(shape);

            // Gregorian day
            g2.setFont(new Font("SansSerif", isToday ? Font.BOLD : Font.PLAIN, 16));
            FontMetrics fm = g2.getFontMetrics();
            String greg = String.valueOf(date.getDayOfMonth());
            int gy = Math.max(fm.getAscent() + 6, (int) (h * 0.36));
            g2.setColor(isToday ? primary : text);
            g2.drawString(greg, (w - fm.stringWidth(greg)) / 2, gy);

            // Hijri day
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            FontMetrics fh = g2.getFontMetrics();
            String hj = String.valueOf(hijriDay);
            g2.setColor(new Color(text.getRed(), text.getGreen(), text.getBlue(), 140));
            g2.drawString(hj, (w - fh.stringWidth(hj)) / 2, gy + fh.getAscent() + 3);

            // markers + first name when there is room
            if (!items.isEmpty()) {
                boolean room = h >= 84;
                int dotsY = room ? h - 24 : h - 11;
                int n = Math.min(3, items.size());
                int dotSize = 7;
                int startX = (w - (n * dotSize + (n - 1) * 4)) / 2;
                for (int i = 0; i < n; i++) {
                    g2.setColor(items.get(i).color());
                    g2.fillOval(startX + i * (dotSize + 4), dotsY, dotSize, dotSize);
                }
                if (room) {
                    g2.setFont(new Font("SansSerif", Font.BOLD, 10));
                    FontMetrics fn = g2.getFontMetrics();
                    String name = items.get(0).name();
                    int max = w - 12;
                    if (fn.stringWidth(name) > max) {
                        while (name.length() > 1 && fn.stringWidth(name + "…") > max) {
                            name = name.substring(0, name.length() - 1);
                        }
                        name = name + "…";
                    }
                    g2.setColor(items.get(0).color());
                    g2.drawString(name, (w - fn.stringWidth(name)) / 2, h - 9);
                }
            }
            g2.dispose();
        }
    }

    private static class Dot extends JComponent {
        private final Color color;

        Dot(Color color) {
            this.color = color;
            setPreferredSize(new Dimension(14, 14));
            setMinimumSize(new Dimension(14, 14));
            setMaximumSize(new Dimension(14, 14));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillOval(2, 3, 10, 10);
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ rebuild

    private void rebuildCalendar() {
        Locale locale = locale();
        today = DateUtils.today();
        monthItems.clear();
        calendarGrid.removeAll();

        // header: Gregorian month + Hijri month(s) of this month
        String gregMonth = currentYearMonth.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, locale);
        monthLabel.setText(capitalize(gregMonth) + " " + currentYearMonth.getYear());
        hijriRangeLabel.setText(hijriRange(locale));

        // day-of-week row
        DayOfWeek[] dows = DayOfWeek.values();   // Monday ... Sunday
        for (int i = 0; i < 7; i++) {
            JLabel l = dowLabels.get(i);
            l.setText(dows[i].getDisplayName(TextStyle.SHORT, locale));
            l.setForeground(dows[i] == DayOfWeek.FRIDAY ? ThemeManager.getColor("primary") : ThemeManager.getColor("text"));
        }

        int lead = currentYearMonth.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < lead; i++) calendarGrid.add(blank());

        for (int day = 1; day <= currentYearMonth.lengthOfMonth(); day++) {
            LocalDate date = currentYearMonth.atDay(day);
            HijrahDate hj = hijriOf(date);
            List<Item> items = itemsFor(date, hj);
            if (!items.isEmpty()) monthItems.put(date, items);
            calendarGrid.add(new DayCell(date, hj.get(ChronoField.DAY_OF_MONTH), items));
        }
        while (calendarGrid.getComponentCount() < 42) calendarGrid.add(blank());

        rebuildSide(locale);

        calendarGrid.revalidate();
        calendarGrid.repaint();
    }

    private JPanel blank() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        return p;
    }

    private String hijriRange(Locale locale) {
        try {
            HijrahDate a = hijriOf(currentYearMonth.atDay(1));
            HijrahDate b = hijriOf(currentYearMonth.atEndOfMonth());
            DateTimeFormatter mf = DateTimeFormatter.ofPattern("MMMM", locale);
            String ma = mf.format(a);
            String mb = mf.format(b);
            int ya = a.get(ChronoField.YEAR);
            int yb = b.get(ChronoField.YEAR);
            if (a.get(ChronoField.MONTH_OF_YEAR) == b.get(ChronoField.MONTH_OF_YEAR) && ya == yb) {
                return capitalize(ma) + " " + ya + " AH";
            }
            if (ya == yb) return capitalize(ma) + " – " + capitalize(mb) + " " + ya + " AH";
            return capitalize(ma) + " " + ya + " – " + capitalize(mb) + " " + yb + " AH";
        } catch (RuntimeException e) {
            return HijriUtils.format(hijriOf(currentYearMonth.atDay(15)), locale);
        }
    }

    // ------------------------------------------------------------------ side panel

    private void rebuildSide(Locale locale) {
        Color text = ThemeManager.getColor("text");
        Color primary = ThemeManager.getColor("primary");
        Color dim = new Color(text.getRed(), text.getGreen(), text.getBlue(), 150);

        sidePanel.setBackground(ThemeManager.getColor("surface"));
        sideScrollRef.getViewport().setBackground(ThemeManager.getColor("surface"));
        sideScrollRef.setBorder(BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1));
        sidePanel.removeAll();

        // 1) Ramadan countdown
        JLabel ramadan = new JLabel(wrap("☾  " + ramadanInfo()));
        ramadan.setFont(new Font("SansSerif", Font.BOLD, 13));
        ramadan.setForeground(primary);
        addLeft(ramadan);
        sidePanel.add(Box.createVerticalStrut(14));
        sidePanel.add(separator());
        sidePanel.add(Box.createVerticalStrut(12));

        // 2) selected day
        String dayTitle = capitalize(selectedDate.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale)));
        JLabel dayLabel = new JLabel(wrap(dayTitle));
        dayLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        dayLabel.setForeground(text);
        addLeft(dayLabel);

        JLabel hijriLabel = new JLabel(wrap(HijriUtils.format(hijriOf(selectedDate), locale)));
        hijriLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        hijriLabel.setForeground(primary);
        addLeft(hijriLabel);
        sidePanel.add(Box.createVerticalStrut(10));

        List<Item> dayItems = itemsFor(selectedDate, hijriOf(selectedDate));
        if (dayItems.isEmpty()) {
            JLabel none = new JLabel(wrap(tr("Aucun événement ce jour.", "Nothing on this day.", "لا توجد مناسبات في هذا اليوم.")));
            none.setFont(new Font("SansSerif", Font.PLAIN, 12));
            none.setForeground(dim);
            addLeft(none);
            sidePanel.add(Box.createVerticalStrut(8));
        } else {
            for (Item it : dayItems) addLeft(itemRow(it));
        }

        JButton add = new JButton("+  " + tr("Ajouter un événement", "Add an event", "إضافة حدث"));
        add.setFocusPainted(false);
        add.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemeManager.styleButton(add);
        add.addActionListener(e -> openEventDialog(null, selectedDate));
        addLeft(add);

        // 3) this month
        sidePanel.add(Box.createVerticalStrut(16));
        sidePanel.add(separator());
        sidePanel.add(Box.createVerticalStrut(12));

        JLabel monthTitle = new JLabel(tr("Ce mois-ci", "This month", "هذا الشهر"));
        monthTitle.setFont(new Font("SansSerif", Font.BOLD, 15));
        monthTitle.setForeground(text);
        addLeft(monthTitle);
        sidePanel.add(Box.createVerticalStrut(8));

        if (monthItems.isEmpty()) {
            JLabel none = new JLabel(wrap(tr("Aucun jour férié ni événement ce mois-ci.",
                    "No holiday or event this month.", "لا توجد عطل أو أحداث هذا الشهر.")));
            none.setFont(new Font("SansSerif", Font.PLAIN, 12));
            none.setForeground(dim);
            addLeft(none);
        } else {
            for (Map.Entry<LocalDate, List<Item>> en : monthItems.entrySet()) {
                for (Item it : en.getValue()) addLeft(monthRow(en.getKey(), it));
            }
        }

        sidePanel.revalidate();
        sidePanel.repaint();
    }

    private void addLeft(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidePanel.add(c);
    }

    private JComponent separator() {
        JSeparator s = new JSeparator();
        s.setForeground(ThemeManager.getColor("border"));
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        return s;
    }

    /** Row for the selected day (with Edit / Delete for personal events). */
    private JPanel itemRow(Item it) {
        Color text = ThemeManager.getColor("text");
        Color dim = new Color(text.getRed(), text.getGreen(), text.getBlue(), 150);

        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(2, 0, 10, 0));

        JPanel dotHolder = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 2));
        dotHolder.setOpaque(false);
        dotHolder.add(new Dot(it.color()));

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);

        JLabel name = new JLabel(wrap(it.name()));
        name.setFont(new Font("SansSerif", Font.BOLD, 13));
        name.setForeground(text);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(name);

        JLabel detail = new JLabel(wrap(it.detail()));
        detail.setFont(new Font("SansSerif", Font.PLAIN, 11));
        detail.setForeground(it.color());
        detail.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(detail);

        if (it.event() != null) {
            String note = it.event().note();
            if (note != null && !note.isBlank()) {
                JLabel noteLabel = new JLabel(wrap(note));
                noteLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
                noteLabel.setForeground(dim);
                noteLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
                texts.add(Box.createVerticalStrut(2));
                texts.add(noteLabel);
            }

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
            actions.setOpaque(false);
            actions.setAlignmentX(Component.LEFT_ALIGNMENT);
            JButton edit = linkButton(tr("Modifier", "Edit", "تعديل"));
            JButton del = linkButton(tr("Supprimer", "Delete", "حذف"));
            edit.addActionListener(e -> openEventDialog(it.event(), it.event().date()));
            del.addActionListener(e -> deleteEvent(it.event()));
            actions.add(edit);
            actions.add(del);
            texts.add(Box.createVerticalStrut(2));
            texts.add(actions);
        }

        row.add(dotHolder, BorderLayout.LINE_START);
        row.add(texts, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JButton linkButton(String label) {
        JButton b = new JButton(label);
        b.setFont(new Font("SansSerif", Font.BOLD, 11));
        b.setForeground(ThemeManager.getColor("primary"));
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setMargin(new Insets(0, 0, 0, 0));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Row of the "this month" list: day number + name, click to select the day. */
    private JPanel monthRow(LocalDate date, Item it) {
        Color text = ThemeManager.getColor("text");

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(3, 0, 5, 0));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel day = new JLabel(String.valueOf(date.getDayOfMonth()), SwingConstants.CENTER);
        day.setFont(new Font("SansSerif", Font.BOLD, 13));
        day.setForeground(it.color());
        day.setPreferredSize(new Dimension(26, 18));

        JLabel name = new JLabel(wrap(it.name()));
        name.setFont(new Font("SansSerif", date.equals(selectedDate) ? Font.BOLD : Font.PLAIN, 12));
        name.setForeground(text);

        row.add(day, BorderLayout.LINE_START);
        row.add(name, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                selectDate(date);
            }
        });
        return row;
    }

    // ------------------------------------------------------------------ Ramadan countdown

    private String ramadanInfo() {
        LocalDate t = DateUtils.today();
        if (!t.equals(ramadanComputedFor)) {
            ramadanComputedFor = t;
            ramadanText = computeRamadan(t);
        }
        return ramadanText;
    }

    private String computeRamadan(LocalDate from) {
        HijrahDate now = hijriOf(from);
        if (now.get(ChronoField.MONTH_OF_YEAR) == 9) {
            int d = now.get(ChronoField.DAY_OF_MONTH);
            return tr("Ramadan en cours : jour " + d, "Ramadan in progress: day " + d, "رمضان: اليوم " + d);
        }
        for (int i = 1; i <= 400; i++) {
            HijrahDate h = hijriOf(from.plusDays(i));
            if (h.get(ChronoField.MONTH_OF_YEAR) == 9 && h.get(ChronoField.DAY_OF_MONTH) == 1) {
                return tr("Ramadan dans " + i + " jour" + (i > 1 ? "s" : ""),
                        "Ramadan in " + i + " day" + (i > 1 ? "s" : ""),
                        "رمضان بعد " + i + " يومًا");
            }
        }
        return "";
    }

    // ------------------------------------------------------------------ personal events

    private static Date toDate(LocalDate d, LocalTime t) {
        return Date.from(d.atTime(t).atZone(ZoneId.systemDefault()).toInstant());
    }

    private static LocalDate toLocalDate(Date d) {
        return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static LocalTime toLocalTime(Date d) {
        return d.toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
    }

    /** Add (existing == null) or edit a personal event. */
    private void openEventDialog(CalendarEvent existing, LocalDate defaultDate) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner,
                existing == null ? tr("Nouvel événement", "New event", "حدث جديد")
                        : tr("Modifier l'événement", "Edit event", "تعديل الحدث"),
                Dialog.ModalityType.APPLICATION_MODAL);

        Color text = ThemeManager.getColor("text");

        JTextField titleField = new JTextField(existing == null ? "" : existing.title(), 24);

        LocalDate startDate = existing == null ? defaultDate : existing.date();
        JSpinner dateSpinner = new JSpinner(new SpinnerDateModel(toDate(startDate, LocalTime.NOON), null, null, java.util.Calendar.DAY_OF_MONTH));
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "dd/MM/yyyy"));

        boolean hasTime = existing != null && existing.time() != null;
        JCheckBox timeCheck = new JCheckBox(tr("Heure :", "Time:", "الوقت:"), hasTime);
        LocalTime startTime = hasTime ? existing.time() : LocalTime.of(9, 0);
        JSpinner timeSpinner = new JSpinner(new SpinnerDateModel(toDate(LocalDate.of(2000, 1, 1), startTime), null, null, java.util.Calendar.MINUTE));
        timeSpinner.setEditor(new JSpinner.DateEditor(timeSpinner, "HH:mm"));
        timeSpinner.setEnabled(hasTime);
        timeCheck.addActionListener(e -> timeSpinner.setEnabled(timeCheck.isSelected()));

        JComboBox<String> repeatCombo = new JComboBox<>(new String[]{
                CalendarEventStore.REPEAT_NONE, CalendarEventStore.REPEAT_MONTHLY, CalendarEventStore.REPEAT_YEARLY});
        repeatCombo.setSelectedItem(existing == null ? CalendarEventStore.REPEAT_NONE : existing.repeat());
        repeatCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                return super.getListCellRendererComponent(list, repeatName(String.valueOf(value)), index, sel, focus);
            }
        });

        JComboBox<Integer> colorCombo = new JComboBox<>(new Integer[]{0, 1, 2, 3, 4});
        colorCombo.setSelectedItem(existing == null ? 0 : Math.max(0, Math.min(4, existing.color())));
        colorCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                int i = value instanceof Integer n ? n : 0;
                JLabel l = (JLabel) super.getListCellRendererComponent(list, "●  " + colorName(i), index, sel, focus);
                if (!sel) l.setForeground(EVENT_COLORS[i]);
                return l;
            }
        });

        JTextArea noteArea = new JTextArea(existing == null ? "" : existing.note(), 4, 24);
        noteArea.setLineWrap(true);
        noteArea.setWrapStyleWord(true);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(16, 18, 8, 18));
        form.setBackground(ThemeManager.getColor("surface"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 4, 5, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        String[] labels = {tr("Titre :", "Title:", "العنوان:"), tr("Date :", "Date:", "التاريخ:"), null,
                tr("Répétition :", "Repeat:", "التكرار:"), tr("Couleur :", "Colour:", "اللون:"), tr("Note :", "Note:", "ملاحظة:")};
        JComponent[] fields = {titleField, dateSpinner, timeSpinner, repeatCombo, colorCombo, new JScrollPane(noteArea)};
        for (int i = 0; i < fields.length; i++) {
            c.gridy = i;
            c.gridx = 0;
            c.weightx = 0;
            if (labels[i] == null) {
                form.add(timeCheck, c);
                timeCheck.setForeground(text);
                timeCheck.setOpaque(false);
            } else {
                JLabel l = new JLabel(labels[i]);
                l.setForeground(text);
                l.setFont(new Font("SansSerif", Font.BOLD, 13));
                form.add(l, c);
            }
            c.gridx = 1;
            c.weightx = 1;
            form.add(fields[i], c);
        }

        JButton saveBtn = new JButton(tr("Enregistrer", "Save", "حفظ"));
        JButton cancelBtn = new JButton(tr("Annuler", "Cancel", "إلغاء"));
        JButton deleteBtn = new JButton(tr("Supprimer", "Delete", "حذف"));
        for (JButton b : new JButton[]{saveBtn, cancelBtn, deleteBtn}) {
            b.setFocusPainted(false);
            ThemeManager.styleButton(b);
        }

        saveBtn.addActionListener(e -> {
            String title = titleField.getText().trim();
            if (title.isEmpty()) {
                JOptionPane.showMessageDialog(dlg,
                        tr("Le titre est obligatoire.", "The title is required.", "العنوان مطلوب."));
                titleField.requestFocusInWindow();
                return;
            }
            LocalDate date = toLocalDate((Date) dateSpinner.getValue());
            LocalTime time = timeCheck.isSelected() ? toLocalTime((Date) timeSpinner.getValue()) : null;
            CalendarEvent ev = new CalendarEvent(
                    existing == null ? CalendarEventStore.newId() : existing.id(),
                    title, date, time,
                    (String) repeatCombo.getSelectedItem(),
                    (Integer) colorCombo.getSelectedItem(),
                    noteArea.getText().trim());
            store.save(ev);
            currentYearMonth = YearMonth.from(date);
            selectedDate = date;
            dlg.dispose();
            rebuildCalendar();
        });
        cancelBtn.addActionListener(e -> dlg.dispose());
        deleteBtn.addActionListener(e -> {
            dlg.dispose();
            deleteEvent(existing);
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 8));
        buttons.setBackground(ThemeManager.getColor("surface"));
        if (existing != null) buttons.add(deleteBtn);
        buttons.add(cancelBtn);
        buttons.add(saveBtn);

        dlg.getContentPane().setBackground(ThemeManager.getColor("surface"));
        dlg.getContentPane().add(form, BorderLayout.CENTER);
        dlg.getContentPane().add(buttons, BorderLayout.SOUTH);
        dlg.getRootPane().setDefaultButton(saveBtn);
        dlg.applyComponentOrientation(getComponentOrientation());
        dlg.pack();
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private void deleteEvent(CalendarEvent ev) {
        if (ev == null) return;
        int r = JOptionPane.showConfirmDialog(this,
                tr("Supprimer « " + ev.title() + " » ?", "Delete \"" + ev.title() + "\"?", "حذف \"" + ev.title() + "\"؟"),
                tr("Supprimer l'événement", "Delete event", "حذف الحدث"),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r == JOptionPane.YES_OPTION) {
            store.delete(ev.id());
            rebuildCalendar();
        }
    }

    // ------------------------------------------------------------------ texts / theme

    public void refreshTexts() {
        todayButton.setText(tr("Aujourd'hui", "Today", "اليوم"));
        addButton.setText("+  " + tr("Événement", "Event", "حدث"));
        for (JButton b : new JButton[]{todayButton, addButton}) ThemeManager.styleButton(b);
        applyColors();
        ramadanComputedFor = null;
        rebuildCalendar();
    }

    private void applyColors() {
        monthLabel.setForeground(ThemeManager.getColor("text"));
        hijriRangeLabel.setForeground(ThemeManager.getColor("primary"));
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        applyColors();
        for (JButton b : new JButton[]{todayButton, addButton}) ThemeManager.styleButton(b);
        rebuildCalendar();
    }
}
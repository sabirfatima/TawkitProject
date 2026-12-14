package ma.tawkit.ui.user;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.UserNotificationDao;
import ma.tawkit.dao.UserNotificationDao.Notice;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Holiday;
import ma.tawkit.service.HijriSettings;
import ma.tawkit.service.NotificationService;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.prefs.Preferences;

/**
 * Cloche de notifications de l'utilisateur connecté :
 * notifications envoyées par le Super Admin + jours fériés d'aujourd'hui et des 3 prochains jours.
 * La base est relue toutes les 30 secondes ; un message apparaît en bas de l'écran pour les nouveautés.
 */
public class NotificationBell extends JButton {

    private static final int REFRESH_MS = 30_000;
    private static final int HOLIDAY_DAYS_AHEAD = 3;

    private static final Color GOLD = new Color(240, 205, 130);
    private static final Color DARK = new Color(13, 40, 28);
    private static final Color CARD = new Color(24, 58, 42);
    private static final Color CARD_UNREAD = new Color(40, 82, 58);
    private static final Color TEXT = new Color(245, 240, 225);
    private static final Color MUTED = new Color(175, 195, 180);
    private static final Color RED = new Color(214, 69, 65);

    /** Un jour férié proche : dans combien de jours (0 = aujourd'hui). */
    private record Upcoming(Holiday holiday, LocalDate date, int inDays) {}

    private record Data(List<Notice> notices, List<Upcoming> holidays) {}

    private final UserNotificationDao dao = new UserNotificationDao();
    private final Preferences prefs = Preferences.userNodeForPackage(NotificationBell.class);
    private final Timer timer = new Timer(REFRESH_MS, e -> reload());

    private Data data = new Data(List.of(), List.of());
    private boolean loading = false;

    public NotificationBell() {
        setPreferredSize(new Dimension(40, 34));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Notifications");
        addActionListener(e -> showList());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        timer.start();
        SwingUtilities.invokeLater(this::reload);
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    // ------------------------------------------------------------------ chargement

    private void reload() {
        User user = SessionManager.getCurrentUser();
        if (user == null || loading) return;
        loading = true;

        new SwingWorker<Data, Void>() {
            @Override
            protected Data doInBackground() throws Exception {
                // Envoie les notifications programmées dont l'heure est arrivée
                try {
                    new NotificationService().processDueScheduledNotifications();
                } catch (Exception e) {
                    System.err.println("Notifications programmées : " + e.getMessage());
                }
                List<Notice> notices = List.of();
                try {
                    notices = dao.findForUser(user.id());
                } catch (SQLException e) {
                    System.err.println("Notifications : " + e.getMessage());
                }
                List<Upcoming> holidays = List.of();
                try {
                    holidays = upcoming(dao.findHolidays(user.cityId()));
                } catch (SQLException e) {
                    System.err.println("Jours fériés : " + e.getMessage());
                }
                return new Data(notices, holidays);
            }

            @Override
            protected void done() {
                loading = false;
                try {
                    data = get();
                    repaint();
                    announceNews(user);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    System.err.println("Notifications : " + e.getCause().getMessage());
                }
            }
        }.execute();
    }

    private static List<Upcoming> upcoming(List<Holiday> all) {
        List<Upcoming> result = new ArrayList<>();
        int offset = HijriSettings.offset();
        for (int i = 0; i <= HOLIDAY_DAYS_AHEAD; i++) {
            LocalDate date = LocalDate.now().plusDays(i);
            HijrahDate hijri = HijriUtils.adjustDate(HijriUtils.toHijri(date), offset);
            for (Holiday h : all) {
                boolean match = "ISLAMIC".equalsIgnoreCase(h.getType())
                        ? same(h.getHijriMonth(), hijri.get(ChronoField.MONTH_OF_YEAR))
                          && same(h.getHijriDay(), hijri.get(ChronoField.DAY_OF_MONTH))
                        : same(h.getGregMonth(), date.getMonthValue())
                          && same(h.getGregDay(), date.getDayOfMonth());
                if (match) result.add(new Upcoming(h, date, i));
            }
        }
        return result;
    }

    private static boolean same(Integer value, int expected) {
        return value != null && value == expected;
    }

    // ------------------------------------------------------------------ pastille

    private boolean holidaysSeen(User user) {
        return LocalDate.now().toString().equals(prefs.get("seen." + user.id(), ""));
    }

    private int badgeCount() {
        User user = SessionManager.getCurrentUser();
        if (user == null) return 0;
        int unread = (int) data.notices().stream().filter(n -> !n.read()).count();
        return unread + (holidaysSeen(user) ? 0 : data.holidays().size());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        g2.setColor(new Color(26, 68, 148, 220));
        g2.fillRoundRect(2, 1, getWidth() - 4, getHeight() - 2, 10, 10);
        g2.setColor(GOLD);
        g2.fillArc(cx - 7, cy - 9, 14, 16, 0, 180);
        g2.fillRect(cx - 7, cy - 2, 14, 6);
        g2.fillRoundRect(cx - 10, cy + 3, 20, 3, 3, 3);
        g2.fillOval(cx - 3, cy + 6, 6, 5);

        int count = badgeCount();
        if (count > 0) {
            String text = count > 9 ? "9+" : String.valueOf(count);
            g2.setColor(RED);
            g2.fillOval(getWidth() - 18, 0, 17, 17);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font(Font.DIALOG, Font.BOLD, 10));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, getWidth() - 9 - fm.stringWidth(text) / 2, 12);
        }
        g2.dispose();
    }

    // ------------------------------------------------------------------ message à l'écran

    private void announceNews(User user) {
        if (!isShowing()) return;

        List<Notice> fresh = data.notices().stream()
                .filter(n -> !n.toastShown() && !n.read()).toList();
        String today = LocalDate.now().toString();
        boolean newHoliday = !data.holidays().isEmpty()
                && !today.equals(prefs.get("toast." + user.id(), ""));

        List<String> lines = new ArrayList<>();
        if (newHoliday) {
            Upcoming first = data.holidays().get(0);
            lines.add(when(first.inDays()) + " : " + name(first.holiday()));
        }
        if (fresh.size() == 1) {
            lines.add(fresh.get(0).title() + "\n" + shorten(fresh.get(0).message()));
        } else if (fresh.size() > 1) {
            lines.add(tr(fresh.size() + " nouvelles notifications",
                    fresh.size() + " new notifications",
                    "إشعارات جديدة: " + fresh.size()));
        }
        if (lines.isEmpty()) return;

        showToast(String.join("\n\n", lines));
        if (newHoliday) prefs.put("toast." + user.id(), today);

        List<Integer> ids = fresh.stream().map(Notice::id).toList();
        inBackground(() -> dao.markToastShown(user.id(), ids));
    }

    private void showToast(String message) {
        JRootPane root = SwingUtilities.getRootPane(this);
        if (root == null) return;
        JLayeredPane layers = root.getLayeredPane();

        JTextArea area = text(message, 13, Font.BOLD, TEXT);
        area.setOpaque(true);
        area.setBackground(DARK);
        area.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GOLD, 2), new EmptyBorder(12, 14, 12, 14)));
        area.setSize(320, Short.MAX_VALUE);
        int height = area.getPreferredSize().height;
        int x = I18n.isRightToLeft() ? 20 : layers.getWidth() - 340;
        area.setBounds(x, layers.getHeight() - height - 90, 320, height);
        area.applyComponentOrientation(orientation());
        area.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Runnable close = () -> {
            layers.remove(area);
            layers.repaint();
        };
        area.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { close.run(); }
        });

        layers.add(area, JLayeredPane.POPUP_LAYER);
        layers.repaint();

        Timer hide = new Timer(8000, e -> close.run());
        hide.setRepeats(false);
        hide.start();
    }

    // ------------------------------------------------------------------ liste

    private void showList() {
        User user = SessionManager.getCurrentUser();
        if (user == null) return;

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBackground(DARK);
        list.setBorder(new EmptyBorder(8, 8, 8, 8));

        for (Upcoming u : data.holidays()) {
            boolean islamic = "ISLAMIC".equalsIgnoreCase(u.holiday().getType());
            String kind = islamic
                    ? tr("Événement islamique", "Islamic event", "مناسبة إسلامية")
                    : tr("Jour férié", "Public holiday", "عطلة رسمية");
            list.add(card(when(u.inDays()) + " : " + name(u.holiday()),
                    kind + " · " + u.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    !holidaysSeen(user), null));
        }
        for (Notice n : data.notices()) {
            String date = n.date() == null ? ""
                    : "\n" + n.date().toLocalDateTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            list.add(card(n.title(), n.message() + date, !n.read(), n.url()));
        }
        if (list.getComponentCount() == 0) {
            list.add(card(tr("Aucune notification", "No notification", "لا توجد إشعارات"), "", false, null));
        }

        list.applyComponentOrientation(orientation());

        JScrollPane scroll = new JScrollPane(list,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(GOLD));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(360, Math.min(420, list.getPreferredSize().height + 4)));

        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createEmptyBorder());
        popup.add(scroll);
        popup.show(this, I18n.isRightToLeft() ? 0 : getWidth() - 360, getHeight() + 4);

        // La liste est ouverte : tout est considéré comme lu (compté chez le Super Admin)
        prefs.put("seen." + user.id(), LocalDate.now().toString());
        List<Integer> unread = data.notices().stream().filter(n -> !n.read()).map(Notice::id).toList();
        data = new Data(data.notices().stream()
                .map(n -> new Notice(n.id(), n.title(), n.message(), n.url(), true, true, n.date()))
                .toList(), data.holidays());
        repaint();
        inBackground(() -> dao.markRead(user.id(), unread));
    }

    private JComponent card(String title, String body, boolean unread, String url) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(unread ? CARD_UNREAD : CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 6, 0, DARK), new EmptyBorder(8, 10, 8, 10)));

        JTextArea head = text(title, 13, Font.BOLD, GOLD);
        head.setSize(310, Short.MAX_VALUE);
        card.add(head, BorderLayout.NORTH);
        if (!body.isBlank()) {
            JTextArea content = text(body, 12, Font.PLAIN, TEXT);
            content.setSize(310, Short.MAX_VALUE);
            card.add(content, BorderLayout.CENTER);
        }
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            JButton open = new JButton(tr("Ouvrir le lien", "Open link", "فتح الرابط"));
            open.setForeground(MUTED);
            open.setContentAreaFilled(false);
            open.setBorderPainted(false);
            open.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            open.addActionListener(e -> {
                try {
                    Desktop.getDesktop().browse(URI.create(url));
                } catch (Exception ex) {
                    System.err.println("Impossible d'ouvrir " + url + " : " + ex.getMessage());
                }
            });
            card.add(open, BorderLayout.SOUTH);
        }
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
        return card;
    }

    // ------------------------------------------------------------------ utilitaires

    private static JTextArea text(String value, int size, int style, Color color) {
        JTextArea area = new JTextArea(value);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(Font.DIALOG, style, size));
        area.setForeground(color);
        return area;
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 120 ? s.substring(0, 120) + "…" : s;
    }

    private static String when(int inDays) {
        return switch (inDays) {
            case 0 -> tr("Aujourd'hui", "Today", "اليوم");
            case 1 -> tr("Demain", "Tomorrow", "غدا");
            default -> tr("Dans " + inDays + " jours", "In " + inDays + " days", "بعد " + inDays + " أيام");
        };
    }

    private static String name(Holiday h) {
        String chosen = switch (I18n.getCurrentLanguage()) {
            case "ar" -> h.getNameAr();
            case "en" -> h.getNameEn();
            default -> h.getNameFr();
        };
        return chosen == null || chosen.isBlank() ? h.getNameFr() : chosen;
    }

    private static String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private static ComponentOrientation orientation() {
        return I18n.isRightToLeft()
                ? ComponentOrientation.RIGHT_TO_LEFT
                : ComponentOrientation.LEFT_TO_RIGHT;
    }

    private interface Task {
        void run() throws SQLException;
    }

    private static void inBackground(Task task) {
        new Thread(() -> {
            try {
                task.run();
            } catch (SQLException e) {
                System.err.println("Notifications : " + e.getMessage());
            }
        }, "notifications-update").start();
    }
}

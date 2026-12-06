package ma.tawkit.ui.user.calendar;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Personal calendar events of the user, kept in a small text file on this computer
 * (~/.tawkit/events_<user>.tsv). No database change, works even without a user in the database.
 * Later it can be replaced by a database table: only this class would change.
 */
public final class CalendarEventStore {

    public static final String REPEAT_NONE = "NONE";
    public static final String REPEAT_MONTHLY = "MONTHLY";
    public static final String REPEAT_YEARLY = "YEARLY";

    /** time == null means "all day". color is an index in the palette of CalendarPanel. */
    public record CalendarEvent(String id, String title, LocalDate date, LocalTime time,
                                String repeat, int color, String note) {

        public boolean occursOn(LocalDate d) {
            if (d.isBefore(date)) return false;
            int wanted = Math.min(date.getDayOfMonth(), d.lengthOfMonth());
            return switch (repeat == null ? REPEAT_NONE : repeat) {
                case REPEAT_YEARLY -> d.getMonthValue() == date.getMonthValue() && d.getDayOfMonth() == wanted;
                case REPEAT_MONTHLY -> d.getDayOfMonth() == wanted;
                default -> d.equals(date);
            };
        }
    }

    private final Path file;
    private final List<CalendarEvent> events = new ArrayList<>();

    public CalendarEventStore(String userKey) {
        String safe = (userKey == null || userKey.isBlank()) ? "guest" : userKey.replaceAll("[^A-Za-z0-9_-]", "_");
        this.file = Paths.get(System.getProperty("user.home"), ".tawkit", "events_" + safe + ".tsv");
        load();
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    // ------------------------------------------------------------------ queries

    /** Events happening on this day, all-day first then by time. */
    public synchronized List<CalendarEvent> on(LocalDate d) {
        List<CalendarEvent> out = new ArrayList<>();
        for (CalendarEvent e : events) {
            if (e.occursOn(d)) out.add(e);
        }
        out.sort(Comparator.comparing((CalendarEvent e) -> e.time() == null ? LocalTime.MIN : e.time())
                .thenComparing(e -> e.title().toLowerCase()));
        return out;
    }

    // ------------------------------------------------------------------ changes

    /** Adds the event, or replaces the one with the same id. */
    public synchronized void save(CalendarEvent event) {
        events.removeIf(e -> e.id().equals(event.id()));
        events.add(event);
        persist();
    }

    public synchronized void delete(String id) {
        events.removeIf(e -> e.id().equals(id));
        persist();
    }

    // ------------------------------------------------------------------ file

    private void load() {
        events.clear();
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                List<String> f = split(line);
                if (f.size() < 7) continue;
                try {
                    events.add(new CalendarEvent(
                            f.get(0),
                            f.get(5),
                            LocalDate.parse(f.get(1)),
                            f.get(2).isEmpty() ? null : LocalTime.parse(f.get(2)),
                            f.get(3).isEmpty() ? REPEAT_NONE : f.get(3),
                            Integer.parseInt(f.get(4)),
                            f.get(6)));
                } catch (RuntimeException bad) {
                    System.err.println("CalendarEventStore: ligne ignorée : " + bad.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("CalendarEventStore: lecture impossible : " + e.getMessage());
        }
    }

    private void persist() {
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>();
            for (CalendarEvent e : events) {
                lines.add(String.join("\t",
                        esc(e.id()),
                        e.date().toString(),
                        e.time() == null ? "" : e.time().toString(),
                        e.repeat() == null ? REPEAT_NONE : e.repeat(),
                        String.valueOf(e.color()),
                        esc(e.title()),
                        esc(e.note() == null ? "" : e.note())));
            }
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, lines, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("CalendarEventStore: sauvegarde impossible : " + e.getMessage());
        }
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '\\' -> b.append("\\\\");
                case '\t' -> b.append("\\t");
                case '\n' -> b.append("\\n");
                case '\r' -> { }
                default -> b.append(c);
            }
        }
        return b.toString();
    }

    /** Splits a line on tabs and undoes the escaping. */
    private static List<String> split(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char n = line.charAt(++i);
                cur.append(n == 't' ? '\t' : n == 'n' ? '\n' : n);
            } else if (c == '\t') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }
}
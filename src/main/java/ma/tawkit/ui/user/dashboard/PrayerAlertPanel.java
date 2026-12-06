package ma.tawkit.ui.user.dashboard;

import ma.tawkit.i18n.I18n;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Alerte "prière imminente" : anneau qui se vide + MM:SS.
 * Elle ne décide pas quand s'afficher : DashboardPanel l'active.
 */
public class PrayerAlertPanel extends JPanel {

    private static final int ALERT_SECONDS = 300;

    private static final Color GOLD = new Color(255, 225, 145);
    private static final Color AMBER = new Color(255, 170, 60);
    private static final Color SOFT_WHITE = new Color(235, 240, 230);
    private static final Color MUTED = new Color(190, 205, 195);

    private static final String ARABIC_FONT_FAMILY = findArabicFontFamily();

    private String prayerKey = "fajr";
    private String prayerFallbackName = "Fajr";
    private LocalDateTime target;
    private ZoneId zone = ZoneId.systemDefault();
    private boolean use24h = true;
    private Runnable onDismiss;

    private final Rectangle closeBounds = new Rectangle();

    // Rafraîchit ~20 fois par seconde pour que l'anneau soit fluide.
    private final Timer animTimer = new Timer(50, e -> {
        if (isShowing()) repaint();
    });

    public PrayerAlertPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(950, 120));
        setMinimumSize(new Dimension(350, 105));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (closeBounds.contains(e.getPoint()) && onDismiss != null) {
                    onDismiss.run();
                }
            }
        });

        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(closeBounds.contains(e.getPoint())
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
            }
        });
    }

    /** Définit la prière visée (appelé par DashboardPanel). */
    public void setPrayer(String key, String fallbackName,
                          LocalDateTime target, ZoneId zone, boolean use24h) {
        this.prayerKey = key;
        this.prayerFallbackName = fallbackName;
        this.target = target;
        this.zone = zone != null ? zone : ZoneId.systemDefault();
        this.use24h = use24h;
        repaint();
    }

    /** Action du bouton × (masquer l'alerte). */
    public void setOnDismiss(Runnable onDismiss) {
        this.onDismiss = onDismiss;
    }

    public void refreshTexts() {
        repaint();
    }

    public void refreshTheme() {
        repaint();
    }

    // ------------------------------------------------------------------
    // Dessin
    // ------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (target == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        long remMs = Duration.between(LocalDateTime.now(zone), target).toMillis();
        boolean isNow = remMs <= 0;
        long remSec = isNow ? 0 : (remMs + 999) / 1000;
        boolean lastMinute = !isNow && remSec <= 60;

        double pulse = (Math.sin(System.currentTimeMillis() / 450.0) + 1) / 2;
        Color accent = lastMinute ? AMBER : GOLD;

        // --- Carte en verre (même style que le header) ---
        RoundRectangle2D card =
                new RoundRectangle2D.Double(5, 3, w - 10, h - 6, 22, 22);
        g2.setColor(new Color(20, 45, 60, 95));
        g2.fill(card);

        g2.setStroke(new BasicStroke(1.4f));
        if (lastMinute) {
            g2.setColor(withAlpha(accent, (int) (70 + 150 * pulse)));
        } else if (isNow) {
            g2.setColor(withAlpha(GOLD, 210));
        } else {
            g2.setColor(new Color(255, 255, 255, 38));
        }
        g2.draw(card);

        // --- Anneau central ---
        int cx = w / 2;
        int cy = h / 2;
        int d = Math.max(40, Math.min(h - 26, 100));
        double rx = cx - d / 2.0;
        double ry = cy - d / 2.0;

        double fraction = isNow
                ? 1.0
                : Math.min(1.0, remMs / (ALERT_SECONDS * 1000.0));

        // Piste
        g2.setStroke(new BasicStroke(7f));
        g2.setColor(new Color(255, 255, 255, 45));
        g2.draw(new Ellipse2D.Double(rx, ry, d, d));

        // Lueur pulsante pendant la dernière minute
        if (lastMinute) {
            g2.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g2.setColor(withAlpha(accent, (int) (20 + 55 * pulse)));
            g2.draw(new Arc2D.Double(rx, ry, d, d, 90, -360 * fraction,
                    Arc2D.OPEN));
        }

        // Arc de progression (part de 12h, se vide dans le sens horaire)
        g2.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g2.setColor(accent);
        g2.draw(new Arc2D.Double(rx, ry, d, d, 90, -360 * fraction,
                Arc2D.OPEN));

        // --- Chiffres MM:SS ---
        String digits = String.format("%02d:%02d", remSec / 60, remSec % 60);
        Font digitFont = new Font("Monospaced", Font.BOLD,
                Math.max(16, (int) (d * 0.26)));
        g2.setFont(digitFont);
        g2.setColor(accent);
        FontMetrics dfm = g2.getFontMetrics();
        g2.drawString(digits,
                cx - dfm.stringWidth(digits) / 2,
                cy + (dfm.getAscent() - dfm.getDescent()) / 2);

        // --- Zone gauche : nom arabe + nom + heure ---
        drawLeft(g2, h, cy);

        // --- Zone droite : textes (seulement si assez large) ---
        if (w >= 700) {
            drawRight(g2, w, cy, isNow);
        }

        // --- Bouton × ---
        closeBounds.setBounds(w - 36, 8, 26, 26);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(235, 240, 230, 170));
        int bx = closeBounds.x + 8;
        int by = closeBounds.y + 8;
        g2.drawLine(bx, by, bx + 10, by + 10);
        g2.drawLine(bx + 10, by, bx, by + 10);

        g2.dispose();
    }

    private void drawLeft(Graphics2D g2, int h, int cy) {
        int x = 32;

        Font arFont = new Font(ARABIC_FONT_FAMILY, Font.BOLD,
                Math.min(36, Math.max(24, h / 3)));
        Font subFont = new Font("SansSerif", Font.BOLD, 15);

        FontMetrics arFm = g2.getFontMetrics(arFont);
        FontMetrics subFm = g2.getFontMetrics(subFont);

        int total = arFm.getHeight() + subFm.getHeight();
        int top = cy - total / 2;

        g2.setFont(arFont);
        g2.setColor(Color.WHITE);
        g2.drawString(arabicName(), x, top + arFm.getAscent());

        String time = target.format(DateTimeFormatter.ofPattern(
                use24h ? "HH:mm" : "hh:mm a"));

        g2.setFont(subFont);
        g2.setColor(GOLD);
        g2.drawString(localName() + " \u00b7 " + time,
                x, top + arFm.getHeight() + subFm.getAscent());
    }

    private void drawRight(Graphics2D g2, int w, int cy, boolean isNow) {
        int rightX = w - 40;

        if (isNow) {
            Font f = new Font("SansSerif", Font.BOLD, 17);
            g2.setFont(f);
            g2.setColor(GOLD);
            String t = tr("C'est l'heure de la pri\u00e8re",
                    "It's time to pray",
                    "\u062D\u0627\u0646 \u0648\u0642\u062A \u0627\u0644\u0635\u0644\u0627\u0629");
            g2.drawString(t, rightX - g2.getFontMetrics().stringWidth(t),
                    cy + 6);
            return;
        }

        Font small = new Font("SansSerif", Font.PLAIN, 13);
        Font big = new Font("SansSerif", Font.BOLD, 16);
        FontMetrics sfm = g2.getFontMetrics(small);
        FontMetrics bfm = g2.getFontMetrics(big);

        int total = sfm.getHeight() + bfm.getHeight();
        int top = cy - total / 2;

        String line1 = tr("Il reste", "Time left",
                "\u0627\u0644\u0648\u0642\u062A \u0627\u0644\u0645\u062A\u0628\u0642\u064A");
        String line2 = tr("Pr\u00e9parez-vous pour la pri\u00e8re",
                "Get ready for prayer",
                "\u0627\u0633\u062A\u0639\u062F \u0644\u0644\u0635\u0644\u0627\u0629");

        g2.setFont(small);
        g2.setColor(MUTED);
        g2.drawString(line1, rightX - sfm.stringWidth(line1),
                top + sfm.getAscent());

        g2.setFont(big);
        g2.setColor(SOFT_WHITE);
        g2.drawString(line2, rightX - bfm.stringWidth(line2),
                top + sfm.getHeight() + bfm.getAscent());
    }

    // ------------------------------------------------------------------
    // Textes
    // ------------------------------------------------------------------

    private String localName() {
        String name = I18n.get("user", "user.prayer." + prayerKey);
        if (name == null || name.isBlank()
                || name.startsWith("user.prayer.")
                || name.contains("\uFFFD")) {
            return prayerFallbackName;
        }
        return name;
    }

    private String arabicName() {
        return switch (prayerKey) {
            case "fajr" -> "\u0627\u0644\u0641\u062C\u0631";
            case "dhuhr" -> "\u0627\u0644\u0638\u0647\u0631";
            case "asr" -> "\u0627\u0644\u0639\u0635\u0631";
            case "maghrib" -> "\u0627\u0644\u0645\u063A\u0631\u0628";
            case "isha" -> "\u0627\u0644\u0639\u0634\u0627\u0621";
            default -> prayerFallbackName;
        };
    }

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "en" -> en;
            case "ar" -> ar;
            default -> fr;
        };
    }

    private static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.max(0, Math.min(255, alpha)));
    }

    private static String findArabicFontFamily() {
        try {
            for (String name : GraphicsEnvironment
                    .getLocalGraphicsEnvironment()
                    .getAvailableFontFamilyNames()) {
                if ("Traditional Arabic".equalsIgnoreCase(name)) {
                    return name;
                }
            }
        } catch (Exception ignored) {
        }
        return "Arial";
    }

    @Override
    public void addNotify() {
        super.addNotify();
        animTimer.start();
    }

    @Override
    public void removeNotify() {
        animTimer.stop();
        super.removeNotify();
    }
}
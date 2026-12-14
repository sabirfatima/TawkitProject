package ma.tawkit.ui.user.dashboard;

import ma.tawkit.dao.AnnouncementDao;
import ma.tawkit.dao.AnnouncementDao.TickerItem;
import ma.tawkit.i18n.I18n;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.net.URI;
import java.text.Bidi;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Bandeau défilant des annonces publiées (page visiteur).
 * - relit la base toutes les 30 secondes : une annonce approuvée apparaît sans redémarrer ;
 * - s'arrête au survol de la souris ; un clic ouvre l'article ou le texte de l'annonce ;
 * - reste caché tant qu'il n'y a aucune annonce publiée.
 */
public class AnnouncementTicker extends JComponent {

    private static final int HEIGHT = 36;
    private static final int GAP = 60;          // espace entre deux annonces
    private static final int SPEED = 2;         // pixels par image
    private static final int REFRESH_MS = 30_000;

    private static final Color BACKGROUND = new Color(9, 32, 25);
    private static final Color GOLD = new Color(201, 168, 76);
    private static final Color TEXT = new Color(245, 240, 225);

    private final AnnouncementDao dao = new AnnouncementDao();
    private final Timer scrollTimer = new Timer(30, e -> scroll());
    private final Timer refreshTimer = new Timer(REFRESH_MS, e -> reload());
    private final Runnable languageListener = () -> SwingUtilities.invokeLater(this::repaint);

    private List<TickerItem> items = List.of();
    private int offset = 0;
    private boolean paused = false;

    /** Zones cliquables calculées au dernier dessin. */
    private final List<Rectangle> hitBoxes = new ArrayList<>();
    private final List<TickerItem> hitItems = new ArrayList<>();

    public AnnouncementTicker() {
        setPreferredSize(new Dimension(100, HEIGHT));
        setFont(new Font("Segoe UI", Font.PLAIN, 14));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setVisible(false);

        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { paused = true; }
            @Override public void mouseExited(MouseEvent e)  { paused = false; }
            @Override public void mouseClicked(MouseEvent e) { open(e.getPoint()); }
        });
    }

    @Override
    public void addNotify() {
        super.addNotify();
        I18n.addLanguageChangeListener(languageListener);
        reload();
        scrollTimer.start();
        refreshTimer.start();
    }

    @Override
    public void removeNotify() {
        scrollTimer.stop();
        refreshTimer.stop();
        I18n.removeLanguageChangeListener(languageListener);
        super.removeNotify();
    }

    /** Lecture de la base en arrière-plan pour ne pas bloquer l'interface. */
    private void reload() {
        new SwingWorker<List<TickerItem>, Void>() {
            @Override
            protected List<TickerItem> doInBackground() throws Exception {
                return dao.findPublished(LocalDate.now());
            }

            @Override
            protected void done() {
                try {
                    apply(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    // Base injoignable : on garde les annonces déjà affichées
                    System.err.println("Bandeau des annonces : " + e.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void apply(List<TickerItem> loaded) {
        if (loaded.equals(items)) return;
        items = loaded;
        offset = 0;
        setVisible(!items.isEmpty());
        if (getParent() != null) {
            getParent().revalidate();
            getParent().repaint();
        }
    }

    private void scroll() {
        if (paused || !isShowing() || items.isEmpty()) return;
        offset += SPEED;
        repaint();
    }

    // ------------------------------------------------------------------ textes

    private static String pick(String fr, String ar, String en) {
        String chosen = switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
        // Les articles Hespress n'ont que le champ "français" : on s'en sert par défaut
        return (chosen == null || chosen.isBlank()) ? fr : chosen;
    }

    /** Texte défilant : le titre seul pour un article, titre + texte pour une annonce manuelle. */
    private static String lineOf(TickerItem item) {
        String line = pick(item.titleFr(), item.titleAr(), item.titleEn());
        if (item.url() == null || item.url().isBlank()) {
            String body = pick(item.bodyFr(), item.bodyAr(), item.bodyEn());
            if (body != null && !body.isBlank()) {
                if (body.length() > 160) body = body.substring(0, 160) + "…";
                line += " : " + body;
            }
        }
        return line.replaceAll("\\s+", " ").trim();
    }

    private static boolean isArabic(String text) {
        return !new Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).baseIsLeftToRight();
    }

    // ------------------------------------------------------------------ dessin

    @Override
    protected void paintComponent(Graphics g) {
        hitBoxes.clear();
        hitItems.clear();
        if (items.isEmpty()) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        g2.setColor(BACKGROUND);
        g2.fillRect(0, 0, w, h);
        g2.setColor(GOLD);
        g2.fillRect(0, 0, w, 2);

        // Préparation des textes (l'arabe est mis en forme de droite à gauche)
        List<TextLayout> layouts = new ArrayList<>();
        int total = 0;
        int arabic = 0;
        for (TickerItem item : items) {
            String line = lineOf(item);
            if (line.isEmpty()) line = "…";
            if (isArabic(line)) arabic++;
            Font font = getFont().canDisplayUpTo(line) < 0
                    ? getFont()
                    : new Font(Font.DIALOG, Font.PLAIN, getFont().getSize());
            TextLayout layout = new TextLayout(line, Map.of(TextAttribute.FONT, font),
                    g2.getFontRenderContext());
            layouts.add(layout);
            total += (int) Math.ceil(layout.getAdvance()) + GAP;
        }
        // L'arabe se lit de droite à gauche : le bandeau défile alors vers la droite
        boolean toRight = arabic * 2 > items.size();

        // Étiquette fixe (à droite quand l'application est en arabe)
        String label = switch (I18n.getCurrentLanguage()) {
            case "ar" -> "الإعلانات";
            case "en" -> "News";
            default -> "Annonces";
        };
        Font labelFont = new Font(Font.DIALOG, Font.BOLD, 13);
        g2.setFont(labelFont);
        FontMetrics fm = g2.getFontMetrics();
        int labelWidth = fm.stringWidth(label) + 28;
        boolean rtlUi = I18n.isRightToLeft();
        int labelX = rtlUi ? w - labelWidth : 0;
        int areaX = rtlUi ? 0 : labelWidth;
        int areaWidth = w - labelWidth;

        g2.setColor(GOLD);
        g2.fillRect(labelX, 2, labelWidth, h - 2);
        g2.setColor(BACKGROUND);
        g2.drawString(label, labelX + 14, (h + fm.getAscent() - fm.getDescent()) / 2 + 1);

        // Défilement : la suite d'annonces est répétée pour remplir toute la largeur
        g2.clipRect(areaX, 2, areaWidth, h - 2);
        int shift = offset % total;
        int baseline = h / 2 + 6;
        int start = toRight ? areaX + shift - total : areaX - shift;

        for (int x = start; x < areaX + areaWidth; x += total) {
            int cursor = x;
            for (int i = 0; i < items.size(); i++) {
                // En défilement vers la droite, la première annonce est placée à droite
                int index = toRight ? items.size() - 1 - i : i;
                TextLayout layout = layouts.get(index);
                int width = (int) Math.ceil(layout.getAdvance());

                g2.setColor(TEXT);
                layout.draw(g2, cursor, baseline);
                g2.setColor(GOLD);
                g2.fillOval(cursor + width + GAP / 2 - 3, h / 2 - 2, 6, 6);

                hitBoxes.add(new Rectangle(cursor, 0, width, h)
                        .intersection(new Rectangle(areaX, 0, areaWidth, h)));
                hitItems.add(items.get(index));
                cursor += width + GAP;
            }
        }
        g2.dispose();
    }

    // ------------------------------------------------------------------ clic

    private void open(Point point) {
        for (int i = 0; i < hitBoxes.size(); i++) {
            if (hitBoxes.get(i).contains(point)) {
                show(hitItems.get(i));
                return;
            }
        }
    }

    private void show(TickerItem item) {
        String url = item.url();
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))
                && Desktop.isDesktopSupported()
                && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            try {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            } catch (Exception e) {
                System.err.println("Impossible d'ouvrir " + url + " : " + e.getMessage());
            }
        }

        String body = pick(item.bodyFr(), item.bodyAr(), item.bodyEn());
        JTextArea area = new JTextArea(body == null ? "" : body, 6, 40);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        JOptionPane.showMessageDialog(this, new JScrollPane(area),
                pick(item.titleFr(), item.titleAr(), item.titleEn()),
                JOptionPane.PLAIN_MESSAGE);
        paused = false;
    }
}

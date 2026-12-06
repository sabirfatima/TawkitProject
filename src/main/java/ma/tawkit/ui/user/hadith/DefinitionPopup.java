package ma.tawkit.ui.user.hadith;
// PEN-V2

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseAdapter;
import java.awt.geom.Rectangle2D;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Small definition box drawn inside the window, under the highlighted word.
 * It is not a separate window. It closes with the cross, Escape, scrolling or leaving the page.
 */
final class DefinitionPopup {

    private static final int WIDTH = 340;
    private static final int MAX_TEXT_HEIGHT = 200;

    private static JPanel box;               // the box on screen, or null
    private static Runnable cleanup;         // removes the box and its listeners

    private DefinitionPopup() { }

    /** selection = highlighted word or sentence; lang = its language; ui = application language. */
    static void show(JTextComponent text, int start, int end, String selection,
                     String lang, String ui) {
        hide();
        JRootPane root = SwingUtilities.getRootPane(text);
        if (root == null) return;
        JLayeredPane layers = root.getLayeredPane();

        Color surface = ThemeManager.getColor("surface");
        Color primary = ThemeManager.getColor("primary");
        Color textColor = ThemeManager.getColor("text");

        JLabel title = new JLabel(selection.length() > 28 ? selection.substring(0, 28) + "..." : selection);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        title.setForeground(primary);

        JButton close = new JButton("×");
        close.setFont(new Font("SansSerif", Font.BOLD, 18));
        close.setForeground(textColor);
        close.setContentAreaFilled(false);
        close.setBorder(new EmptyBorder(0, 8, 0, 0));
        close.setFocusable(false);
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> hide());

        JEditorPane body = new JEditorPane("text/html", "");
        body.setEditable(false);
        body.setFocusable(false);
        body.setOpaque(false);
        body.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        body.setFont(new Font("SansSerif", Font.PLAIN, 13));
        body.setForeground(textColor);

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JLabel source = new JLabel(" ");
        source.setFont(new Font("SansSerif", Font.PLAIN, 10));
        source.setForeground(textColor);

        JButton google = new JButton(tr("Chercher sur Google", "Search on Google", "ابحث في جوجل"));
        google.setFocusable(false);
        google.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemeManager.styleButton(google);
        google.addActionListener(e -> searchGoogle(selection, lang, source));

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setOpaque(false);
        bottom.add(source, BorderLayout.NORTH);
        bottom.add(google, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.CENTER);
        top.add(close, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(new Color(surface.getRGB()));       // solid, so the hadith does not show through
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(primary, 2, true),
                new EmptyBorder(10, 12, 10, 12)));
        panel.add(top, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        panel.addMouseListener(new MouseAdapter() { });          // clicks stay in the box

        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "closeDefinition");
        panel.getActionMap().put("closeDefinition", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                hide();
            }
        });

        setBody(body, scroll, tr("Recherche...", "Searching...", "جار البحث..."));
        box = panel;
        layers.add(panel, JLayeredPane.POPUP_LAYER);
        place(layers, text, start, end);

        // close the box when it would no longer be under its word
        Dimension windowSize = layers.getSize();
        ComponentAdapter onResize = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (!layers.getSize().equals(windowSize)) hide();
            }
        };
        layers.addComponentListener(onResize);
        HierarchyListener onHidden = e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !text.isShowing()) hide();
        };
        text.addHierarchyListener(onHidden);
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, text);
        Point scrollPosition = viewport == null ? null : viewport.getViewPosition();
        ChangeListener onScroll = e -> {
            if (!viewport.getViewPosition().equals(scrollPosition)) hide();
        };
        if (viewport != null) viewport.addChangeListener(onScroll);

        cleanup = () -> {
            layers.removeComponentListener(onResize);
            text.removeHierarchyListener(onHidden);
            if (viewport != null) viewport.removeChangeListener(onScroll);
            layers.remove(panel);
            layers.repaint();
        };

        new SwingWorker<DefinitionService.Result, Void>() {
            @Override
            protected DefinitionService.Result doInBackground() throws Exception {
                return DefinitionService.explain(selection, lang, ui);
            }

            @Override
            protected void done() {
                if (box != panel) return;            // closed or replaced meanwhile
                String message;
                try {
                    DefinitionService.Result result = get();
                    if (result != null) {
                        message = result.html();
                        source.setText("Source : " + result.source());
                    } else {
                        message = tr("Aucune définition trouvée.", "No definition found.", "لا يوجد تعريف.");
                    }
                } catch (Exception ex) {
                    System.err.println("Définition indisponible : " + ex.getMessage());
                    message = tr("Définition indisponible (connexion Internet ou limite du service).",
                            "Definition unavailable (Internet connection or service limit).",
                            "التعريف غير متوفر.");
                }
                setBody(body, scroll, message);
                place(layers, text, start, end);
            }
        }.execute();
    }

    /** The address opened by the Google button. */
    static URI googleAddress(String selection, String lang) {
        boolean sentence = selection.strip().contains(" ");
        String prefix = switch (lang) {
            case "ar" -> sentence ? "شرح حديث " : "معنى ";
            case "en" -> sentence ? "hadith meaning " : "definition ";
            default -> sentence ? "explication hadith " : "définition ";
        };
        String query = selection.length() > 200 ? selection.substring(0, 200) : selection;
        return URI.create("https://www.google.com/search?q="
                + URLEncoder.encode(prefix + query, StandardCharsets.UTF_8));
    }

    private static void searchGoogle(String selection, String lang, JLabel status) {
        try {
            Desktop.getDesktop().browse(googleAddress(selection, lang));
        } catch (Exception e) {
            status.setText(tr("Impossible d'ouvrir le navigateur.", "Could not open the browser.",
                    "تعذر فتح المتصفح."));
        }
    }

    static void hide() {
        if (box == null) return;
        box = null;
        Runnable r = cleanup;
        cleanup = null;
        if (r != null) r.run();
    }

    private static void setBody(JEditorPane body, JScrollPane scroll, String html) {
        body.setText("<html><body>" + html + "</body></html>");
        body.setSize(WIDTH - 46, Short.MAX_VALUE);
        int height = Math.min(MAX_TEXT_HEIGHT, body.getPreferredSize().height);
        scroll.setPreferredSize(new Dimension(WIDTH - 28, height + 2));
        body.setCaretPosition(0);
    }

    /** Under the word; above it when there is not enough room below. */
    private static void place(JLayeredPane layers, JTextComponent text, int start, int end) {
        try {
            Rectangle2D a = text.modelToView2D(start);
            Rectangle2D b = text.modelToView2D(end);
            double middle = a.getY() == b.getY() ? (a.getX() + b.getX()) / 2 : a.getX();
            Point under = SwingUtilities.convertPoint(text,
                    (int) middle, (int) Math.max(a.getMaxY(), b.getMaxY()) + 4, layers);
            Point over = SwingUtilities.convertPoint(text, (int) middle, (int) a.getY() - 4, layers);

            Dimension size = box.getPreferredSize();
            int x = Math.max(8, Math.min(under.x - WIDTH / 2, layers.getWidth() - WIDTH - 8));
            int y = under.y;
            if (y + size.height > layers.getHeight() - 8 && over.y - size.height >= 8) {
                y = over.y - size.height;
            }
            int height = Math.min(size.height, layers.getHeight() - y - 8);
            box.setBounds(x, y, WIDTH, height);
            box.revalidate();
            layers.repaint();
        } catch (BadLocationException e) {
            hide();
        }
    }

    private static String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }
}
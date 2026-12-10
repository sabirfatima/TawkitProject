package ma.tawkit.ui.theme;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.UIResource;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.HierarchyEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Habillage « Tawkit » : fond bleu nuit, texte doré, boutons bleus (comme l'écran utilisateur).
 *
 * - Palette et polices centralisées.
 * - Card : panneau à coins arrondis.
 * - restyle(...) : recolore automatiquement les écrans existants qui utilisent des couleurs
 *   claires écrites en dur (fonds blancs, textes noirs, boutons gris...).
 * - activate()/deactivate() : active le style pour la durée de vie de la fenêtre SuperAdmin.
 */
public final class Skin {

    public static final Color BG_TOP     = new Color(8, 12, 24);
    public static final Color BG         = new Color(11, 18, 32);
    public static final Color BG_BOTTOM  = new Color(30, 42, 74);
    public static final Color BAR        = new Color(15, 24, 44);
    public static final Color SURFACE    = new Color(19, 29, 50);
    public static final Color FIELD      = new Color(24, 36, 62);
    public static final Color BORDER     = new Color(44, 60, 92);
    public static final Color TEXT       = new Color(237, 240, 247);
    public static final Color MUTED      = new Color(150, 163, 190);
    public static final Color GOLD       = new Color(245, 214, 138);
    public static final Color BLUE       = new Color(37, 99, 235);
    public static final Color BLUE_HOVER = new Color(59, 122, 246);
    public static final Color GREEN      = new Color(34, 150, 100);
    public static final Color AMBER      = new Color(226, 160, 63);
    public static final Color DANGER     = new Color(224, 82, 70);
    public static final Color ROSE       = new Color(196, 100, 140);
    public static final Color TEAL       = new Color(45, 160, 170);

    private static final String FONT = "Segoe UI";

    private Skin() {
    }

    public static Font font(int style, int size) {
        return new Font(FONT, style, size);
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    // =====================================================================
    //  Panneau arrondi
    // =====================================================================

    public static class Card extends JPanel {

        private final Color fill;
        private final Color line;
        private final int radius;

        public Card() {
            this(new FlowLayout(), new Color(19, 29, 50, 225), BORDER, 18);
        }

        public Card(LayoutManager layout) {
            this(layout, new Color(19, 29, 50, 225), BORDER, 18);
        }

        public Card(LayoutManager layout, Color fill, Color line, int radius) {
            super(layout);
            this.fill = fill;
            this.line = line;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            if (line != null) {
                g2.setColor(line);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    //  Activation / désactivation
    // =====================================================================

    private static ThemeManager.Theme previousTheme;
    private static final Map<String, Object> savedDefaults = new HashMap<>();
    private static boolean active;
    private static AWTEventListener listener;

    public static synchronized void activate() {
        if (active) return;
        active = true;
        previousTheme = ThemeManager.getCurrentTheme();
        ThemeManager.setTheme(ThemeManager.Theme.DARK);
        installDefaults();
        enableAutoRestyle();
    }

    public static synchronized void deactivate() {
        if (!active) return;
        active = false;
        disableAutoRestyle();
        for (Map.Entry<String, Object> e : savedDefaults.entrySet()) {
            UIManager.put(e.getKey(), e.getValue());
        }
        savedDefaults.clear();
        if (previousTheme != null) ThemeManager.setTheme(previousTheme);
    }

    private static void put(String key, Object value) {
        if (!savedDefaults.containsKey(key)) savedDefaults.put(key, UIManager.get(key));
        UIManager.put(key, value);
    }

    private static void installDefaults() {
        Color sel = BLUE;
        put("Panel.background", BG);
        put("OptionPane.background", BG);
        put("OptionPane.messageForeground", TEXT);
        put("Label.foreground", TEXT);
        put("Button.background", BLUE);
        put("Button.foreground", Color.WHITE);
        put("TextField.background", FIELD);
        put("TextField.foreground", TEXT);
        put("TextField.caretForeground", TEXT);
        put("TextField.selectionBackground", sel);
        put("PasswordField.background", FIELD);
        put("PasswordField.foreground", TEXT);
        put("TextArea.background", FIELD);
        put("TextArea.foreground", TEXT);
        put("TextArea.caretForeground", TEXT);
        put("FormattedTextField.background", FIELD);
        put("FormattedTextField.foreground", TEXT);
        put("ComboBox.background", FIELD);
        put("ComboBox.foreground", TEXT);
        put("ComboBox.selectionBackground", sel);
        put("ComboBox.selectionForeground", Color.WHITE);
        put("List.background", SURFACE);
        put("List.foreground", TEXT);
        put("List.selectionBackground", sel);
        put("List.selectionForeground", Color.WHITE);
        put("Table.background", SURFACE);
        put("Table.foreground", TEXT);
        put("Table.gridColor", BORDER);
        put("Table.selectionBackground", sel);
        put("Table.selectionForeground", Color.WHITE);
        put("TableHeader.background", BAR);
        put("TableHeader.foreground", GOLD);
        put("TableHeader.cellBorder", new MatteBorder(0, 0, 1, 1, BORDER));
        put("ScrollPane.background", BG);
        put("Viewport.background", BG);
        put("ScrollBar.background", BG);
        put("ScrollBar.track", BG);
        put("ScrollBar.thumb", BORDER);
        put("ScrollBar.thumbShadow", BORDER);
        put("ScrollBar.thumbHighlight", BORDER);
        put("ScrollBar.thumbDarkShadow", BORDER);
        put("ScrollBar.trackHighlight", BG);
        put("TabbedPane.background", BG);
        put("TabbedPane.foreground", TEXT);
        put("TabbedPane.selected", SURFACE);
        put("TabbedPane.contentAreaColor", BORDER);
        put("TabbedPane.light", BORDER);
        put("TabbedPane.highlight", BORDER);
        put("TabbedPane.shadow", BORDER);
        put("TabbedPane.darkShadow", BORDER);
        put("TabbedPane.focus", BLUE);
        put("CheckBox.background", BG);
        put("CheckBox.foreground", TEXT);
        put("RadioButton.background", BG);
        put("RadioButton.foreground", TEXT);
        put("ToolTip.background", SURFACE);
        put("ToolTip.foreground", TEXT);
        put("Separator.foreground", BORDER);
        put("SplitPane.background", BG);
    }

    // =====================================================================
    //  Recoloration automatique des composants ajoutés
    // =====================================================================

    private static void enableAutoRestyle() {
        listener = ev -> {
            if (ev instanceof HierarchyEvent he
                    && (he.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) != 0) {
                Component c = he.getComponent();
                if (c != null && c.getParent() != null && !inSkipZone(c)) {
                    restyle(c);
                }
            }
        };
        Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.HIERARCHY_EVENT_MASK);
    }

    private static void disableAutoRestyle() {
        if (listener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
            listener = null;
        }
    }

    private static boolean inSkipZone(Component c) {
        for (Component p = c; p != null; p = p.getParent()) {
            if (p instanceof JComboBox || p instanceof JSpinner || p instanceof JScrollBar
                    || p instanceof JTableHeader || p instanceof JFileChooser
                    || p instanceof JColorChooser) {
                return true;
            }
        }
        return false;
    }

    public static void restyle(Component c) {
        if (c == null) return;
        if (c instanceof JComponent jc) styleOne(jc);
        if (c instanceof JComboBox || c instanceof JSpinner || c instanceof JScrollBar
                || c instanceof JFileChooser || c instanceof JColorChooser) {
            return;
        }
        if (c instanceof Container ct) {
            for (Component child : ct.getComponents()) restyle(child);
        }
    }

    private static void styleOne(JComponent jc) {

        // Composants déjà stylés à la main (champs, boutons des écrans Super Admin) : on ne touche pas
        if (jc.getClientProperty("skin.skip") != null) return;

        Border mapped = mapBorder(jc.getBorder());
        if (mapped != jc.getBorder()) jc.setBorder(mapped);

        if (jc instanceof JScrollPane sp) {
            Component view = sp.getViewport().getView();
            boolean dataView = view instanceof JTable || view instanceof JList || view instanceof JTextComponent;
            sp.setBackground(BG);
            sp.getViewport().setBackground(dataView ? SURFACE : BG);
            if (sp.getBorder() instanceof UIResource) {
                sp.setBorder(new LineBorder(BORDER));
            }
            thinScrollBars(sp);
        } else if (jc instanceof JTable t) {
            t.setBackground(SURFACE);
            t.setForeground(TEXT);
            t.setGridColor(BORDER);
            t.setSelectionBackground(BLUE);
            t.setSelectionForeground(Color.WHITE);
            t.setFillsViewportHeight(true);
            JTableHeader h = t.getTableHeader();
            if (h != null) {
                h.setBackground(BAR);
                h.setForeground(GOLD);
                if (h.getDefaultRenderer() instanceof JLabel hl) {
                    hl.setBorder(new MatteBorder(0, 0, 1, 1, BORDER));
                    hl.setBackground(BAR);
                    hl.setForeground(GOLD);
                }
            }
        } else if (jc instanceof JTextComponent tc) {
            tc.setBackground(FIELD);
            tc.setForeground(TEXT);
            tc.setCaretColor(TEXT);
            tc.setSelectionColor(BLUE);
            tc.setSelectedTextColor(Color.WHITE);
            tc.setDisabledTextColor(MUTED);
            if (!(tc instanceof JTextArea) || tc.getBorder() != null) {
                tc.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(4, 8, 4, 8)));
            }
        } else if (jc instanceof JComboBox<?> cb) {
            cb.setBackground(FIELD);
            cb.setForeground(TEXT);
        } else if (jc instanceof JList<?> l) {
            l.setBackground(SURFACE);
            l.setForeground(TEXT);
            l.setSelectionBackground(BLUE);
            l.setSelectionForeground(Color.WHITE);
        } else if (jc instanceof JCheckBox || jc instanceof JRadioButton) {
            jc.setOpaque(false);
            jc.setForeground(TEXT);
        } else if (jc instanceof JButton b) {
            styleButton(b);
        } else if (jc instanceof JLabel l) {
            styleLabel(l);
        } else if (jc instanceof JTabbedPane tp) {
            tp.setBackground(BG);
            tp.setForeground(TEXT);
        } else if (jc instanceof JSeparator s) {
            s.setForeground(BORDER);
        } else if (jc instanceof JSplitPane sp) {
            sp.setBackground(BG);
        } else if (jc instanceof JPanel || jc.getClass() == JComponent.class) {
            Color bg = jc.getBackground();
            if (jc.isOpaque() && bg != null && lum(bg) > 0.6 && sat(bg) < 0.25) {
                jc.setBackground(lum(bg) > 0.985 ? SURFACE : BG);
            }
        }
    }

    private static void styleButton(JButton b) {
        Color bg = b.getBackground();
        boolean filled = b.isContentAreaFilled() && b.isOpaque();
        if (filled && bg != null && lum(bg) > 0.7 && sat(bg) < 0.15) {
            b.setBackground(BLUE);
            b.setForeground(Color.WHITE);
            b.setFocusPainted(false);
            b.setBorderPainted(false);
            b.setBorder(new EmptyBorder(8, 14, 8, 14));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        } else if (!b.isContentAreaFilled() || !b.isOpaque()) {
            Color fg = b.getForeground();
            if (fg != null && lum(fg) < 0.55) b.setForeground(GOLD);
        } else if (b.getBorder() instanceof UIResource) {
            // bouton déjà coloré mais avec la bordure grise du look d'origine : on l'aplatit
            b.setBorder(new EmptyBorder(8, 14, 8, 14));
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }

    private static void styleLabel(JLabel l) {
        Color fg = l.getForeground();
        if (fg == null) return;
        double lu = lum(fg);
        double sa = sat(fg);
        if (sa < 0.12) {
            if (lu < 0.3) l.setForeground(TEXT);
            else if (lu <= 0.75) l.setForeground(MUTED);
        } else if (lu < 0.45) {
            l.setForeground(lighten(fg, 0.5));
        }
    }

    private static Border mapBorder(Border b) {
        if (b == null) return null;
        if (b instanceof CompoundBorder cb) {
            Border o = mapBorder(cb.getOutsideBorder());
            Border i = mapBorder(cb.getInsideBorder());
            if (o == cb.getOutsideBorder() && i == cb.getInsideBorder()) return b;
            return new CompoundBorder(o, i);
        }
        if (b instanceof MatteBorder mb) {
            Color c = mb.getMatteColor();
            if (c != null && lum(c) > 0.6) return new MatteBorder(mb.getBorderInsets(), BORDER);
            return b;
        }
        if (b instanceof LineBorder lb) {
            if (lum(lb.getLineColor()) > 0.6) {
                return new LineBorder(BORDER, lb.getThickness(), lb.getRoundedCorners());
            }
            return b;
        }
        if (b instanceof TitledBorder tb) {
            tb.setTitleColor(GOLD);
            Border inner = mapBorder(tb.getBorder());
            if (inner != tb.getBorder()) tb.setBorder(inner);
            return tb;
        }
        if (b instanceof EtchedBorder) {
            return new LineBorder(BORDER);
        }
        return b;
    }


    // =====================================================================
    //  Barres de défilement fines
    // =====================================================================

    public static void thinScrollBars(JScrollPane sp) {
        JScrollBar v = sp.getVerticalScrollBar();
        if (v != null && !(v.getUI() instanceof ThinScrollBarUI)) v.setUI(new ThinScrollBarUI());
        JScrollBar h = sp.getHorizontalScrollBar();
        if (h != null && !(h.getUI() instanceof ThinScrollBarUI)) h.setUI(new ThinScrollBarUI());
    }

    private static final class ThinScrollBarUI extends BasicScrollBarUI {

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return empty();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return empty();
        }

        private static JButton empty() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            // piste transparente
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isThumbRollover() || isDragging ? new Color(110, 130, 175) : new Color(70, 90, 132));
            if (scrollbar.getOrientation() == Adjustable.VERTICAL) {
                g2.fillRoundRect(r.x + (r.width - 6) / 2, r.y + 2, 6, Math.max(8, r.height - 4), 6, 6);
            } else {
                g2.fillRoundRect(r.x + 2, r.y + (r.height - 6) / 2, Math.max(8, r.width - 4), 6, 6, 6);
            }
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            return scrollbar.getOrientation() == Adjustable.VERTICAL
                    ? new Dimension(10, 48) : new Dimension(48, 10);
        }
    }

    // =====================================================================
    //  Couleurs
    // =====================================================================

    static double lum(Color c) {
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255.0;
    }

    static double sat(Color c) {
        int max = Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue()));
        int min = Math.min(c.getRed(), Math.min(c.getGreen(), c.getBlue()));
        return (max - min) / 255.0;
    }

    static Color lighten(Color c, double amount) {
        return new Color(
                (int) (c.getRed() + (255 - c.getRed()) * amount),
                (int) (c.getGreen() + (255 - c.getGreen()) * amount),
                (int) (c.getBlue() + (255 - c.getBlue()) * amount));
    }
}

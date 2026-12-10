package ma.tawkit.chatbot;

import javax.swing.JButton; //creer le bouton flottant
import javax.swing.JFrame;//representer la fenetre principale   
import javax.swing.JLayeredPane;//superposer plusieurs composants
import javax.swing.JRootPane;//acceder a la structure de la fenetre
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;// bjojhom dessiner le bouton
import java.awt.Graphics2D;
import java.awt.RenderingHints;//ameliorer la qualite du dessin
import java.awt.event.ComponentAdapter;//reagir au redimentionnement 
import java.awt.event.ComponentEvent;//representer un evenement de composant
import java.util.function.Supplier;//fournir une valeur hza la langue hnaza 

/**
 * Bouton flottant + fenêtre de chat posés PAR-DESSUS toute la fenêtre principale
 * (couche "palette" du JLayeredPane) : le chatbot est donc visible dans tous les onglets,
 * sans rien modifier dans les onglets eux-mêmes.
 *
 * Usage, une seule ligne dans ta fenêtre principale :
 *     ChatbotOverlay.install(this, service, () -> I18n.getLang());
 */
public final class ChatbotOverlay {

    private static final int FAB = 56;      // diamètre du bouton
    private static final int MARGIN = 20;

    private final JLayeredPane layer;
    private final FabButton fab = new FabButton();
    private final ChatbotPanel panel;
    //constructeur de la classe
    private ChatbotOverlay(JRootPane root, TafsirService service, Supplier<String> lang) {
        layer = root.getLayeredPane();
        panel = new ChatbotPanel(service, lang, this::close);
        panel.setVisible(false);

        fab.addActionListener(e -> toggle());
        fab.setToolTipText("Tafsir");

        layer.add(panel, JLayeredPane.POPUP_LAYER);
        layer.add(fab, JLayeredPane.POPUP_LAYER);
        layer.setLayer(panel, JLayeredPane.POPUP_LAYER + 1);   // le panneau passe au-dessus du bouton

        // quand l'app passe en arabe (RTL), le chat passe à gauche pour ne pas gêner le menu latéral
        layer.addPropertyChangeListener("componentOrientation", e -> reposition());

        layer.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { reposition(); }
            @Override public void componentShown(ComponentEvent e) { reposition(); }
        });
        reposition();
    }

    public static ChatbotOverlay install(JFrame frame, TafsirService service, Supplier<String> lang) {
        return install(frame.getRootPane(), service, lang);
    }

    public static ChatbotOverlay install(JRootPane root, TafsirService service, Supplier<String> lang) {
        return new ChatbotOverlay(root, service, lang);
    }

    public void open() {
        reposition();
        panel.setVisible(true);
        panel.focusInput();
    }

    public void close() {
        panel.setVisible(false);
    }
// tch3lo wla ttfih 
    public void toggle() {
        if (panel.isVisible()) close(); else open();
    }

    /** À appeler quand l'utilisateur change la langue de l'app. */
    public void onLanguageChanged() {
        panel.applyLanguage();
    }
//calcule les dimensions et position du bouton et du panneau 
    private void reposition() {
        int w = layer.getWidth(), h = layer.getHeight();
        if (w <= 0 || h <= 0) return;
        boolean rtl = !layer.getComponentOrientation().isLeftToRight();

        int fabX = rtl ? MARGIN : w - FAB - MARGIN;
        fab.setBounds(fabX, h - FAB - MARGIN, FAB, FAB);

        int pw = Math.min(400, w - 2 * MARGIN);
        int ph = Math.min(560, h - FAB - 2 * MARGIN - 12);
        ph = Math.max(ph, 220);
        int x = rtl ? MARGIN : w - pw - MARGIN;
        int y = Math.max(8, h - FAB - MARGIN - 12 - ph);
        panel.setBounds(x, y, pw, ph);
        layer.revalidate();
        layer.repaint();
    }

    /** Bouton rond avec une icône de bulle de discussion, dessinée à la main. */
    private static final class FabButton extends JButton {
        private boolean hover;

        FabButton() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(FAB, FAB));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(0, 0, 0, 70));
            g2.fillOval(2, 4, w - 4, h - 4);                         // ombre
            g2.setColor(hover ? ChatbotPanel.ACCENT.brighter() : ChatbotPanel.ACCENT);
            g2.fillOval(0, 0, w - 4, h - 4);
            // bulle
            g2.setColor(Color.WHITE);
            int bx = 14, by = 15, bw = w - 4 - 28, bh = h - 4 - 34;
            g2.fillRoundRect(bx, by, bw, bh, 10, 10);
            g2.fillPolygon(new int[] {bx + 6, bx + 6, bx + 16}, new int[] {by + bh - 1, by + bh + 8, by + bh - 1}, 3);
            // trois points
            g2.setColor(ChatbotPanel.ACCENT);
            int cy = by + bh / 2 - 2;
            for (int i = 0; i < 3; i++) g2.fillOval(bx + bw / 2 - 11 + i * 8, cy, 5, 5);
            g2.dispose();
        }
    }
}
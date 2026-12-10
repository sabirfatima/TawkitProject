package ma.tawkit.chatbot;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/**
 * Fenêtre de discussion du chatbot de tafsir (thème sombre).
 * Textes de l'interface en fr / ar / en, selon la langue courante de l'app.
 */
public class ChatbotPanel extends JPanel {

    // --- Couleurs : à remplacer par celles de ton ThemeManager si tu veux la cohérence totale
    static final Color BG        = new Color(0x1B1D22);
    static final Color HEADER_BG = new Color(0x24272E);
    static final Color BOT_BG    = new Color(0x2C3038);
    static final Color USER_BG   = new Color(0x2E7D5B);
    static final Color ERROR_BG  = new Color(0x7A2E2E);
    static final Color FG        = new Color(0xECEFF1);
    static final Color MUTED     = new Color(0x9AA3AD);
    static final Color ACCENT    = new Color(0x2E7D5B);

    private final TafsirService service;
    private final Supplier<String> lang;

    private final JLabel title = new JLabel();
    private final JLabel disclaimer = new JLabel();
    private final JButton newChat = flatButton("↻");
    private final JButton close = flatButton("✕");
    private final JButton send = new JButton();
    private final JTextArea input = new JTextArea(2, 20);
    private final MessagesPanel messages = new MessagesPanel();
    private final JScrollPane scroll = new JScrollPane(messages);
    private Bubble pending;//la bulle de message en attente de réponse du bot
    private boolean busy;//en cours de traitement d'une requête, on bloque l'UI pour éviter les collisions
//constructeur de la classe
    public ChatbotPanel(TafsirService service, Supplier<String> lang, Runnable onClose) {
        super(new BorderLayout());
        this.service = service;
        this.lang = lang;
        setBackground(BG);
        setBorder(BorderFactory.createLineBorder(new Color(0x3A3F49)));

        // ---- en-tête
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(HEADER_BG);
        header.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 8));
        title.setForeground(FG);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 15f));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        buttons.setOpaque(false);
        buttons.add(newChat);
        buttons.add(close);
        header.add(title, BorderLayout.CENTER);
        header.add(buttons, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        newChat.addActionListener(e -> resetConversation());
        close.addActionListener(e -> { if (onClose != null) onClose.run(); });

        // ---- zone des messages
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BG);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { messages.revalidate(); }
        });
        add(scroll, BorderLayout.CENTER);

        // ---- saisie
        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        input.setBackground(BOT_BG);
        input.setForeground(FG);
        input.setCaretColor(FG);
        input.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        input.setFont(input.getFont().deriveFont(14f));
        // Entrée = envoyer, Maj+Entrée = nouvelle ligne
        input.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "send");
        input.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), "insert-break");
        input.getActionMap().put("send", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { submit(); }
        });

        send.setBackground(ACCENT);
        send.setForeground(Color.WHITE);
        send.setFocusPainted(false);
        send.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        send.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        send.addActionListener(e -> submit());

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));
        inputRow.setOpaque(false);
        inputRow.add(new JScrollPane(input) {{ setBorder(null); }}, BorderLayout.CENTER);
        inputRow.add(send, BorderLayout.EAST);

        disclaimer.setForeground(MUTED);
        disclaimer.setFont(disclaimer.getFont().deriveFont(Font.PLAIN, 11f));
        disclaimer.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        bottom.setBackground(HEADER_BG);
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 8, 6, 8));
        bottom.add(inputRow, BorderLayout.CENTER);
        bottom.add(disclaimer, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        applyLanguage();
    }

    // ------------------------------------------------------------------ API publique

    /** À appeler quand l'utilisateur change la langue de l'app : textes de l'UI + nouvelle conversation. */
    public void applyLanguage() {
        boolean rtl = isArabic();
        ComponentOrientation o = rtl ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
        input.setComponentOrientation(o);
        title.setText(t("title"));
        newChat.setToolTipText(t("new"));
        close.setToolTipText(t("close"));
        send.setText(t("send"));
        disclaimer.setText(t("disclaimer"));
        resetConversation();
    }

    public void focusInput() {
        input.requestFocusInWindow();
    }

    // ------------------------------------------------------------------ logique

    private void resetConversation() {
        if (busy) return;
        service.resetConversation();
        messages.removeAll();
        pending = null;
        addBubble(t("welcome"), false, BOT_BG);
        messages.revalidate();
        messages.repaint();
    }

    private void submit() {
        if (busy) return;
        final String text = input.getText().trim();
        if (text.isEmpty()) return;
        input.setText("");
        addBubble(text, true, USER_BG);
        pending = addBubble(t("thinking"), false, BOT_BG);
        setBusy(true);

        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                return service.ask(text);
            }
            @Override protected void done() {
                String answer;
                Color color = BOT_BG;
                try {
                    answer = get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    answer = t("error") + " " + e.getMessage();
                    color = ERROR_BG;
                } catch (ExecutionException e) {
                    Throwable c = e.getCause() != null ? e.getCause() : e;
                    answer = t("error") + " " + c.getMessage();
                    color = ERROR_BG;
                }
                if (pending != null) pending.setContent(answer, color);
                pending = null;
                setBusy(false);
                messages.revalidate();
                scrollToBottom();
                input.requestFocusInWindow();
            }
        }.execute();
    }

    private void setBusy(boolean b) {
        busy = b;
        send.setEnabled(!b);
        input.setEditable(!b);
        newChat.setEnabled(!b);
    }

    private Bubble addBubble(String text, boolean fromUser, Color bg) {
        Bubble bubble = new Bubble(text, bg);
        boolean rtl = isArabic();
        // utilisateur : côté "fin" de la ligne ; bot : côté "début"
        boolean right = fromUser != rtl;
        JPanel row = new JPanel(new BorderLayout()) {
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        row.add(bubble, right ? BorderLayout.EAST : BorderLayout.WEST);
        messages.add(row);
        messages.revalidate();
        scrollToBottom();
        return bubble;
    }

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            javax.swing.JScrollBar bar = scroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    private int bubbleWidth() {
        int w = scroll.getViewport().getWidth();
        if (w <= 0) w = 340;
        return Math.max(160, w - 56);
    }

    // ------------------------------------------------------------------ langue / textes

    private String code() {
        String l = lang.get();
        return l == null ? "fr" : l.toLowerCase();
    }

    private boolean isArabic() {
        return code().startsWith("ar");
    }

    private String t(String key) {
        String c = code();
        int i = c.startsWith("ar") ? 2 : c.startsWith("en") ? 1 : 0; // 0 = fr, 1 = en, 2 = ar
        String[] v;
        switch (key) {
            case "title":
                v = new String[] {"Tafsir du Coran", "Quran Tafsir", "تفسير القرآن"}; break;
            case "new":
                v = new String[] {"Nouvelle conversation", "New conversation", "محادثة جديدة"}; break;
            case "close":
                v = new String[] {"Fermer", "Close", "إغلاق"}; break;
            case "send":
                v = new String[] {"Envoyer", "Send", "إرسال"}; break;
            case "thinking":
                v = new String[] {"…", "…", "…"}; break;
            case "error":
                v = new String[] {"Impossible d'obtenir le tafsir :", "Could not get the tafsir:", "تعذّر الحصول على التفسير:"}; break;
            case "disclaimer":
                v = new String[] {
                    "Réponse générée par IA : vérifiez auprès d'un savant.",
                    "AI-generated answer: please verify with a scholar.",
                    "إجابة مولَّدة بالذكاء الاصطناعي: يُرجى التحقق من عالم."}; break;
            case "welcome":
                v = new String[] {
                    "Assalamu alaykum. Écris un verset (par exemple 2:255, « Ayat al-Kursi » ou le texte en arabe) "
                        + "et je t'en explique le sens (tafsir). Tu peux ensuite me poser des questions sur ce tafsir.",
                    "Assalamu alaykum. Type a verse (for example 2:255, \"Ayat al-Kursi\" or the Arabic text) "
                        + "and I will explain its meaning (tafsir). You can then ask me questions about that tafsir.",
                    "السلام عليكم. اكتب آية (مثل 2:255 أو «آية الكرسي» أو نصّها بالعربية) "
                        + "وسأشرح لك معناها (التفسير). ويمكنك بعدها أن تسألني عن هذا التفسير."}; break;
            default:
                return key;
        }
        return v[i];
    }

    // ------------------------------------------------------------------ composants internes

    private static JButton flatButton(String text) {
        JButton b = new JButton(text);
        b.setForeground(MUTED);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Liste verticale qui suit la largeur de la zone visible. */
    private static final class MessagesPanel extends JPanel implements Scrollable {
        MessagesPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(BG);
            setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Bulle de message : texte sélectionnable/copiable, fond arrondi, retour à la ligne automatique. */
    private final class Bubble extends JTextArea {
        private Color fill;

        Bubble(String text, Color fill) {
            this.fill = fill;
            setEditable(false);
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(false);
            setForeground(FG);
            setFont(getFont().deriveFont(14f));
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            setContent(text, fill);
        }

        void setContent(String text, Color fill) {
            this.fill = fill;
            setText(text);
            setCaretPosition(0);
            setComponentOrientation(arabicDominant(text)
                    ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT);
            revalidate();
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            int maxW = bubbleWidth();
            // largeur "naturelle" : la ligne la plus longue + marges, plafonnée à maxW
            java.awt.FontMetrics fm = getFontMetrics(getFont());
            java.awt.Insets in = getInsets();
            int widest = 0;
            for (String line : getText().split("\n", -1)) widest = Math.max(widest, fm.stringWidth(line));
            int w = Math.min(maxW, widest + in.left + in.right + 4);
            setSize(w, Short.MAX_VALUE);             // force le calcul du retour à la ligne à cette largeur
            Dimension d = super.getPreferredSize();
            return new Dimension(w, d.height);
        }

        @Override public Dimension getMaximumSize() { return getPreferredSize(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Vrai si la majorité des lettres du texte sont arabes. */
    static boolean arabicDominant(String s) {
        int ar = 0, letters = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (c >= 0x0600 && c <= 0x06FF) ar++;
            }
        }
        return letters > 0 && ar * 2 > letters;
    }
}

package ma.tawkit.ui.superadmin;

import ma.tawkit.ui.theme.Skin;
import ma.tawkit.utils.ValidationUtils;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.AbstractDocument;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Petite boîte à outils graphique des écrans Super Admin :
 * boutons arrondis, champs avec texte d'aide, champ mot de passe avec « œil »,
 * jauge de robustesse, cartes de statistiques et fenêtres de dialogue au style Tawkit.
 */
public final class SaUi {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final SecureRandom RANDOM = new SecureRandom();

    private SaUi() {
    }

    public static String dateTime(LocalDateTime d, String ifNull) {
        return d == null ? ifNull : d.format(DATE_TIME);
    }

    // =====================================================================
    //  BOUTON ARRONDI
    // =====================================================================

    public static final class Btn extends JButton {

        private final Color base;
        private boolean hover;

        public Btn(String text, Color base) {
            super(text);
            this.base = base;
            putClientProperty("skin.skip", Boolean.TRUE);
            setFont(Skin.font(Font.BOLD, 13));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 18, 10, 18));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = base;
            if (!isEnabled()) {
                c = Skin.alpha(base, 70);
            } else if (getModel().isPressed()) {
                c = base.darker();
            } else if (hover) {
                c = brighter(base);
            }
            g2.setColor(c);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Color getForeground() {
            return isEnabled() ? Color.WHITE : new Color(255, 255, 255, 110);
        }
    }

    private static Color brighter(Color c) {
        return new Color(Math.min(255, c.getRed() + 22), Math.min(255, c.getGreen() + 22),
                Math.min(255, c.getBlue() + 22));
    }

    // =====================================================================
    //  CHAMPS
    // =====================================================================

    private static javax.swing.border.Border border(boolean focus, boolean error) {
        Color line = error ? Skin.DANGER : focus ? Skin.BLUE_HOVER : Skin.BORDER;
        return new CompoundBorder(new LineBorder(line, 1, true), new EmptyBorder(8, 12, 8, 12));
    }

    /** Champ texte avec texte d'aide grisé, bordure qui réagit au focus et à l'erreur. */
    public static class Field extends JTextField {

        private final String hint;
        private boolean error;
        private int padLeft = 12;
        private int padRight = 12;

        public Field(String hint, int columns) {
            super(columns);
            this.hint = hint;
            style(this);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    applyBorder(true);
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    applyBorder(false);
                    repaint();
                }
            });
        }

        public void setPadding(int left, int right) {
            padLeft = left;
            padRight = right;
            applyBorder(hasFocus());
        }

        private void applyBorder(boolean focus) {
            Color line = error ? Skin.DANGER : focus ? Skin.BLUE_HOVER : Skin.BORDER;
            setBorder(new CompoundBorder(new LineBorder(line, 1, true),
                    new EmptyBorder(8, padLeft, 8, padRight)));
        }

        public void setError(boolean error) {
            this.error = error;
            applyBorder(hasFocus());
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (hint != null && getText().isEmpty() && !hasFocus()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(Skin.alpha(Skin.MUTED, 170));
                g2.setFont(getFont());
                Insets in = getInsets();
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(hint, in.left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        }
    }

    /** Liste déroulante sombre, sans bordure grise du look d'origine. */
    public static void styleCombo(JComboBox<?> cb) {
        cb.putClientProperty("skin.skip", Boolean.TRUE);
        cb.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton b = new JButton() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(Skin.MUTED);
                        int cx = getWidth() / 2, cy = getHeight() / 2;
                        g2.fillPolygon(new int[]{cx - 5, cx + 5, cx}, new int[]{cy - 2, cy - 2, cy + 3}, 3);
                        g2.dispose();
                    }
                };
                b.setBorder(BorderFactory.createEmptyBorder());
                b.setContentAreaFilled(false);
                b.setFocusable(false);
                return b;
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
                g.setColor(Skin.FIELD);
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        cb.setOpaque(true);
        cb.setBackground(Skin.FIELD);
        cb.setForeground(Skin.TEXT);
        cb.setFont(Skin.font(Font.PLAIN, 13));
        cb.setBorder(new CompoundBorder(new LineBorder(Skin.BORDER, 1, true), new EmptyBorder(0, 6, 0, 2)));
        cb.setFocusable(false);
        cb.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                super.getListCellRendererComponent(l, v, i, sel, false);
                setBackground(sel ? Skin.BLUE : Skin.SURFACE);
                setForeground(Skin.TEXT);
                setBorder(new EmptyBorder(6, 10, 6, 10));
                return this;
            }
        });
    }

    /** Ligne « message à gauche, bouton à droite » à hauteur fixe. */
    public static JPanel actionRow(JLabel status, JComponent button) {
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(button);
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.add(status, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return row;
    }

    public static void style(JTextComponent tc) {
        tc.putClientProperty("skin.skip", Boolean.TRUE);
        tc.setFont(Skin.font(Font.PLAIN, 14));
        tc.setBackground(Skin.FIELD);
        tc.setForeground(Skin.TEXT);
        tc.setCaretColor(Skin.TEXT);
        tc.setSelectionColor(Skin.BLUE);
        tc.setSelectedTextColor(Color.WHITE);
        tc.setBorder(border(false, false));
    }

    /** Limite la saisie à max caractères et refuse les espaces si noSpace est vrai. */
    public static void limit(JTextComponent tc, int max, boolean noSpace) {
        ((AbstractDocument) tc.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
                replace(fb, off, 0, s, a);
            }

            @Override
            public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
                if (s == null) s = "";
                if (noSpace) s = s.replaceAll("\\s", "");
                int room = max - (fb.getDocument().getLength() - len);
                if (room <= 0) {
                    if (!s.isEmpty()) Toolkit.getDefaultToolkit().beep();
                    if (len > 0 && s.isEmpty()) super.replace(fb, off, len, s, a);
                    return;
                }
                if (s.length() > room) s = s.substring(0, room);
                super.replace(fb, off, len, s, a);
            }
        });
    }

    /** Champ mot de passe limité à la longueur autorisée, avec bouton œil pour afficher/masquer. */
    public static final class PasswordBox extends JPanel {

        private final JPasswordField field = new JPasswordField();
        private final JToggleButton eye = new JToggleButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isSelected() ? Skin.GOLD : Skin.MUTED);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2, cy = getHeight() / 2;
                g2.drawArc(cx - 9, cy - 8, 18, 16, 20, 140);
                g2.drawArc(cx - 9, cy - 8, 18, 16, 200, 140);
                g2.fillOval(cx - 3, cy - 3, 6, 6);
                if (!isSelected()) g2.drawLine(cx - 8, cy + 8, cx + 8, cy - 8);
                g2.dispose();
            }
        };
        private final char echo;
        private boolean error;

        public PasswordBox() {
            super(new BorderLayout());
            setOpaque(true);
            setBackground(Skin.FIELD);
            putClientProperty("skin.skip", Boolean.TRUE);

            style(field);
            field.setBorder(new EmptyBorder(8, 12, 8, 4));
            echo = field.getEchoChar();
            limit(field, ValidationUtils.PASSWORD_MAX_LENGTH, true);

            eye.putClientProperty("skin.skip", Boolean.TRUE);
            eye.setFocusable(false);
            eye.setContentAreaFilled(false);
            eye.setBorderPainted(false);
            eye.setOpaque(false);
            eye.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            eye.setToolTipText("Afficher / masquer le mot de passe");
            eye.setPreferredSize(new Dimension(38, 30));
            eye.addActionListener(e -> {
                field.setEchoChar(eye.isSelected() ? (char) 0 : echo);
            });

            add(field, BorderLayout.CENTER);
            add(eye, BorderLayout.EAST);
            refreshBorder(false);

            field.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    refreshBorder(true);
                }

                @Override
                public void focusLost(FocusEvent e) {
                    refreshBorder(false);
                }
            });
        }

        private void refreshBorder(boolean focus) {
            Color line = error ? Skin.DANGER : focus ? Skin.BLUE_HOVER : Skin.BORDER;
            setBorder(new LineBorder(line, 1, true));
        }

        public void setError(boolean error) {
            this.error = error;
            refreshBorder(field.hasFocus());
        }

        public String getText() {
            return new String(field.getPassword());
        }

        public void setText(String text) {
            field.setText(text);
        }

        public void reveal(boolean show) {
            eye.setSelected(show);
            field.setEchoChar(show ? (char) 0 : echo);
            eye.repaint();
        }

        public void onChange(Runnable r) {
            field.getDocument().addDocumentListener(new SimpleDocListener(r));
        }

        public JPasswordField inner() {
            return field;
        }
    }

    public static final class SimpleDocListener implements javax.swing.event.DocumentListener {
        private final Runnable r;

        public SimpleDocListener(Runnable r) {
            this.r = r;
        }

        @Override
        public void insertUpdate(javax.swing.event.DocumentEvent e) {
            r.run();
        }

        @Override
        public void removeUpdate(javax.swing.event.DocumentEvent e) {
            r.run();
        }

        @Override
        public void changedUpdate(javax.swing.event.DocumentEvent e) {
            r.run();
        }
    }

    /** Génère un mot de passe aléatoire respectant les règles (lettres + au moins un chiffre). */
    public static String generatePassword() {
        String letters = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
        String digits = "23456789";
        int len = ValidationUtils.PASSWORD_MAX_LENGTH;
        char[] out = new char[len];
        for (int i = 0; i < len; i++) {
            out[i] = letters.charAt(RANDOM.nextInt(letters.length()));
        }
        for (int k = 0; k < 2 && k < len; k++) {
            out[RANDOM.nextInt(len)] = digits.charAt(RANDOM.nextInt(digits.length()));
        }
        boolean hasDigit = false;
        for (char c : out) if (Character.isDigit(c)) hasDigit = true;
        if (!hasDigit) out[0] = digits.charAt(0);
        boolean hasLetter = false;
        for (char c : out) if (Character.isLetter(c)) hasLetter = true;
        if (!hasLetter) out[len - 1] = 'K';
        return new String(out);
    }

    // =====================================================================
    //  JAUGE DE ROBUSTESSE
    // =====================================================================

    public static final class StrengthBar extends JComponent {

        private int level; // 0 à 3
        private String label = " ";

        public StrengthBar() {
            setPreferredSize(new Dimension(100, 22));
        }

        public void update(String pw) {
            if (pw == null || pw.isEmpty()) {
                level = 0;
                label = " ";
            } else {
                int score = 0;
                if (pw.length() >= ValidationUtils.PASSWORD_MIN_LENGTH) score++;
                if (pw.chars().anyMatch(Character::isUpperCase) && pw.chars().anyMatch(Character::isLowerCase)) score++;
                if (pw.chars().anyMatch(Character::isDigit)) score++;
                if (pw.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) score++;
                level = score <= 1 ? 1 : score <= 3 ? 2 : 3;
                if (ValidationUtils.passwordError(pw) != null) level = 1;
                label = level == 1 ? "Faible" : level == 2 ? "Correct" : "Fort";
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color on = level == 1 ? Skin.DANGER : level == 2 ? Skin.AMBER : Skin.GREEN;
            int segW = (getWidth() - 70 - 8) / 3;
            for (int i = 0; i < 3; i++) {
                g2.setColor(i < level ? on : Skin.BORDER);
                g2.fillRoundRect(i * (segW + 4), 8, segW, 6, 6, 6);
            }
            g2.setFont(Skin.font(Font.BOLD, 11));
            g2.setColor(level == 0 ? Skin.MUTED : on);
            g2.drawString(label, getWidth() - 62, 14);
            g2.dispose();
        }
    }

    // =====================================================================
    //  CARTE DE STATISTIQUE
    // =====================================================================

    public static final class StatCard extends Skin.Card {

        private final JLabel value = new JLabel("0");

        public StatCard(String title, String caption, Color accent) {
            super(new BorderLayout(), new Color(19, 29, 50, 235), Skin.BORDER, 18);
            setBorder(new EmptyBorder(14, 18, 14, 18));

            JLabel t = new JLabel(title);
            t.setFont(Skin.font(Font.BOLD, 12));
            t.setForeground(Skin.MUTED);

            value.setFont(Skin.font(Font.BOLD, 30));
            value.setForeground(accent);

            JLabel c = new JLabel(caption);
            c.setFont(Skin.font(Font.PLAIN, 11));
            c.setForeground(Skin.MUTED);

            JPanel box = new JPanel();
            box.setOpaque(false);
            box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
            box.add(t);
            box.add(value);
            box.add(c);
            add(box, BorderLayout.CENTER);

            JPanel bar = new JPanel();
            bar.setBackground(accent);
            bar.setPreferredSize(new Dimension(4, 10));
            bar.putClientProperty("skin.skip", Boolean.TRUE);
            add(bar, BorderLayout.WEST);
            ((BorderLayout) getLayout()).setHgap(14);
        }

        public void setValue(int v) {
            value.setText(String.valueOf(v));
        }
    }

    // =====================================================================
    //  LIBELLÉS
    // =====================================================================

    public static JLabel label(String text, int style, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Skin.font(style, size));
        l.setForeground(color);
        return l;
    }

    public static JLabel errorLabel() {
        JLabel l = label(" ", Font.PLAIN, 11, Skin.DANGER);
        l.setBorder(new EmptyBorder(3, 2, 0, 0));
        return l;
    }

    /** Étiquette + champ + message d'erreur empilés verticalement. */
    public static JPanel fieldBlock(String title, JComponent field, JLabel error) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel l = label(title, Font.BOLD, 12, Skin.GOLD);
        l.setBorder(new EmptyBorder(0, 2, 5, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        error.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(field);
        p.add(error);
        p.setBorder(new EmptyBorder(0, 0, 6, 0));
        return p;
    }

    public static void showError(JLabel label, String message) {
        label.setText(message == null ? " " : message);
    }

    // =====================================================================
    //  FENÊTRE DE DIALOGUE ARRONDIE
    // =====================================================================

    /**
     * Crée une fenêtre modale sans bordure système, aux coins arrondis,
     * déplaçable, fermée par Échap ou par la croix.
     */
    public static JDialog dialog(Component owner, String title, String subtitle, JComponent body, int width) {

        Window win = owner == null ? null : SwingUtilities.getWindowAncestor(owner);
        if (win == null && owner instanceof Window w) win = w;

        JDialog d = new JDialog(win, title, Dialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);
        d.setBackground(new Color(0, 0, 0, 0));

        Skin.Card card = new Skin.Card(new BorderLayout(), new Color(13, 21, 38), Skin.BORDER, 24);
        card.setBorder(new EmptyBorder(18, 24, 20, 24));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(0, 0, 14, 0));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel t = label(title, Font.BOLD, 19, Skin.GOLD);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(t);
        if (subtitle != null) {
            JLabel s = label(subtitle, Font.PLAIN, 12, Skin.MUTED);
            s.setBorder(new EmptyBorder(3, 0, 0, 0));
            s.setAlignmentX(Component.LEFT_ALIGNMENT);
            titles.add(s);
        }

        JButton close = new JButton("✕");
        close.putClientProperty("skin.skip", Boolean.TRUE);
        close.setFocusable(false);
        close.setContentAreaFilled(false);
        close.setBorderPainted(false);
        close.setOpaque(false);
        close.setForeground(Skin.MUTED);
        close.setFont(Skin.font(Font.BOLD, 15));
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> d.dispose());
        close.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                close.setForeground(Skin.DANGER);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                close.setForeground(Skin.MUTED);
            }
        });

        head.add(titles, BorderLayout.CENTER);
        head.add(close, BorderLayout.EAST);

        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);

        Point[] origin = new Point[1];
        MouseAdapter drag = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                origin[0] = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (origin[0] == null) return;
                Point p = d.getLocation();
                d.setLocation(p.x + e.getX() - origin[0].x, p.y + e.getY() - origin[0].y);
            }
        };
        head.addMouseListener(drag);
        head.addMouseMotionListener(drag);

        JPanel root = new JPanel(new BorderLayout());
        root.setOpaque(false);
        root.setBorder(new EmptyBorder(0, 0, 0, 0));
        root.add(card, BorderLayout.CENTER);
        d.setContentPane(root);

        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        d.pack();
        d.setSize(new Dimension(width, d.getHeight()));
        d.setLocationRelativeTo(owner);
        return d;
    }

    public static JPanel buttonRow(JComponent... buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(12, 0, 0, 0));
        for (JComponent b : buttons) row.add(b);
        return row;
    }

    public static void message(Component owner, String title, String text, boolean error) {
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JLabel l = new JLabel("<html><div style='width:300px'>" + escape(text) + "</div></html>");
        l.setFont(Skin.font(Font.PLAIN, 13));
        l.setForeground(Skin.TEXT);
        body.add(l, BorderLayout.CENTER);

        JDialog d = dialog(owner, title, null, body, 420);
        Btn ok = new Btn("OK", error ? Skin.DANGER : Skin.BLUE);
        ok.addActionListener(e -> d.dispose());
        body.add(buttonRow(ok), BorderLayout.SOUTH);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.getRootPane().setDefaultButton(ok);
        d.setVisible(true);
    }

    /** Question Oui / Non au style Tawkit. */
    public static boolean confirm(Component owner, String title, String text, String yesLabel, Color yesColor) {
        boolean[] result = {false};
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JLabel l = new JLabel("<html><div style='width:320px'>" + escape(text) + "</div></html>");
        l.setFont(Skin.font(Font.PLAIN, 13));
        l.setForeground(Skin.TEXT);
        body.add(l, BorderLayout.CENTER);

        JDialog d = dialog(owner, title, null, body, 440);
        Btn no = new Btn("Annuler", new Color(70, 84, 112));
        Btn yes = new Btn(yesLabel, yesColor);
        no.addActionListener(e -> d.dispose());
        yes.addActionListener(e -> {
            result[0] = true;
            d.dispose();
        });
        body.add(buttonRow(no, yes), BorderLayout.SOUTH);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.getRootPane().setDefaultButton(yes);
        d.setVisible(true);
        return result[0];
    }

    /** Libellé lisible d'une action du journal d'audit. */
    public static String actionLabel(String action) {
        if (action == null) return "";
        return switch (action) {
            case "LOGIN_OK" -> "Connexion";
            case "LOGIN_FAILED" -> "Échec de connexion";
            case "LOGIN_REFUSED" -> "Connexion refusée";
            case "LOGIN_BLOCKED" -> "Connexion bloquée";
            case "PASSWORD_CHANGED" -> "Mot de passe modifié";
            case "SUPERADMIN_CREATE" -> "Création d'un super admin";
            case "SUPERADMIN_UPDATE" -> "Modification d'un super admin";
            case "SUPERADMIN_ACTIVATE" -> "Activation d'un compte";
            case "SUPERADMIN_DEACTIVATE" -> "Désactivation d'un compte";
            case "SUPERADMIN_PASSWORD_RESET" -> "Réinitialisation de mot de passe";
            case "PROFILE_UPDATE" -> "Profil modifié";
            default -> {
                String t = action.replace('_', ' ').toLowerCase(Locale.ROOT);
                yield Character.toUpperCase(t.charAt(0)) + t.substring(1);
            }
        };
    }

    public static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
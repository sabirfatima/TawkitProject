package ma.tawkit.ui.user.tasbih;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

/**
 * Full Tasbih page: one counter per dhikr (kept even after closing the application),
 * a goal per dhikr with rounds, a box with today's statistics, undo, a big round button
 * and the keyboard (space = count, backspace = undo).
 * The page title is shown by the top bar of UserFrame, so there is no title here.
 */
public class TasbihPanel extends BasePanel {

    private record Dhikr(String i18nKey, String arabic, int defaultTarget) { }

    private static final Dhikr[] DHIKRS = {
            new Dhikr("user.dashboard.tasbih.subhanallah",   "سُبْحَانَ ٱللَّٰهِ", 33),
            new Dhikr("user.dashboard.tasbih.alhamdulillah", "ٱلْحَمْدُ لِلَّٰهِ", 33),
            new Dhikr("user.dashboard.tasbih.allahuakbar",   "ٱللَّٰهُ أَكْبَرُ", 33),
            new Dhikr("user.dashboard.tasbih.lailaha",       "لَا إِلَٰهَ إِلَّا ٱللَّٰهُ", 100),
            new Dhikr("user.dashboard.tasbih.astaghfirullah", "أَسْتَغْفِرُ ٱللَّٰهَ", 100),
            new Dhikr("user.dashboard.tasbih.salawat",       "ٱللَّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", 100)
    };
    private static final Integer[] TARGETS = {33, 99, 100, 500, 1000};
    private static final String PREF_NODE = "ma/tawkit/tasbih";

    @SuppressWarnings("unused")
    private final Consumer<String> pageNavigator;   // kept so UserFrame does not change

    private final int[] counts = new int[DHIKRS.length];
    private final int[] targets = new int[DHIKRS.length];
    private int current = 0;
    private boolean updating = false;
    private String todayDate = "";    // day to which todayTotal belongs
    private final int[] todayCounts = new int[DHIKRS.length];   // recited today, per dhikr
    private Timer dayWatcher;                                    // resets the statistics at midnight

    private final JPanel card = new Card(480);

    // today's statistics box
    private final JPanel statsCard = new Card(310);
    private final JLabel statsTitle = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel statsDate = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel statsTotal = new JLabel("0", SwingConstants.CENTER);
    private final JLabel statsTotalText = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel statsGoals = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel[] statNames = new JLabel[DHIKRS.length];
    private final JLabel[] statValues = new JLabel[DHIKRS.length];
    private final JProgressBar[] statBars = new JProgressBar[DHIKRS.length];
    private final JComboBox<String> dhikrCombo = new JComboBox<>();
    private final JLabel arabicLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel countLabel = new JLabel("0", SwingConstants.CENTER);
    private final JLabel roundLabel = new JLabel(" ", SwingConstants.CENTER);
    private final PlusButton plusButton = new PlusButton();
    private final JProgressBar progressBar = new JProgressBar(0, 33);
    private final JLabel goalLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel targetLabel = new JLabel();
    private final JComboBox<Integer> targetCombo = new JComboBox<>(TARGETS);
    private final JButton undoButton = new JButton();
    private final JButton resetButton = new JButton();
    private final JLabel hintLabel = new JLabel(" ", SwingConstants.CENTER);

    public TasbihPanel(Consumer<String> pageNavigator) {
        this.pageNavigator = pageNavigator;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(16, 24, 16, 24));

        loadState();
        buildUI();
        refreshTexts();
    }

    // ------------------------------------------------------------------ card painted by hand

    private static class Card extends JPanel {
        private final int minWidth;

        Card(int minWidth) {
            this.minWidth = minWidth;
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(Math.max(minWidth, d.width), d.height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 26, 26);
            g2.setColor(ThemeManager.getColor("surface"));
            g2.fill(shape);
            g2.setColor(ThemeManager.getColor("border"));
            g2.draw(shape);
            g2.dispose();
        }
    }

    /** Keeps the card centred, and lets it scroll when the window is too small. */
    private static class CenterPanel extends JPanel implements Scrollable {
        CenterPanel() {
            super(new GridBagLayout());
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return 100; }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() != null && getParent().getWidth() >= getPreferredSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
        }
    }

    /** Big round "+" button. */
    private static class PlusButton extends JButton {
        PlusButton() {
            Dimension size = new Dimension(130, 130);
            setPreferredSize(size);
            setMinimumSize(size);
            setMaximumSize(size);         // without this, BoxLayout squeezes the button
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);          // so the space bar keeps counting
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int size = Math.min(getWidth(), getHeight()) - 8;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            Color base = ThemeManager.getColor("primary");
            Color fill = getModel().isPressed() ? base.darker()
                    : getModel().isRollover() ? base.brighter() : base;

            g2.setColor(new Color(0, 0, 0, 50));
            g2.fill(new Ellipse2D.Double(x + 2, y + 5, size, size));
            g2.setColor(fill);
            g2.fill(new Ellipse2D.Double(x, y, size, size));
            g2.setColor(new Color(245, 218, 150));
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Double(x + 5, y + 5, size - 10, size - 10));

            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            int arm = size / 6;
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(Math.max(4f, size / 20f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - arm, cy, cx + arm, cy);
            g2.drawLine(cx, cy - arm, cx, cy + arm);
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ UI

    private void buildUI() {
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(20, 34, 18, 34));

        dhikrCombo.setFont(new Font("SansSerif", Font.BOLD, 14));
        dhikrCombo.setPreferredSize(new Dimension(360, 34));
        dhikrCombo.setMaximumSize(new Dimension(420, 34));
        dhikrCombo.addActionListener(e -> {
            if (updating) return;
            int idx = dhikrCombo.getSelectedIndex();
            if (idx >= 0) selectDhikr(idx);
            requestFocusInWindow();       // so the space bar counts again
        });

        arabicLabel.setFont(new Font("Serif", Font.PLAIN, 38));
        countLabel.setFont(new Font("SansSerif", Font.BOLD, 60));
        roundLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));

        plusButton.addActionListener(e -> increment());

        progressBar.setStringPainted(false);
        progressBar.setBorderPainted(false);
        progressBar.setPreferredSize(new Dimension(360, 8));
        progressBar.setMaximumSize(new Dimension(420, 8));

        goalLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        hintLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));

        targetLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        targetCombo.setSelectedItem(targets[current]);
        targetCombo.addActionListener(e -> {
            if (updating || targetCombo.getSelectedItem() == null) return;
            targets[current] = (Integer) targetCombo.getSelectedItem();
            save("target_" + current, targets[current]);
            showCurrent();
            requestFocusInWindow();
        });

        undoButton.setFocusable(false);
        undoButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        undoButton.addActionListener(e -> undo());

        resetButton.setFocusable(false);
        resetButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        resetButton.addActionListener(e -> confirmReset());

        JPanel bottomRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        bottomRow.setOpaque(false);
        bottomRow.add(targetLabel);
        bottomRow.add(targetCombo);
        bottomRow.add(undoButton);
        bottomRow.add(resetButton);

        for (JComponent c : new JComponent[]{dhikrCombo, arabicLabel, countLabel, roundLabel,
                plusButton,                progressBar, goalLabel, bottomRow, hintLabel}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        card.add(dhikrCombo);
        card.add(Box.createVerticalStrut(12));
        card.add(arabicLabel);
        card.add(countLabel);
        card.add(roundLabel);
        card.add(Box.createVerticalStrut(12));
        card.add(progressBar);
        card.add(Box.createVerticalStrut(6));
        card.add(goalLabel);
        card.add(Box.createVerticalStrut(12));
        card.add(plusButton);
        card.add(Box.createVerticalStrut(12));
        card.add(bottomRow);
        card.add(Box.createVerticalStrut(8));
        card.add(hintLabel);

        CenterPanel holder = new CenterPanel();
        buildStatsCard();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        holder.add(card, gbc);
        gbc.fill = GridBagConstraints.VERTICAL;     // same height as the counter card
        gbc.insets = new Insets(0, 16, 0, 0);
        holder.add(statsCard, gbc);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        add(scroll, BorderLayout.CENTER);

        // "released" = one count per press, even if the key is held down
        bindKey("released SPACE", "tasbihCount", this::increment);
        bindKey("released BACK_SPACE", "tasbihUndo", this::undo);

        setFocusable(true);
    }

    private void buildStatsCard() {
        statsCard.setLayout(new BoxLayout(statsCard, BoxLayout.Y_AXIS));
        statsCard.setBorder(new EmptyBorder(20, 22, 18, 22));

        statsTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        statsDate.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statsTotal.setFont(new Font("SansSerif", Font.BOLD, 40));
        statsTotalText.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statsGoals.setFont(new Font("SansSerif", Font.BOLD, 13));

        for (JLabel l : new JLabel[]{statsTitle, statsDate, statsTotal, statsTotalText, statsGoals}) {
            l.setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        statsCard.add(statsTitle);
        statsCard.add(statsDate);
        statsCard.add(Box.createVerticalStrut(8));
        statsCard.add(statsTotal);
        statsCard.add(statsTotalText);
        statsCard.add(Box.createVerticalStrut(6));
        statsCard.add(statsGoals);
        statsCard.add(Box.createVerticalStrut(14));

        for (int i = 0; i < DHIKRS.length; i++) {
            statNames[i] = new JLabel();
            statValues[i] = new JLabel();
            statBars[i] = new JProgressBar();
            statBars[i].setBorderPainted(false);
            statBars[i].setPreferredSize(new Dimension(100, 5));

            JPanel row = new JPanel(new BorderLayout(8, 3));
            row.setOpaque(false);
            row.add(statNames[i], BorderLayout.LINE_START);
            row.add(statValues[i], BorderLayout.LINE_END);
            row.add(statBars[i], BorderLayout.SOUTH);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            row.setAlignmentX(Component.CENTER_ALIGNMENT);

            statsCard.add(row);
            statsCard.add(Box.createVerticalStrut(9));
        }
        statsCard.add(Box.createVerticalGlue());
    }

    private void bindKey(String key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    // ------------------------------------------------------------------ state

    private Preferences prefs() {
        return Preferences.userRoot().node(PREF_NODE);
    }

    private void loadState() {
        for (int i = 0; i < DHIKRS.length; i++) {
            counts[i] = 0;
            targets[i] = DHIKRS[i].defaultTarget();
        }
        try {
            Preferences p = prefs();
            for (int i = 0; i < DHIKRS.length; i++) {
                counts[i] = Math.max(0, p.getInt("count_" + i, 0));
                int t = p.getInt("target_" + i, DHIKRS[i].defaultTarget());
                targets[i] = t > 0 ? t : DHIKRS[i].defaultTarget();
            }
            int last = p.getInt("last", 0);
            current = (last >= 0 && last < DHIKRS.length) ? last : 0;
            todayDate = p.get("today_date", "");
            for (int i = 0; i < DHIKRS.length; i++) {
                todayCounts[i] = Math.max(0, p.getInt("today_" + i, 0));
            }
        } catch (Exception e) {
            System.err.println("TasbihPanel: lecture du compteur impossible : " + e.getMessage());
        }
    }

    private void save(String key, int value) {
        try {
            prefs().putInt(key, value);
        } catch (Exception e) {
            System.err.println("TasbihPanel: sauvegarde impossible : " + e.getMessage());
        }
    }

    private void selectDhikr(int idx) {
        current = idx;
        save("last", idx);
        updating = true;
        targetCombo.setSelectedItem(targets[current]);
        updating = false;
        showCurrent();
    }

    /** Empties today's statistics when the date changes. */
    private void checkNewDay() {
        String now = LocalDate.now().toString();
        if (now.equals(todayDate)) return;
        todayDate = now;
        try {
            prefs().put("today_date", todayDate);
        } catch (Exception e) {
            System.err.println("TasbihPanel: sauvegarde impossible : " + e.getMessage());
        }
        for (int i = 0; i < DHIKRS.length; i++) {
            todayCounts[i] = 0;
            save("today_" + i, 0);
        }
    }

    private void increment() {
        if (counts[current] == Integer.MAX_VALUE) return;
        checkNewDay();
        counts[current]++;
        todayCounts[current]++;
        save("count_" + current, counts[current]);
        save("today_" + current, todayCounts[current]);
        showCurrent();
    }

    private void undo() {
        if (counts[current] == 0) return;
        checkNewDay();
        counts[current]--;
        todayCounts[current] = Math.max(0, todayCounts[current] - 1);
        save("count_" + current, counts[current]);
        save("today_" + current, todayCounts[current]);
        showCurrent();
    }

    private void confirmReset() {
        int result = JOptionPane.showConfirmDialog(
                this,
                I18n.get("user", "user.dashboard.tasbih.reset.confirm"),
                I18n.get("user", "user.dashboard.tasbih.reset"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (result == JOptionPane.YES_OPTION) {
            counts[current] = 0;
            save("count_" + current, 0);
            showCurrent();
        }
        requestFocusInWindow();
    }

    // ------------------------------------------------------------------ display

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private void showCurrent() {
        checkNewDay();
        int target = Math.max(1, targets[current]);
        int count = counts[current];
        int value = count == 0 ? 0 : (count - 1) % target + 1;     // position in the round
        int round = count == 0 ? 1 : (count - 1) / target + 1;
        boolean reached = count > 0 && value == target;

        arabicLabel.setText(DHIKRS[current].arabic());
        countLabel.setText(String.valueOf(count));
        roundLabel.setText(tr("Tour ", "Round ", "الدورة ") + round);

        progressBar.setMaximum(target);
        progressBar.setValue(value);

        String prefix = reached
                ? tr("Objectif atteint : ", "Goal reached: ", "تم بلوغ الهدف : ")
                : I18n.get("user", "user.dashboard.tasbih.goal") + " : ";
        goalLabel.setText(prefix + value + " / " + target);
        goalLabel.setForeground(ThemeManager.getColor(reached ? "primary" : "text"));
        undoButton.setEnabled(count > 0);
        showStats();
    }

    /** Fills today's statistics box. "Reset" does not erase these numbers. */
    private void showStats() {
        Locale loc = Locale.forLanguageTag(I18n.getCurrentLanguage());
        statsTitle.setText(tr("Statistiques du jour", "Today's statistics", "إحصائيات اليوم"));
        statsDate.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", loc)));

        long total = 0;
        int reached = 0;
        for (int i = 0; i < DHIKRS.length; i++) {
            int target = Math.max(1, targets[i]);
            int done = todayCounts[i];
            total += done;
            if (done >= target) reached++;

            statNames[i].setText(I18n.get("user", DHIKRS[i].i18nKey()));
            statNames[i].setFont(new Font("SansSerif", i == current ? Font.BOLD : Font.PLAIN, 13));
            statValues[i].setText(done + " / " + target);
            statValues[i].setFont(new Font("SansSerif", Font.BOLD, 13));
            statValues[i].setForeground(ThemeManager.getColor(done >= target ? "primary" : "text"));
            statBars[i].setMaximum(target);
            statBars[i].setValue(Math.min(done, target));
        }
        statsTotal.setText(String.valueOf(total));
        statsTotalText.setText(tr("récitations aujourd'hui", "recitations today", "ذكر اليوم"));
        statsGoals.setText(tr("Objectifs atteints : ", "Goals reached: ", "الأهداف المحققة : ")
                + reached + " / " + DHIKRS.length);
    }

    public void refreshTexts() {
        updating = true;
        dhikrCombo.removeAllItems();
        for (Dhikr d : DHIKRS) {
            dhikrCombo.addItem(I18n.get("user", d.i18nKey()));
        }
        dhikrCombo.setSelectedIndex(current);
        targetCombo.setSelectedItem(targets[current]);

        targetLabel.setText(tr("Objectif :", "Goal :", "الهدف :"));
        undoButton.setText(tr("Annuler -1", "Undo -1", "تراجع -1"));
        resetButton.setText(tr("Réinitialiser", "Reset", "إعادة تعيين"));
        hintLabel.setText(tr("Espace : compter   |   Retour arrière : annuler",
                "Space: count   |   Backspace: undo",
                "المسافة: عدّ   |   مفتاح المسح: تراجع"));
        updating = false;

        applyColors();
        showCurrent();
    }

    private void applyColors() {
        Color text = ThemeManager.getColor("text");
        Color primary = ThemeManager.getColor("primary");
        Color dim = new Color(text.getRed(), text.getGreen(), text.getBlue(), 200);

        arabicLabel.setForeground(primary);
        countLabel.setForeground(text);
        roundLabel.setForeground(dim);
        targetLabel.setForeground(text);
        hintLabel.setForeground(dim);

        statsTitle.setForeground(text);
        statsDate.setForeground(dim);
        statsTotal.setForeground(primary);
        statsTotalText.setForeground(dim);
        statsGoals.setForeground(text);
        for (int i = 0; i < DHIKRS.length; i++) {
            statNames[i].setForeground(text);
            statBars[i].setForeground(primary);
            statBars[i].setBackground(ThemeManager.getColor("border"));
        }

        progressBar.setForeground(primary);
        progressBar.setBackground(ThemeManager.getColor("border"));
        ThemeManager.styleButton(undoButton);
        ThemeManager.styleButton(resetButton);
        styleCombo(dhikrCombo);
        styleCombo(targetCombo);

        card.repaint();
        statsCard.repaint();
        plusButton.repaint();
    }

    /** Visible arrow and theme colours for a drop-down list. */
    private void styleCombo(JComboBox<?> combo) {
        Color surface = ThemeManager.getColor("surface");
        Color text = ThemeManager.getColor("text");
        Color primary = ThemeManager.getColor("primary");

        DefaultListCellRenderer renderer = new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                boolean highlight = selected && index >= 0;
                setBackground(highlight ? primary : surface);
                setForeground(highlight ? Color.WHITE : text);
                setBorder(new EmptyBorder(3, 8, 3, 8));
                return this;
            }
        };

        combo.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                return new BasicArrowButton(SwingConstants.SOUTH, primary, primary, Color.WHITE, primary);
            }

            // The default painting puts a light grey box behind the selected value.
            @Override
            public void paintCurrentValue(Graphics g, Rectangle r, boolean hasFocus) {
                Component c = renderer.getListCellRendererComponent(
                        listBox, comboBox.getSelectedItem(), -1, false, false);
                c.setFont(comboBox.getFont());
                currentValuePane.paintComponent(g, c, comboBox, r.x, r.y, r.width, r.height, false);
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle r, boolean hasFocus) {
                g.setColor(surface);
                g.fillRect(r.x, r.y, r.width, r.height);
            }
        });
        combo.setBackground(surface);
        combo.setForeground(text);
        combo.setBorder(BorderFactory.createLineBorder(primary));
        combo.setRenderer(renderer);
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        applyColors();
        showCurrent();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
        if (dayWatcher == null) {
            dayWatcher = new Timer(30_000, e -> {
                if (!LocalDate.now().toString().equals(todayDate)) showCurrent();
            });
        }
        dayWatcher.start();
    }

    @Override
    public void removeNotify() {
        if (dayWatcher != null) dayWatcher.stop();
        super.removeNotify();
    }
}
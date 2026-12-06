package ma.tawkit.ui.user.dashboard;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.base.BasePanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.geom.Ellipse2D;

public class TasbihCard extends BasePanel {

    // Constantes statiques : disponibles dès la création du combo.
    private static final Color COMBO_BG = new Color(30, 55, 45);
    private static final Color ARROW_COLOR = new Color(245, 218, 150);
    private static final Color BUTTON_GREEN = new Color(28, 105, 72);

    private final JLabel headerTitle = new JLabel("", SwingConstants.CENTER);

    // Le combo garde sa flèche visible même après un changement de thème.
    private final JComboBox<String> dhikrCombo = new JComboBox<>() {
        @Override
        public void updateUI() {
            super.updateUI();
            setUI(new BasicComboBoxUI() {
                @Override
                protected JButton createArrowButton() {
                    BasicArrowButton arrow = new BasicArrowButton(
                            BasicArrowButton.SOUTH,
                            COMBO_BG,
                            COMBO_BG,
                            ARROW_COLOR,
                            COMBO_BG
                    );
                    arrow.setBorder(BorderFactory.createEmptyBorder());
                    return arrow;
                }
            });
        }
    };

    private final JLabel currentCountLabel = new JLabel("0", SwingConstants.CENTER);
    // Le bouton garde son cercle vert même après un changement de thème :
    // updateComponentTreeUI() remet l'UI par défaut, donc on réapplique la nôtre à chaque updateUI().
        // Le cercle est dessiné par le bouton lui-même : aucun changement de thème ne peut l'effacer.
    private final JButton incrementBtn = new JButton("+") {
        @Override
        public void updateUI() {
            super.updateUI();
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight());
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            g2.setColor(new Color(0, 0, 0, 45));
            g2.fill(new Ellipse2D.Double(x + 2, y + 3, size - 4, size - 4));

            g2.setColor(getModel().isPressed() ? BUTTON_GREEN.darker() : BUTTON_GREEN);
            g2.fill(new Ellipse2D.Double(x + 2, y + 2, size - 4, size - 4));

            g2.setColor(new Color(255, 230, 165, 150));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new Ellipse2D.Double(x + 3, y + 3, size - 6, size - 6));

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int textX = (getWidth() - fm.stringWidth("+")) / 2;
            int textY = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(Color.WHITE);
            g2.drawString("+", textX, textY);

            g2.dispose();
        }
    };
    private final JProgressBar progressBar = new JProgressBar(0, 33);
    private final JLabel goalLabel = new JLabel("0 / 33", SwingConstants.CENTER);
    private final JButton resetBtn = new JButton("\u21BA");

    private int count = 0;
    private int target = 33;

    private final Color gold = new Color(245, 218, 150);
    private final Color brightGold = new Color(255, 230, 165);
    private final Color green = BUTTON_GREEN;

    public TasbihCard() {
        setLayout(new BorderLayout(0, 7));
        setOpaque(false);
        setBorder(new EmptyBorder(5, 5, 5, 5));

        buildUI();
        refreshTexts();
    }

    private void buildUI() {
        JPanel topRow = new JPanel(new BorderLayout(4, 0));
        topRow.setOpaque(false);

        headerTitle.setFont(new Font("SansSerif", Font.BOLD, 13));
        headerTitle.setForeground(gold);

        resetBtn.setFont(new Font("SansSerif", Font.BOLD, 16));
        resetBtn.setForeground(Color.WHITE);
        resetBtn.setContentAreaFilled(false);
        resetBtn.setFocusPainted(false);
        resetBtn.setBorder(new EmptyBorder(2, 6, 2, 6));
        resetBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        resetBtn.setToolTipText("R\u00e9initialiser");
        resetBtn.addActionListener(e -> confirmReset());

        topRow.add(headerTitle, BorderLayout.CENTER);
        topRow.add(resetBtn, BorderLayout.LINE_END);

        add(topRow, BorderLayout.NORTH);

        // Combo : suit la largeur de la carte
        dhikrCombo.setFont(new Font("SansSerif", Font.BOLD, 11));
        dhikrCombo.setPreferredSize(new Dimension(120, 28));
        dhikrCombo.setMinimumSize(new Dimension(60, 28));

        populateDhikrList();
        dhikrCombo.addActionListener(e -> updateTargetBasedOnDhikr());

        currentCountLabel.setFont(new Font("SansSerif", Font.BOLD, 29));
        currentCountLabel.setForeground(brightGold);

        incrementBtn.setFont(new Font("SansSerif", Font.BOLD, 22));
        incrementBtn.setForeground(Color.WHITE);
        incrementBtn.setBackground(green);
        incrementBtn.setFocusPainted(false);
        incrementBtn.setBorderPainted(false);
        incrementBtn.setContentAreaFilled(false);
        incrementBtn.setOpaque(false);
        incrementBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        incrementBtn.setPreferredSize(new Dimension(68, 68));
        incrementBtn.setMinimumSize(new Dimension(56, 56));
        incrementBtn.addActionListener(e -> increment());

        progressBar.setValue(0);
        progressBar.setStringPainted(false);
        progressBar.setBorderPainted(false);
        progressBar.setPreferredSize(new Dimension(100, 6));
        progressBar.setMinimumSize(new Dimension(40, 6));
        progressBar.setForeground(new Color(220, 185, 105));
        progressBar.setBackground(new Color(255, 255, 255, 65));

        goalLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        goalLabel.setForeground(new Color(225, 230, 220));

        // Bloc regroupe et centre verticalement :
        // combo, compteur, bouton, barre et objectif restent ensemble.
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridy = 0;
        gbc.weighty = 1.0;
        center.add(spacer(), gbc);

        gbc.gridy = 1;
        gbc.weighty = 0.0;
        gbc.insets = new Insets(0, 6, 0, 6);
        center.add(dhikrCombo, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(6, 0, 0, 0);
        center.add(currentCountLabel, gbc);

        gbc.gridy = 3;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(4, 0, 0, 0);
        center.add(incrementBtn, gbc);

        gbc.gridy = 4;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(12, 6, 0, 6);
        center.add(progressBar, gbc);

        gbc.gridy = 5;
        gbc.insets = new Insets(4, 0, 0, 0);
        center.add(goalLabel, gbc);

        gbc.gridy = 6;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 0, 0);
        center.add(spacer(), gbc);

        add(center, BorderLayout.CENTER);
    }

    /** Dessine le bouton "+" comme un cercle vert. */
    private static class CircleButtonUI extends BasicButtonUI {
        @Override
        public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int size = Math.min(c.getWidth(), c.getHeight());
            int x = (c.getWidth() - size) / 2;
            int y = (c.getHeight() - size) / 2;

            g2.setColor(new Color(0, 0, 0, 45));
            g2.fill(new Ellipse2D.Double(x + 2, y + 3, size - 4, size - 4));

            g2.setColor(BUTTON_GREEN);
            g2.fill(new Ellipse2D.Double(x + 2, y + 2, size - 4, size - 4));

            g2.setColor(new Color(255, 230, 165, 150));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new Ellipse2D.Double(x + 3, y + 3, size - 6, size - 6));

            g2.setFont(c.getFont());
            FontMetrics fm = g2.getFontMetrics();
            String text = "+";
            int textX = (c.getWidth() - fm.stringWidth(text)) / 2;
            int textY = (c.getHeight() - fm.getHeight()) / 2 + fm.getAscent();

            g2.setColor(Color.WHITE);
            g2.drawString(text, textX, textY);

            g2.dispose();
        }
    }

    private JPanel spacer() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(1, 1));
        return p;
    }

    private void populateDhikrList() {
        dhikrCombo.removeAllItems();
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.subhanallah"));
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.alhamdulillah"));
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.allahuakbar"));
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.lailaha"));
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.astaghfirullah"));
        dhikrCombo.addItem(I18n.get("user", "user.dashboard.tasbih.salawat"));
    }

    private void updateTargetBasedOnDhikr() {
        int index = dhikrCombo.getSelectedIndex();
        target = (index == 3 || index == 4 || index == 5) ? 100 : 33;

        progressBar.setMaximum(target);
        updateProgress();
    }

    private void increment() {
        count++;
        currentCountLabel.setText(String.valueOf(count));
        updateProgress();

        if (count == target) {
            currentCountLabel.setForeground(brightGold);

            Timer flash = new Timer(500, event -> {
                currentCountLabel.setForeground(brightGold);
            });

            flash.setRepeats(false);
            flash.start();
        }
    }

    private void updateProgress() {
        int progressValue = count % target;

        if (progressValue == 0 && count > 0) {
            progressValue = target;
        }

        progressBar.setValue(progressValue);

        goalLabel.setText(
                count + " / " + target + " (" +
                        I18n.get("user", "user.dashboard.tasbih.goal") + ")"
        );
    }

    private void confirmReset() {
        int result = JOptionPane.showConfirmDialog(
                this,
                I18n.get("user", "user.dashboard.tasbih.reset.confirm"),
                I18n.get("user", "user.dashboard.tasbih.reset"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );

        if (result == JOptionPane.YES_OPTION) {
            count = 0;
            currentCountLabel.setText("0");
            currentCountLabel.setForeground(brightGold);
            updateProgress();
        }
    }

    public void refreshTexts() {
        headerTitle.setText(
                I18n.getCurrentLanguage().equals("ar")
                        ? I18n.get("user", "user.dashboard.tasbih.title")
                        : "TASBIH"
        );

        resetBtn.setText("\u21BA");

        int selectedIndex = dhikrCombo.getSelectedIndex();
        populateDhikrList();

        if (selectedIndex >= 0 && selectedIndex < dhikrCombo.getItemCount()) {
            dhikrCombo.setSelectedIndex(selectedIndex);
        }

        updateProgress();
        refreshColors();
    }

    private void refreshColors() {
        headerTitle.setForeground(gold);
        currentCountLabel.setForeground(brightGold);

        progressBar.setForeground(new Color(220, 185, 105));
        goalLabel.setForeground(new Color(225, 230, 220));

        resetBtn.setForeground(Color.WHITE);
        resetBtn.setContentAreaFilled(false);

        dhikrCombo.setForeground(Color.WHITE);
        dhikrCombo.setBackground(COMBO_BG);

        incrementBtn.repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        refreshColors();
    }
}
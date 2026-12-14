package ma.tawkit.ui.user.hadith;
// PEN-V2

import ma.tawkit.dao.HadithDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Hadith;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.function.Supplier;

public class HadithPanel extends BasePanel {

    private static final Font ARABIC_FONT = new Font("Traditional Arabic", Font.BOLD, 24);
    private static final Font TRANS_FONT = new Font("SansSerif", Font.ITALIC, 16);
    private static final int TEXT_WIDTH = 650;

    private final JLabel headerTitle = new JLabel();
    private final JButton nextHadithButton = new JButton();
    private final JButton penButton = new JButton();
    private boolean penOn = false;                       // highlighter pen
    private JScrollPane pageScroll;

    private final JPanel cardPanel = new JPanel();
    private final SelectableText arabicText = new SelectableText();
    private final SelectableText transText = new SelectableText();
    private final JLabel sourceLabel = new JLabel();

    private final HadithDao hadithDao = new HadithDao();
    private Hadith currentHadith;
    private String transLang = "fr";   // language of the translation currently displayed

    public HadithPanel() {
        setLayout(new BorderLayout(0, 20));
        setBorder(new EmptyBorder(25, 30, 25, 30));

        // Top Header
        JPanel topRow = new JPanel(new BorderLayout(15, 0));
        topRow.setOpaque(false);

        headerTitle.setFont(new Font("SansSerif", Font.BOLD, 24));
        headerTitle.setForeground(ThemeManager.getColor("text"));
        topRow.add(headerTitle, BorderLayout.WEST);

        nextHadithButton.setFocusPainted(false);
        nextHadithButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        ThemeManager.styleButton(nextHadithButton);
        nextHadithButton.addActionListener(e -> loadRandomHadith());
        penButton.setFocusPainted(false);
        penButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        penButton.setIcon(new PenIcon());
        penButton.setIconTextGap(8);
        penButton.addActionListener(e -> setPen(!penOn));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        buttons.setOpaque(false);
        buttons.add(penButton);
        buttons.add(nextHadithButton);
        topRow.add(buttons, BorderLayout.EAST);

        add(topRow, BorderLayout.NORTH);

        // Center Hadith Card
        cardPanel.setLayout(new BoxLayout(cardPanel, BoxLayout.Y_AXIS));
        cardPanel.setBackground(ThemeManager.getColor("surface"));
        cardPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(30, 35, 30, 35)
        ));

        JLabel quoteIcon = new JLabel("❝", SwingConstants.CENTER);
        quoteIcon.setFont(new Font("SansSerif", Font.BOLD, 36));
        quoteIcon.setForeground(ThemeManager.getColor("primary"));
        quoteIcon.setAlignmentX(Component.CENTER_ALIGNMENT);
        cardPanel.add(quoteIcon);
        cardPanel.add(Box.createVerticalStrut(15));

        cardPanel.add(arabicText);
        cardPanel.add(Box.createVerticalStrut(22));
        cardPanel.add(transText);
        cardPanel.add(Box.createVerticalStrut(25));

        sourceLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        sourceLabel.setForeground(ThemeManager.getColor("primary"));
        sourceLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        sourceLabel.setHorizontalAlignment(SwingConstants.CENTER);
        cardPanel.add(sourceLabel);

        JPanel centerWrapper = new CenterPanel();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        centerWrapper.add(cardPanel, gbc);

        pageScroll = new JScrollPane(centerWrapper);       // long hadiths can be scrolled
        pageScroll.setOpaque(false);
        pageScroll.getViewport().setOpaque(false);
        pageScroll.setBorder(null);
        pageScroll.getVerticalScrollBar().setUnitIncrement(18);
        pageScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(pageScroll, BorderLayout.CENTER);

        // Word definitions on selection (Arabic = "ar", translation = its own language)
        attachLookup(arabicText, () -> "ar");
        attachLookup(transText, () -> transLang);

        // Refresh when the user changes the translation in the settings screen
        HadithSettings.addListener(this::refreshTexts);

        loadRandomHadith();
        refreshTexts();
    }

    private void loadRandomHadith() {
        try {
            // À l'ouverture : le dernier ajouté ; le bouton « suivant » tire au hasard.
            Hadith h = currentHadith == null ? hadithDao.findLatest() : hadithDao.findRandom();
            if (h != null) {
                currentHadith = h;
            } else {
                java.util.List<Hadith> all = hadithDao.findAll();
                if (!all.isEmpty()) {
                    currentHadith = all.get(0);
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur chargement hadith : " + e.getMessage());
        }

        displayHadith();
    }

    /** Decides which translation to show, based on the setting (or the app language in AUTO mode). */
    private String resolveTranslation() {
        HadithSettings.Translation mode = HadithSettings.getTranslation();
        if (mode == HadithSettings.Translation.AUTO) {
            mode = switch (I18n.getCurrentLanguage()) {
                case "en" -> HadithSettings.Translation.EN;
                case "ar" -> HadithSettings.Translation.NONE;
                default -> HadithSettings.Translation.FR;
            };
        }
        Hadith h = currentHadith;
        if (mode == HadithSettings.Translation.EN && h.getTextEn() != null && !h.getTextEn().isBlank()) {
            transLang = "en";
            return h.getTextEn();
        }
        if (mode == HadithSettings.Translation.EN || mode == HadithSettings.Translation.FR) {
            transLang = "fr";           // EN falls back to FR when there is no English text
            return h.getTextFr();
        }
        return null;                    // NONE
    }

    private void displayHadith() {
        DefinitionPopup.hide();
        SwingUtilities.invokeLater(() -> pageScroll.getVerticalScrollBar().setValue(0));
        Color text = ThemeManager.getColor("text");

        if (currentHadith == null) {
            arabicText.setContent("لا توجد أحاديث متاحة حالياً.", ARABIC_FONT, text, true, TEXT_WIDTH);
            transText.setContent("Aucun hadith disponible.", TRANS_FONT, text, false, TEXT_WIDTH);
            sourceLabel.setText("");
            return;
        }

        arabicText.setContent(currentHadith.getTextAr(), ARABIC_FONT, text, true, TEXT_WIDTH);

        String trans = resolveTranslation();
        boolean hasTrans = trans != null && !trans.isBlank();
        transText.setVisible(hasTrans);
        if (hasTrans) {
            transText.setContent("« " + trans + " »", TRANS_FONT, text, false, TEXT_WIDTH);
        }

        String src = currentHadith.getSource();
        if (src != null && !src.isBlank()) {
            sourceLabel.setText(I18n.get("user", "user.hadith.source") + " : " + src);
        } else {
            sourceLabel.setText("");
        }

        cardPanel.revalidate();
        cardPanel.repaint();
    }

    /** With the pen on, each highlighted word or sentence shows its definition under it. */
    private void attachLookup(SelectableText t, Supplier<String> textLang) {
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (!penOn || !SwingUtilities.isLeftMouseButton(e)) return;

                int start = t.getSelectionStart();
                int end = t.getSelectionEnd();
                int[] range = null;
                if (start == end) {                      // simple click
                    int pos = t.positionAt(e.getPoint());
                    if (pos < 0) {
                        DefinitionPopup.hide();
                        return;
                    }
                    range = t.highlightAt(pos);          // click on a mark: show it again
                    start = end = pos;
                }
                String content = t.plainText();
                if (range == null) range = SelectableText.wordBounds(content, start, end);
                if (range == null) return;
                t.highlight(range[0], range[1]);

                String ui = I18n.getCurrentLanguage();
                DefinitionPopup.show(t, range[0], range[1], content.substring(range[0], range[1]),
                        textLang.get(), ui);
            }
        });
    }

    private void setPen(boolean on) {
        penOn = on;
        if (on) HadithSettings.setDefinitionsEnabled(true);
        if (!on) {
            DefinitionPopup.hide();
            arabicText.clearHighlights();
            transText.clearHighlights();
        }
        updatePenButton();
    }

    private void updatePenButton() {
        penButton.setText(penOn
                ? tr("Surligneur : activé", "Highlighter: on", "قلم التظليل: مفعل")
                : tr("Surligneur", "Highlighter", "قلم التظليل"));
        ThemeManager.styleButton(penButton);
        penButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(penOn ? new Color(255, 196, 0) : ThemeManager.getColor("primary"), 2),
                new EmptyBorder(5, 12, 5, 12)));
    }

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    public void refreshTexts() {
        headerTitle.setText(I18n.get("user", "user.hadith"));
        nextHadithButton.setText("↻ " + I18n.get("user", "user.hadith.next"));
        ThemeManager.styleButton(nextHadithButton);

        updatePenButton();

        displayHadith();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        headerTitle.setForeground(ThemeManager.getColor("text"));
        cardPanel.setBackground(ThemeManager.getColor("surface"));
        cardPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(30, 35, 30, 35)
        ));
        sourceLabel.setForeground(ThemeManager.getColor("primary"));
        ThemeManager.styleButton(nextHadithButton);
        updatePenButton();
        displayHadith();
    }

    /** Centres the card, as wide as the page, with vertical scrolling when it is too tall. */
    private static class CenterPanel extends JPanel implements Scrollable {
        CenterPanel() {
            super(new GridBagLayout());
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return 120; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
        }
    }

    /** Small drawing of a highlighter pen. */
    private static class PenIcon implements Icon {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 18; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            g2.setColor(new Color(255, 196, 0));
            g2.fillRect(1, 15, 16, 3);                                      // the yellow line
            g2.fillPolygon(new int[]{3, 6, 9, 5}, new int[]{13, 8, 11, 13}, 4);   // the tip
            g2.setColor(Color.WHITE);
            g2.fillPolygon(new int[]{6, 13, 16, 9}, new int[]{8, 1, 4, 11}, 4);   // the body
            g2.dispose();
        }
    }
}
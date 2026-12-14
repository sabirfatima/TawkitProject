
package ma.tawkit.ui.user.dashboard;

import ma.tawkit.dao.HadithDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Hadith;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.user.UserSettings;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.sql.SQLException;
import java.util.function.Consumer;

public class HadithHighlightCard extends BasePanel {

    private static final Color GOLD = new Color(245, 218, 150);
    private static final Color SOFT_WHITE = new Color(220, 225, 215);
    private static final Color TRANSLATION_COLOR =
            new Color(235, 238, 230);

    // Texte arabe de secours : "Les actes ne valent que par les intentions"
    private static final String FALLBACK_ARABIC =
            "\u0625\u0650\u0646\u0651\u064E\u0645\u064E\u0627 "
                    + "\u0627\u0644\u0652\u0623\u064E\u0639\u0652\u0645\u064E\u0627\u0644\u064F "
                    + "\u0628\u0650\u0627\u0644\u0646\u0651\u0650\u064A\u0651\u064E\u0627\u062A\u0650 "
                    + "\u0648\u064E\u0625\u0650\u0646\u0651\u064E\u0645\u064E\u0627 "
                    + "\u0644\u0650\u0643\u064F\u0644\u0651\u0650 "
                    + "\u0627\u0645\u0652\u0631\u0650\u0626\u064D "
                    + "\u0645\u064E\u0627 \u0646\u064E\u0648\u064E\u0649";

    private static final String ARABIC_FONT_FAMILY =
            findArabicFontFamily();

    private final JLabel headerTitle =
            new JLabel("", SwingConstants.CENTER);

    private final JLabel sourceBadge =
            new JLabel("", SwingConstants.CENTER);

    private final WrappingTextPane arabicPane =
            new WrappingTextPane();

    private final WrappingTextPane translationPane =
            new WrappingTextPane();

    private final HadithDao hadithDao = new HadithDao();
    private final Consumer<String> pageNavigator;

    private Hadith currentHadith;

    // Change de hadith toutes les 15 secondes.
        private final Timer rotationTimer = new Timer(UserSettings.getQuoteSeconds(15) * 1000, e -> {
        loadRandomHadith();
        displayHadith();
        revalidate();
        repaint();
    });

    public HadithHighlightCard(Consumer<String> pageNavigator) {
        this.pageNavigator = pageNavigator;

        setLayout(new BorderLayout(0, 5));
        setOpaque(false);
        setBorder(new EmptyBorder(5, 12, 5, 12));

        buildUI();
        loadRandomHadith();
        refreshTexts();
    }

    private static String findArabicFontFamily() {
        try {
            String[] names = GraphicsEnvironment
                    .getLocalGraphicsEnvironment()
                    .getAvailableFontFamilyNames();

            for (String name : names) {
                if ("Traditional Arabic".equalsIgnoreCase(name)) {
                    return name;
                }
            }
        } catch (Exception ignored) {
        }

        return "Arial";
    }

    private void buildUI() {
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        headerTitle.setFont(
                new Font("SansSerif", Font.BOLD, 16)
        );
        headerTitle.setForeground(GOLD);
        headerTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        sourceBadge.setFont(
                new Font("SansSerif", Font.PLAIN, 12)
        );
        sourceBadge.setForeground(SOFT_WHITE);
        sourceBadge.setAlignmentX(Component.CENTER_ALIGNMENT);

        header.add(headerTitle);
        header.add(Box.createVerticalStrut(3));
        header.add(sourceBadge);

        add(header, BorderLayout.NORTH);

        arabicPane.setComponentOrientation(
                ComponentOrientation.RIGHT_TO_LEFT
        );

        // Contenu centré verticalement.
        JPanel content = new JPanel(new GridBagLayout());
        content.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridy = 0;
        gbc.weighty = 1.0;
        content.add(spacer(), gbc);

        gbc.gridy = 1;
        gbc.weighty = 0.0;
        content.add(arabicPane, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(8, 0, 0, 0);
        content.add(translationPane, gbc);

        gbc.gridy = 3;
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        content.add(spacer(), gbc);

        add(content, BorderLayout.CENTER);
    }

    private JPanel spacer() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(1, 1));
        return panel;
    }

    private void loadRandomHadith() {
        try {
            // Sélectionne un hadith adapté à la carte du dashboard.
            // Au premier affichage : le dernier ajouté ; ensuite la rotation est aléatoire.
            Hadith hadith = currentHadith == null
                    ? hadithDao.findLatestForDashboard()
                    : hadithDao.findRandomForDashboard();

            if (hadith != null) {
                currentHadith = hadith;
            }
        } catch (SQLException e) {
            System.err.println(
                    "HadithHighlightCard: Erreur chargement : "
                            + e.getMessage()
            );
        }
    }

    private void displayHadith() {
        String lang = I18n.getCurrentLanguage();

        String arabic;
        String translation;
        String source;

        if (currentHadith == null) {
            arabic = FALLBACK_ARABIC;
            source = "Al-Bukhari";

            if ("en".equals(lang)) {
                translation =
                        "Actions are judged by intentions, and every person "
                                + "will receive according to what they intended.";
            } else if ("ar".equals(lang)) {
                translation = "";
            } else {
                translation =
                        "Les actes ne valent que par leurs intentions.";
            }
        } else {
            arabic = currentHadith.getTextAr() != null
                    ? currentHadith.getTextAr()
                    : "";

            String french = currentHadith.getTextFr();
            String english = currentHadith.getTextEn();

            switch (lang) {
                case "en" -> {
                    translation = english;

                    if (translation == null
                            || translation.isBlank()) {
                        translation = french;
                    }
                }

                case "ar" -> translation = "";

                default -> {
                    // En français, utiliser le français si disponible.
                    // Sinon, afficher l'anglais comme solution de secours.
                    translation = french;

                    if (translation == null
                            || translation.isBlank()) {
                        translation = english;
                    }
                }
            }

            source = currentHadith.getSource() != null
                    ? currentHadith.getSource()
                    : "";

            if (currentHadith.getNumber() != null
                    && currentHadith.getNumber() > 0) {
                source += " \u2022 "
                        + currentHadith.getNumber();
            }

            if (source.isBlank()) {
                source = "Hadith";
            }
        }

        sourceBadge.setText(source);

        // Taille adaptée à la longueur du texte arabe.
        int arabicSize = arabic.length() <= 120
                ? 23
                : (arabic.length() <= 250 ? 20 : 17);

        arabicPane.setCenteredText(
                arabic,
                new Font(
                        ARABIC_FONT_FAMILY,
                        Font.BOLD,
                        arabicSize
                ),
                Color.WHITE
        );

        if (translation != null
                && !translation.isBlank()) {

            int translationSize =
                    translation.length() <= 160
                            ? 14
                            : 12;

            translationPane.setCenteredText(
                    "\u00ab\u00a0" + translation + "\u00a0\u00bb",
                    new Font(
                            "SansSerif",
                            Font.ITALIC,
                            translationSize
                    ),
                    TRANSLATION_COLOR
            );

            translationPane.setVisible(true);
        } else {
            translationPane.setCenteredText(
                    "",
                    new Font(
                            "SansSerif",
                            Font.ITALIC,
                            14
                    ),
                    TRANSLATION_COLOR
            );

            translationPane.setVisible(false);
        }
    }

    // Démarre le timer lorsque la carte est ajoutée à l'interface.
    @Override
    public void addNotify() {
        super.addNotify();
        rotationTimer.start();
    }

    // Arrête le timer lorsque la carte est retirée de l'interface.
    @Override
    public void removeNotify() {
        rotationTimer.stop();
        super.removeNotify();
    }

    public void refreshTexts() {
        headerTitle.setText(
                I18n.get(
                        "user",
                        "user.dashboard.hadith.title"
                ).toUpperCase()
        );

        displayHadith();
        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();

        headerTitle.setForeground(GOLD);
        sourceBadge.setForeground(SOFT_WHITE);

        displayHadith();
        repaint();
    }

    /**
     * Zone de texte transparente et centrée,
     * avec retour automatique à la ligne.
     */
    private static class WrappingTextPane
            extends JTextPane {

        WrappingTextPane() {
            setEditable(false);
            setFocusable(false);
            setOpaque(false);
            setBackground(new Color(0, 0, 0, 0));
            setBorder(null);
        }

        void setCenteredText(
                String text,
                Font font,
                Color color
        ) {
            setFont(font);
            setForeground(color);
            setText(text);

            StyledDocument doc = getStyledDocument();

            SimpleAttributeSet paragraph =
                    new SimpleAttributeSet();

            StyleConstants.setAlignment(
                    paragraph,
                    StyleConstants.ALIGN_CENTER
            );

            doc.setParagraphAttributes(
                    0,
                    doc.getLength() + 1,
                    paragraph,
                    false
            );

            SimpleAttributeSet chars =
                    new SimpleAttributeSet();

            StyleConstants.setFontFamily(
                    chars,
                    font.getFamily()
            );

            StyleConstants.setFontSize(
                    chars,
                    font.getSize()
            );

            StyleConstants.setBold(
                    chars,
                    font.isBold()
            );

            StyleConstants.setItalic(
                    chars,
                    font.isItalic()
            );

            StyleConstants.setForeground(
                    chars,
                    color
            );

            doc.setCharacterAttributes(
                    0,
                    doc.getLength(),
                    chars,
                    false
            );

            revalidate();
        }

        @Override
        public Dimension getPreferredSize() {
            Container parent = getParent();

            if (parent != null
                    && parent.getWidth() > 0) {

                setSize(
                        parent.getWidth(),
                        Short.MAX_VALUE
                );

                return new Dimension(
                        parent.getWidth(),
                        super.getPreferredSize().height
                );
            }

            return super.getPreferredSize();
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(
                    1,
                    super.getMinimumSize().height
            );
        }
    }
}

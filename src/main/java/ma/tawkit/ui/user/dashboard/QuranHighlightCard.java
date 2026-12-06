package ma.tawkit.ui.user.dashboard;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AyahDao;
import ma.tawkit.dao.SurahDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Ayah;
import ma.tawkit.model.Surah;
import ma.tawkit.model.UserPreference;
import ma.tawkit.ui.base.BasePanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public class QuranHighlightCard extends BasePanel {

    private static final Color GOLD = new Color(245, 218, 150);
    private static final Color SOFT_WHITE = new Color(220, 225, 215);
    private static final Color TRANSLATION_COLOR = new Color(235, 238, 230);

    private static final String DEFAULT_MODE = "RANDOM";
    private static final int DEFAULT_SECONDS = 15;
    private static final int MIN_SECONDS = 5;

    private static final String FALLBACK_ARABIC =
            "\u0628\u0650\u0633\u0652\u0645\u0650 "
                    + "\u0627\u0644\u0644\u0651\u064E\u0647\u0650 "
                    + "\u0627\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 "
                    + "\u0627\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650";

    private static final String ARABIC_FONT_FAMILY = findArabicFontFamily();

    private final JLabel headerTitle = new JLabel("", SwingConstants.CENTER);
    private final JLabel surahRefBadge = new JLabel("", SwingConstants.CENTER);

    private final WrappingTextPane arabicPane = new WrappingTextPane();
    private final WrappingTextPane translationPane = new WrappingTextPane();

    private final SurahDao surahDao = new SurahDao();
    private final AyahDao ayahDao = new AyahDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();

    private Surah currentSurah;
    private Ayah currentAyah;
    private String translationText = "";
    private String translationLang = "";

    private String quoteMode = DEFAULT_MODE;
    private int quoteSeconds = DEFAULT_SECONDS;

    private List<Surah> allSurahs = new ArrayList<>();
    private List<Ayah> surahAyahs = new ArrayList<>();

    private final Random random = new Random();

    private final Timer rotationTimer =
            new Timer(DEFAULT_SECONDS * 1000, e -> showNextVerse());

    public QuranHighlightCard(Consumer<String> pageNavigator) {
        setLayout(new BorderLayout(0, 5));
        setOpaque(false);
        setBorder(new EmptyBorder(5, 12, 5, 12));

        buildUI();
        loadVerseData();

        rotationTimer.setDelay(quoteSeconds * 1000);
        rotationTimer.setInitialDelay(quoteSeconds * 1000);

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
        // Quran card title
        headerTitle.setFont(new Font("SansSerif", Font.BOLD, 17));
        headerTitle.setForeground(GOLD);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        headerTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        header.add(headerTitle);

        add(header, BorderLayout.NORTH);

        // Surah name and ayah reference in the CENTER of the card
        surahRefBadge.setFont(new Font("SansSerif", Font.BOLD, 16));
        surahRefBadge.setForeground(GOLD);
        surahRefBadge.setAlignmentX(Component.CENTER_ALIGNMENT);

        arabicPane.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);

        JPanel content = new JPanel(new GridBagLayout());
        content.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Flexible space above the Quran content
        gbc.gridy = 0;
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        content.add(spacer(), gbc);

        // Surah name and reference
        gbc.gridy = 1;
        gbc.weighty = 0.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        content.add(surahRefBadge, gbc);

        // Arabic ayah
        gbc.gridy = 2;
        gbc.insets = new Insets(6, 0, 0, 0);
        content.add(arabicPane, gbc);

        // Translation
        gbc.gridy = 3;
        gbc.insets = new Insets(8, 0, 0, 0);
        content.add(translationPane, gbc);

        // Flexible space below the Quran content
        gbc.gridy = 4;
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

    // ---------------------------------------------------------
    // Load Quran data
    // ---------------------------------------------------------

    private void loadVerseData() {
        User user = SessionManager.getCurrentUser();

        int surahId = 1;
        int ayahNum = 1;

        try {
            if (user != null) {
                UserPreference pref = prefDao.findById(user.id());

                if (pref != null) {
                    readRotationSettings(pref);

                    if (pref.getLastSurah() != null
                            && pref.getLastSurah() > 0) {

                        surahId = pref.getLastSurah();

                        if (pref.getLastAyah() != null
                                && pref.getLastAyah() > 0) {
                            ayahNum = pref.getLastAyah();
                        }
                    }
                }
            }

            allSurahs = new ArrayList<>(surahDao.findAll());
            allSurahs.sort(Comparator.comparingInt(Surah::getId));

            currentSurah = surahDao.findById(surahId);

            if (currentSurah == null && !allSurahs.isEmpty()) {
                currentSurah = allSurahs.get(0);
            }

            if (currentSurah != null) {
                loadAyahsOf(currentSurah);

                if (!surahAyahs.isEmpty()) {
                    final int targetNum = ayahNum;

                    currentAyah = surahAyahs.stream()
                            .filter(a -> a.getNumber() == targetNum)
                            .findFirst()
                            .orElse(surahAyahs.get(0));
                }
            }

            loadTranslation();

        } catch (SQLException e) {
            System.err.println(
                    "QuranHighlightCard: Error loading Quran: "
                            + e.getMessage()
            );
        }
    }

    private void readRotationSettings(UserPreference pref) {
        String mode = pref.getQuoteMode();

        if (mode != null && !mode.isBlank()) {
            quoteMode = mode.trim().toUpperCase();
        }

        int seconds = pref.getQuoteDurationSec();

        if (seconds > 0) {
            quoteSeconds = Math.max(MIN_SECONDS, seconds);
            rotationTimer.setDelay(quoteSeconds * 1000);
        }
    }

    private void loadAyahsOf(Surah surah) throws SQLException {
        surahAyahs = new ArrayList<>(
                ayahDao.findBySurah(surah.getId())
        );

        surahAyahs.sort(Comparator.comparingInt(Ayah::getNumber));
    }

    private void loadTranslation() throws SQLException {
        translationText = "";
        translationLang = I18n.getCurrentLanguage();

        if (currentAyah == null) {
            return;
        }

        String lang = I18n.getCurrentLanguage();

        // En arabe, le texte arabe suffit : pas de traduction sur le dashboard.
        if ("ar".equals(lang)) {
            return;
        }

        String translation =
                ayahDao.findTranslation(currentAyah.getId(), lang);

        if (translation == null && !"fr".equals(lang)) {
            translation =
                    ayahDao.findTranslation(currentAyah.getId(), "fr");
        }

        translationText =
                translation != null ? translation : "";
    }

    // ---------------------------------------------------------
    // Automatic verse rotation
    // ---------------------------------------------------------

    private void showNextVerse() {
        if (currentSurah == null || allSurahs.isEmpty()) {
            return;
        }

        try {
            if ("SEQUENTIAL".equals(quoteMode)) {
                pickNextInOrder();
            } else {
                pickRandom();
            }

            loadTranslation();
            refreshTexts();

        } catch (SQLException e) {
            System.err.println(
                    "QuranHighlightCard: Error rotating ayah: "
                            + e.getMessage()
            );
        }
    }

    private int indexOfCurrentAyah() {
        if (currentAyah == null) {
            return -1;
        }

        for (int i = 0; i < surahAyahs.size(); i++) {
            if (surahAyahs.get(i).getId() == currentAyah.getId()) {
                return i;
            }
        }

        return -1;
    }

    private int indexOfCurrentSurah() {
        if (currentSurah == null) {
            return -1;
        }

        for (int i = 0; i < allSurahs.size(); i++) {
            if (allSurahs.get(i).getId() == currentSurah.getId()) {
                return i;
            }
        }

        return -1;
    }

    private void pickNextInOrder() throws SQLException {
        int index = indexOfCurrentAyah();

        if (index >= 0 && index + 1 < surahAyahs.size()) {
            currentAyah = surahAyahs.get(index + 1);
            return;
        }

        int start = indexOfCurrentSurah();

        if (start < 0) {
            start = 0;
        }

        for (int step = 1; step <= allSurahs.size(); step++) {
            Surah candidate =
                    allSurahs.get((start + step) % allSurahs.size());

            loadAyahsOf(candidate);

            if (!surahAyahs.isEmpty()) {
                currentSurah = candidate;
                currentAyah = surahAyahs.get(0);
                return;
            }
        }

        loadAyahsOf(currentSurah);
    }

    private void pickRandom() throws SQLException {
        final int maxAttempts = 8;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            Surah candidate =
                    allSurahs.get(random.nextInt(allSurahs.size()));

            loadAyahsOf(candidate);

            if (surahAyahs.isEmpty()) {
                continue;
            }

            Ayah candidateAyah =
                    surahAyahs.get(random.nextInt(surahAyahs.size()));

            boolean same = currentAyah != null
                    && candidateAyah.getId() == currentAyah.getId();

            if (same && attempt < maxAttempts - 1) {
                continue;
            }

            currentSurah = candidate;
            currentAyah = candidateAyah;
            return;
        }

        loadAyahsOf(currentSurah);
    }

    // ---------------------------------------------------------
    // Display
    // ---------------------------------------------------------

    private String getCurrentSurahName() {
        if (currentSurah == null) {
            return "Al-Fatiha";
        }

        String language = I18n.getCurrentLanguage();

        String name = switch (language) {
            case "ar" -> currentSurah.getNameAr();
            case "en" -> currentSurah.getNameEn();
            default -> currentSurah.getNameFr();
        };

        // If the selected language name is empty, try other names.
        if (name == null || name.isBlank()) {
            name = currentSurah.getNameEn();
        }

        if (name == null || name.isBlank()) {
            name = currentSurah.getNameFr();
        }

        if (name == null || name.isBlank()) {
            name = currentSurah.getNameAr();
        }

        if (name == null || name.isBlank()) {
            name = "Surah " + currentSurah.getId();
        }

        return name.trim();
    }

    public void refreshTexts() {
        headerTitle.setText(
                I18n.get("user", "user.dashboard.quran.title")
                        .toUpperCase()
        );

        // Si la langue a changé depuis le dernier chargement, on recharge la traduction.
        if (!I18n.getCurrentLanguage().equals(translationLang)) {
            try {
                loadTranslation();
            } catch (SQLException e) {
                System.err.println(
                        "QuranHighlightCard: Error loading translation: "
                                + e.getMessage()
                );
            }
        }

        boolean arabicUi = "ar".equals(I18n.getCurrentLanguage());

        String arabic;
        String translation;

        if (currentSurah != null && currentAyah != null) {
            String surahName = getCurrentSurahName();

            surahRefBadge.setText(
                    surahName
                            + "  \u2022  "
                            + currentSurah.getId()
                            + ":"
                            + currentAyah.getNumber()
            );

            arabic = currentAyah.getTextAr() != null
                    ? currentAyah.getTextAr()
                    : "";

            translation = translationText.isBlank()
                    ? ""
                    : "\u00ab\u00a0"
                            + translationText
                            + "\u00a0\u00bb";

        } else {
            surahRefBadge.setText("Al-Fatiha  \u2022  1:1");
            arabic = FALLBACK_ARABIC;

            translation = arabicUi
                    ? ""
                    : I18n.get(
                            "user",
                            "user.dashboard.quran.default_verse"
                    );
        }

        int arabicSize = arabic.length() <= 80
                ? 29
                : (arabic.length() <= 160
                ? 25
                : (arabic.length() <= 300 ? 21 : 18));

        arabicPane.setCenteredText(
                arabic,
                new Font(
                        ARABIC_FONT_FAMILY,
                        Font.BOLD,
                        arabicSize
                ),
                Color.WHITE
        );

        if (translation != null && !translation.isBlank()) {
            int translationSize = translation.length() <= 120
                    ? 16
                    : (translation.length() <= 250 ? 14 : 12);

            translationPane.setCenteredText(
                    translation,
                    new Font(
                            "SansSerif",
                            Font.PLAIN,
                            translationSize
                    ),
                    TRANSLATION_COLOR
            );

            translationPane.setVisible(true);

        } else {
            translationPane.setCenteredText(
                    "",
                    new Font("SansSerif", Font.PLAIN, 16),
                    TRANSLATION_COLOR
            );

            translationPane.setVisible(false);
        }

        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();

        headerTitle.setForeground(GOLD);
        surahRefBadge.setForeground(GOLD);

        refreshTexts();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        rotationTimer.start();
    }

    @Override
    public void removeNotify() {
        rotationTimer.stop();
        super.removeNotify();
    }

    // ---------------------------------------------------------
    // Wrapping text pane
    // ---------------------------------------------------------

    private static class WrappingTextPane extends JTextPane {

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

            StyledDocument document = getStyledDocument();

            SimpleAttributeSet paragraph =
                    new SimpleAttributeSet();

            StyleConstants.setAlignment(
                    paragraph,
                    StyleConstants.ALIGN_CENTER
            );

            document.setParagraphAttributes(
                    0,
                    document.getLength() + 1,
                    paragraph,
                    false
            );

            SimpleAttributeSet characters =
                    new SimpleAttributeSet();

            StyleConstants.setFontFamily(
                    characters,
                    font.getFamily()
            );

            StyleConstants.setFontSize(
                    characters,
                    font.getSize()
            );

            StyleConstants.setBold(
                    characters,
                    font.isBold()
            );

            StyleConstants.setItalic(
                    characters,
                    font.isItalic()
            );

            StyleConstants.setForeground(
                    characters,
                    color
            );

            document.setCharacterAttributes(
                    0,
                    document.getLength(),
                    characters,
                    false
            );

            revalidate();
        }

        @Override
        public Dimension getPreferredSize() {
            Container parent = getParent();

            if (parent != null && parent.getWidth() > 0) {
                setSize(parent.getWidth(), Short.MAX_VALUE);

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
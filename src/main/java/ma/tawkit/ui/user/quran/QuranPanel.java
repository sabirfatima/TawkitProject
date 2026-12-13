package ma.tawkit.ui.user.quran;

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
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.audio.ReciterBar;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Quran page. By default the surah is shown as one continuous Arabic text.
 * When a translation is chosen (page settings button), each verse is followed by its translation.
 */
public class QuranPanel extends BasePanel {

    private static final String PREF_NODE = "ma/tawkit/quran";
    private static final String PREF_KEY = "translation";
    private static final String NONE = "none";   // continuous Arabic text
    private static final String APP = "app";     // follow the application language

    private final JLabel headerTitle = new JLabel();
    private final JLabel surahLabel = new JLabel();
    private final JComboBox<SurahItem> surahComboBox = new JComboBox<>();
    private final JLabel surahInfoLabel = new JLabel();
    private final JButton settingsButton = new JButton();
    private final JPopupMenu settingsMenu = new JPopupMenu();
    private final Map<String, JRadioButtonMenuItem> modeItems = new LinkedHashMap<>();
    private final JTextPane textPane = new JTextPane();
    private final JScrollPane scrollPane = new JScrollPane(textPane);

    private final SurahDao surahDao = new SurahDao();
    private final AyahDao ayahDao = new AyahDao();
    private final UserPreferenceDao prefDao = new UserPreferenceDao();

    private final ReciterBar reciterBar = new ReciterBar(() -> this.currentSurah);
    private boolean updatingCombo = false;
    private Surah currentSurah;
    private String translationMode = NONE;

    private List<Verse> verses = new ArrayList<>();
    private String shownKey = "";            // surah + language currently loaded or loading
    private String message = null;           // shown instead of the verses (loading, error...)
    private SwingWorker<List<Verse>, Void> loader;

    private record Verse(int number, String arabic, String translation) { }

    private record SurahItem(Surah surah) {
        @Override
        public String toString() {
            if (surah == null) return "-";
            String lang = I18n.getCurrentLanguage();
            String name = switch (lang) {
                case "ar" -> surah.getNameAr();
                case "en" -> surah.getNameEn() + " (" + surah.getNameAr() + ")";
                default -> surah.getNameFr() + " (" + surah.getNameAr() + ")";
            };
            return surah.getId() + ". " + name;
        }
    }

    public QuranPanel() {
        setLayout(new BorderLayout(0, 16));
        setBorder(new EmptyBorder(25, 30, 25, 30));

        // Header
        JPanel topPanel = new JPanel(new BorderLayout(0, 8));
        topPanel.setOpaque(false);

        JPanel row1 = new JPanel(new BorderLayout(15, 0));
        row1.setOpaque(false);

        headerTitle.setFont(new Font("SansSerif", Font.BOLD, 24));
        row1.add(headerTitle, BorderLayout.WEST);

        JPanel selectorPanel = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        selectorPanel.setOpaque(false);
        surahLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        selectorPanel.add(surahLabel);
        selectorPanel.add(surahComboBox);
        selectorPanel.add(settingsButton);
        row1.add(selectorPanel, BorderLayout.EAST);

        surahInfoLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        topPanel.add(row1, BorderLayout.NORTH);
        topPanel.add(surahInfoLabel, BorderLayout.SOUTH);
        add(topPanel, BorderLayout.NORTH);

        // Text
        textPane.setEditable(false);
        textPane.setMargin(new Insets(20, 30, 20, 30));
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scrollPane, BorderLayout.CENTER);
        add(reciterBar, BorderLayout.SOUTH);

        loadMode();
        buildSettingsMenu();

        surahComboBox.addActionListener(e -> {
            if (updatingCombo) return;
            SurahItem item = (SurahItem) surahComboBox.getSelectedItem();
            if (item != null && item.surah() != null) {
                reciterBar.stop();
                currentSurah = item.surah();
                updateSurahInfo();
                loadVerses();
                saveLastReadSurah(currentSurah.getId());
            }
        });

        loadSurahs();
        refreshTexts();
    }

    // ------------------------------------------------------------------ page settings

    private void buildSettingsMenu() {
        ButtonGroup group = new ButtonGroup();
        for (String mode : new String[]{NONE, APP, "fr", "en"}) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem();
            item.setSelected(mode.equals(translationMode));
            item.addActionListener(e -> setMode(mode));
            group.add(item);
            modeItems.put(mode, item);
            settingsMenu.add(item);
            if (mode.equals(NONE)) settingsMenu.addSeparator();
        }
        settingsButton.setFocusPainted(false);
        settingsButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        settingsButton.addActionListener(e ->
                settingsMenu.show(settingsButton, 0, settingsButton.getHeight()));
    }

    private void loadMode() {
        try {
            String saved = Preferences.userRoot().node(PREF_NODE).get(PREF_KEY, NONE);
            translationMode = List.of(NONE, APP, "fr", "en").contains(saved) ? saved : NONE;
        } catch (Exception e) {
            System.err.println("QuranPanel : lecture des paramètres impossible : " + e.getMessage());
        }
    }

    private void setMode(String mode) {
        translationMode = mode;
        try {
            Preferences.userRoot().node(PREF_NODE).put(PREF_KEY, mode);
        } catch (Exception e) {
            System.err.println("QuranPanel : sauvegarde des paramètres impossible : " + e.getMessage());
        }
        loadVerses();
    }

    /** Language of the translation to show, or null for the continuous Arabic text. */
    private String translationLanguage() {
        String lang = APP.equals(translationMode) ? I18n.getCurrentLanguage() : translationMode;
        return (NONE.equals(lang) || "ar".equals(lang)) ? null : lang;
    }

    // ------------------------------------------------------------------ data

    private void loadSurahs() {
        try {
            List<Surah> surahs = surahDao.findAll();
            updatingCombo = true;
            surahComboBox.removeAllItems();

            int initialSurahId = 1;
            User user = SessionManager.getCurrentUser();
            if (user != null) {
                UserPreference p = prefDao.findById(user.id());
                if (p != null && p.getLastSurah() != null && p.getLastSurah() > 0) {
                    initialSurahId = p.getLastSurah();
                }
            }

            SurahItem selectedItem = null;
            for (Surah s : surahs) {
                SurahItem item = new SurahItem(s);
                surahComboBox.addItem(item);
                if (s.getId() == initialSurahId) {
                    selectedItem = item;
                }
            }

            if (selectedItem != null) {
                surahComboBox.setSelectedItem(selectedItem);
                currentSurah = selectedItem.surah();
            } else if (!surahs.isEmpty()) {
                currentSurah = surahs.get(0);
                surahComboBox.setSelectedIndex(0);
            } else {
                message = tr("Aucune sourate trouvée.", "No surah found.", "لا توجد سور.");
            }
        } catch (SQLException e) {
            message = tr("Erreur lors du chargement des sourates.", "Could not load the surahs.", "تعذر تحميل السور.");
            System.err.println("Erreur chargement sourates : " + e.getMessage());
        } finally {
            updatingCombo = false;
        }
    }

    /** Reads the verses in the background so the window does not freeze on long surahs. */
    private void loadVerses() {
        if (currentSurah == null) {
            render();
            return;
        }
        final int surahId = currentSurah.getId();
        final String lang = translationLanguage();
        final String key = surahId + ":" + lang;
        if (key.equals(shownKey)) return;          // already loaded
        shownKey = key;

        if (loader != null) loader.cancel(false);
        verses = new ArrayList<>();
        message = tr("Chargement...", "Loading...", "جار التحميل...");
        render();

        loader = new SwingWorker<>() {
            @Override
            protected List<Verse> doInBackground() throws Exception {
                List<Verse> result = new ArrayList<>();
                for (Ayah ayah : ayahDao.findBySurah(surahId)) {
                    if (isCancelled()) break;
                    String translation = null;
                    if (lang != null) {
                        translation = ayahDao.findTranslation(ayah.getId(), lang);
                    }
                    result.add(new Verse(ayah.getNumber(), ayah.getTextAr(), translation));
                }
                return result;
            }

            @Override
            protected void done() {
                if (isCancelled() || loader != this) return;   // an older request
                try {
                    verses = get();
                    message = verses.isEmpty()
                            ? tr("Aucun verset disponible.", "No verse available.", "لا توجد آيات.") : null;
                } catch (Exception e) {
                    shownKey = "";                              // allow a new try
                    message = tr("Erreur lors du chargement des versets.",
                            "Could not load the verses.", "تعذر تحميل الآيات.");
                    System.err.println("Erreur chargement versets : " + e.getMessage());
                }
                render();
            }
        };
        loader.execute();
    }

    // ------------------------------------------------------------------ display

    private void render() {
        StyledDocument doc = new DefaultStyledDocument();
        Color text = ThemeManager.getColor("text");
        Color primary = ThemeManager.getColor("primary");

        try {
            if (message != null) {
                append(doc, message, style("SansSerif", 15, text), paragraph(StyleConstants.ALIGN_CENTER, 0.2f, 20));
            } else if (translationLanguage() == null) {
                // continuous text: one single paragraph
                SimpleAttributeSet arabic = style(arabicFont(), 30, text);
                SimpleAttributeSet marker = style(arabicFont(), 24, primary);
                for (Verse v : verses) {
                    doc.insertString(doc.getLength(), v.arabic().strip(), arabic);
                    doc.insertString(doc.getLength(), marker(v.number()), marker);
                    doc.insertString(doc.getLength(), " ", arabic);
                }
                doc.setParagraphAttributes(0, doc.getLength(),
                        paragraph(StyleConstants.ALIGN_RIGHT, 0.25f, 0), false);
            } else {
                // each verse followed by its translation
                SimpleAttributeSet arabic = style(arabicFont(), 28, text);
                SimpleAttributeSet marker = style(arabicFont(), 22, primary);
                SimpleAttributeSet translated = style("SansSerif", 15, text);
                for (Verse v : verses) {
                    int start = doc.getLength();
                    doc.insertString(start, v.arabic().strip(), arabic);
                    doc.insertString(doc.getLength(), marker(v.number()), marker);
                    doc.insertString(doc.getLength(), "\n", arabic);
                    doc.setParagraphAttributes(start, doc.getLength() - start - 1,
                            paragraph(StyleConstants.ALIGN_RIGHT, 0.15f, 4), false);

                    String t = (v.translation() == null || v.translation().isBlank())
                            ? tr("Traduction non disponible.", "Translation not available.", "الترجمة غير متوفرة.")
                            : v.translation().strip();
                    append(doc, v.number() + ".  " + t, translated,
                            paragraph(StyleConstants.ALIGN_LEFT, 0.15f, 26));
                }
            }
        } catch (BadLocationException e) {
            System.err.println("QuranPanel : affichage impossible : " + e.getMessage());
        }

        textPane.setDocument(doc);
        textPane.setCaretPosition(0);
    }

    private static void append(StyledDocument doc, String s, SimpleAttributeSet chars,
                               SimpleAttributeSet para) throws BadLocationException {
        int start = doc.getLength();
        doc.insertString(start, s + "\n", chars);
        doc.setParagraphAttributes(start, s.length(), para, false);
    }

    private static SimpleAttributeSet style(String font, int size, Color color) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setFontFamily(a, font);
        StyleConstants.setFontSize(a, size);
        StyleConstants.setForeground(a, color);
        return a;
    }

    private static SimpleAttributeSet paragraph(int alignment, float lineSpacing, float spaceBelow) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setAlignment(a, alignment);
        StyleConstants.setLineSpacing(a, lineSpacing);
        StyleConstants.setSpaceBelow(a, spaceBelow);
        return a;
    }

    /** First installed font able to draw every character of the surah. */
    private String arabicFont() {
        StringBuilder sample = new StringBuilder("\uFD3F\u0661\uFD3E");
        for (Verse v : verses) sample.append(v.arabic().strip());
        for (String name : new String[]{"Amiri Quran", "Amiri", "KFGQPC Uthmanic Script HAFS",
                "Traditional Arabic", "Sakkal Majalla", "Arial"}) {
            Font f = new Font(name, Font.PLAIN, 20);
            boolean installed = !f.getFamily().equals(Font.DIALOG);
            if (installed && f.canDisplayUpTo(sample.toString()) == -1) return name;
        }
        return Font.SANS_SERIF;
    }

    /**
     * Verse number in Arabic digits between ornate brackets, with a leading space.
     * The invisible right-to-left marks (U+200F) stop Swing from misplacing the brackets.
     */
    private static String marker(int number) {
        StringBuilder digits = new StringBuilder();
        for (char c : String.valueOf(number).toCharArray()) {
            digits.append((char) ('\u0660' + (c - '0')));
        }
        return "\u200F \uFD3F" + digits + "\uFD3E\u200F";
    }

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    private void updateSurahInfo() {
        if (currentSurah == null) return;
        String revType = currentSurah.getRevelationType();
        String revText = "MECCAN".equalsIgnoreCase(revType)
                ? I18n.get("user", "user.quran.revelation.meccan")
                : I18n.get("user", "user.quran.revelation.medinan");

        surahInfoLabel.setText(I18n.get("user", "user.quran.revelation") + " : " + revText
                + "  •  " + currentSurah.getAyahCount() + " " + I18n.get("user", "user.quran.ayah").toLowerCase());
    }

    private void saveLastReadSurah(int surahId) {
        User user = SessionManager.getCurrentUser();
        if (user == null) return;
        try {
            UserPreference p = prefDao.findById(user.id());
            if (p != null) {
                p.setLastSurah(surahId);
                prefDao.update(p);
            }
        } catch (SQLException e) {
            System.err.println("Sauvegarde de la dernière sourate impossible : " + e.getMessage());
        }
    }

    private void applyColors() {
        Color text = ThemeManager.getColor("text");
        headerTitle.setForeground(text);
        surahLabel.setForeground(text);
        surahInfoLabel.setForeground(ThemeManager.getColor("primary"));
        textPane.setBackground(ThemeManager.getColor("surface"));
        scrollPane.getViewport().setBackground(ThemeManager.getColor("surface"));
        scrollPane.setBorder(BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1));
        ThemeManager.styleButton(settingsButton);
    }

    public void refreshTexts() {
        headerTitle.setText(I18n.get("user", "user.quran"));
        surahLabel.setText(I18n.get("user", "user.quran.surah") + " :");
        settingsButton.setText(tr("Paramètres", "Settings", "الإعدادات"));
        modeItems.get(NONE).setText(tr("Lecture continue (arabe seul)",
                "Continuous reading (Arabic only)", "قراءة متصلة (العربية فقط)"));
        modeItems.get(APP).setText(tr("Traduction : langue de l'application",
                "Translation: application language", "الترجمة: لغة التطبيق"));
        modeItems.get("fr").setText(tr("Traduction : français", "Translation: French", "الترجمة: الفرنسية"));
        modeItems.get("en").setText(tr("Traduction : anglais", "Translation: English", "الترجمة: الإنجليزية"));

        surahComboBox.repaint();
        applyColors();
        updateSurahInfo();
        loadVerses();       // reloads only if the translation language changed
    }

    @Override
    public void refreshTheme() {
        super.refreshTheme();
        applyColors();
        render();
    }
}
package ma.tawkit.ui.admin;

import ma.tawkit.database.DatabaseManager;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Paramètres nationaux — même style que SuperAdminFrame (Skin : bleu nuit, texte doré, cartes arrondies).
 *
 * - Formulaires typés (interrupteur, choix, compteur, texte) avec validation.
 * - Onglets par catégorie + onglet « Avancé » (clés non gérées par les formulaires).
 * - Suivi des modifications, enregistrement transactionnel, journal d'audit (ancienne → nouvelle valeur).
 * - Accès base de données hors du thread Swing (SwingWorker).
 * - Recherche, import / export, valeurs par défaut, Ctrl+S.
 */
public class SettingsManagementPanel extends JPanel {

    // ================================================================= Modèle

    private enum Type { CHOICE, BOOL, INT, TEXT }

    private static final class Choice {
        final String value, label;
        Choice(String value, String label) { this.value = value; this.label = label; }
    }

    private static final class Def {
        final String category, key, label, description, defaultValue;
        final Type type;
        final Choice[] choices;
        final int min, max;
        final boolean critical;

        private Def(String category, String key, String label, String description, Type type,
                    String defaultValue, Choice[] choices, int min, int max, boolean critical) {
            this.category = category; this.key = key; this.label = label; this.description = description;
            this.type = type; this.defaultValue = defaultValue; this.choices = choices;
            this.min = min; this.max = max; this.critical = critical;
        }

        static Def choice(String cat, String key, String label, String desc, String def,
                          boolean critical, Choice... choices) {
            return new Def(cat, key, label, desc, Type.CHOICE, def, choices, 0, 0, critical);
        }
        static Def bool(String cat, String key, String label, String desc, boolean def, boolean critical) {
            return new Def(cat, key, label, desc, Type.BOOL, String.valueOf(def), null, 0, 0, critical);
        }
        static Def integer(String cat, String key, String label, String desc, int def, int min, int max) {
            return new Def(cat, key, label, desc, Type.INT, String.valueOf(def), null, min, max, false);
        }
        static Def text(String cat, String key, String label, String desc, String def) {
            return new Def(cat, key, label, desc, Type.TEXT, def, null, 0, 0, false);
        }

        /** La valeur brute est-elle acceptable pour ce paramètre ? */
        boolean valid(String v) {
            if (v == null) return false;
            switch (type) {
                case CHOICE:
                    for (Choice c : choices) if (c.value.equals(v)) return true;
                    return false;
                case BOOL:
                    return v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false");
                case INT:
                    try {
                        int n = Integer.parseInt(v.trim());
                        return n >= min && n <= max;
                    } catch (NumberFormatException e) {
                        return false;
                    }
                default:
                    return true;
            }
        }

        /** Forme canonique d'une valeur valide (« TRUE » → « true », « 07 » → « 7 »). */
        String canon(String v) {
            switch (type) {
                case BOOL: return v.toLowerCase();
                case INT: return String.valueOf(Integer.parseInt(v.trim()));
                default: return v;
            }
        }

        /** Texte lisible d'une valeur, pour les confirmations et l'audit. */
        String display(String v) {
            if (v == null) return "(vide)";
            switch (type) {
                case CHOICE:
                    for (Choice c : choices) if (c.value.equals(v)) return c.label;
                    return v;
                case BOOL:
                    return "true".equalsIgnoreCase(v) ? "activé" : "désactivé";
                case INT:
                    return signed(v, min < 0);
                default:
                    return v.isEmpty() ? "(vide)" : v;
            }
        }
    }

    private static String signed(String v, boolean showPlus) {
        try {
            int n = Integer.parseInt(v.trim());
            return showPlus && n > 0 ? "+" + n : String.valueOf(n);
        } catch (NumberFormatException e) {
            return v;
        }
    }

    private interface Editor {
        JComponent component();
        String get();
        void set(String value); // reçoit toujours une valeur valide ; ne déclenche pas onChange
    }

    private static final class Field {
        final Def def;
        final Editor editor;
        final FieldRow row;
        String baseline; // valeur actuellement en base (ou valeur par défaut si absente)
        Field(Def def, Editor editor, FieldRow row) { this.def = def; this.editor = editor; this.row = row; }
        boolean dirty() { return baseline != null && !editor.get().equals(baseline); }
    }

    // ============================================================== Registre

    private static final String GEN = "Général";
    private static final String PRI = "Horaires de prière";
    private static final String HIJ = "Calendrier hijri";
    private static final String NOT = "Notifications";
    private static final String MOD = "Modules";
    private static final String MNT = "Maintenance";
    private static final String ADV = "Avancé";

    private static final String[] CATEGORIES = {GEN, PRI, HIJ, NOT, MOD, MNT};

    private static String subtitle(String cat) {
        switch (cat) {
            case GEN: return "Langue, thème et fuseau horaire appliqués par défaut.";
            case PRI: return "Méthode de calcul nationale et ajustements en minutes.";
            case HIJ: return "Source du calendrier et correction du jour hijri.";
            case NOT: return "Adhan et rappels envoyés aux utilisateurs.";
            case MOD: return "Activer ou désactiver les modules de l'application.";
            default:  return "Accès à l'application et version minimale requise.";
        }
    }

    /** À aligner avec les clés réellement utilisées par votre application. */
    private static List<Def> defs() {
        List<Def> d = new ArrayList<>();

        d.add(Def.choice(GEN, "default_language", "Langue par défaut", "Langue au premier lancement", "fr", false,
                new Choice("fr", "Français"), new Choice("ar", "العربية"), new Choice("en", "English")));
        d.add(Def.choice(GEN, "default_theme", "Thème par défaut", "Apparence au premier lancement", "light", false,
                new Choice("light", "Clair"), new Choice("dark", "Sombre"), new Choice("auto", "Automatique")));
        d.add(Def.choice(GEN, "timezone", "Fuseau horaire", "Utilisé pour tous les horaires", "Africa/Casablanca", true,
                new Choice("Africa/Casablanca", "Africa/Casablanca"), new Choice("UTC", "UTC")));

        d.add(Def.choice(PRI, "prayer_method", "Méthode de calcul nationale",
                "Angles Fajr / Isha utilisés pour tous les utilisateurs", "habous", true,
                new Choice("habous", "Ministère des Habous"), new Choice("mwl", "Ligue islamique mondiale"),
                new Choice("egypt", "Autorité égyptienne"), new Choice("umm_al_qura", "Umm al-Qura")));
        d.add(Def.choice(PRI, "asr_school", "École juridique (Asr)", "Calcul de l'ombre pour Asr", "standard", true,
                new Choice("standard", "Standard"), new Choice("hanafi", "Hanafite")));
        String[][] prayers = {{"fajr", "Fajr"}, {"dhuhr", "Dhuhr"}, {"asr", "Asr"}, {"maghrib", "Maghrib"}, {"isha", "Isha"}};
        for (String[] p : prayers) {
            d.add(Def.integer(PRI, "adjust_" + p[0], "Ajustement " + p[1], "En minutes (-30 à +30)", 0, -30, 30));
        }
        d.add(Def.bool(PRI, "ramadan_mode_auto", "Mode Ramadan automatique", "Imsak, Iftar et Tarawih", true, false));

        d.add(Def.choice(HIJ, "hijri_source", "Source du calendrier", "Observation de la lune ou calcul astronomique",
                "moon_sighting", true,
                new Choice("moon_sighting", "Observation de la lune"), new Choice("calculated", "Calcul astronomique")));
        d.add(Def.integer(HIJ, "hijri_day_offset", "Correction du jour hijri", "En jours (-2 à +2)", 0, -2, 2));

        d.add(Def.bool(NOT, "adhan_enabled", "Adhan activé", "Notification sonore à l'heure de la prière", true, false));
        d.add(Def.integer(NOT, "reminder_minutes", "Rappel avant la prière", "En minutes, 0 = désactivé", 10, 0, 60));
        d.add(Def.bool(NOT, "jumua_reminder", "Rappel de Jumu'a", "Rappel le vendredi", true, false));

        d.add(Def.bool(MOD, "module_qibla", "Qibla", "Boussole de la Qibla", true, false));
        d.add(Def.bool(MOD, "module_tasbih", "Tasbih", "Compteur de dhikr", true, false));
        d.add(Def.bool(MOD, "module_quran", "Coran", "Lecture et récitation", true, false));
        d.add(Def.bool(MOD, "module_hijri", "Calendrier hijri", "Affichage de la date hijri", true, false));

        d.add(Def.bool(MNT, "maintenance_mode", "Mode maintenance", "Bloque l'accès des utilisateurs", false, true));
        d.add(Def.text(MNT, "maintenance_message", "Message de maintenance", "Affiché aux utilisateurs", ""));
        d.add(Def.text(MNT, "min_app_version", "Version minimale de l'application", "Ex. 1.4.0", "1.0.0"));
        return d;
    }

    private boolean isHidden(String key) {
        if (!dedicatedScreens) return false;
        if (key.startsWith("hijri_") || key.equals("module_hijri")) return true;
        for (Def d : defs()) if (d.key.equals(key)) return d.category.equals(PRI);
        return false;
    }

    // ================================================================= État

    private static final Color FIELD_BG = new Color(11, 18, 32);
    private static final Color CARD_BG = new Color(15, 24, 44, 238);
    private static final Color OK = new Color(76, 175, 120);
    private static final Color DANGER_BTN = new Color(196, 70, 60);

    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final Map<String, TabButton> tabs = new LinkedHashMap<>();
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private String currentTab = GEN;

    /** Réglages gérés dans des écrans dédiés, donc absents d'ici (formulaires et onglet « Avancé »). */
    private final boolean dedicatedScreens;
    private final List<String> categories = new ArrayList<>(List.of(CATEGORIES));

    private final TextBox search = new TextBox("Rechercher un paramètre…", 250, () -> {});
    private final JLabel status = new JLabel();
    private final PillButton saveBtn = new PillButton("Enregistrer", PillButton.Variant.PRIMARY);
    private final PillButton cancelBtn = new PillButton("Annuler", PillButton.Variant.GHOST);
    private final PillButton defaultsBtn = new PillButton("Valeurs par défaut", PillButton.Variant.GHOST);
    private final PillButton importBtn = new PillButton("Importer", PillButton.Variant.GHOST);
    private final PillButton exportBtn = new PillButton("Exporter", PillButton.Variant.GHOST);
    private final PillButton rawAdd = new PillButton("Ajouter", PillButton.Variant.PRIMARY);
    private final PillButton rawEdit = new PillButton("Modifier", PillButton.Variant.PRIMARY);
    private final PillButton rawDel = new PillButton("Supprimer", PillButton.Variant.DANGER);

    private final DefaultTableModel rawModel = new DefaultTableModel(new Object[]{"Clé", "Valeur"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable rawTable = new JTable(rawModel);

    private boolean loading;
    private boolean busy;
    private String busyText = "";
    private String lastSaved;

    // ================================================================== UI

    public SettingsManagementPanel() {
        this(false);
    }

    /** {@code dedicatedScreens} : masque les horaires de prière et le calendrier hijri (superadmin). */
    protected SettingsManagementPanel(boolean dedicatedScreens) {
        this.dedicatedScreens = dedicatedScreens;
        if (dedicatedScreens) categories.removeAll(List.of(PRI, HIJ));
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        add(buildTop(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        wireActions();
        showTab(GEN);
        refreshAll();
        loadData();
    }

    /** Vrai si des modifications ne sont pas encore enregistrées (utile pour confirmer avant de quitter la page). */
    public boolean hasUnsavedChanges() {
        for (Field f : fields.values()) if (f.dirty()) return true;
        return false;
    }

    private JComponent buildTop() {
        JLabel sub = new JLabel("Configuration appliquée à toute l'application");
        sub.setFont(Skin.font(Font.PLAIN, 12));
        sub.setForeground(Skin.MUTED);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(search);
        right.add(importBtn);
        right.add(exportBtn);

        JPanel line = new JPanel(new BorderLayout());
        line.setOpaque(false);
        line.add(sub, BorderLayout.WEST);
        line.add(right, BorderLayout.EAST);

        JPanel tabBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabBar.setOpaque(false);
        List<String> names = new ArrayList<>(categories);
        names.add(ADV);
        for (String n : names) {
            TabButton t = new TabButton(n, () -> showTab(n));
            tabs.put(n, t);
            tabBar.add(t);
        }

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        tabBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(line);
        top.add(Box.createVerticalStrut(10));
        top.add(tabBar);
        return top;
    }

    private JComponent buildCenter() {
        cardPanel.setOpaque(false);

        Map<String, FieldRow> lastRows = new LinkedHashMap<>();
        Map<String, JPanel> rowPanels = new LinkedHashMap<>();
        for (String c : categories) {
            JPanel rows = new JPanel();
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            rows.setOpaque(false);
            rowPanels.put(c, rows);
        }

        for (Def d : defs()) {
            if (isHidden(d.key)) continue;
            Editor ed = createEditor(d, () -> { if (!loading) refreshAll(); });
            FieldRow row = new FieldRow(d, ed.component());
            fields.put(d.key, new Field(d, ed, row));
            rowPanels.get(d.category).add(row);
            lastRows.put(d.category, row);
        }
        for (FieldRow r : lastRows.values()) r.hideSeparator();

        for (String c : categories) cardPanel.add(categoryPage(c, rowPanels.get(c)), c);
        cardPanel.add(buildAdvancedPage(), ADV);
        return cardPanel;
    }

    private JComponent categoryPage(String cat, JPanel rows) {
        JLabel h = new JLabel(cat);
        h.setFont(Skin.font(Font.BOLD, 16));
        h.setForeground(Skin.GOLD);
        JLabel s = new JLabel(subtitle(cat));
        s.setFont(Skin.font(Font.PLAIN, 12));
        s.setForeground(Skin.MUTED);

        JPanel head = new JPanel();
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(8, 0, 8, 0));
        h.setAlignmentX(Component.LEFT_ALIGNMENT);
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(h);
        head.add(Box.createVerticalStrut(2));
        head.add(s);

        Skin.Card card = new Skin.Card(new BorderLayout(), CARD_BG, Skin.BORDER, 20);
        card.setBorder(new EmptyBorder(10, 22, 10, 22));
        card.add(head, BorderLayout.NORTH);
        card.add(rows, BorderLayout.CENTER);

        Column col = new Column();
        col.add(card, BorderLayout.NORTH);
        return scroll(col);
    }

    private static JScrollPane scroll(JComponent view) {
        JScrollPane sp = new JScrollPane(view,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        Skin.thinScrollBars(sp);
        return sp;
    }

    private JComponent buildAdvancedPage() {
        JLabel info = new JLabel("Clés présentes en base mais non gérées par les formulaires (accès brut).");
        info.setFont(Skin.font(Font.PLAIN, 12));
        info.setForeground(Skin.MUTED);

        rawTable.setRowHeight(30);
        rawTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rawTable.setAutoCreateRowSorter(true);
        rawTable.setBackground(FIELD_BG);
        rawTable.setForeground(Skin.TEXT);
        rawTable.setGridColor(Skin.BORDER);
        rawTable.setSelectionBackground(Skin.BLUE);
        rawTable.setSelectionForeground(Color.WHITE);
        rawTable.setFont(Skin.font(Font.PLAIN, 13));
        rawTable.getTableHeader().setBackground(CARD_BG);
        rawTable.getTableHeader().setForeground(Skin.GOLD);
        rawTable.getTableHeader().setFont(Skin.font(Font.BOLD, 13));
        rawTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && rawTable.getSelectedRow() >= 0) rawEditSelected();
            }
        });

        JScrollPane sp = new JScrollPane(rawTable);
        sp.getViewport().setBackground(FIELD_BG);
        sp.setBorder(BorderFactory.createLineBorder(Skin.BORDER));
        Skin.thinScrollBars(sp);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btns.setOpaque(false);
        btns.add(rawAdd);
        btns.add(rawEdit);
        btns.add(rawDel);

        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.add(info, BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        p.add(btns, BorderLayout.SOUTH);
        return p;
    }

    private JComponent buildFooter() {
        status.setFont(Skin.font(Font.BOLD, 13));
        status.setForeground(Skin.TEXT);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(defaultsBtn);
        btns.add(cancelBtn);
        btns.add(saveBtn);

        Skin.Card bar = new Skin.Card(new BorderLayout(), CARD_BG, Skin.BORDER, 20);
        bar.setBorder(new EmptyBorder(8, 18, 8, 12));
        bar.add(status, BorderLayout.WEST);
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    private void wireActions() {
        saveBtn.addActionListener(e -> saveAll());
        cancelBtn.addActionListener(e -> loadData());
        defaultsBtn.addActionListener(e -> resetToDefaults());
        importBtn.addActionListener(e -> importFile());
        exportBtn.addActionListener(e -> exportFile());
        rawAdd.addActionListener(e -> rawSave(null));
        rawEdit.addActionListener(e -> rawEditSelected());
        rawDel.addActionListener(e -> rawDelete());
        search.onChange(this::applyFilter);

        KeyStroke ctrlS = KeyStroke.getKeyStroke(KeyEvent.VK_S, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(ctrlS, "save-settings");
        getActionMap().put("save-settings", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { saveAll(); }
        });
    }

    private void showTab(String name) {
        currentTab = name;
        cards.show(cardPanel, name);
        for (Map.Entry<String, TabButton> e : tabs.entrySet()) e.getValue().setActive(e.getKey().equals(name));
    }

    // ============================================================ Éditeurs

    private Editor createEditor(Def d, Runnable onChange) {
        switch (d.type) {
            case CHOICE: {
                int chars = 0;
                for (Choice c : d.choices) chars += c.label.length();
                boolean wide = d.choices.length > 3 || chars > 30;
                return wide ? new Dropdown(d.choices, onChange) : new Segmented(d.choices, onChange);
            }
            case BOOL:
                return new Toggle(onChange);
            case INT:
                return new Stepper(d.min, d.max, Integer.parseInt(d.defaultValue), onChange);
            default:
                return new TextBox(null, 300, onChange);
        }
    }

    // ============================================================= Données

    private Map<String, String> readAll() throws SQLException {
        Map<String, String> m = new LinkedHashMap<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement s = c.prepareStatement("SELECT key, value FROM app_setting ORDER BY key");
             ResultSet r = s.executeQuery()) {
            while (r.next()) m.put(r.getString(1), r.getString(2));
        }
        return m;
    }

    private void loadData() {
        async("Chargement…", this::readAll, this::apply);
    }

    private void apply(Map<String, String> stored) {
        loading = true;
        try {
            for (Field f : fields.values()) {
                String raw = stored.get(f.def.key);
                boolean ok = f.def.valid(raw);
                f.editor.set(ok ? f.def.canon(raw) : f.def.defaultValue);
                // valeur absente => défaut ; valeur invalide en base => conservée comme référence, donc « modifiée »
                f.baseline = raw == null ? f.def.defaultValue : ok ? f.def.canon(raw) : raw;
            }
            rawModel.setRowCount(0);
            for (Map.Entry<String, String> e : stored.entrySet()) {
                if (!fields.containsKey(e.getKey()) && !isHidden(e.getKey())) rawModel.addRow(new Object[]{e.getKey(), e.getValue()});
            }
        } finally {
            loading = false;
        }
        refreshAll();
    }

    /** Tâche base de données hors thread Swing, avec gestion de l'état « occupé » et des erreurs. */
    private <T> void async(String text, Callable<T> work, Consumer<T> onSuccess) {
        setBusy(true, text);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }

            @Override protected void done() {
                try {
                    T result = get();
                    setBusy(false, "");
                    if (onSuccess != null) onSuccess.accept(result);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "");
                } catch (ExecutionException e) {
                    setBusy(false, "");
                    error(e.getCause() != null ? e.getCause() : e);
                }
            }
        }.execute();
    }

    private void saveAll() {
        if (busy) return;

        List<Field> dirty = new ArrayList<>();
        for (Field f : fields.values()) if (f.dirty()) dirty.add(f);
        if (dirty.isEmpty()) return;

        String[] bad = validateAll();
        if (bad != null) {
            showTab(bad[0]);
            JOptionPane.showMessageDialog(this, bad[1], "Valeur invalide", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean critical = false;
        StringBuilder msg = new StringBuilder(dirty.size() + " paramètre(s) seront enregistrés :\n\n");
        List<String[]> changes = new ArrayList<>(); // clé, nouvelle valeur, ligne d'audit
        int shown = 0;
        for (Field f : dirty) {
            String now = f.editor.get();
            String line = f.def.label + " : " + f.def.display(f.baseline) + " → " + f.def.display(now);
            if (shown++ < 8) msg.append("• ").append(line).append('\n');
            if (f.def.critical) critical = true;
            changes.add(new String[]{f.def.key, now, "Paramètre " + f.def.key + " : "
                    + f.def.display(f.baseline) + " → " + f.def.display(now)});
        }
        if (dirty.size() > 8) msg.append("• … et ").append(dirty.size() - 8).append(" autre(s)\n");
        if (critical) msg.append("\nAttention : au moins un réglage critique concerne tous les utilisateurs.");

        if (JOptionPane.showConfirmDialog(this, msg.toString(), "Confirmer l'enregistrement",
                JOptionPane.OK_CANCEL_OPTION,
                critical ? JOptionPane.WARNING_MESSAGE : JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }

        async("Enregistrement…", () -> {
            writeAll(changes);
            return null;
        }, r -> {
            lastSaved = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            loadData();
        });
    }

    private String[] validateAll() {
        String ver = fields.get("min_app_version").editor.get();
        if (!ver.matches("\\d+\\.\\d+(\\.\\d+)?")) {
            return new String[]{MNT, "La version minimale doit avoir le format 1.4 ou 1.4.0."};
        }
        if ("true".equals(fields.get("maintenance_mode").editor.get())
                && fields.get("maintenance_message").editor.get().isEmpty()) {
            return new String[]{MNT, "Saisissez le message affiché pendant la maintenance."};
        }
        return null;
    }

    /** Écrit tous les changements dans UNE transaction, puis journalise (hors transaction). */
    private void writeAll(List<String[]> changes) throws Exception {
        try (Connection c = DatabaseManager.getConnection()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                for (String[] ch : changes) writeSetting(c, ch[0], ch[1]);
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        }
        for (String[] ch : changes) {
            try {
                AdminAudit.log("UPDATE", "SETTING", ch[2]);
            } catch (Exception ignored) {
                // un échec d'audit ne doit pas annuler un enregistrement déjà validé
            }
        }
    }

    /** UPDATE puis INSERT : fonctionne sans contrainte d'unicité particulière ni syntaxe propre à un SGBD. */
    private static void writeSetting(Connection c, String key, String value) throws SQLException {
        try (PreparedStatement u = c.prepareStatement("UPDATE app_setting SET value = ? WHERE key = ?")) {
            u.setString(1, value);
            u.setString(2, key);
            if (u.executeUpdate() > 0) return;
        }
        try (PreparedStatement i = c.prepareStatement("INSERT INTO app_setting(key, value) VALUES(?, ?)")) {
            i.setString(1, key);
            i.setString(2, value);
            i.executeUpdate();
        }
    }

    private void resetToDefaults() {
        if (busy) return;
        if (JOptionPane.showConfirmDialog(this,
                "Remettre tous les paramètres aux valeurs par défaut ?\n"
                        + "Rien n'est enregistré tant que vous ne cliquez pas sur « Enregistrer ».",
                "Valeurs par défaut", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        loading = true;
        try {
            for (Field f : fields.values()) f.editor.set(f.def.defaultValue);
        } finally {
            loading = false;
        }
        refreshAll();
    }

    // ========================================================== Rafraîchir

    private void setBusy(boolean b, String text) {
        busy = b;
        busyText = text;
        refreshStatus();
    }

    private void refreshAll() {
        for (Field f : fields.values()) f.row.setDirty(f.dirty());
        for (String cat : categories) {
            boolean any = false;
            for (Field f : fields.values()) if (f.def.category.equals(cat) && f.dirty()) any = true;
            tabs.get(cat).setDirty(any);
        }
        refreshStatus();
    }

    private void refreshStatus() {
        int n = 0;
        for (Field f : fields.values()) if (f.dirty()) n++;

        if (busy) {
            status.setText(busyText);
            status.setForeground(Skin.MUTED);
        } else if (n > 0) {
            status.setText("● " + n + " modification" + (n > 1 ? "s" : "")
                    + " non enregistrée" + (n > 1 ? "s" : ""));
            status.setForeground(Skin.GOLD);
        } else {
            status.setText("● Tout est enregistré" + (lastSaved != null ? " · " + lastSaved : ""));
            status.setForeground(OK);
        }
        saveBtn.setEnabled(!busy && n > 0);
        cancelBtn.setEnabled(!busy && n > 0);
        defaultsBtn.setEnabled(!busy);
        importBtn.setEnabled(!busy);
        exportBtn.setEnabled(!busy);
        rawAdd.setEnabled(!busy);
        rawEdit.setEnabled(!busy);
        rawDel.setEnabled(!busy);
    }

    private static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().trim();
    }

    private void applyFilter() {
        String q = norm(search.getText());
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Field f : fields.values()) {
            boolean match = q.isEmpty()
                    || norm(f.def.label).contains(q)
                    || norm(f.def.description).contains(q)
                    || f.def.key.contains(q);
            f.row.setVisible(match);
            if (match) counts.merge(f.def.category, 1, Integer::sum);
        }
        for (String cat : categories) tabs.get(cat).setMatches(q.isEmpty() ? -1 : counts.getOrDefault(cat, 0));
        if (!q.isEmpty() && counts.getOrDefault(currentTab, 0) == 0) {
            for (String cat : categories) {
                if (counts.getOrDefault(cat, 0) > 0) { showTab(cat); break; }
            }
        }
        cardPanel.revalidate();
        cardPanel.repaint();
    }

    // ================================================== Import / Export

    private void exportFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Exporter les paramètres");
        fc.setSelectedFile(new File("tawkit-parametres.properties"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = fc.getSelectedFile();
        if (!file.getName().contains(".")) file = new File(file.getParentFile(), file.getName() + ".properties");
        if (file.exists() && JOptionPane.showConfirmDialog(this, "Remplacer " + file.getName() + " ?",
                "Fichier existant", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write("# Paramètres Tawkit\n");
            for (Field f : fields.values()) {
                String v = f.editor.get().replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n");
                w.write(f.def.key + "=" + v + "\n");
            }
        } catch (IOException e) {
            error(e);
        }
    }

    private void importFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Importer des paramètres");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Properties p = new Properties();
        try (Reader r = new InputStreamReader(new FileInputStream(fc.getSelectedFile()), StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            error(e);
            return;
        }

        int applied = 0, ignored = 0;
        loading = true;
        try {
            for (String k : p.stringPropertyNames()) {
                Field f = fields.get(k);
                String v = p.getProperty(k);
                if (f != null && f.def.valid(v)) {
                    f.editor.set(f.def.canon(v));
                    applied++;
                } else {
                    ignored++;
                }
            }
        } finally {
            loading = false;
        }
        refreshAll();
        JOptionPane.showMessageDialog(this, applied + " paramètre(s) importé(s)"
                + (ignored > 0 ? ", " + ignored + " ignoré(s) (clé inconnue ou valeur invalide)" : "")
                + ".\nCliquez sur « Enregistrer » pour les appliquer.");
    }

    // ====================================================== Onglet Avancé

    private void rawEditSelected() {
        int r = rawTable.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un paramètre.");
            return;
        }
        rawSave(String.valueOf(rawModel.getValueAt(rawTable.convertRowIndexToModel(r), 0)));
    }

    private void rawSave(String oldKey) {
        JTextField key = new JTextField(oldKey == null ? "" : oldKey);
        JTextField value = new JTextField();
        if (oldKey != null) {
            int r = rawTable.convertRowIndexToModel(rawTable.getSelectedRow());
            value.setText(String.valueOf(rawModel.getValueAt(r, 1)));
            key.setEditable(false);
        }
        Object[] form = {"Clé", key, "Valeur", value};
        if (JOptionPane.showConfirmDialog(this, form,
                oldKey == null ? "Ajouter un paramètre" : "Modifier le paramètre",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        String k = key.getText().trim();
        String v = value.getText();
        if (!k.matches("[a-z0-9_.]+")) {
            JOptionPane.showMessageDialog(this, "Clé invalide (minuscules, chiffres, _ et . uniquement).");
            return;
        }
        if (fields.containsKey(k)) {
            JOptionPane.showMessageDialog(this, "Cette clé est gérée dans les onglets du formulaire.");
            return;
        }
        boolean creation = oldKey == null;
        async("Enregistrement…", () -> {
            try (Connection c = DatabaseManager.getConnection()) {
                writeSetting(c, k, v);
            }
            try {
                AdminAudit.log(creation ? "CREATE" : "UPDATE", "SETTING",
                        (creation ? "Ajout du paramètre : " : "Modification du paramètre : ") + k);
            } catch (Exception ignored) { }
            return null;
        }, r -> loadData());
    }

    private void rawDelete() {
        int r = rawTable.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un paramètre.");
            return;
        }
        String k = String.valueOf(rawModel.getValueAt(rawTable.convertRowIndexToModel(r), 0));
        if (JOptionPane.showConfirmDialog(this, "Supprimer " + k + " ?", "Confirmation",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        async("Suppression…", () -> {
            int rows;
            try (Connection c = DatabaseManager.getConnection();
                 PreparedStatement s = c.prepareStatement("DELETE FROM app_setting WHERE key = ?")) {
                s.setString(1, k);
                rows = s.executeUpdate();
            }
            if (rows > 0) {
                try {
                    AdminAudit.log("DELETE", "SETTING", "Suppression du paramètre : " + k);
                } catch (Exception ignored) { }
            }
            return null;
        }, x -> loadData());
    }

    private void error(Throwable e) {
        JOptionPane.showMessageDialog(this, e.getMessage(), "Erreur - paramètres", JOptionPane.ERROR_MESSAGE);
    }

    // ================================================ Composants graphiques

    private static Graphics2D g2(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    private static Color lighten(Color c) {
        return new Color(Math.min(255, c.getRed() + 22), Math.min(255, c.getGreen() + 22), Math.min(255, c.getBlue() + 22));
    }

    private static void focusRing(Graphics2D g, JComponent c, int arc) {
        if (c.isFocusOwner()) {
            g.setColor(Skin.GOLD);
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(1, 1, c.getWidth() - 3, c.getHeight() - 3, arc, arc);
        }
    }

    private static void drawCentered(Graphics2D g, String s, int x, int y, int w, int h) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + (h + fm.getAscent() - fm.getDescent()) / 2);
    }

    private static void repaintOnFocus(JComponent c) {
        c.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { c.repaint(); }
            @Override public void focusLost(FocusEvent e) { c.repaint(); }
        });
    }

    /** Colonne qui suit la largeur de la zone visible (pour que les cartes s'étirent). */
    private static final class Column extends JPanel implements Scrollable {
        Column() { super(new BorderLayout()); setOpaque(false); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return o == SwingConstants.VERTICAL ? Math.max(16, r.height - 32) : r.width;
        }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Ligne d'un paramètre : libellé + description à gauche, contrôle à droite, repère doré si modifié. */
    private static final class FieldRow extends JPanel {
        private boolean dirty;

        FieldRow(Def d, JComponent control) {
            super(new BorderLayout(16, 0));
            setOpaque(false);
            setBorder(BorderFactory.createCompoundBorder(
                    new MatteBorder(0, 0, 1, 0, Skin.BORDER), new EmptyBorder(12, 12, 12, 4)));

            JLabel title = new JLabel(d.label);
            title.setFont(Skin.font(Font.BOLD, 13));
            title.setForeground(Skin.TEXT);
            JLabel desc = new JLabel(d.description);
            desc.setFont(Skin.font(Font.PLAIN, 11));
            desc.setForeground(Skin.MUTED);
            desc.setBorder(new EmptyBorder(2, 0, 0, 0));

            JPanel titleLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            titleLine.setOpaque(false);
            titleLine.add(title);
            if (d.critical) {
                title.setBorder(new EmptyBorder(0, 0, 0, 8));
                titleLine.add(new Chip("CRITIQUE"));
            }

            JPanel texts = new JPanel();
            texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
            texts.setOpaque(false);
            titleLine.setAlignmentX(Component.LEFT_ALIGNMENT);
            desc.setAlignmentX(Component.LEFT_ALIGNMENT);
            texts.add(titleLine);
            texts.add(desc);

            JPanel right = new JPanel(new GridBagLayout());
            right.setOpaque(false);
            right.add(control);

            add(texts, BorderLayout.CENTER);
            add(right, BorderLayout.EAST);
        }

        void hideSeparator() {
            setBorder(new EmptyBorder(12, 12, 12, 4));
        }

        void setDirty(boolean v) {
            if (dirty != v) { dirty = v; repaint(); }
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (dirty) {
                Graphics2D g2 = g2(g);
                g2.setColor(Skin.GOLD);
                g2.fillRoundRect(0, 12, 3, Math.max(8, getHeight() - 25), 3, 3);
                g2.dispose();
            }
        }
    }

    /** Petite pastille dorée (« CRITIQUE »). */
    private static final class Chip extends JComponent {
        private final String text;
        Chip(String text) { this.text = text; }
        @Override public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(Skin.font(Font.BOLD, 9)).stringWidth(text) + 14, 16);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            g2.setColor(Skin.GOLD);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g2.setColor(new Color(40, 30, 10));
            g2.setFont(Skin.font(Font.BOLD, 9));
            drawCentered(g2, text, 0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }

    /** Bouton arrondi : PRIMARY (bleu), GHOST (contour), DANGER (rouge). */
    private static final class PillButton extends JButton {
        enum Variant { PRIMARY, GHOST, DANGER }

        private final Variant variant;
        private boolean hover;

        PillButton(String text, Variant variant) {
            super(text);
            this.variant = variant;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override public boolean isOpaque() { return false; }

        @Override public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(Skin.font(Font.BOLD, 13)).stringWidth(getText()) + 36, 40);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            if (!isEnabled()) g2.setComposite(AlphaComposite.SrcOver.derive(0.4f));
            int w = getWidth(), h = getHeight();
            if (variant == Variant.GHOST) {
                if (hover && isEnabled()) {
                    g2.setColor(new Color(255, 255, 255, 22));
                    g2.fillRoundRect(0, 0, w, h, 14, 14);
                }
                g2.setColor(Skin.BORDER);
                g2.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);
                g2.setColor(Skin.TEXT);
            } else {
                Color base = variant == Variant.PRIMARY ? Skin.BLUE : DANGER_BTN;
                g2.setColor(hover && isEnabled() ? lighten(base) : base);
                g2.fillRoundRect(0, 0, w, h, 14, 14);
                g2.setColor(Color.WHITE);
            }
            g2.setFont(Skin.font(Font.BOLD, 13));
            drawCentered(g2, getText(), 0, 0, w, h);
            focusRing(g2, this, 14);
            g2.dispose();
        }
    }

    /** Onglet en pastille, comme le menu latéral : actif en bleu, point doré si modifié, compteur de recherche. */
    private static final class TabButton extends JButton {
        private final String label;
        private boolean active, hover, dirty;
        private int matches = -1;

        TabButton(String label, Runnable action) {
            this.label = label;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(label);
            addActionListener(e -> action.run());
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        void setActive(boolean v) { active = v; repaint(); }
        void setDirty(boolean v) { dirty = v; repaint(); }
        void setMatches(int n) { matches = n; repaint(); }

        @Override public boolean isOpaque() { return false; }

        @Override public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(Skin.font(Font.BOLD, 13)).stringWidth(label) + 56, 40);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            int w = getWidth(), h = getHeight();
            if (active) {
                g2.setColor(Skin.BLUE);
                g2.fillRoundRect(0, 0, w, h, 16, 16);
            } else if (hover) {
                g2.setColor(new Color(255, 255, 255, 22));
                g2.fillRoundRect(0, 0, w, h, 16, 16);
            }
            boolean dim = matches == 0;
            g2.setColor(active ? Color.WHITE : dim ? Skin.MUTED : new Color(196, 206, 228));
            g2.setFont(Skin.font(active ? Font.BOLD : Font.PLAIN, 13));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, 18, (h + fm.getAscent() - fm.getDescent()) / 2);

            if (matches > 0) {
                String t = String.valueOf(matches);
                g2.setFont(Skin.font(Font.BOLD, 10));
                FontMetrics f2 = g2.getFontMetrics();
                int bw = Math.max(16, f2.stringWidth(t) + 8);
                int bx = w - bw - 8;
                g2.setColor(Skin.GOLD);
                g2.fillRoundRect(bx, (h - 16) / 2, bw, 16, 16, 16);
                g2.setColor(new Color(40, 30, 10));
                drawCentered(g2, t, bx, (h - 16) / 2, bw, 16);
            } else if (dirty) {
                g2.setColor(Skin.GOLD);
                g2.fillOval(w - 18, (h - 8) / 2, 8, 8);
            }
            focusRing(g2, this, 16);
            g2.dispose();
        }
    }

    /** Champ texte arrondi, avec indication grisée quand il est vide. */
    private static final class TextBox extends JTextField implements Editor {
        private final String hint;
        private Runnable onChange;

        TextBox(String hint, int width, Runnable onChange) {
            this.hint = hint;
            this.onChange = onChange;
            setOpaque(false);
            setForeground(Skin.TEXT);
            setCaretColor(Skin.TEXT);
            setSelectionColor(Skin.BLUE);
            setSelectedTextColor(Color.WHITE);
            setFont(Skin.font(Font.PLAIN, 13));
            setBorder(new EmptyBorder(7, 12, 7, 12));
            setPreferredSize(new Dimension(width, 36));
            getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { fire(); }
                public void removeUpdate(DocumentEvent e) { fire(); }
                public void changedUpdate(DocumentEvent e) { fire(); }
            });
            repaintOnFocus(this);
        }

        void onChange(Runnable r) { this.onChange = r; }
        private void fire() { if (onChange != null) onChange.run(); }

        public JComponent component() { return this; }
        public String get() { return getText().trim(); }
        public void set(String v) { setText(v == null ? "" : v); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            g2.setColor(FIELD_BG);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.setColor(isFocusOwner() ? Skin.GOLD : Skin.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();
            super.paintComponent(g);
            if (hint != null && getText().isEmpty()) {
                Graphics2D h = g2(g);
                h.setColor(Skin.MUTED);
                h.setFont(getFont());
                FontMetrics fm = h.getFontMetrics();
                h.drawString(hint, getInsets().left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                h.dispose();
            }
        }
    }

    /** Interrupteur Activé / Désactivé (Espace ou Entrée au clavier). */
    private static final class Toggle extends JComponent implements Editor {
        private boolean on;
        private final Runnable onChange;

        Toggle(Runnable onChange) {
            this.onChange = onChange;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { requestFocusInWindow(); flip(); }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) flip();
                }
            });
            repaintOnFocus(this);
        }

        private void flip() { on = !on; repaint(); onChange.run(); }

        public JComponent component() { return this; }
        public String get() { return String.valueOf(on); }
        public void set(String v) { on = "true".equalsIgnoreCase(v); repaint(); }

        @Override public Dimension getPreferredSize() { return new Dimension(130, 30); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            int y = (getHeight() - 26) / 2;
            g2.setColor(on ? Skin.BLUE : FIELD_BG);
            g2.fillRoundRect(0, y, 46, 26, 26, 26);
            g2.setColor(on ? Skin.BLUE : Skin.BORDER);
            g2.drawRoundRect(0, y, 45, 25, 26, 26);
            g2.setColor(Color.WHITE);
            g2.fillOval(on ? 23 : 3, y + 3, 20, 20);
            g2.setColor(on ? Skin.TEXT : Skin.MUTED);
            g2.setFont(Skin.font(Font.PLAIN, 13));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(on ? "Activé" : "Désactivé", 56, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            if (isFocusOwner()) {
                g2.setColor(Skin.GOLD);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(-1, y - 1, 47, 27, 28, 28);
            }
            g2.dispose();
        }
    }

    /** Choix court : pastilles côte à côte (flèches gauche / droite au clavier). */
    private static final class Segmented extends JComponent implements Editor {
        private final Choice[] opts;
        private final Runnable onChange;
        private int sel;

        Segmented(Choice[] opts, Runnable onChange) {
            this.opts = opts;
            this.onChange = onChange;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    FontMetrics fm = getFontMetrics(Skin.font(Font.PLAIN, 13));
                    int x = 3;
                    for (int i = 0; i < opts.length; i++) {
                        int w = fm.stringWidth(opts[i].label) + 30;
                        if (e.getX() >= x && e.getX() < x + w) { choose(i); return; }
                        x += w;
                    }
                }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_RIGHT) choose(Math.min(opts.length - 1, sel + 1));
                    if (e.getKeyCode() == KeyEvent.VK_LEFT) choose(Math.max(0, sel - 1));
                }
            });
            repaintOnFocus(this);
        }

        private void choose(int i) {
            if (i != sel) { sel = i; repaint(); onChange.run(); }
        }

        public JComponent component() { return this; }
        public String get() { return opts[sel].value; }
        public void set(String v) {
            for (int i = 0; i < opts.length; i++) if (opts[i].value.equals(v)) sel = i;
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(Skin.font(Font.PLAIN, 13));
            int w = 6;
            for (Choice c : opts) w += fm.stringWidth(c.label) + 30;
            return new Dimension(w, 38);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            g2.setColor(FIELD_BG);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            g2.setColor(Skin.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setFont(Skin.font(Font.PLAIN, 13));
            FontMetrics fm = g2.getFontMetrics();
            int x = 3;
            for (int i = 0; i < opts.length; i++) {
                int w = fm.stringWidth(opts[i].label) + 30;
                if (i == sel) {
                    g2.setColor(Skin.BLUE);
                    g2.fillRoundRect(x, 3, w, getHeight() - 6, 11, 11);
                }
                g2.setColor(i == sel ? Color.WHITE : new Color(196, 206, 228));
                drawCentered(g2, opts[i].label, x, 0, w, getHeight());
                x += w;
            }
            focusRing(g2, this, 14);
            g2.dispose();
        }
    }

    /** Choix long : liste déroulante au style Tawkit (Entrée / Espace ouvre, flèches haut / bas changent). */
    private static final class Dropdown extends JComponent implements Editor {
        private final Choice[] opts;
        private final Runnable onChange;
        private int sel;

        Dropdown(Choice[] opts, Runnable onChange) {
            this.opts = opts;
            this.onChange = onChange;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { requestFocusInWindow(); openPopup(); }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_SPACE) openPopup();
                    if (e.getKeyCode() == KeyEvent.VK_DOWN) choose(Math.min(opts.length - 1, sel + 1));
                    if (e.getKeyCode() == KeyEvent.VK_UP) choose(Math.max(0, sel - 1));
                }
            });
            repaintOnFocus(this);
        }

        private void choose(int i) {
            if (i != sel) { sel = i; repaint(); onChange.run(); }
        }

        private void openPopup() {
            JPopupMenu pm = new JPopupMenu();
            pm.setBorder(BorderFactory.createLineBorder(Skin.BORDER));
            pm.setBackground(new Color(15, 24, 44));
            for (int i = 0; i < opts.length; i++) pm.add(new Item(i, pm));
            pm.show(this, 0, getHeight() + 2);
        }

        public JComponent component() { return this; }
        public String get() { return opts[sel].value; }
        public void set(String v) {
            for (int i = 0; i < opts.length; i++) if (opts[i].value.equals(v)) sel = i;
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(Skin.font(Font.PLAIN, 13));
            int w = 200;
            for (Choice c : opts) w = Math.max(w, fm.stringWidth(c.label) + 56);
            return new Dimension(w, 38);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            g2.setColor(FIELD_BG);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.setColor(Skin.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(Skin.TEXT);
            g2.setFont(Skin.font(Font.PLAIN, 13));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(opts[sel].label, 14, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            int cx = getWidth() - 22, cy = getHeight() / 2;
            g2.setColor(Skin.GOLD);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - 5, cy - 2, cx, cy + 3);
            g2.drawLine(cx, cy + 3, cx + 5, cy - 2);
            focusRing(g2, this, 12);
            g2.dispose();
        }

        private final class Item extends JComponent {
            private final int index;
            private boolean hover;

            Item(int index, JPopupMenu pm) {
                this.index = index;
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                    @Override public void mouseReleased(MouseEvent e) { choose(Item.this.index); pm.setVisible(false); }
                });
            }

            @Override public Dimension getPreferredSize() {
                return new Dimension(Math.max(160, Dropdown.this.getWidth() - 2), 34);
            }

            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = g2(g);
                g2.setColor(new Color(15, 24, 44));
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (hover) {
                    g2.setColor(new Color(255, 255, 255, 28));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
                g2.setColor(index == sel ? Skin.GOLD : Skin.TEXT);
                g2.setFont(Skin.font(index == sel ? Font.BOLD : Font.PLAIN, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(opts[index].label, 14, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        }
    }

    /** Compteur − / + borné (clics, flèches du clavier ou molette de la souris). */
    private static final class Stepper extends JComponent implements Editor {
        private static final int BTN = 36;
        private final int min, max;
        private final Runnable onChange;
        private int value;

        Stepper(int min, int max, int def, Runnable onChange) {
            this.min = min;
            this.max = max;
            this.value = def;
            this.onChange = onChange;
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (e.getX() < BTN) step(-1);
                    else if (e.getX() >= getWidth() - BTN) step(1);
                }
            });
            addMouseWheelListener(e -> step(e.getWheelRotation() < 0 ? 1 : -1));
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    int k = e.getKeyCode();
                    if (k == KeyEvent.VK_UP || k == KeyEvent.VK_RIGHT) step(1);
                    if (k == KeyEvent.VK_DOWN || k == KeyEvent.VK_LEFT) step(-1);
                }
            });
            repaintOnFocus(this);
        }

        private void step(int d) {
            int n = Math.max(min, Math.min(max, value + d));
            if (n != value) { value = n; repaint(); onChange.run(); }
        }

        public JComponent component() { return this; }
        public String get() { return String.valueOf(value); }
        public void set(String v) { value = Integer.parseInt(v.trim()); repaint(); }

        @Override public Dimension getPreferredSize() { return new Dimension(150, 38); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = g2(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(FIELD_BG);
            g2.fillRoundRect(0, 0, w, h, 12, 12);
            g2.setColor(Skin.BORDER);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
            g2.drawLine(BTN, 6, BTN, h - 7);
            g2.drawLine(w - BTN, 6, w - BTN, h - 7);

            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cy = h / 2;
            g2.setColor(value > min ? Skin.GOLD : Skin.BORDER);
            g2.drawLine(BTN / 2 - 5, cy, BTN / 2 + 5, cy);
            g2.setColor(value < max ? Skin.GOLD : Skin.BORDER);
            int px = w - BTN / 2;
            g2.drawLine(px - 5, cy, px + 5, cy);
            g2.drawLine(px, cy - 5, px, cy + 5);

            g2.setColor(Skin.TEXT);
            g2.setFont(Skin.font(Font.BOLD, 14));
            drawCentered(g2, signed(String.valueOf(value), min < 0), BTN, 0, w - 2 * BTN, h);
            focusRing(g2, this, 12);
            g2.dispose();
        }
    }
}
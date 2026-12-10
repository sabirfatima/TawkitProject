package ma.tawkit.ui.superadmin;

import ma.tawkit.ui.admin.AuditLogManagementPanel;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Journal d'audit global et détection des activités suspectes (SUPER_ADMIN).
 *
 * Refonte alignée sur « Gestion des super administrateurs » :
 *  - Journal global : cartes de statistiques, barre d'outils avec RECHERCHE INSTANTANÉE
 *    (loupe, croix, Échap, Ctrl+F), filtres Action / Période, compteur, export CSV,
 *    tableau lisible (actions colorées, dates courtes, tri numérique, double-clic = détail) ;
 *  - Activités suspectes : mêmes cartes, filtres, tableau + volet de détail qui ne
 *    s'écrase plus.
 *
 * Le tableau de AuditLogManagementPanel est réutilisé comme source de données, mais sa
 * barre de recherche d'origine (qui dépendait du bouton « Rechercher ») n'est plus affichée.
 */
public class SuperAdminAuditLogPanel extends JPanel {

    private static final String VIEW_GLOBAL = "GLOBAL";
    private static final String VIEW_SUSPICIOUS = "SUSPICIOUS";

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.FRENCH);

    private static final Color ROW_A = Skin.SURFACE;
    private static final Color ROW_B = new Color(22, 33, 57);
    private static final Color SELECTION = new Color(37, 99, 235, 170);
    private static final Color GRID = new Color(34, 48, 78);
    private static final Color CARD_BG = new Color(15, 24, 44, 240);

    private final AuditLogManagementPanel auditPanel;
    private final CardLayout viewLayout = new CardLayout();
    private final JPanel viewContainer = new JPanel(viewLayout);

    private final JButton globalTabBtn;
    private final JButton suspiciousTabBtn;

    // ---- Journal global
    private JTable globalTable;
    private TableRowSorter<TableModel> globalSorter;
    private TableModel watchedModel;
    private TableModelListener modelListener;
    private boolean globalAdjusting = false;

    private final SearchField searchField = new SearchField();
    private final JComboBox<String> actionFilter = new JComboBox<>(new String[]{"Toutes les actions"});
    private final JComboBox<String> periodFilter = new JComboBox<>(new String[]{
            "Toutes les dates", "Aujourd'hui", "7 derniers jours", "30 derniers jours"});
    private final JLabel globalCount = SaUi.label(" ", Font.PLAIN, 12, Skin.MUTED);
    private final JLabel flash = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);
    private final javax.swing.Timer flashTimer = new javax.swing.Timer(4500, e -> flash.setText(" "));
    private final javax.swing.Timer searchTimer = new javax.swing.Timer(120, e -> applyGlobalFilter());
    private final javax.swing.Timer globalRefreshTimer = new javax.swing.Timer(80, e -> onGlobalDataChanged());

    private final SaUi.StatCard totalCard = new SaUi.StatCard("ÉVÉNEMENTS", "Dans le journal chargé", Skin.GOLD);
    private final SaUi.StatCard todayCard = new SaUi.StatCard("AUJOURD'HUI", "Actions du jour", Skin.BLUE);
    private final SaUi.StatCard loginCard = new SaUi.StatCard("CONNEXIONS", "Ouvertures de session", Skin.GREEN);
    private final SaUi.StatCard changeCard = new SaUi.StatCard("MODIFICATIONS", "Créations, mises à jour, suppressions", Skin.AMBER);

    // ---- Activités suspectes
    private final DefaultTableModel alertsModel;
    private final JTable alertsTable;
    private final JTextArea detailArea;
    private final JLabel detailTitle = new JLabel("Détail de l'alerte sélectionnée");
    private final JLabel lastAnalysisLabel = new JLabel("Dernière analyse : -");
    private final JComboBox<String> severityFilter;
    private final JComboBox<String> categoryFilter;

    private final SaUi.StatCard kpiFailedLogins = new SaUi.StatCard("ÉCHECS CONNEXION", "Tentatives échouées", Skin.DANGER);
    private final SaUi.StatCard kpiUnusualLogins = new SaUi.StatCard("CONNEXIONS INSOLITES", "Hors plage habituelle", Skin.GOLD);
    private final SaUi.StatCard kpiRepeatedDeletes = new SaUi.StatCard("SUPPRESSIONS", "Actions répétées", new Color(235, 120, 50));
    private final SaUi.StatCard kpiSensitiveMods = new SaUi.StatCard("MODIFS SENSIBLES", "Rôles, réglages, comptes", Skin.BLUE);
    private final SaUi.StatCard kpiUnauthorized = new SaUi.StatCard("ACCÈS REFUSÉS", "Non autorisés", new Color(185, 65, 95));

    private final List<SuspiciousAlert> allAlerts = new ArrayList<>();
    private final List<SuspiciousAlert> filteredAlerts = new ArrayList<>();

    public SuperAdminAuditLogPanel() {
        this(new AuditLogManagementPanel());
    }

    SuperAdminAuditLogPanel(AuditLogManagementPanel auditPanel) {
        super(new BorderLayout(0, 14));
        this.auditPanel = auditPanel;

        setOpaque(false);
        setBorder(new EmptyBorder(6, 6, 10, 6));

        globalTabBtn = createPillButton("Journal global", true);
        suspiciousTabBtn = createPillButton("Activités suspectes", false);

        alertsModel = new DefaultTableModel(
                new String[]{"Sévérité", "Catégorie", "Utilisateur", "Événements", "Détection", "Dernière occurrence"},
                0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        alertsTable = new EmptyAwareTable(alertsModel, "Aucune activité suspecte détectée : tout est calme.");
        styleAlertsTable();
        alertsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedAlertDetail();
            }
        });

        detailArea = new JTextArea(4, 40);
        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(Skin.font(Font.PLAIN, 13));
        detailArea.setBackground(new Color(10, 17, 32));
        detailArea.setForeground(Skin.TEXT);
        detailArea.setBorder(new EmptyBorder(8, 12, 8, 12));
        detailArea.setText("Sélectionnez une alerte pour voir les détails et l'action recommandée.");

        severityFilter = new JComboBox<>(new String[]{"Toutes sévérités", "CRITIQUE", "ÉLEVÉE", "MOYENNE"});
        categoryFilter = new JComboBox<>(new String[]{
                "Toutes catégories",
                "Connexions échouées",
                "Connexions inhabituelles",
                "Suppressions répétées",
                "Modifications sensibles",
                "Accès non autorisés"
        });
        SaUi.styleCombo(severityFilter);
        SaUi.styleCombo(categoryFilter);
        severityFilter.setPreferredSize(new Dimension(180, 38));
        categoryFilter.setPreferredSize(new Dimension(220, 38));
        severityFilter.addActionListener(e -> renderFilteredAlerts());
        categoryFilter.addActionListener(e -> renderFilteredAlerts());

        add(createTopBar(), BorderLayout.NORTH);

        viewContainer.setOpaque(false);
        viewContainer.add(buildGlobalView(), VIEW_GLOBAL);
        viewContainer.add(buildSuspiciousView(), VIEW_SUSPICIOUS);
        add(viewContainer, BorderLayout.CENTER);

        // Ctrl+F : focus sur la recherche du journal
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "find");
        getActionMap().put("find", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                switchView(VIEW_GLOBAL);
                searchField.requestFocusInWindow();
                searchField.selectAll();
            }
        });

        switchView(VIEW_GLOBAL);
        refreshSuspiciousDetections();
    }

    // =====================================================================
    //  BARRE DU HAUT
    // =====================================================================

    private JComponent createTopBar() {
        JPanel top = new JPanel(new BorderLayout(12, 8));
        top.setOpaque(false);

        JLabel title = SaUi.label("Journal d'audit global", Font.BOLD, 26, Skin.TEXT);
        JLabel subtitle = SaUi.label("Consultation des actions système et détection des activités suspectes",
                Font.PLAIN, 13, Skin.MUTED);
        subtitle.setBorder(new EmptyBorder(5, 0, 0, 0));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        titles.add(title);
        titles.add(subtitle);

        Skin.Card tabs = new Skin.Card(new FlowLayout(FlowLayout.LEFT, 4, 4),
                new Color(11, 18, 36, 240), Skin.BORDER, 16);
        tabs.add(globalTabBtn);
        tabs.add(suspiciousTabBtn);

        globalTabBtn.addActionListener(e -> switchView(VIEW_GLOBAL));
        suspiciousTabBtn.addActionListener(e -> {
            switchView(VIEW_SUSPICIOUS);
            refreshSuspiciousDetections();
        });

        JButton analyzeBtn = createPrimaryButton("Actualiser l'analyse", Skin.BLUE);
        analyzeBtn.addActionListener(e -> {
            switchView(VIEW_SUSPICIOUS);
            refreshSuspiciousDetections();
        });

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightControls.setOpaque(false);
        rightControls.add(tabs);
        rightControls.add(analyzeBtn);

        top.add(titles, BorderLayout.WEST);
        top.add(rightControls, BorderLayout.EAST);
        return top;
    }

    private void switchView(String viewName) {
        viewLayout.show(viewContainer, viewName);
        boolean isGlobal = VIEW_GLOBAL.equals(viewName);
        stylePillButton(globalTabBtn, isGlobal);
        stylePillButton(suspiciousTabBtn, !isGlobal);
        revalidate();
        repaint();
    }

    // =====================================================================
    //  JOURNAL GLOBAL
    // =====================================================================

    private JComponent buildGlobalView() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setOpaque(false);

        globalTable = findFirstTable(auditPanel);
        if (globalTable == null) {
            // Secours : on affiche le panneau d'origine tel quel
            Skin.Card wrapper = new Skin.Card(new BorderLayout(),
                    new Color(13, 21, 39, 235), Skin.BORDER, 18);
            wrapper.setBorder(new EmptyBorder(12, 14, 14, 14));
            wrapper.add(auditPanel, BorderLayout.CENTER);
            root.add(wrapper, BorderLayout.CENTER);
            return root;
        }

        JPanel stats = new JPanel(new GridLayout(1, 4, 14, 0));
        stats.setOpaque(false);
        stats.add(totalCard);
        stats.add(todayCard);
        stats.add(loginCard);
        stats.add(changeCard);
        stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JComponent toolbar = createGlobalToolbar();
        toolbar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(stats);
        top.add(Box.createVerticalStrut(14));
        top.add(toolbar);

        Skin.Card tableCard = new Skin.Card(new BorderLayout(),
                new Color(13, 21, 39, 235), Skin.BORDER, 18);
        tableCard.setBorder(new EmptyBorder(10, 10, 10, 10));

        // On récupère le défileur du tableau d'origine (sans sa barre de recherche)
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, globalTable);
        if (sp == null) {
            sp = new JScrollPane(globalTable);
        }
        sp.putClientProperty("skin.skip", Boolean.TRUE);
        sp.setBorder(new LineBorder(Skin.BORDER, 1, true));
        sp.getViewport().setBackground(Skin.SURFACE);
        sp.setBackground(Skin.SURFACE);
        Skin.thinScrollBars(sp);
        tableCard.add(sp, BorderLayout.CENTER);

        styleGlobalTable();
        wireGlobalFilters();

        root.add(top, BorderLayout.NORTH);
        root.add(tableCard, BorderLayout.CENTER);
        return root;
    }

    private JComponent createGlobalToolbar() {
        searchField.setToolTipText("Recherche instantanée dans tout le journal (Ctrl+F)");
        SaUi.styleCombo(actionFilter);
        SaUi.styleCombo(periodFilter);
        actionFilter.setPreferredSize(new Dimension(190, 38));
        periodFilter.setPreferredSize(new Dimension(180, 38));

        SaUi.Btn exportBtn = new SaUi.Btn("Exporter CSV", new Color(70, 84, 112));
        exportBtn.addActionListener(e -> exportCsv());
        SaUi.Btn refreshBtn = new SaUi.Btn("Actualiser", Skin.BLUE);
        refreshBtn.addActionListener(e -> refreshGlobal());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(searchField);
        left.add(actionFilter);
        left.add(periodFilter);
        left.add(globalCount);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        right.add(flash);
        right.add(exportBtn);
        right.add(refreshBtn);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(left, BorderLayout.WEST);
        p.add(right, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return p;
    }

    private void wireGlobalFilters() {
        searchTimer.setRepeats(false);
        flashTimer.setRepeats(false);
        globalRefreshTimer.setRepeats(false);

        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(() -> {
            searchTimer.restart();
            searchField.repaint();
        }));
        actionFilter.addActionListener(e -> {
            if (!globalAdjusting) applyGlobalFilter();
        });
        periodFilter.addActionListener(e -> {
            if (!globalAdjusting) applyGlobalFilter();
        });

        modelListener = e -> globalRefreshTimer.restart();
        globalTable.addPropertyChangeListener("model", e -> {
            attachModel();
            onGlobalDataChanged();
        });
        attachModel();
        onGlobalDataChanged();
    }

    private void attachModel() {
        if (watchedModel != null) {
            watchedModel.removeTableModelListener(modelListener);
        }
        watchedModel = globalTable.getModel();
        watchedModel.addTableModelListener(modelListener);

        globalSorter = new TableRowSorter<>(watchedModel);
        for (int i = 0; i < watchedModel.getColumnCount(); i++) {
            String n = watchedModel.getColumnName(i).toLowerCase(Locale.ROOT);
            if (n.equals("id") || n.contains("utilisateur")) {
                globalSorter.setComparator(i, (a, b) -> Integer.compare(num(a), num(b)));
            }
        }
        globalTable.setRowSorter(globalSorter);
    }

    private static int num(Object o) {
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (Exception ex) {
            return 0;
        }
    }

    private static int colIndex(TableModel m, String contains) {
        for (int i = 0; i < m.getColumnCount(); i++) {
            if (m.getColumnName(i).toLowerCase(Locale.ROOT).contains(contains)) return i;
        }
        return -1;
    }

    /** Recalcule statistiques, liste des actions et filtre quand les données changent. */
    private void onGlobalDataChanged() {
        TableModel m = globalTable.getModel();
        int actionCol = colIndex(m, "action");
        int dateCol = colIndex(m, "date");

        int total = m.getRowCount(), today = 0, logins = 0, changes = 0;
        String td = LocalDate.now().toString();
        Set<String> actions = new TreeSet<>();

        for (int r = 0; r < total; r++) {
            if (dateCol >= 0 && String.valueOf(m.getValueAt(r, dateCol)).startsWith(td)) today++;
            if (actionCol >= 0) {
                String a = String.valueOf(m.getValueAt(r, actionCol));
                if (a != null && !a.isBlank() && !"null".equals(a)) actions.add(a);
                String up = a.toUpperCase(Locale.ROOT);
                if (up.startsWith("LOGIN")) logins++;
                else if (up.startsWith("CREATE") || up.startsWith("UPDATE") || up.startsWith("DELETE")) changes++;
            }
        }
        totalCard.setValue(total);
        todayCard.setValue(today);
        loginCard.setValue(logins);
        changeCard.setValue(changes);

        Object prev = actionFilter.getSelectedItem();
        globalAdjusting = true;
        actionFilter.removeAllItems();
        actionFilter.addItem("Toutes les actions");
        for (String a : actions) actionFilter.addItem(a);
        if (prev != null && actions.contains(prev.toString())) {
            actionFilter.setSelectedItem(prev);
        } else {
            actionFilter.setSelectedIndex(0);
        }
        globalAdjusting = false;

        applyGlobalFilter();
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private void applyGlobalFilter() {
        if (globalSorter == null) return;

        String q = normalize(searchField.getText());
        String[] terms = q.isEmpty() ? new String[0] : q.split("\\s+");
        int actionIdx = actionFilter.getSelectedIndex();
        String action = actionIdx > 0 ? String.valueOf(actionFilter.getSelectedItem()) : null;

        LocalDate today = LocalDate.now();
        LocalDate cutoff = switch (periodFilter.getSelectedIndex()) {
            case 1 -> today;
            case 2 -> today.minusDays(6);
            case 3 -> today.minusDays(29);
            default -> null;
        };

        TableModel m = globalTable.getModel();
        final int actionCol = colIndex(m, "action");
        final int dateCol = colIndex(m, "date");

        globalSorter.setRowFilter(new RowFilter<TableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends TableModel, ? extends Integer> e) {
                if (action != null && actionCol >= 0 && !action.equalsIgnoreCase(e.getStringValue(actionCol))) {
                    return false;
                }
                if (cutoff != null) {
                    if (dateCol < 0) return false;
                    String d = e.getStringValue(dateCol);
                    if (d == null || d.length() < 10) return false;
                    try {
                        if (LocalDate.parse(d.substring(0, 10)).isBefore(cutoff)) return false;
                    } catch (Exception ex) {
                        return false;
                    }
                }
                if (terms.length > 0) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < e.getValueCount(); i++) {
                        sb.append(e.getStringValue(i)).append(' ');
                    }
                    String hay = normalize(sb.toString());
                    for (String t : terms) {
                        if (!hay.contains(t)) return false;
                    }
                }
                return true;
            }
        });

        int shown = globalTable.getRowCount();
        int total = m.getRowCount();
        globalCount.setText(shown == total
                ? total + (total > 1 ? " événements" : " événement")
                : shown + " sur " + total);
    }

    private void styleGlobalTable() {
        JTable t = globalTable;
        t.putClientProperty("skin.skip", Boolean.TRUE);
        t.setRowHeight(40);
        t.setFont(Skin.font(Font.PLAIN, 14));
        t.setBackground(Skin.SURFACE);
        t.setForeground(Skin.TEXT);
        t.setGridColor(GRID);
        t.setShowVerticalLines(false);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setSelectionBackground(SELECTION);
        t.setSelectionForeground(Color.WHITE);
        t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTableHeader h = t.getTableHeader();
        if (h != null) {
            h.setReorderingAllowed(false);
            h.setPreferredSize(new Dimension(0, 42));
            h.setFont(Skin.font(Font.BOLD, 13));
            h.setBackground(new Color(22, 34, 58));
            h.setForeground(Skin.GOLD);
        }

        AuditCellRenderer renderer = new AuditCellRenderer();
        t.setDefaultRenderer(Object.class, renderer);
        t.setDefaultRenderer(Number.class, renderer);
        t.setDefaultRenderer(Integer.class, renderer);
        t.setDefaultRenderer(Long.class, renderer);
        for (int i = 0; i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setCellRenderer(null);
        }
        int[] widths = {70, 130, 150, 200, 420, 180};
        for (int i = 0; i < widths.length && i < t.getColumnModel().getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && t.rowAtPoint(e.getPoint()) >= 0) {
                    showRowDetail(t, t.getSelectedRow());
                }
            }
        });
    }

    private void showRowDetail(JTable t, int viewRow) {
        if (viewRow < 0) return;
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < t.getColumnCount(); c++) {
            Object v = t.getValueAt(viewRow, c);
            sb.append(t.getColumnName(c)).append(" : ").append(v == null ? "-" : v).append("\n");
        }
        SaUi.message(this, "Détail de l'entrée d'audit", sb.toString().trim(), false);
    }

    /** Recharge les données via le panneau d'origine (équivalent de son bouton « Rechercher »). */
    private void refreshGlobal() {
        for (JTextField tf : findAll(auditPanel, JTextField.class)) {
            tf.setText("");
        }
        for (JComboBox<?> cb : findAll(auditPanel, JComboBox.class)) {
            if (cb.getItemCount() > 0) cb.setSelectedIndex(0);
        }
        boolean clicked = false;
        for (JButton b : findAll(auditPanel, JButton.class)) {
            String txt = b.getText() == null ? "" : b.getText().toLowerCase(Locale.ROOT);
            if (txt.contains("recherch") || txt.contains("actualis")) {
                b.doClick();
                clicked = true;
                break;
            }
        }
        if (clicked) {
            flash("Journal actualisé.", Skin.GREEN);
            javax.swing.Timer t = new javax.swing.Timer(700, ev -> refreshSuspiciousDetections());
            t.setRepeats(false);
            t.start();
        } else {
            flash("Rechargement indisponible.", Skin.AMBER);
        }
    }

    private void exportCsv() {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Exporter le journal affiché");
        ch.setSelectedFile(new File("journal_audit.csv"));
        if (ch.showSaveDialog(this) != JFileChooser.APPROVE_OPTION || ch.getSelectedFile() == null) return;

        try (BufferedWriter w = Files.newBufferedWriter(ch.getSelectedFile().toPath(), StandardCharsets.UTF_8)) {
            w.write('\uFEFF');
            int cols = globalTable.getColumnCount();
            for (int c = 0; c < cols; c++) {
                w.write(csv(globalTable.getColumnName(c)));
                w.write(c < cols - 1 ? ";" : "\n");
            }
            for (int r = 0; r < globalTable.getRowCount(); r++) {
                for (int c = 0; c < cols; c++) {
                    Object v = globalTable.getValueAt(r, c);
                    w.write(csv(v == null ? "" : v.toString()));
                    w.write(c < cols - 1 ? ";" : "\n");
                }
            }
            flash(globalTable.getRowCount() + " lignes exportées.", Skin.GREEN);
        } catch (IOException ex) {
            SaUi.message(this, "Erreur", "Export impossible : " + ex.getMessage(), true);
        }
    }

    private static String csv(String s) {
        String v = s.replace("\"", "\"\"");
        return "\"" + v + "\"";
    }

    private void flash(String text, Color color) {
        flash.setForeground(color);
        flash.setText(text);
        flashTimer.restart();
    }

    // =====================================================================
    //  ACTIVITÉS SUSPECTES
    // =====================================================================

    private JComponent buildSuspiciousView() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setOpaque(false);

        JPanel kpiRow = new JPanel(new GridLayout(1, 5, 14, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(kpiFailedLogins);
        kpiRow.add(kpiUnusualLogins);
        kpiRow.add(kpiRepeatedDeletes);
        kpiRow.add(kpiSensitiveMods);
        kpiRow.add(kpiUnauthorized);
        kpiRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpiRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        SaUi.Btn resetBtn = new SaUi.Btn("Réinitialiser", new Color(70, 84, 112));
        resetBtn.addActionListener(e -> {
            severityFilter.setSelectedIndex(0);
            categoryFilter.setSelectedIndex(0);
            renderFilteredAlerts();
        });

        lastAnalysisLabel.setFont(Skin.font(Font.PLAIN, 12));
        lastAnalysisLabel.setForeground(Skin.MUTED);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(severityFilter);
        left.add(categoryFilter);
        left.add(resetBtn);

        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(lastAnalysisLabel, BorderLayout.EAST);
        toolbar.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolbar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(kpiRow);
        top.add(Box.createVerticalStrut(14));
        top.add(toolbar);

        Skin.Card tableCard = new Skin.Card(new BorderLayout(),
                new Color(12, 20, 38, 240), Skin.BORDER, 18);
        tableCard.setBorder(new EmptyBorder(10, 10, 10, 10));
        JScrollPane tableScroll = new JScrollPane(alertsTable);
        tableScroll.putClientProperty("skin.skip", Boolean.TRUE);
        tableScroll.setBorder(new LineBorder(Skin.BORDER, 1, true));
        tableScroll.getViewport().setBackground(Skin.SURFACE);
        tableScroll.setBackground(Skin.SURFACE);
        Skin.thinScrollBars(tableScroll);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        Skin.Card detailCard = new Skin.Card(new BorderLayout(0, 8), CARD_BG, Skin.BORDER, 16);
        detailCard.setBorder(new EmptyBorder(10, 14, 12, 14));

        detailTitle.setFont(Skin.font(Font.BOLD, 14));
        detailTitle.setForeground(Skin.GOLD);

        SaUi.Btn copyBtn = new SaUi.Btn("Copier", new Color(70, 84, 112));
        copyBtn.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(detailArea.getText()), null));

        JPanel detailHeader = new JPanel(new BorderLayout());
        detailHeader.setOpaque(false);
        detailHeader.add(detailTitle, BorderLayout.WEST);
        detailHeader.add(copyBtn, BorderLayout.EAST);

        JScrollPane detailScroll = new JScrollPane(detailArea);
        detailScroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER));
        detailScroll.setPreferredSize(new Dimension(100, 84));
        Skin.thinScrollBars(detailScroll);

        detailCard.add(detailHeader, BorderLayout.NORTH);
        detailCard.add(detailScroll, BorderLayout.CENTER);

        root.add(top, BorderLayout.NORTH);
        root.add(tableCard, BorderLayout.CENTER);
        root.add(detailCard, BorderLayout.SOUTH);
        return root;
    }

    private void styleAlertsTable() {
        alertsTable.putClientProperty("skin.skip", Boolean.TRUE);
        alertsTable.setRowHeight(40);
        alertsTable.setFont(Skin.font(Font.PLAIN, 14));
        alertsTable.setBackground(Skin.SURFACE);
        alertsTable.setForeground(Skin.TEXT);
        alertsTable.setGridColor(GRID);
        alertsTable.setShowVerticalLines(false);
        alertsTable.setIntercellSpacing(new Dimension(0, 1));
        alertsTable.setFillsViewportHeight(true);
        alertsTable.setSelectionBackground(SELECTION);
        alertsTable.setSelectionForeground(Color.WHITE);
        alertsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTableHeader h = alertsTable.getTableHeader();
        h.setReorderingAllowed(false);
        h.setPreferredSize(new Dimension(0, 42));
        h.setFont(Skin.font(Font.BOLD, 13));
        h.setBackground(new Color(22, 34, 58));
        h.setForeground(Skin.GOLD);

        SeverityRenderer r = new SeverityRenderer();
        alertsTable.setDefaultRenderer(Object.class, r);
        alertsTable.setDefaultRenderer(Integer.class, r);

        int[] widths = {120, 190, 120, 100, 360, 180};
        for (int i = 0; i < widths.length; i++) {
            alertsTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    // =====================================================================
    //  BOUTONS
    // =====================================================================

    private JButton createPillButton(String text, boolean active) {
        JButton btn = new JButton(text);
        btn.setFont(Skin.font(Font.BOLD, 13));
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(9, 18, 9, 18));
        stylePillButton(btn, active);
        return btn;
    }

    private void stylePillButton(JButton btn, boolean active) {
        if (active) {
            btn.setBackground(Skin.BLUE);
            btn.setForeground(Color.WHITE);
        } else {
            btn.setBackground(new Color(24, 36, 62));
            btn.setForeground(Skin.TEXT);
        }
    }

    private JButton createPrimaryButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(Skin.font(Font.BOLD, 13));
        btn.setForeground(Color.WHITE);
        btn.setBackground(bg);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(9, 16, 9, 16));
        return btn;
    }

    // =====================================================================
    //  ANALYSE
    // =====================================================================

    public void refreshSuspiciousDetections() {
        // Lecture du tableau sur le thread Swing, calcul en arrière-plan
        final List<AuditEntry> entries = collectEntries();
        detailTitle.setText("Analyse en cours...");
        new SwingWorker<List<SuspiciousAlert>, Void>() {
            @Override
            protected List<SuspiciousAlert> doInBackground() {
                return analyzeEntries(entries);
            }

            @Override
            protected void done() {
                try {
                    allAlerts.clear();
                    allAlerts.addAll(get());
                    updateKpis();
                    renderFilteredAlerts();
                    lastAnalysisLabel.setText("Dernière analyse : "
                            + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                            + "  ·  " + entries.size() + " événements examinés");
                } catch (Exception ex) {
                    detailTitle.setText("Erreur d'analyse");
                    detailArea.setText("Erreur d'analyse : " + ex.getMessage());
                }
            }
        }.execute();
    }

    private List<AuditEntry> collectEntries() {
        List<AuditEntry> list = new ArrayList<>();

        for (String methodName : List.of("getEntries", "getLogs", "getAuditLogs", "loadLogs", "findAll")) {
            Object raw = invokeNoArg(auditPanel, methodName);
            if (raw instanceof Collection<?> col) {
                for (Object item : col) {
                    AuditEntry entry = parseAuditObject(item);
                    if (entry != null) {
                        list.add(entry);
                    }
                }
                if (!list.isEmpty()) {
                    return list;
                }
            }
        }

        JTable foundTable = globalTable != null ? globalTable : findFirstTable(auditPanel);
        if (foundTable != null) {
            TableModel model = foundTable.getModel();
            for (int r = 0; r < model.getRowCount(); r++) {
                String id = cellStr(model, r, 0);
                String user = cellStr(model, r, 1);
                String action = cellStr(model, r, 2);
                String entity = cellStr(model, r, 3);
                String details = cellStr(model, r, 4);
                String dateStr = cellStr(model, r, 5);
                list.add(new AuditEntry(id, user, action, entity, details, parseDate(dateStr)));
            }
        }
        return list;
    }

    private List<SuspiciousAlert> analyzeEntries(List<AuditEntry> entries) {
        List<SuspiciousAlert> alerts = new ArrayList<>();
        if (entries.isEmpty()) {
            return alerts;
        }

        Map<String, List<AuditEntry>> byUser = new HashMap<>();
        Map<String, List<AuditEntry>> failedLoginsByUser = new HashMap<>();
        Map<String, List<AuditEntry>> deletesByUser = new HashMap<>();

        for (AuditEntry e : entries) {
            String userKey = (e.user == null || e.user.isBlank()) ? "inconnu" : e.user.trim();
            byUser.computeIfAbsent(userKey, k -> new ArrayList<>()).add(e);

            String actionUpper = e.action == null ? "" : e.action.toUpperCase(Locale.ROOT);
            String detailsUpper = e.details == null ? "" : e.details.toUpperCase(Locale.ROOT);
            String entityUpper = e.entity == null ? "" : e.entity.toUpperCase(Locale.ROOT);

            if (actionUpper.contains("FAIL") || actionUpper.contains("LOGIN_ERR")
                    || detailsUpper.contains("ÉCHEC") || detailsUpper.contains("ECHEC")
                    || detailsUpper.contains("FAILED") || detailsUpper.contains("INVALID PASSWORD")
                    || detailsUpper.contains("MOT DE PASSE INCORRECT")) {
                failedLoginsByUser.computeIfAbsent(userKey, k -> new ArrayList<>()).add(e);
            }

            if (actionUpper.contains("UNAUTHORIZED") || actionUpper.contains("FORBIDDEN")
                    || actionUpper.contains("ACCESS_DENIED") || detailsUpper.contains("NON AUTORIS")
                    || detailsUpper.contains("ACCÈS REFUS") || detailsUpper.contains("ACCES REFUS")
                    || detailsUpper.contains("PERMISSION") || detailsUpper.contains("403")) {
                alerts.add(new SuspiciousAlert(
                        "CRITIQUE",
                        "Accès non autorisés",
                        userKey,
                        1,
                        "Tentative d'accès refusée sur " + e.entity,
                        e.timestamp,
                        "Action : " + e.action + " | Entité : " + e.entity
                                + "\nDétails : " + e.details
                                + "\nRecommandation : Vérifier les permissions et l'origine de la requête.",
                        "UNAUTHORIZED"
                ));
            }

            if (actionUpper.contains("DELETE") || actionUpper.contains("SUPPR")
                    || actionUpper.contains("REMOVE") || actionUpper.contains("PURGE")) {
                deletesByUser.computeIfAbsent(userKey, k -> new ArrayList<>()).add(e);
            }

            boolean sensitiveEntity = entityUpper.contains("APP_USER") || entityUpper.contains("USER")
                    || entityUpper.contains("ROLE") || entityUpper.contains("SETTING")
                    || entityUpper.contains("CALCULATION") || entityUpper.contains("SECURITY");
            boolean sensitiveAction = actionUpper.contains("UPDATE") || actionUpper.contains("EDIT")
                    || actionUpper.contains("ROLE") || actionUpper.contains("LOCK")
                    || actionUpper.contains("UNLOCK") || actionUpper.contains("CONFIG")
                    || detailsUpper.contains("RÔLE") || detailsUpper.contains("ROLE")
                    || detailsUpper.contains("STATUT") || detailsUpper.contains("ADMIN");

            if (sensitiveEntity && sensitiveAction && !actionUpper.startsWith("LOGIN")) {
                alerts.add(new SuspiciousAlert(
                        "ÉLEVÉE",
                        "Modifications sensibles",
                        userKey,
                        1,
                        "Modification sensible sur " + e.entity + " (" + e.action + ")",
                        e.timestamp,
                        "Entité : " + e.entity + " | Action : " + e.action
                                + "\nDétails : " + e.details
                                + "\nRecommandation : Valider ce changement auprès de la gouvernance.",
                        "SENSITIVE_MOD"
                ));
            }
        }

        for (Map.Entry<String, List<AuditEntry>> item : failedLoginsByUser.entrySet()) {
            List<AuditEntry> list = item.getValue();
            if (list.size() >= 3) {
                alerts.add(new SuspiciousAlert(
                        "CRITIQUE",
                        "Connexions échouées",
                        item.getKey(),
                        list.size(),
                        list.size() + " tentatives de connexion échouées",
                        latestTimestamp(list),
                        "Utilisateur : " + item.getKey() + " | Échecs : " + list.size()
                                + "\nDernier détail : " + list.get(list.size() - 1).details
                                + "\nRecommandation : Surveiller le compte et vérifier une tentative brute-force.",
                        "FAILED_LOGIN"
                ));
            }
        }

        for (Map.Entry<String, List<AuditEntry>> item : deletesByUser.entrySet()) {
            List<AuditEntry> list = item.getValue();
            if (list.size() >= 3) {
                alerts.add(new SuspiciousAlert(
                        "ÉLEVÉE",
                        "Suppressions répétées",
                        item.getKey(),
                        list.size(),
                        list.size() + " suppressions répétées détectées",
                        latestTimestamp(list),
                        "Utilisateur : " + item.getKey() + " | Suppressions : " + list.size()
                                + "\nDernière entité : " + list.get(list.size() - 1).entity
                                + "\nRecommandation : Vérifier l'intégrité des données supprimées.",
                        "REPEATED_DELETE"
                ));
            }
        }

        for (Map.Entry<String, List<AuditEntry>> item : byUser.entrySet()) {
            List<AuditEntry> userEntries = new ArrayList<>(item.getValue());
            userEntries.sort(Comparator.comparing(a -> a.timestamp != null ? a.timestamp : LocalDateTime.MIN));

            List<AuditEntry> nightLogins = new ArrayList<>();
            int rapidBurstCount = 0;
            LocalDateTime prevLogin = null;

            for (AuditEntry e : userEntries) {
                String act = e.action == null ? "" : e.action.toUpperCase(Locale.ROOT);
                if (act.contains("LOGIN") && e.timestamp != null) {
                    int hour = e.timestamp.getHour();
                    if (hour >= 0 && hour < 5) {
                        nightLogins.add(e);
                    }
                    if (prevLogin != null && Duration.between(prevLogin, e.timestamp).toMinutes() < 2) {
                        rapidBurstCount++;
                    }
                    prevLogin = e.timestamp;
                }
            }

            if (!nightLogins.isEmpty()) {
                alerts.add(new SuspiciousAlert(
                        "MOYENNE",
                        "Connexions inhabituelles",
                        item.getKey(),
                        nightLogins.size(),
                        "Connexion hors plage habituelle (00h–05h)",
                        latestTimestamp(nightLogins),
                        "Utilisateur : " + item.getKey() + " | Connexions nocturnes : " + nightLogins.size()
                                + "\nDernière occurrence : " + formatTs(latestTimestamp(nightLogins))
                                + "\nRecommandation : Confirmer l'activité nocturne avec l'administrateur.",
                        "UNUSUAL_LOGIN"
                ));
            } else if (rapidBurstCount >= 3) {
                alerts.add(new SuspiciousAlert(
                        "MOYENNE",
                        "Connexions inhabituelles",
                        item.getKey(),
                        rapidBurstCount,
                        "Rafale de connexions rapprochées (< 2 min)",
                        latestTimestamp(userEntries),
                        "Utilisateur : " + item.getKey() + " | Rafales : " + rapidBurstCount
                                + "\nRecommandation : Vérifier les reconnexions répétées.",
                        "UNUSUAL_LOGIN"
                ));
            }
        }

        alerts.sort(Comparator
                .comparingInt((SuspiciousAlert a) -> severityRank(a.severity))
                .thenComparing((SuspiciousAlert a) -> a.lastOccurrence != null ? a.lastOccurrence : LocalDateTime.MIN,
                        Comparator.reverseOrder()));
        return alerts;
    }

    private void updateKpis() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("FAILED_LOGIN", 0);
        counts.put("UNUSUAL_LOGIN", 0);
        counts.put("REPEATED_DELETE", 0);
        counts.put("SENSITIVE_MOD", 0);
        counts.put("UNAUTHORIZED", 0);

        for (SuspiciousAlert a : allAlerts) {
            counts.computeIfPresent(a.code, (k, v) -> v + Math.max(1, a.count));
        }

        kpiFailedLogins.setValue(counts.get("FAILED_LOGIN"));
        kpiUnusualLogins.setValue(counts.get("UNUSUAL_LOGIN"));
        kpiRepeatedDeletes.setValue(counts.get("REPEATED_DELETE"));
        kpiSensitiveMods.setValue(counts.get("SENSITIVE_MOD"));
        kpiUnauthorized.setValue(counts.get("UNAUTHORIZED"));

        suspiciousTabBtn.setText(allAlerts.isEmpty()
                ? "Activités suspectes"
                : "Activités suspectes (" + allAlerts.size() + ")");
    }

    private void renderFilteredAlerts() {
        String sev = (String) severityFilter.getSelectedItem();
        String cat = (String) categoryFilter.getSelectedItem();

        alertsModel.setRowCount(0);
        filteredAlerts.clear();

        for (SuspiciousAlert alert : allAlerts) {
            boolean matchSev = sev == null || "Toutes sévérités".equals(sev) || sev.equalsIgnoreCase(alert.severity);
            boolean matchCat = cat == null || "Toutes catégories".equals(cat) || cat.equalsIgnoreCase(alert.category);
            if (matchSev && matchCat) {
                filteredAlerts.add(alert);
                alertsModel.addRow(new Object[]{
                        alert.severity,
                        alert.category,
                        alert.user,
                        alert.count,
                        alert.summary,
                        formatTs(alert.lastOccurrence)
                });
            }
        }

        if (filteredAlerts.isEmpty()) {
            detailTitle.setText("Aucune alerte");
            detailArea.setText("Aucune activité suspecte détectée pour les critères sélectionnés.");
        } else {
            alertsTable.setRowSelectionInterval(0, 0);
            showSelectedAlertDetail();
        }
    }

    private void showSelectedAlertDetail() {
        int row = alertsTable.getSelectedRow();
        if (row < 0 || row >= filteredAlerts.size()) return;
        SuspiciousAlert a = filteredAlerts.get(row);
        detailTitle.setText(a.severity + "  ·  " + a.category + "  ·  Utilisateur " + a.user);
        detailArea.setText(a.detail);
        detailArea.setCaretPosition(0);
    }

    private static int severityRank(String severity) {
        return switch (severity.toUpperCase(Locale.ROOT)) {
            case "CRITIQUE" -> 0;
            case "ÉLEVÉE", "ELEVEE" -> 1;
            case "MOYENNE" -> 2;
            default -> 3;
        };
    }

    private static LocalDateTime latestTimestamp(List<AuditEntry> entries) {
        return entries.stream()
                .map(e -> e.timestamp)
                .filter(t -> t != null)
                .max(LocalDateTime::compareTo)
                .orElse(LocalDateTime.now());
    }

    private static String formatTs(LocalDateTime dt) {
        return dt != null ? dt.format(TS_FMT) : "-";
    }

    private static LocalDateTime parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String clean = raw.trim();
        if (clean.length() >= 19) {
            try {
                return LocalDateTime.parse(clean.substring(0, 19).replace(' ', 'T'));
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static String cellStr(TableModel model, int row, int col) {
        if (col >= model.getColumnCount()) return "";
        Object v = model.getValueAt(row, col);
        return v == null ? "" : v.toString();
    }

    private static JTable findFirstTable(Container container) {
        for (Component c : container.getComponents()) {
            if (c instanceof JTable t) return t;
            if (c instanceof Container child) {
                JTable found = findFirstTable(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static <T extends Component> List<T> findAll(Container container, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component c : container.getComponents()) {
            if (type.isInstance(c)) {
                result.add(type.cast(c));
            }
            if (c instanceof Container child) {
                result.addAll(findAll(child, type));
            }
        }
        return result;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) return null;
        try {
            Method m = target.getClass().getMethod(name);
            m.setAccessible(true);
            return m.invoke(target);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static AuditEntry parseAuditObject(Object obj) {
        if (obj == null) return null;
        String id = strField(obj, "id", "getId");
        String user = strField(obj, "username", "getUsername", "userId", "getUserId", "actor", "getActor");
        String action = strField(obj, "action", "getAction");
        String entity = strField(obj, "entity", "getEntity", "target", "getTarget");
        String details = strField(obj, "details", "getDetails", "description", "getDescription");
        Object tsObj = objField(obj, "createdAt", "getCreatedAt", "timestamp", "getTimestamp", "date", "getDate");

        LocalDateTime ldt = null;
        if (tsObj instanceof LocalDateTime t) {
            ldt = t;
        } else if (tsObj instanceof Instant inst) {
            ldt = LocalDateTime.ofInstant(inst, ZoneId.systemDefault());
        } else if (tsObj instanceof java.sql.Timestamp sqlTs) {
            ldt = sqlTs.toLocalDateTime();
        } else if (tsObj != null) {
            ldt = parseDate(tsObj.toString());
        }

        return new AuditEntry(id, user, action, entity, details, ldt);
    }

    private static String strField(Object obj, String... names) {
        Object v = objField(obj, names);
        return v == null ? "" : v.toString();
    }

    private static Object objField(Object obj, String... names) {
        for (String name : names) {
            try {
                Method m = obj.getClass().getMethod(name);
                m.setAccessible(true);
                return m.invoke(obj);
            } catch (Exception ignored) {
            }
            try {
                var f = obj.getClass().getDeclaredField(name);
                f.setAccessible(true);
                return f.get(obj);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private record AuditEntry(
            String id,
            String user,
            String action,
            String entity,
            String details,
            LocalDateTime timestamp
    ) {}

    private record SuspiciousAlert(
            String severity,
            String category,
            String user,
            int count,
            String summary,
            LocalDateTime lastOccurrence,
            String detail,
            String code
    ) {}

    // =====================================================================
    //  COMPOSANTS ET RENDUS
    // =====================================================================

    /** Champ de recherche : loupe à gauche, croix pour effacer à droite, Échap pour vider. */
    private static final class SearchField extends SaUi.Field {

        SearchField() {
            super("Rechercher : utilisateur, action, entité, détails…", 26);
            setPadding(36, 32);
            setPreferredSize(new Dimension(380, 38));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!getText().isEmpty() && e.getX() > getWidth() - 30) {
                        setText("");
                        requestFocusInWindow();
                    }
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    boolean onClear = !getText().isEmpty() && e.getX() > getWidth() - 30;
                    setCursor(Cursor.getPredefinedCursor(onClear ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
                }
            });
            getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clear");
            getActionMap().put("clear", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    setText("");
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cy = getHeight() / 2;
            g2.setColor(hasFocus() ? Skin.GOLD : Skin.MUTED);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(13, cy - 8, 11, 11);
            g2.drawLine(22, cy + 1, 27, cy + 6);
            if (!getText().isEmpty()) {
                int x = getWidth() - 20;
                g2.setColor(Skin.MUTED);
                g2.drawLine(x - 4, cy - 4, x + 4, cy + 4);
                g2.drawLine(x - 4, cy + 4, x + 4, cy - 4);
            }
            g2.dispose();
        }
    }

    /** Tableau qui affiche un message quand il est vide. */
    private static final class EmptyAwareTable extends JTable {
        private final String emptyText;

        EmptyAwareTable(TableModel model, String emptyText) {
            super(model);
            this.emptyText = emptyText;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getRowCount() == 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(Skin.font(Font.PLAIN, 14));
                g2.setColor(Skin.MUTED);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(emptyText, Math.max(8, (getWidth() - fm.stringWidth(emptyText)) / 2), 70);
                g2.dispose();
            }
        }
    }

    /** Rendu du journal global : actions colorées, dates courtes, info-bulle. */
    private static final class AuditCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            String text = value == null ? "" : value.toString();
            String col = table.getColumnName(column).toLowerCase(Locale.ROOT);
            boolean isDate = col.contains("date");
            boolean isAction = col.equals("action");
            boolean isId = col.equals("id") || col.contains("utilisateur");

            if (isDate && text.length() > 19) {
                text = text.substring(0, 19).replace('T', ' ');
            }

            super.getTableCellRendererComponent(table, text, isSelected, false, row, column);
            setBorder(new EmptyBorder(0, 14, 0, 10));
            setHorizontalAlignment(isId || isDate ? SwingConstants.CENTER : SwingConstants.LEFT);
            setFont(isAction ? Skin.font(Font.BOLD, 13) : Skin.font(Font.PLAIN, 14));
            setToolTipText(value == null || value.toString().isEmpty() ? null : value.toString());

            setBackground(isSelected ? table.getSelectionBackground() : row % 2 == 0 ? ROW_A : ROW_B);
            setForeground(isSelected ? Color.WHITE : isAction ? actionColor(text) : Skin.TEXT);
            return this;
        }

        private static Color actionColor(String action) {
            String a = action.toUpperCase(Locale.ROOT);
            if (a.contains("FAIL") || a.contains("DELETE") || a.contains("DENIED")) {
                return new Color(248, 113, 113);
            }
            if (a.startsWith("LOGIN")) return new Color(74, 222, 128);
            if (a.startsWith("CREATE")) return new Color(96, 165, 250);
            if (a.startsWith("UPDATE")) return new Color(251, 191, 36);
            if (a.startsWith("SYNC")) return new Color(167, 139, 250);
            return Skin.TEXT;
        }
    }

    /** Rendu des alertes : sévérité colorée, colonnes numériques centrées. */
    private static final class SeverityRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            String text = value == null ? "" : value.toString();
            boolean isSeverity = column == 0 && !text.isEmpty();
            super.getTableCellRendererComponent(table, isSeverity ? "●  " + text : text,
                    isSelected, false, row, column);

            setBorder(new EmptyBorder(0, 14, 0, 10));
            setHorizontalAlignment(column == 3 || column == 5 ? SwingConstants.CENTER : SwingConstants.LEFT);
            setFont(isSeverity ? Skin.font(Font.BOLD, 13) : Skin.font(Font.PLAIN, 14));
            setToolTipText(text.isEmpty() ? null : text);

            setBackground(isSelected ? table.getSelectionBackground() : row % 2 == 0 ? ROW_A : ROW_B);
            setForeground(isSelected ? Color.WHITE : Skin.TEXT);
            if (!isSelected && isSeverity) {
                String sev = text.toUpperCase(Locale.ROOT);
                if ("CRITIQUE".equals(sev)) {
                    setForeground(new Color(255, 105, 105));
                } else if (sev.startsWith("ÉLEV") || sev.startsWith("ELEV")) {
                    setForeground(new Color(255, 175, 75));
                } else {
                    setForeground(Skin.GOLD);
                }
            }
            return this;
        }
    }
}
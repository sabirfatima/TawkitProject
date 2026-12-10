package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.AuditService;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;
import ma.tawkit.ui.superadmin.SaUi.Btn;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.*;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.ZoneId;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Gestion des pays et des villes – Super administration.
 *
 * - Tous les pays du monde (norme ISO 3166, noms FR / AR / EN) en un clic.
 * - Villes prédéfinies pour de nombreux pays + saisie manuelle pour N'IMPORTE quelle ville
 *   + import CSV (code_pays;nom_fr;nom_ar;nom_en) pour charger de grandes listes.
 * - Contrôle des doublons, nombre de villes par pays, filtre pays → villes,
 *   suppression sécurisée, audit de chaque action.
 */
public class CountryCityManagementPanel extends JPanel {

    // colonnes
    private static final String[] COUNTRY_COLS = {"ID", "Code ISO", "Nom français", "Nom arabe", "Nom anglais", "Villes"};
    private static final String[] CITY_COLS = {"ID", "Nom français", "Nom arabe", "Nom anglais", "Pays", "Code",
            "Fuseau horaire", "Coordonnées", "PaysId"};
    private static final int CITY_COL_COUNTRY_ID = 8;

    private final CountryDao countryDao = new CountryDao();
    private final CityDao cityDao = new CityDao();
    private final AuditService audit = new AuditService();

    private final DefaultTableModel countryModel = new DefaultTableModel(COUNTRY_COLS, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 || c == 5 ? Integer.class : String.class; }
    };
    private final DefaultTableModel cityModel = new DefaultTableModel(CITY_COLS, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 || c == CITY_COL_COUNTRY_ID ? Integer.class : String.class; }
    };

    private final JTable countryTable = new JTable(countryModel);
    private final JTable cityTable = new JTable(cityModel);
    private final TableRowSorter<DefaultTableModel> countrySorter = new TableRowSorter<>(countryModel);
    private final TableRowSorter<DefaultTableModel> citySorter = new TableRowSorter<>(cityModel);

    private final JTabbedPane tabs = new JTabbedPane();
    private final SaUi.Field searchField = new SaUi.Field("Rechercher un pays, une ville, un code…", 26);
    private final JComboBox<CountryItem> cityCountryFilter = new JComboBox<>();
    private boolean adjustingCombo = false;

    private final JLabel countLabel = SaUi.label(" ", Font.PLAIN, 12, Skin.MUTED);
    private final JLabel flash = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);
    private final javax.swing.Timer flashTimer = new javax.swing.Timer(5000, e -> flash.setText(" "));
    private final javax.swing.Timer searchTimer = new javax.swing.Timer(120, e -> applyFilters());

    private final SaUi.StatCard countriesCard = new SaUi.StatCard("PAYS", "Référentiel géographique", Skin.GOLD);
    private final SaUi.StatCard citiesCard = new SaUi.StatCard("VILLES", "Localisations enregistrées", Skin.BLUE);
    private final SaUi.StatCard emptyCard = new SaUi.StatCard("PAYS SANS VILLE", "À compléter", Skin.AMBER);

    private final JLabel statsLabel = SaUi.label(" ", Font.BOLD, 14, Skin.GOLD);

    private final Btn editBtn = new Btn("Modifier", Skin.BLUE);
    private final Btn deleteBtn = new Btn("Supprimer", Skin.DANGER);

    // détail : villes du pays sélectionné
    private final DefaultTableModel detailModel = new DefaultTableModel(
            new Object[]{"Ville", "Nom arabe", "Nom anglais", "Fuseau horaire", "Coordonnées"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable detailTable = new JTable(detailModel);
    private final TableRowSorter<DefaultTableModel> detailSorter = new TableRowSorter<>(detailModel);
    private final JLabel detailTitle = SaUi.label(" ", Font.BOLD, 14, Skin.GOLD);
    private List<City> detailCities = new ArrayList<>();

    private List<Country> allCountries = new ArrayList<>();
    private List<City> allCities = new ArrayList<>();
    private Map<Integer, Integer> cityCount = new HashMap<>();
    private Map<Integer, Country> countryById = new HashMap<>();

    public CountryCityManagementPanel() {
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(createHeader());
        top.add(Box.createVerticalStrut(8));
        top.add(createStats());
        top.add(Box.createVerticalStrut(10));
        top.add(createToolbar());

        add(top, BorderLayout.NORTH);
        add(createCenter(), BorderLayout.CENTER);
        add(createActions(), BorderLayout.SOUTH);

        loadData();
    }

    /** Appelé depuis l'extérieur (navigation). */
    public void refreshData() {
        loadData();
    }

    // =====================================================================
    //  CONSTRUCTION
    // =====================================================================

    private JComponent createHeader() {
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = SaUi.label("Organisation géographique", Font.BOLD, 26, Skin.TEXT);
        JLabel sub = SaUi.label("Double-cliquez sur un pays pour voir ses villes.", Font.PLAIN, 13, Skin.MUTED);
        sub.setBorder(new EmptyBorder(5, 0, 0, 0));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(sub);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(titles, BorderLayout.WEST);
        p.add(flash, BorderLayout.EAST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    /** Ligne de statistiques compacte (libère de la place pour les tableaux). */
    private JComponent createStats() {
        statsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return statsLabel;
    }

    private JComponent createToolbar() {
        searchField.setToolTipText("Recherche instantanée (Ctrl+F)");
        searchField.setPreferredSize(new Dimension(340, 38));
        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(searchTimer::restart));
        searchTimer.setRepeats(false);
        flashTimer.setRepeats(false);
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clear");
        searchField.getActionMap().put("clear", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { searchField.setText(""); }
        });

        SaUi.styleCombo(cityCountryFilter);
        cityCountryFilter.setPreferredSize(new Dimension(220, 38));
        cityCountryFilter.addActionListener(e -> {
            if (!adjustingCombo) applyFilters();
        });

        Btn refresh = new Btn("Actualiser", new Color(70, 84, 112));
        refresh.addActionListener(e -> {
            loadData();
            flash("Liste actualisée.", Skin.GREEN);
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(searchField);
        left.add(cityCountryFilter);
        left.add(countLabel);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(left, BorderLayout.WEST);
        p.add(refresh, BorderLayout.EAST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "find");
        getActionMap().put("find", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                searchField.requestFocusInWindow();
                searchField.selectAll();
            }
        });
        return p;
    }

    private JComponent createCenter() {
        setupTable(countryTable, countrySorter, new int[]{60, 90, 230, 230, 230, 80}, 3);
        setupTable(cityTable, citySorter, new int[]{60, 150, 150, 150, 140, 60, 150, 170}, 2);
        cityTable.removeColumn(cityTable.getColumnModel().getColumn(CITY_COL_COUNTRY_ID)); // PaysId masqué

        countrySorter.setSortKeys(List.of(new RowSorter.SortKey(2, SortOrder.ASCENDING)));
        citySorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.ASCENDING)));

        countryTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && countryTable.rowAtPoint(e.getPoint()) >= 0) showCitiesOfSelectedCountry();
            }
        });
        cityTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && cityTable.rowAtPoint(e.getPoint()) >= 0) editSelected();
            }
        });
        countryTable.getSelectionModel().addListSelectionListener(e -> {
            updateButtons();
            if (!e.getValueIsAdjusting()) refreshDetail();
        });
        cityTable.getSelectionModel().addListSelectionListener(e -> updateButtons());

        tabs.setFont(Skin.font(Font.BOLD, 13));
        setupTable(detailTable, detailSorter, new int[]{190, 190, 190, 200, 200}, 1);
                detailSorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        detailTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int r = detailTable.rowAtPoint(e.getPoint());
                if (e.getClickCount() == 2 && r >= 0) {
                    City c = detailCities.get(detailTable.convertRowIndexToModel(r));
                    if (cityForm(c)) loadData();
                }
            }
        });

        // un seul tableau simple : double-clic sur un pays -> ses villes (onglet « Villes »)
        tabs.addTab("Pays", wrap(countryTable));
        tabs.addTab("Villes", wrap(cityTable));
        tabs.addChangeListener(e -> {
            cityCountryFilter.setVisible(tabs.getSelectedIndex() == 1);
            applyFilters();
        });
        cityCountryFilter.setVisible(false);
        return tabs;
    }

    private JScrollPane wrap(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.putClientProperty("skin.skip", Boolean.TRUE);
        sp.setBorder(new LineBorder(Skin.BORDER, 1, true));
        sp.getViewport().setBackground(Skin.SURFACE);
        sp.setBackground(Skin.SURFACE);
        Skin.thinScrollBars(sp);
        return sp;
    }

    private void setupTable(JTable t, TableRowSorter<DefaultTableModel> sorter, int[] widths, int arabicCol) {
        t.putClientProperty("skin.skip", Boolean.TRUE);
        t.setRowSorter(sorter);
        t.setRowHeight(34);
        t.setFont(Skin.font(Font.PLAIN, 14));
        t.setBackground(Skin.SURFACE);
        t.setForeground(Skin.TEXT);
        t.setGridColor(new Color(34, 48, 78));
        t.setShowVerticalLines(false);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setSelectionBackground(new Color(37, 99, 235, 170));
        t.setSelectionForeground(Color.WHITE);
        t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setPreferredSize(new Dimension(0, 40));
        t.getTableHeader().setFont(Skin.font(Font.BOLD, 13));

        GeoRenderer r = new GeoRenderer(arabicCol);
        for (int i = 0; i < widths.length; i++) {
            t.getColumnModel().getColumn(i).setCellRenderer(r);
            t.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private final class GeoRenderer extends DefaultTableCellRenderer {
        private final int arabicCol;
        GeoRenderer(int arabicCol) { this.arabicCol = arabicCol; }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v == null ? "" : v, sel, false, row, col);
            setBorder(new EmptyBorder(0, 14, 0, 14));
            setFont(Skin.font(Font.PLAIN, 14));
            setBackground(sel ? t.getSelectionBackground() : row % 2 == 0 ? Skin.SURFACE : new Color(22, 33, 57));
            setForeground(sel ? Color.WHITE : Skin.TEXT);

            boolean isCountry = t == countryTable;
            boolean isDetail = t == detailTable;
            boolean center = (!isDetail && col == 0) || (isCountry && (col == 1 || col == 5))
                    || (!isCountry && !isDetail && (col == 5 || col == 7)) || (isDetail && col == 4);
            if (col == arabicCol) {
                setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
                setHorizontalAlignment(SwingConstants.RIGHT);
            } else {
                setComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT);
                setHorizontalAlignment(center ? SwingConstants.CENTER : SwingConstants.LEFT);
            }
            if (isCountry && col == 5 && !sel) {
                setForeground(Integer.valueOf(0).equals(v) ? Skin.AMBER : Skin.TEXT);
            }
            if (col == 0 && !sel && !isDetail) setForeground(Skin.MUTED);
            if (!isCountry && !sel && "À compléter".equals(v)) setForeground(Skin.AMBER);
            return this;
        }
    }

    private static JMenuItem menuItem(String text, String tip, Runnable action) {
        JMenuItem m = new JMenuItem(text);
        m.setToolTipText(tip);
        m.setFont(Skin.font(Font.PLAIN, 13));
        m.setBackground(Skin.SURFACE);
        m.setForeground(Skin.TEXT);
        m.setBorder(new EmptyBorder(9, 16, 9, 16));
        m.addActionListener(e -> action.run());
        return m;
    }

    private static JPanel row(JComponent... parts) {
        JPanel r = new JPanel(new GridLayout(1, parts.length, 12, 0));
        r.setOpaque(false);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (JComponent c : parts) r.add(c);
        return r;
    }

    private JComponent createActions() {
        editBtn.addActionListener(e -> editSelected());
        deleteBtn.addActionListener(e -> deleteSelected());

        Btn importBtn = new Btn("Importer…", new Color(45, 85, 115));
        JPopupMenu importMenu = new JPopupMenu();
        importMenu.setBackground(Skin.SURFACE);
        importMenu.setBorder(new LineBorder(Skin.BORDER, 1, true));
        importMenu.add(menuItem("Tous les pays du monde", "Ajoute les ~249 pays (ISO 3166) qui manquent", this::importAllCountries));
        importMenu.add(menuItem("Villes prédéfinies", "Maroc complet + grandes villes de nombreux pays, avec coordonnées et fuseau", this::importPresetCities));
        importMenu.add(menuItem("Grandes villes de TOUS les pays (internet)",
                "Télécharge GeoNames : jusqu'à 25 grandes villes par pays, avec coordonnées et fuseau", this::importWorldCitiesOnline));
        importMenu.add(menuItem("Villes depuis un fichier CSV",
                "code_pays;nom_fr;nom_ar;nom_en;latitude;longitude;fuseau", this::importCitiesCsv));
        importBtn.addActionListener(e -> importMenu.show(importBtn, 0, -importMenu.getPreferredSize().height));

        Btn addCountry = new Btn("+ Ajouter un pays", Skin.BLUE);
        addCountry.addActionListener(e -> {
            if (countryForm(null)) loadData();
        });
        Btn addCity = new Btn("+ Ajouter une ville", Skin.GREEN);
        addCity.addActionListener(e -> {
            if (cityForm(null)) loadData();
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        left.setOpaque(false);
        left.add(importBtn);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        right.setOpaque(false);
        right.add(deleteBtn);
        right.add(editBtn);
        right.add(addCity);
        right.add(addCountry);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(left, BorderLayout.WEST);
        p.add(right, BorderLayout.EAST);
        updateButtons();
        return p;
    }

    // =====================================================================
    //  DONNÉES
    // =====================================================================

    private void loadData() {
        try {
            allCountries = countryDao.findAll();
            allCities = cityDao.findAll();
        } catch (SQLException ex) {
            SaUi.message(this, "Erreur", "Chargement impossible : " + ex.getMessage(), true);
            return;
        }

        countryById = new HashMap<>();
        for (Country c : allCountries) {
            int id = c.getId();
            countryById.put(id, c);
        }
        cityCount = new HashMap<>();
        for (City c : allCities) {
            int cid = c.getCountryId();
            cityCount.merge(cid, 1, Integer::sum);
        }

        countryModel.setRowCount(0);
        int empty = 0;
        for (Country c : allCountries) {
            int id = c.getId();
            int n = cityCount.getOrDefault(id, 0);
            if (n == 0) empty++;
            countryModel.addRow(new Object[]{id, codeOf(c), c.getNameFr(), c.getNameAr(), c.getNameEn(), n});
        }

        cityModel.setRowCount(0);
        for (City c : allCities) {
            int cid = c.getCountryId();
            Country co = countryById.get(cid);
            cityModel.addRow(new Object[]{
                    c.getId(), c.getNameFr(), c.getNameAr(), c.getNameEn(),
                    co == null ? "?" : co.getNameFr(), co == null ? "" : codeOf(co),
                    c.getTimezone() == null || c.getTimezone().isBlank() ? "—" : c.getTimezone(),
                    c.getLatitude() == 0 && c.getLongitude() == 0 ? "À compléter"
                            : fmtCoord(c.getLatitude()) + ", " + fmtCoord(c.getLongitude()),
                    cid});
        }

        countriesCard.setValue(allCountries.size());
        citiesCard.setValue(allCities.size());
        emptyCard.setValue(empty);
        statsLabel.setText(allCountries.size() + " pays   •   " + allCities.size() + " villes   •   " + empty + " pays sans ville");

        rebuildCountryFilter();
        applyFilters();
        refreshDetail();
    }

    private void rebuildCountryFilter() {
        Integer keep = selectedFilterCountryId();
        adjustingCombo = true;
        cityCountryFilter.removeAllItems();
        cityCountryFilter.addItem(new CountryItem(null, "Tous les pays"));
        List<Country> sorted = new ArrayList<>(allCountries);
        sorted.sort(Comparator.comparing(c -> normalize(c.getNameFr())));
        for (Country c : sorted) {
            int id = c.getId();
            cityCountryFilter.addItem(new CountryItem(id, c.getNameFr()));
        }
        selectFilterCountry(keep);
        adjustingCombo = false;
    }

    private Integer selectedFilterCountryId() {
        CountryItem it = (CountryItem) cityCountryFilter.getSelectedItem();
        return it == null ? null : it.id();
    }

    private void selectFilterCountry(Integer id) {
        for (int i = 0; i < cityCountryFilter.getItemCount(); i++) {
            if (Objects.equals(cityCountryFilter.getItemAt(i).id(), id)) {
                cityCountryFilter.setSelectedIndex(i);
                return;
            }
        }
        if (cityCountryFilter.getItemCount() > 0) cityCountryFilter.setSelectedIndex(0);
    }

    private void showCitiesOfSelectedCountry() {
        Country c = selectedCountry();
        if (c == null) return;
        int id = c.getId();
        adjustingCombo = true;
        selectFilterCountry(id);
        adjustingCombo = false;
        searchField.setText("");
        tabs.setSelectedIndex(1);
    }

    private void applyFilters() {
        String q = normalize(searchField.getText());
        String[] terms = q.isEmpty() ? new String[0] : q.split("\\s+");
        Integer filterId = selectedFilterCountryId();

        countrySorter.setRowFilter(new RowFilter<>() {
            @Override public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                String hay = normalize(e.getStringValue(1) + " " + e.getStringValue(2) + " " + e.getStringValue(3) + " " + e.getStringValue(4));
                for (String t : terms) if (!hay.contains(t)) return false;
                return true;
            }
        });
        citySorter.setRowFilter(new RowFilter<>() {
            @Override public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                if (filterId != null && !filterId.equals(e.getValue(CITY_COL_COUNTRY_ID))) return false;
                String hay = normalize(e.getStringValue(1) + " " + e.getStringValue(2) + " " + e.getStringValue(3)
                        + " " + e.getStringValue(4) + " " + e.getStringValue(5));
                for (String t : terms) if (!hay.contains(t)) return false;
                return true;
            }
        });

        if (tabs.getSelectedIndex() == 0) {
            countLabel.setText(countryTable.getRowCount() + " sur " + countryModel.getRowCount() + " pays");
        } else {
            countLabel.setText(cityTable.getRowCount() + " sur " + cityModel.getRowCount() + " ville(s)");
        }
        updateButtons();
    }

    /** Affiche, sous le tableau des pays, les villes du pays sélectionné. */
    private void refreshDetail() {
        if (true) return; // plus de second tableau
        detailModel.setRowCount(0);
        detailCities = new ArrayList<>();
        int row = countryTable.getSelectedRow();
        if (row < 0) {
            detailTitle.setText("Sélectionnez un pays pour voir ses villes.");
            return;
        }
        int id = (Integer) countryModel.getValueAt(countryTable.convertRowIndexToModel(row), 0);
        Country co = countryById.get(id);
        for (City c : allCities) {
            int cid = c.getCountryId();
            if (cid == id) detailCities.add(c);
        }
        detailCities.sort(Comparator.comparing(c -> normalize(c.getNameFr())));
        for (City c : detailCities) {
            detailModel.addRow(new Object[]{
                    c.getNameFr(), c.getNameAr(), c.getNameEn(),
                    c.getTimezone() == null || c.getTimezone().isBlank() ? "—" : c.getTimezone(),
                    c.getLatitude() == 0 && c.getLongitude() == 0 ? "À compléter"
                            : fmtCoord(c.getLatitude()) + ", " + fmtCoord(c.getLongitude())});
        }
        String name = co == null ? "" : co.getNameFr();
        detailTitle.setText(detailCities.isEmpty()
                ? "Villes de « " + name + " » : aucune. Utilisez « Importer… » ou « + Ajouter une ville »."
                : "Villes de « " + name + " » (" + detailCities.size() + ")   —   double-clic pour modifier");
    }

    private void updateButtons() {
        boolean sel = tabs.getSelectedIndex() == 0 ? countryTable.getSelectedRow() >= 0 : cityTable.getSelectedRow() >= 0;
        editBtn.setEnabled(sel);
        deleteBtn.setEnabled(sel);
    }

    private void flash(String text, Color color) {
        flash.setForeground(color);
        flash.setText(text);
        flashTimer.restart();
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    private Country selectedCountry() {
        int row = countryTable.getSelectedRow();
        if (row < 0) {
            flash("Sélectionnez d'abord un pays dans le tableau.", Skin.AMBER);
            return null;
        }
        int id = (Integer) countryModel.getValueAt(countryTable.convertRowIndexToModel(row), 0);
        return countryById.get(id);
    }

    private City selectedCity() {
        int row = cityTable.getSelectedRow();
        if (row < 0) {
            flash("Sélectionnez d'abord une ville dans le tableau.", Skin.AMBER);
            return null;
        }
        int id = (Integer) cityModel.getValueAt(cityTable.convertRowIndexToModel(row), 0);
        for (City c : allCities) {
            if (c.getId() == id) return c;
        }
        return null;
    }

    // =====================================================================
    //  RÉFÉRENTIEL ISO (tous les pays du monde)
    // =====================================================================

    /** iso -> {fr, ar, en}, trié par nom français. */
    private static final Map<String, String[]> WORLD = new LinkedHashMap<>();
    private static final Map<String, String> NAME_TO_ISO = new HashMap<>();

    static {
        Locale fr = Locale.FRENCH, ar = Locale.forLanguageTag("ar"), en = Locale.ENGLISH;
        List<String[]> rows = new ArrayList<>();
        for (String iso : Locale.getISOCountries()) {
            @SuppressWarnings("deprecation") Locale l = new Locale("", iso);
            String nFr = l.getDisplayCountry(fr), nAr = l.getDisplayCountry(ar), nEn = l.getDisplayCountry(en);
            if (nFr == null || nFr.isBlank() || nFr.equals(iso)) continue;
            rows.add(new String[]{iso, nFr, nAr == null || nAr.isBlank() ? nFr : nAr, nEn});
        }
        rows.sort(Comparator.comparing(r -> Normalizer.normalize(r[1], Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)));
        for (String[] r : rows) {
            WORLD.put(r[0], new String[]{r[1], r[2], r[3]});
            for (int i = 1; i <= 3; i++) {
                NAME_TO_ISO.put(Normalizer.normalize(r[i], Normalizer.Form.NFD)
                        .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim(), r[0]);
            }
        }
    }

    private static String codeOf(Country c) {
        String v = c.getIsoCode();
        return v == null ? "" : v.trim().toUpperCase(Locale.ROOT);
    }

    private static void fill(Country c, String code, String fr, String ar, String en) {
        c.setIsoCode(code);
        c.setNameFr(fr);
        c.setNameAr(ar);
        c.setNameEn(en);
    }

    /** Code ISO d'un pays enregistré (code, sinon déduit du nom). */
    private static String isoOf(Country c) {
        String code = codeOf(c);
        if (code.length() == 2 && WORLD.containsKey(code)) return code;
        String byName = NAME_TO_ISO.get(normalize(c.getNameFr()));
        if (byName == null) byName = NAME_TO_ISO.get(normalize(c.getNameEn()));
        return byName == null ? code : byName;
    }

    private Map<String, Country> countriesByIso() {
        Map<String, Country> m = new HashMap<>();
        for (Country c : allCountries) m.put(isoOf(c), c);
        return m;
    }

    // =====================================================================
    //  VILLES PRÉDÉFINIES  (fr|ar|en|latitude|longitude[|fuseau])
    // =====================================================================

    /** Fuseau horaire par défaut d'un pays (code ISO -> identifiant IANA). */
    private static final Map<String, String> DEFAULT_TZ = new HashMap<>();

    static {
        String[] p = {
                "MA", "Africa/Casablanca", "DZ", "Africa/Algiers", "TN", "Africa/Tunis", "LY", "Africa/Tripoli",
                "EG", "Africa/Cairo", "MR", "Africa/Nouakchott", "SN", "Africa/Dakar", "ML", "Africa/Bamako",
                "NE", "Africa/Niamey", "NG", "Africa/Lagos", "GH", "Africa/Accra", "CI", "Africa/Abidjan",
                "SD", "Africa/Khartoum", "ET", "Africa/Addis_Ababa", "KE", "Africa/Nairobi", "ZA", "Africa/Johannesburg",
                "SA", "Asia/Riyadh", "AE", "Asia/Dubai", "QA", "Asia/Qatar", "KW", "Asia/Kuwait", "BH", "Asia/Bahrain",
                "OM", "Asia/Muscat", "YE", "Asia/Aden", "IQ", "Asia/Baghdad", "SY", "Asia/Damascus", "JO", "Asia/Amman",
                "LB", "Asia/Beirut", "PS", "Asia/Gaza", "IL", "Asia/Jerusalem", "TR", "Europe/Istanbul", "IR", "Asia/Tehran",
                "PK", "Asia/Karachi", "AF", "Asia/Kabul", "IN", "Asia/Kolkata", "BD", "Asia/Dhaka", "MY", "Asia/Kuala_Lumpur",
                "SG", "Asia/Singapore", "TH", "Asia/Bangkok", "VN", "Asia/Ho_Chi_Minh", "PH", "Asia/Manila", "ID", "Asia/Jakarta",
                "JP", "Asia/Tokyo", "KR", "Asia/Seoul", "CN", "Asia/Shanghai",
                "FR", "Europe/Paris", "ES", "Europe/Madrid", "PT", "Europe/Lisbon", "IT", "Europe/Rome", "DE", "Europe/Berlin",
                "BE", "Europe/Brussels", "NL", "Europe/Amsterdam", "CH", "Europe/Zurich", "AT", "Europe/Vienna",
                "GB", "Europe/London", "IE", "Europe/Dublin", "SE", "Europe/Stockholm", "NO", "Europe/Oslo",
                "DK", "Europe/Copenhagen", "FI", "Europe/Helsinki", "PL", "Europe/Warsaw", "GR", "Europe/Athens",
                "RU", "Europe/Moscow", "UA", "Europe/Kiev",
                "CA", "America/Toronto", "US", "America/New_York", "MX", "America/Mexico_City", "BR", "America/Sao_Paulo",
                "AR", "America/Argentina/Buenos_Aires", "AU", "Australia/Sydney", "NZ", "Pacific/Auckland"};
        for (int i = 0; i < p.length; i += 2) DEFAULT_TZ.put(p[i], p[i + 1]);
    }

    private static String defaultTz(String iso) {
        return iso == null ? "" : DEFAULT_TZ.getOrDefault(iso, "");
    }

    /** iso -> villes {fr, ar, en, latitude, longitude, fuseau}. */
    private static final Map<String, List<String[]>> PRESET_CITIES = new LinkedHashMap<>();

    private static void cities(String iso, String... rows) {
        List<String[]> l = new ArrayList<>();
        for (String r : rows) {
            String[] x = r.split("\\|");
            l.add(new String[]{x[0], x[1], x[2], x[3], x[4], x.length > 5 ? x[5] : defaultTz(iso)});
        }
        PRESET_CITIES.put(iso, l);
    }

    static {
        cities("MA", "Casablanca|الدار البيضاء|Casablanca|33.5731|-7.5898", "Rabat|الرباط|Rabat|34.0209|-6.8416",
                "Marrakech|مراكش|Marrakech|31.6295|-7.9811", "Fès|فاس|Fez|34.0181|-5.0078",
                "Tanger|طنجة|Tangier|35.7595|-5.8340", "Agadir|أكادير|Agadir|30.4278|-9.5981",
                "Meknès|مكناس|Meknes|33.8935|-5.5473", "Oujda|وجدة|Oujda|34.6867|-1.9114",
                "Kénitra|القنيطرة|Kenitra|34.2610|-6.5802", "Tétouan|تطوان|Tetouan|35.5785|-5.3684",
                "Salé|سلا|Sale|34.0531|-6.7985", "Témara|تمارة|Temara|33.9278|-6.9070", "Safi|آسفي|Safi|32.2994|-9.2372",
                "Mohammédia|المحمدية|Mohammedia|33.6866|-7.3829", "El Jadida|الجديدة|El Jadida|33.2316|-8.5007",
                "Béni Mellal|بني ملال|Beni Mellal|32.3373|-6.3498", "Nador|الناظور|Nador|35.1681|-2.9335",
                "Taza|تازة|Taza|34.2100|-4.0100", "Settat|سطات|Settat|33.0010|-7.6166",
                "Khouribga|خريبكة|Khouribga|32.8811|-6.9063", "Larache|العرائش|Larache|35.1932|-6.1557",
                "Khémisset|الخميسات|Khemisset|33.8244|-6.0663", "Guelmim|كلميم|Guelmim|28.9870|-10.0574",
                "Berrechid|برشيد|Berrechid|33.2655|-7.5875", "Ouarzazate|ورزازات|Ouarzazate|30.9189|-6.8934",
                "Al Hoceïma|الحسيمة|Al Hoceima|35.2517|-3.9372", "Essaouira|الصويرة|Essaouira|31.5085|-9.7595",
                "Errachidia|الرشيدية|Errachidia|31.9314|-4.4244", "Laâyoune|العيون|Laayoune|27.1253|-13.1625",
                "Dakhla|الداخلة|Dakhla|23.6848|-15.9580", "Ifrane|إفران|Ifrane|33.5228|-5.1106",
                "Chefchaouen|شفشاون|Chefchaouen|35.1688|-5.2636", "Taroudant|تارودانت|Taroudant|30.4703|-8.8770",
                "Tiznit|تيزنيت|Tiznit|29.6974|-9.7316", "Ksar el-Kébir|القصر الكبير|Ksar El Kebir|35.0017|-5.9060",
                "Oued Zem|وادي زم|Oued Zem|32.8631|-6.5736", "Sefrou|صفرو|Sefrou|33.8300|-4.8300",
                "Azrou|أزرو|Azrou|33.4344|-5.2210", "Midelt|ميدلت|Midelt|32.6800|-4.7400",
                "Zagora|زاكورة|Zagora|30.3324|-5.8384", "Taourirt|تاوريرت|Taourirt|34.4070|-2.8970",
                "Berkane|بركان|Berkane|34.9200|-2.3200", "Fnideq|الفنيدق|Fnideq|35.8490|-5.3570",
                "Asilah|أصيلة|Asilah|35.4650|-6.0340", "Youssoufia|اليوسفية|Youssoufia|32.2460|-8.5290",
                "Sidi Kacem|سيدي قاسم|Sidi Kacem|34.2210|-5.7070", "Sidi Slimane|سيدي سليمان|Sidi Slimane|34.2650|-5.9260",
                "Skhirat|الصخيرات|Skhirat|33.8520|-7.0300", "Martil|مرتيل|Martil|35.6190|-5.2750",
                "Fquih Ben Salah|الفقيه بن صالح|Fquih Ben Salah|32.5000|-6.6860", "Taounate|تاونات|Taounate|34.5360|-4.6400");
        cities("FR", "Paris|باريس|Paris|48.8566|2.3522", "Lyon|ليون|Lyon|45.7640|4.8357",
                "Marseille|مرسيليا|Marseille|43.2965|5.3698", "Toulouse|تولوز|Toulouse|43.6047|1.4442",
                "Nice|نيس|Nice|43.7102|7.2620", "Nantes|نانت|Nantes|47.2184|-1.5536",
                "Strasbourg|ستراسبورغ|Strasbourg|48.5734|7.7521", "Montpellier|مونبلييه|Montpellier|43.6108|3.8767",
                "Bordeaux|بوردو|Bordeaux|44.8378|-0.5792", "Lille|ليل|Lille|50.6292|3.0573",
                "Rennes|رين|Rennes|48.1173|-1.6778", "Grenoble|غرونوبل|Grenoble|45.1885|5.7245");
        cities("SA", "Riyad|الرياض|Riyadh|24.7136|46.6753", "Djeddah|جدة|Jeddah|21.4858|39.1925",
                "La Mecque|مكة المكرمة|Mecca|21.3891|39.8579", "Médine|المدينة المنورة|Medina|24.5247|39.5692",
                "Dammam|الدمام|Dammam|26.4207|50.0888", "Taïf|الطائف|Taif|21.2703|40.4158",
                "Tabuk|تبوك|Tabuk|28.3838|36.5550", "Abha|أبها|Abha|18.2164|42.5053",
                "Khobar|الخبر|Khobar|26.2794|50.2083", "Yanbu|ينبع|Yanbu|24.0895|38.0618");
        cities("EG", "Le Caire|القاهرة|Cairo|30.0444|31.2357", "Alexandrie|الإسكندرية|Alexandria|31.2001|29.9187",
                "Gizeh|الجيزة|Giza|30.0131|31.2089", "Louxor|الأقصر|Luxor|25.6872|32.6396",
                "Assouan|أسوان|Aswan|24.0889|32.8998", "Charm el-Cheikh|شرم الشيخ|Sharm El Sheikh|27.9158|34.3300",
                "Hurghada|الغردقة|Hurghada|27.2579|33.8116", "Port-Saïd|بورسعيد|Port Said|31.2653|32.3019",
                "Suez|السويس|Suez|29.9668|32.5498");
        cities("TN", "Tunis|تونس|Tunis|36.8065|10.1815", "Sfax|صفاقس|Sfax|34.7406|10.7603",
                "Sousse|سوسة|Sousse|35.8256|10.6369", "Kairouan|القيروان|Kairouan|35.6781|10.0963",
                "Bizerte|بنزرت|Bizerte|37.2744|9.8739", "Monastir|المنستير|Monastir|35.7770|10.8262",
                "Hammamet|الحمامات|Hammamet|36.4000|10.6167", "Djerba|جربة|Djerba|33.8076|10.8451");
        cities("DZ", "Alger|الجزائر|Algiers|36.7538|3.0588", "Oran|وهران|Oran|35.6911|-0.6417",
                "Constantine|قسنطينة|Constantine|36.3650|6.6147", "Annaba|عنابة|Annaba|36.9000|7.7667",
                "Blida|البليدة|Blida|36.4700|2.8300", "Sétif|سطيف|Setif|36.1911|5.4137",
                "Tlemcen|تلمسان|Tlemcen|34.8828|-1.3167", "Batna|باتنة|Batna|35.5559|6.1741");
        cities("AE", "Dubaï|دبي|Dubai|25.2048|55.2708", "Abou Dabi|أبو ظبي|Abu Dhabi|24.4539|54.3773",
                "Charjah|الشارقة|Sharjah|25.3463|55.4209", "Ajman|عجمان|Ajman|25.4052|55.5136",
                "Al Aïn|العين|Al Ain|24.2075|55.7447");
        cities("TR", "Istanbul|إسطنبول|Istanbul|41.0082|28.9784", "Ankara|أنقرة|Ankara|39.9334|32.8597",
                "Izmir|إزمير|Izmir|38.4237|27.1428", "Bursa|بورصة|Bursa|40.1885|29.0610",
                "Antalya|أنطاليا|Antalya|36.8969|30.7133", "Konya|قونية|Konya|37.8746|32.4932");
        cities("CA", "Montréal|مونتريال|Montreal|45.5017|-73.5673", "Québec|كيبك|Quebec|46.8139|-71.2080",
                "Toronto|تورونتو|Toronto|43.6532|-79.3832", "Ottawa|أوتاوا|Ottawa|45.4215|-75.6972",
                "Vancouver|فانكوفر|Vancouver|49.2827|-123.1207|America/Vancouver",
                "Calgary|كالغاري|Calgary|51.0447|-114.0719|America/Edmonton");
        cities("QA", "Doha|الدوحة|Doha|25.2854|51.5310", "Al Rayyan|الريان|Al Rayyan|25.2919|51.4244",
                "Al Wakrah|الوكرة|Al Wakrah|25.1659|51.5976");
        cities("ES", "Madrid|مدريد|Madrid|40.4168|-3.7038", "Barcelone|برشلونة|Barcelona|41.3874|2.1686",
                "Séville|إشبيلية|Seville|37.3891|-5.9845", "Valence|فالنسيا|Valencia|39.4699|-0.3763",
                "Grenade|غرناطة|Granada|37.1773|-3.5986", "Malaga|ملقا|Malaga|36.7213|-4.4214");
        cities("IT", "Rome|روما|Rome|41.9028|12.4964", "Milan|ميلانو|Milan|45.4642|9.1900",
                "Naples|نابولي|Naples|40.8518|14.2681", "Turin|تورينو|Turin|45.0703|7.6869",
                "Florence|فلورنسا|Florence|43.7696|11.2558", "Venise|البندقية|Venice|45.4408|12.3155");
        cities("DE", "Berlin|برلين|Berlin|52.5200|13.4050", "Munich|ميونخ|Munich|48.1351|11.5820",
                "Hambourg|هامبورغ|Hamburg|53.5511|9.9937", "Francfort|فرانكفورت|Frankfurt|50.1109|8.6821",
                "Cologne|كولونيا|Cologne|50.9375|6.9603");
        cities("BE", "Bruxelles|بروكسل|Brussels|50.8503|4.3517", "Anvers|أنتويرب|Antwerp|51.2194|4.4025",
                "Liège|لييج|Liege|50.6326|5.5797", "Gand|غنت|Ghent|51.0543|3.7174");
        cities("GB", "Londres|لندن|London|51.5074|-0.1278", "Manchester|مانشستر|Manchester|53.4808|-2.2426",
                "Birmingham|برمنغهام|Birmingham|52.4862|-1.8904", "Édimbourg|إدنبرة|Edinburgh|55.9533|-3.1883");
        cities("US", "New York|نيويورك|New York|40.7128|-74.0060", "Los Angeles|لوس أنجلوس|Los Angeles|34.0522|-118.2437|America/Los_Angeles",
                "Chicago|شيكاغو|Chicago|41.8781|-87.6298|America/Chicago", "Houston|هيوستن|Houston|29.7604|-95.3698|America/Chicago",
                "Washington|واشنطن|Washington|38.9072|-77.0369", "Miami|ميامي|Miami|25.7617|-80.1918");
        cities("JO", "Amman|عمان|Amman|31.9454|35.9284", "Zarqa|الزرقاء|Zarqa|32.0728|36.0880",
                "Aqaba|العقبة|Aqaba|29.5321|35.0063", "Irbid|إربد|Irbid|32.5556|35.8469");
        cities("KW", "Koweït|الكويت|Kuwait City|29.3759|47.9774", "Hawalli|حولي|Hawalli|29.3328|48.0286");
        cities("OM", "Mascate|مسقط|Muscat|23.5880|58.3829", "Salalah|صلالة|Salalah|17.0151|54.0924");
        cities("BH", "Manama|المنامة|Manama|26.2285|50.5860");
        cities("LB", "Beyrouth|بيروت|Beirut|33.8938|35.5018", "Tripoli|طرابلس|Tripoli|34.4367|35.8497",
                "Saïda|صيدا|Sidon|33.5630|35.3688");
        cities("LY", "Tripoli|طرابلس|Tripoli|32.8872|13.1913", "Benghazi|بنغازي|Benghazi|32.1194|20.0868",
                "Misrata|مصراتة|Misrata|32.3754|15.0925");
        cities("MR", "Nouakchott|نواكشوط|Nouakchott|18.0735|-15.9582", "Nouadhibou|نواذيبو|Nouadhibou|20.9310|-17.0347");
        cities("SN", "Dakar|داكار|Dakar|14.7167|-17.4677", "Touba|طوبى|Touba|14.8500|-15.8833");
        cities("ID", "Jakarta|جاكرتا|Jakarta|-6.2088|106.8456", "Surabaya|سورابايا|Surabaya|-7.2575|112.7521");
        cities("MY", "Kuala Lumpur|كوالالمبور|Kuala Lumpur|3.1390|101.6869");
        cities("PK", "Islamabad|إسلام آباد|Islamabad|33.6844|73.0479", "Karachi|كراتشي|Karachi|24.8607|67.0011",
                "Lahore|لاهور|Lahore|31.5204|74.3587");
        cities("NL", "Amsterdam|أمستردام|Amsterdam|52.3676|4.9041");
        cities("CH", "Genève|جنيف|Geneva|46.2044|6.1432", "Zurich|زيورخ|Zurich|47.3769|8.5417");
        cities("PT", "Lisbonne|لشبونة|Lisbon|38.7223|-9.1393", "Porto|بورتو|Porto|41.1579|-8.6291");

        // ----- pays ajoutés -----
        cities("AF", "Kaboul|كابول|Kabul|34.5553|69.2075", "Kandahar|قندهار|Kandahar|31.6289|65.7372",
                "Hérat|هرات|Herat|34.3529|62.2040", "Mazar-e Charif|مزار شريف|Mazar-i-Sharif|36.7090|67.1109",
                "Jalalabad|جلال آباد|Jalalabad|34.4415|70.4361");
        cities("IR", "Téhéran|طهران|Tehran|35.6892|51.3890", "Mashhad|مشهد|Mashhad|36.2605|59.6168",
                "Ispahan|أصفهان|Isfahan|32.6546|51.6680", "Chiraz|شيراز|Shiraz|29.5918|52.5837",
                "Tabriz|تبريز|Tabriz|38.0962|46.2738");
        cities("IQ", "Bagdad|بغداد|Baghdad|33.3152|44.3661", "Bassora|البصرة|Basra|30.5085|47.7835",
                "Mossoul|الموصل|Mosul|36.3350|43.1189", "Erbil|أربيل|Erbil|36.1911|44.0092",
                "Najaf|النجف|Najaf|31.9961|44.3148");
        cities("SY", "Damas|دمشق|Damascus|33.5138|36.2765", "Alep|حلب|Aleppo|36.2021|37.1343",
                "Homs|حمص|Homs|34.7324|36.7137", "Lattaquié|اللاذقية|Latakia|35.5317|35.7919");
        cities("PS", "Jérusalem|القدس|Jerusalem|31.7683|35.2137|Asia/Jerusalem", "Gaza|غزة|Gaza|31.5018|34.4668",
                "Ramallah|رام الله|Ramallah|31.9038|35.2034", "Hébron|الخليل|Hebron|31.5326|35.0998");
        cities("YE", "Sanaa|صنعاء|Sanaa|15.3694|44.1910", "Aden|عدن|Aden|12.7855|45.0187");
        cities("SD", "Khartoum|الخرطوم|Khartoum|15.5007|32.5599", "Omdourman|أم درمان|Omdurman|15.6445|32.4777");
        cities("NG", "Lagos|لاغوس|Lagos|6.5244|3.3792", "Abuja|أبوجا|Abuja|9.0765|7.3986", "Kano|كانو|Kano|12.0022|8.5920");
        cities("GH", "Accra|أكرا|Accra|5.6037|-0.1870", "Kumasi|كوماسي|Kumasi|6.6885|-1.6244");
        cities("CI", "Abidjan|أبيدجان|Abidjan|5.3600|-4.0083", "Yamoussoukro|ياموسوكرو|Yamoussoukro|6.8276|-5.2893");
        cities("ML", "Bamako|باماكو|Bamako|12.6392|-8.0029");
        cities("NE", "Niamey|نيامي|Niamey|13.5116|2.1254");
        cities("ET", "Addis-Abeba|أديس أبابا|Addis Ababa|9.0300|38.7400");
        cities("KE", "Nairobi|نيروبي|Nairobi|-1.2921|36.8219", "Mombasa|مومباسا|Mombasa|-4.0435|39.6682");
        cities("ZA", "Johannesbourg|جوهانسبرغ|Johannesburg|-26.2041|28.0473", "Le Cap|كيب تاون|Cape Town|-33.9249|18.4241",
                "Durban|ديربان|Durban|-29.8587|31.0218", "Pretoria|بريتوريا|Pretoria|-25.7479|28.2293");
        cities("IN", "New Delhi|نيودلهي|New Delhi|28.6139|77.2090", "Bombay|مومباي|Mumbai|19.0760|72.8777",
                "Bangalore|بنغالور|Bengaluru|12.9716|77.5946", "Hyderabad|حيدر آباد|Hyderabad|17.3850|78.4867");
        cities("BD", "Dacca|دكا|Dhaka|23.8103|90.4125", "Chittagong|شيتاغونغ|Chittagong|22.3569|91.7832");
        cities("TH", "Bangkok|بانكوك|Bangkok|13.7563|100.5018");
        cities("VN", "Hanoï|هانوي|Hanoi|21.0278|105.8342", "Hô Chi Minh-Ville|هو تشي منه|Ho Chi Minh City|10.8231|106.6297");
        cities("PH", "Manille|مانيلا|Manila|14.5995|120.9842");
        cities("SG", "Singapour|سنغافورة|Singapore|1.3521|103.8198");
        cities("JP", "Tokyo|طوكيو|Tokyo|35.6762|139.6503", "Osaka|أوساكا|Osaka|34.6937|135.5023",
                "Kyoto|كيوتو|Kyoto|35.0116|135.7681");
        cities("KR", "Séoul|سيول|Seoul|37.5665|126.9780", "Busan|بوسان|Busan|35.1796|129.0756");
        cities("CN", "Pékin|بكين|Beijing|39.9042|116.4074", "Shanghai|شنغهاي|Shanghai|31.2304|121.4737",
                "Canton|قوانغتشو|Guangzhou|23.1291|113.2644");
        cities("RU", "Moscou|موسكو|Moscow|55.7558|37.6173", "Saint-Pétersbourg|سانت بطرسبرغ|Saint Petersburg|59.9311|30.3609",
                "Kazan|قازان|Kazan|55.7887|49.1221");
        cities("UA", "Kiev|كييف|Kyiv|50.4501|30.5234");
        cities("SE", "Stockholm|ستوكهولم|Stockholm|59.3293|18.0686");
        cities("NO", "Oslo|أوسلو|Oslo|59.9139|10.7522");
        cities("DK", "Copenhague|كوبنهاغن|Copenhagen|55.6761|12.5683");
        cities("FI", "Helsinki|هلسنكي|Helsinki|60.1699|24.9384");
        cities("PL", "Varsovie|وارسو|Warsaw|52.2297|21.0122", "Cracovie|كراكوف|Krakow|50.0647|19.9450");
        cities("AT", "Vienne|فيينا|Vienna|48.2082|16.3738");
        cities("GR", "Athènes|أثينا|Athens|37.9838|23.7275");
        cities("IE", "Dublin|دبلن|Dublin|53.3498|-6.2603");
        cities("MX", "Mexico|مكسيكو سيتي|Mexico City|19.4326|-99.1332");
        cities("BR", "São Paulo|ساو باولو|Sao Paulo|-23.5505|-46.6333", "Rio de Janeiro|ريو دي جانيرو|Rio de Janeiro|-22.9068|-43.1729",
                "Brasilia|برازيليا|Brasilia|-15.7939|-47.8828");
        cities("AR", "Buenos Aires|بوينس آيرس|Buenos Aires|-34.6037|-58.3816");
        cities("AU", "Sydney|سيدني|Sydney|-33.8688|151.2093", "Melbourne|ملبورن|Melbourne|-37.8136|144.9631|Australia/Melbourne",
                "Perth|بيرث|Perth|-31.9505|115.8605|Australia/Perth");
        cities("NZ", "Auckland|أوكلاند|Auckland|-36.8485|174.7633", "Wellington|ويلينغتون|Wellington|-41.2866|174.7756");
    }

    /**
     * Chargement facultatif d'un fichier « /world_cities.csv » placé dans src/main/resources
     * (format : code_pays;nom_fr;nom_ar;nom_en;latitude;longitude;fuseau). Les villes déjà
     * présentes dans la liste prédéfinie ne sont pas dupliquées.
     */
    static {
        try (java.io.InputStream in = CountryCityManagementPanel.class.getResourceAsStream("/world_cities.csv")) {
            if (in != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null) {
                    String[] p = line.split(";", -1);
                    if (p.length < 7 || p[1].isBlank() || p[6].isBlank()) continue;
                    List<String[]> l = PRESET_CITIES.computeIfAbsent(p[0], k -> new ArrayList<>());
                    boolean exists = false;
                    for (String[] x : l) {
                        if (normalize(x[0]).equals(normalize(p[1]))) { exists = true; break; }
                    }
                    if (!exists) l.add(new String[]{p[1], p[2].isEmpty() ? p[1] : p[2], p[3].isEmpty() ? p[1] : p[3], p[4], p[5], p[6]});
                }
            }
        } catch (Exception ignored) { }
    }

    // ---------- outils coordonnées / fuseau ----------

    private static String fmtCoord(double d) {
        return String.format(Locale.ROOT, "%.4f", d);
    }

    private static boolean validZone(String z) {
        try {
            ZoneId.of(z.trim());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Lit un nombre décimal (virgule ou point) dans [-lim, lim], sinon null. */
    private static Double parseCoord(String s, double lim) {
        try {
            double d = Double.parseDouble(s.trim().replace(',', '.'));
            return Double.isFinite(d) && Math.abs(d) <= lim ? d : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Méthode de calcul des prières : celle d'une ville du même pays, sinon la méthode
     * la plus utilisée dans la base (évite method_id = 0, qui viole la clé étrangère).
     */
    private int methodIdFor(int countryId) {
        for (City c : allCities) {
            if (c.getCountryId() == countryId && c.getMethodId() > 0) return c.getMethodId();
        }
        Map<Integer, Integer> freq = new HashMap<>();
        for (City c : allCities) {
            if (c.getMethodId() > 0) freq.merge(c.getMethodId(), 1, Integer::sum);
        }
        return freq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(0);
    }

    // =====================================================================
    //  FORMULAIRE PAYS
    // =====================================================================

    private record PresetCountry(String iso, String fr, String ar, String en) {
        @Override public String toString() { return iso == null ? "— Saisie manuelle —" : fr + " (" + iso + ")"; }
    }

    private record CountryItem(Integer id, String name) {
        @Override public String toString() { return name == null ? "?" : name; }
    }

    private boolean countryForm(Country existing) {
        boolean add = existing == null;
        int selfId = add ? -1 : existing.getId();

        JComboBox<PresetCountry> presets = new JComboBox<>();
        SaUi.styleCombo(presets);
        presets.addItem(new PresetCountry(null, null, null, null));
        for (Map.Entry<String, String[]> e : WORLD.entrySet()) {
            presets.addItem(new PresetCountry(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]));
        }

        SaUi.Field code = new SaUi.Field("ex. MA", 6);
        SaUi.Field fr = new SaUi.Field("ex. Maroc", 24);
        SaUi.Field ar = new SaUi.Field("ex. المغرب", 24);
        SaUi.Field en = new SaUi.Field("ex. Morocco", 24);
        ar.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        SaUi.limit(code, 3, true);
        SaUi.limit(fr, 80, false);
        SaUi.limit(ar, 80, false);
        SaUi.limit(en, 80, false);
        JLabel codeErr = SaUi.errorLabel();
        JLabel frErr = SaUi.errorLabel();

        if (!add) {
            code.setText(codeOf(existing));
            fr.setText(existing.getNameFr());
            ar.setText(existing.getNameAr());
            en.setText(existing.getNameEn());
        }

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        if (add) form.add(SaUi.fieldBlock("Choisir dans la liste des pays du monde", presets, SaUi.errorLabel()));
        form.add(SaUi.fieldBlock("Code ISO (2 ou 3 lettres)", code, codeErr));
        form.add(SaUi.fieldBlock("Nom français", fr, frErr));
        form.add(SaUi.fieldBlock("Nom arabe", ar, SaUi.errorLabel()));
        form.add(SaUi.fieldBlock("Nom anglais", en, SaUi.errorLabel()));

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(form, BorderLayout.CENTER);
        JDialog dialog = SaUi.dialog(this, add ? "Ajouter un pays" : "Modifier le pays",
                add ? "Choisissez un pays dans la liste ou saisissez-le manuellement." : "Pays n° " + existing.getId(), body, 480);

        Btn cancel = new Btn("Annuler", new Color(70, 84, 112));
        Btn ok = new Btn(add ? "Ajouter" : "Enregistrer", Skin.BLUE);
        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        cancel.addActionListener(e -> dialog.dispose());

        presets.addActionListener(e -> {
            PresetCountry p = (PresetCountry) presets.getSelectedItem();
            if (p != null && p.iso() != null) {
                code.setText(p.iso());
                fr.setText(p.fr());
                ar.setText(p.ar());
                en.setText(p.en());
            }
        });

        Runnable validate = () -> {
            String c = code.getText().trim().toUpperCase(Locale.ROOT);
            String f = fr.getText().trim();
            String cErr = !c.matches("[A-Z]{2,3}") ? "Code de 2 ou 3 lettres (ex. MA)." : null;
            String fErr = f.isEmpty() ? "Le nom français est obligatoire." : null;
            for (Country o : allCountries) {
                if (o.getId() == selfId) continue;
                if (cErr == null && c.equals(codeOf(o))) cErr = "Ce code est déjà utilisé par « " + o.getNameFr() + " ».";
                if (fErr == null && normalize(f).equals(normalize(o.getNameFr()))) fErr = "Ce pays existe déjà.";
            }
            boolean showC = !code.getText().isEmpty(), showF = !fr.getText().isEmpty();
            SaUi.showError(codeErr, showC ? cErr : null);
            SaUi.showError(frErr, showF ? fErr : null);
            code.setError(showC && cErr != null);
            fr.setError(showF && fErr != null);
            ok.setEnabled(cErr == null && fErr == null);
        };
        code.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        fr.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));

        boolean[] saved = {false};
        ok.addActionListener(e -> {
            String c = code.getText().trim().toUpperCase(Locale.ROOT);
            String f = fr.getText().trim();
            String a = ar.getText().trim().isEmpty() ? f : ar.getText().trim();
            String n = en.getText().trim().isEmpty() ? f : en.getText().trim();
            try {
                if (add) {
                    Country country = new Country();
                    fill(country, c, f, a, n);
                    countryDao.insert(country);
                    audit.logCurrentUser("COUNTRY_CREATE", "country", "Ajout du pays « " + f + " » (" + c + ")");
                    flash("Pays « " + f + " » ajouté.", Skin.GREEN);
                } else {
                    String before = existing.getNameFr();
                    fill(existing, c, f, a, n);
                    countryDao.update(existing);
                    audit.logCurrentUser("COUNTRY_UPDATE", "country", "Modification du pays « " + before + " » → « " + f + " »");
                    flash("Pays « " + f + " » modifié.", Skin.GREEN);
                }
                saved[0] = true;
                dialog.dispose();
            } catch (SQLException ex) {
                SaUi.message(dialog, "Erreur", "Opération impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        codeErr.setText(" ");
        frErr.setText(" ");
        dialog.getRootPane().setDefaultButton(ok);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
        return saved[0];
    }

    // =====================================================================
    //  FORMULAIRE VILLE
    // =====================================================================

    private record PresetCity(String fr, String ar, String en, String lat, String lon, String tz) {
        @Override public String toString() { return fr == null ? "— Saisie manuelle —" : fr + " (" + en + ")"; }
    }

    private boolean cityForm(City existing) {
        if (allCountries.isEmpty()) {
            SaUi.message(this, "Aucun pays", "Ajoutez d'abord un pays (ou utilisez « Importer tous les pays »).", true);
            return false;
        }
        boolean add = existing == null;
        int selfId = add ? -1 : existing.getId();

        JComboBox<CountryItem> countryBox = new JComboBox<>();
        SaUi.styleCombo(countryBox);
        List<Country> sorted = new ArrayList<>(allCountries);
        sorted.sort(Comparator.comparing(c -> normalize(c.getNameFr())));
        for (Country c : sorted) {
            int id = c.getId();
            countryBox.addItem(new CountryItem(id, c.getNameFr()));
        }

        JComboBox<PresetCity> presetBox = new JComboBox<>();
        SaUi.styleCombo(presetBox);

        SaUi.Field fr = new SaUi.Field("ex. Annaba", 24);
        SaUi.Field ar = new SaUi.Field("ex. عنابة", 24);
        SaUi.Field en = new SaUi.Field("ex. Annaba", 24);
        SaUi.Field lat = new SaUi.Field("ex. 36.9000", 10);
        SaUi.Field lon = new SaUi.Field("ex. 7.7667", 10);
        SaUi.Field tz = new SaUi.Field("ex. Africa/Algiers", 24);
        ar.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        SaUi.limit(fr, 80, false);
        SaUi.limit(ar, 80, false);
        SaUi.limit(en, 80, false);
        SaUi.limit(lat, 12, false);
        SaUi.limit(lon, 12, false);
        SaUi.limit(tz, 60, false);
        JLabel frErr = SaUi.errorLabel();
        JLabel latErr = SaUi.errorLabel();
        JLabel lonErr = SaUi.errorLabel();
        JLabel tzErr = SaUi.errorLabel();

        JLabel hint = SaUi.label("Pas dans la liste ? « Saisie manuelle » : tapez la ville, ses coordonnées et son fuseau.",
                Font.PLAIN, 11, Skin.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setBorder(new EmptyBorder(2, 2, 8, 0));
        JLabel tzHint = SaUi.label("Coordonnées et fuseau servent au calcul des heures de prière.",
                Font.PLAIN, 11, Skin.MUTED);
        tzHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        tzHint.setBorder(new EmptyBorder(2, 2, 0, 0));

        // pays présélectionné : celui de la ville, sinon le filtre actif, sinon le pays sélectionné
        Integer pre = add ? selectedFilterCountryId() : Integer.valueOf(existing.getCountryId());
        if (add && pre == null && countryTable.getSelectedRow() >= 0) {
            pre = (Integer) countryModel.getValueAt(countryTable.convertRowIndexToModel(countryTable.getSelectedRow()), 0);
        }
        for (int i = 0; i < countryBox.getItemCount(); i++) {
            if (Objects.equals(countryBox.getItemAt(i).id(), pre)) {
                countryBox.setSelectedIndex(i);
                break;
            }
        }

        if (!add) {
            fr.setText(existing.getNameFr());
            ar.setText(existing.getNameAr());
            en.setText(existing.getNameEn());
            if (existing.getLatitude() != 0 || existing.getLongitude() != 0) {
                lat.setText(fmtCoord(existing.getLatitude()));
                lon.setText(fmtCoord(existing.getLongitude()));
            }
            tz.setText(existing.getTimezone() == null ? "" : existing.getTimezone());
        }

        boolean[] adjusting = {false};
        String[] lastDefaultTz = {""};
        Runnable loadPresets = () -> {
            adjusting[0] = true;
            presetBox.removeAllItems();
            presetBox.addItem(new PresetCity(null, null, null, null, null, null));
            CountryItem ci = (CountryItem) countryBox.getSelectedItem();
            Country co = ci == null ? null : countryById.get(ci.id());
            String iso = co == null ? null : isoOf(co);
            List<String[]> list = iso == null ? null : PRESET_CITIES.get(iso);
            if (list != null) {
                List<String[]> sortedList = new ArrayList<>(list);
                sortedList.sort(Comparator.comparing(r -> normalize(r[0])));
                for (String[] r : sortedList) presetBox.addItem(new PresetCity(r[0], r[1], r[2], r[3], r[4], r[5]));
            }
            if (list == null || list.isEmpty()) {
                hint.setText("Aucune ville prédéfinie pour ce pays : choisissez « Saisie manuelle » et tapez la ville, ses coordonnées et son fuseau.");
            } else {
                hint.setText(list.size() + " ville(s) prédéfinie(s) pour « " + (co == null ? "" : co.getNameFr())
                        + " » : choisissez-en une dans la liste, ou « Saisie manuelle ».");
            }
            // fuseau par défaut du pays (si le champ est vide ou n'a pas été modifié à la main)
            String def = defaultTz(iso);
            String cur = tz.getText().trim();
            if (!def.isEmpty() && (cur.isEmpty() || cur.equals(lastDefaultTz[0]))) tz.setText(def);
            lastDefaultTz[0] = def;
            adjusting[0] = false;
        };
        loadPresets.run();
        countryBox.addActionListener(e -> loadPresets.run());

        presetBox.addActionListener(e -> {
            PresetCity p = (PresetCity) presetBox.getSelectedItem();
            if (!adjusting[0] && p != null && p.fr() != null) {
                fr.setText(p.fr());
                ar.setText(p.ar());
                en.setText(p.en());
                lat.setText(p.lat());
                lon.setText(p.lon());
                tz.setText(p.tz());
            }
        });

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(row(SaUi.fieldBlock("Pays", countryBox, SaUi.errorLabel()),
                SaUi.fieldBlock("Ville prédéfinie", presetBox, SaUi.errorLabel())));
        form.add(hint);
        form.add(row(SaUi.fieldBlock("Nom français", fr, frErr),
                SaUi.fieldBlock("Nom anglais", en, SaUi.errorLabel())));
        form.add(SaUi.fieldBlock("Nom arabe", ar, SaUi.errorLabel()));
        form.add(row(SaUi.fieldBlock("Latitude", lat, latErr),
                SaUi.fieldBlock("Longitude", lon, lonErr),
                SaUi.fieldBlock("Fuseau horaire", tz, tzErr)));
        form.add(tzHint);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        // défilement de secours si l'écran est petit
        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(null);
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.getVerticalScrollBar().setUnitIncrement(16);
        int maxH = Toolkit.getDefaultToolkit().getScreenSize().height - 330;
        formScroll.setPreferredSize(new Dimension(form.getPreferredSize().width,
                Math.min(form.getPreferredSize().height + 4, Math.max(280, maxH))));
        Skin.thinScrollBars(formScroll);
        body.add(formScroll, BorderLayout.CENTER);
        JDialog dialog = SaUi.dialog(this, add ? "Ajouter une ville" : "Modifier la ville",
                add ? "Rattachée à un pays." : "Ville n° " + existing.getId(), body, 780);

        Btn cancel = new Btn("Annuler", new Color(70, 84, 112));
        Btn ok = new Btn(add ? "Ajouter" : "Enregistrer", Skin.BLUE);
        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        cancel.addActionListener(e -> dialog.dispose());

        Runnable validate = () -> {
            String f = fr.getText().trim();
            CountryItem ci = (CountryItem) countryBox.getSelectedItem();

            String err = f.isEmpty() ? "Le nom français est obligatoire." : null;
            if (err == null && ci != null) {
                for (City o : allCities) {
                    int cid = o.getCountryId();
                    if (o.getId() != selfId && Objects.equals(ci.id(), cid) && normalize(f).equals(normalize(o.getNameFr()))) {
                        err = "Cette ville existe déjà dans ce pays.";
                        break;
                    }
                }
            }

            Double la = parseCoord(lat.getText(), 90), lo = parseCoord(lon.getText(), 180);
            String laErr = la == null ? "Latitude entre -90 et 90 (ex. 36.9000)." : null;
            String loErr = lo == null ? "Longitude entre -180 et 180 (ex. 7.7667)." : null;
            if (la != null && lo != null && la == 0 && lo == 0) laErr = "Coordonnées 0 / 0 invalides.";
            String zErr = tz.getText().trim().isEmpty() ? "Le fuseau horaire est obligatoire."
                    : !validZone(tz.getText()) ? "Fuseau invalide (ex. Africa/Algiers)." : null;

            boolean showF = !fr.getText().isEmpty(), showLa = !lat.getText().isEmpty(),
                    showLo = !lon.getText().isEmpty(), showZ = !tz.getText().isEmpty();
            SaUi.showError(frErr, showF ? err : null);
            SaUi.showError(latErr, showLa ? laErr : null);
            SaUi.showError(lonErr, showLo ? loErr : null);
            SaUi.showError(tzErr, showZ ? zErr : null);
            fr.setError(showF && err != null);
            lat.setError(showLa && laErr != null);
            lon.setError(showLo && loErr != null);
            tz.setError(showZ && zErr != null);
            ok.setEnabled(err == null && laErr == null && loErr == null && zErr == null && ci != null);
        };
        for (SaUi.Field f : new SaUi.Field[]{fr, lat, lon, tz}) {
            f.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        }
        countryBox.addActionListener(e -> validate.run());

        boolean[] saved = {false};
        ok.addActionListener(e -> {
            String f = fr.getText().trim();
            String a = ar.getText().trim().isEmpty() ? f : ar.getText().trim();
            String n = en.getText().trim().isEmpty() ? f : en.getText().trim();
            CountryItem ci = (CountryItem) countryBox.getSelectedItem();
            double la = parseCoord(lat.getText(), 90), lo = parseCoord(lon.getText(), 180);
            String zone = tz.getText().trim();
            try {
                if (add) {
                    City c = new City();
                    c.setNameFr(f);
                    c.setNameAr(a);
                    c.setNameEn(n);
                    c.setCountryId(ci.id());
                    c.setLatitude(la);
                    c.setLongitude(lo);
                    c.setTimezone(zone);
                    c.setMethodId(methodIdFor(ci.id()));
                    cityDao.insert(c);
                    audit.logCurrentUser("CITY_CREATE", "city", "Ajout de la ville « " + f + " » (" + ci.name() + ")");
                    flash("Ville « " + f + " » ajoutée.", Skin.GREEN);
                } else {
                    String before = existing.getNameFr();
                    existing.setNameFr(f);
                    existing.setNameAr(a);
                    existing.setNameEn(n);
                    existing.setCountryId(ci.id());
                    existing.setLatitude(la);
                    existing.setLongitude(lo);
                    existing.setTimezone(zone);
                    if (existing.getMethodId() <= 0) existing.setMethodId(methodIdFor(ci.id()));
                    cityDao.update(existing);
                    audit.logCurrentUser("CITY_UPDATE", "city", "Modification de la ville « " + before + " » → « " + f + " » (" + ci.name() + ")");
                    flash("Ville « " + f + " » modifiée.", Skin.GREEN);
                }
                saved[0] = true;
                dialog.dispose();
            } catch (SQLException ex) {
                SaUi.message(dialog, "Erreur", "Opération impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        frErr.setText(" ");
        latErr.setText(" ");
        lonErr.setText(" ");
        tzErr.setText(" ");
        dialog.getRootPane().setDefaultButton(ok);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
        return saved[0];
    }

    // =====================================================================
    //  MODIFIER / SUPPRIMER
    // =====================================================================

    private void editSelected() {
        if (tabs.getSelectedIndex() == 0) {
            Country c = selectedCountry();
            if (c != null && countryForm(c)) loadData();
        } else {
            City c = selectedCity();
            if (c != null && cityForm(c)) loadData();
        }
    }

    private void deleteSelected() {
        if (tabs.getSelectedIndex() == 0) deleteCountry();
        else deleteCity();
    }

    private void deleteCountry() {
        Country c = selectedCountry();
        if (c == null) return;
        int id = c.getId();
        int n = cityCount.getOrDefault(id, 0);

        String msg = n == 0
                ? "Supprimer le pays « " + c.getNameFr() + " » ?"
                : "Le pays « " + c.getNameFr() + " » contient " + n + " ville(s).\nSupprimer le pays ET toutes ses villes ?";
        if (!SaUi.confirm(this, "Supprimer le pays", msg, "Supprimer", Skin.DANGER)) return;

        try {
            for (City city : allCities) {
                int cid = city.getCountryId();
                if (cid == id) cityDao.delete(city.getId());
            }
            countryDao.delete(id);
            audit.logCurrentUser("COUNTRY_DELETE", "country", "Suppression du pays « " + c.getNameFr() + " » et de " + n + " ville(s)");
            flash("Pays « " + c.getNameFr() + " » supprimé.", Skin.AMBER);
        } catch (SQLException ex) {
            SaUi.message(this, "Suppression impossible",
                    "Des données (utilisateurs, annonces…) sont encore rattachées à ce pays ou à ses villes.\n\n" + ex.getMessage(), true);
        }
        loadData();
    }

    private void deleteCity() {
        City c = selectedCity();
        if (c == null) return;
        if (!SaUi.confirm(this, "Supprimer la ville",
                "Supprimer la ville « " + c.getNameFr() + " » ?", "Supprimer", Skin.DANGER)) return;
        try {
            cityDao.delete(c.getId());
            audit.logCurrentUser("CITY_DELETE", "city", "Suppression de la ville « " + c.getNameFr() + " »");
            flash("Ville « " + c.getNameFr() + " » supprimée.", Skin.AMBER);
        } catch (SQLException ex) {
            SaUi.message(this, "Suppression impossible",
                    "Des utilisateurs ou d'autres données sont rattachés à cette ville.\n\n" + ex.getMessage(), true);
        }
        loadData();
    }

    // =====================================================================
    //  IMPORTS EN MASSE
    // =====================================================================

    /** Ajoute tous les pays ISO manquants. */
    private void importAllCountries() {
        Map<String, Country> have = countriesByIso();
        int missing = 0;
        for (String iso : WORLD.keySet()) if (!have.containsKey(iso)) missing++;
        if (missing == 0) {
            flash("Tous les pays sont déjà enregistrés.", Skin.GREEN);
            SaUi.message(this, "Pays déjà importés",
                    "Les " + WORLD.size() + " pays du monde sont déjà enregistrés (" + allCountries.size()
                            + " pays au total).\nIl n'y a rien à ajouter.", false);
            return;
        }
        if (!SaUi.confirm(this, "Importer tous les pays",
                "Ajouter les " + missing + " pays du monde (noms FR / AR / EN) qui ne sont pas encore enregistrés ?\n"
                        + "Les pays existants ne sont pas modifiés.", "Importer", Skin.GREEN)) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        int added = ensureCountries(WORLD.keySet());
        setCursor(Cursor.getDefaultCursor());

        loadData();
        audit.logCurrentUser("COUNTRY_IMPORT_ALL", "country", "Importation de " + added + " pays");
        flash(added + " pays ajouté(s).", Skin.GREEN);
    }

    /** Insère les pays ISO manquants parmi {@code isos}; recharge les données. Retourne le nombre ajouté. */
    private int ensureCountries(Collection<String> isos) {
        Map<String, Country> have = countriesByIso();
        int added = 0;
        for (String iso : isos) {
            String[] n = WORLD.get(iso);
            if (n == null || have.containsKey(iso)) continue;
            try {
                Country c = new Country();
                fill(c, iso, n[0], n[1], n[2]);
                countryDao.insert(c);
                added++;
            } catch (SQLException ignored) { }
        }
        try {
            allCountries = countryDao.findAll();
        } catch (SQLException ignored) { }
        return added;
    }

    private Set<String> existingCityKeys() {
        Set<String> keys = new HashSet<>();
        for (City c : allCities) {
            int cid = c.getCountryId();
            keys.add(cid + "|" + normalize(c.getNameFr()));
        }
        return keys;
    }

    /** Ajoute les villes prédéfinies (et les pays correspondants s'ils manquent). */
    private void importPresetCities() {
        int total = 0;
        for (List<String[]> l : PRESET_CITIES.values()) total += l.size();
        if (!SaUi.confirm(this, "Importer les villes prédéfinies",
                "Ajouter jusqu'à " + total + " villes (" + PRESET_CITIES.size() + " pays, avec coordonnées et fuseau horaire) ?\n"
                        + "Les pays manquants sont créés, les doublons ignorés.", "Importer", Skin.GREEN)) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        ensureCountries(PRESET_CITIES.keySet());
        Map<String, Country> byIso = countriesByIso();
        Set<String> keys = existingCityKeys();

        int added = 0, failed = 0;
        String lastError = "";
        for (Map.Entry<String, List<String[]>> e : PRESET_CITIES.entrySet()) {
            Country co = byIso.get(e.getKey());
            if (co == null) continue;
            int coId = co.getId();
            int method = methodIdFor(coId);
            for (String[] r : e.getValue()) {
                if (!keys.add(coId + "|" + normalize(r[0]))) continue;
                try {
                    City c = new City();
                    c.setNameFr(r[0]);
                    c.setNameAr(r[1]);
                    c.setNameEn(r[2]);
                    c.setLatitude(Double.parseDouble(r[3]));
                    c.setLongitude(Double.parseDouble(r[4]));
                    c.setTimezone(r[5]);
                    c.setCountryId(coId);
                    c.setMethodId(method);
                    cityDao.insert(c);
                    added++;
                } catch (SQLException ex) {
                    failed++;
                    lastError = ex.getMessage();
                }
            }
        }
        setCursor(Cursor.getDefaultCursor());

        loadData();
        audit.logCurrentUser("CITY_IMPORT_PRESET", "city", "Importation de " + added + " ville(s) prédéfinies");
        if (failed > 0) {
            flash(added + " ajoutée(s), " + failed + " échec(s).", Skin.AMBER);
            SaUi.message(this, "Import partiel", added + " ville(s) ajoutée(s), " + failed + " échec(s).\nDernière erreur :\n" + lastError, true);
        } else {
            flash(added + " ville(s) ajoutée(s).", Skin.GREEN);
        }
    }

    /** Télécharge GeoNames (cities15000) et ajoute jusqu'à 25 grandes villes par pays. */
    private void importWorldCitiesOnline() {
        if (!SaUi.confirm(this, "Villes de tous les pays",
                "Télécharger depuis internet (GeoNames) les grandes villes de tous les pays\n"
                        + "(jusqu'à 25 par pays, avec coordonnées et fuseau horaire) ?\n"
                        + "Les doublons sont ignorés. Cela peut prendre 1 à 2 minutes.", "Télécharger", Skin.GREEN)) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        flash("Téléchargement en cours…", Skin.AMBER);
        final String[] lastError = {""};

        new SwingWorker<int[], Void>() {
            @Override protected int[] doInBackground() throws Exception {
                Pattern arabic = Pattern.compile("^[\\p{IsArabic}\\s\\-]+$");
                Map<String, List<String[]>> byIso = new HashMap<>();

                java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                        .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(20)).build();
                java.net.http.HttpRequest req = java.net.http.HttpRequest.newBuilder(
                        URI.create("https://download.geonames.org/export/dump/cities15000.zip"))
                        .timeout(Duration.ofMinutes(3)).build();
                java.net.http.HttpResponse<InputStream> resp =
                        client.send(req, java.net.http.HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() != 200) throw new IOException("Serveur GeoNames : HTTP " + resp.statusCode());

                try (ZipInputStream zin = new ZipInputStream(resp.body())) {
                    ZipEntry ze;
                    while ((ze = zin.getNextEntry()) != null) {
                        if (!ze.getName().endsWith("cities15000.txt")) continue;
                        BufferedReader br = new BufferedReader(new InputStreamReader(zin, StandardCharsets.UTF_8));
                        String line;
                        while ((line = br.readLine()) != null) {
                            String[] p = line.split("\t", -1);
                            if (p.length < 18) continue;
                            String iso = p[8];
                            String ar = p[1];
                            for (String alt : p[3].split(",")) {
                                if (!alt.isBlank() && arabic.matcher(alt.trim()).matches()) { ar = alt.trim(); break; }
                            }
                            long pop = 0;
                            try { pop = Long.parseLong(p[14]); } catch (Exception ignored) { }
                            byIso.computeIfAbsent(iso, k -> new ArrayList<>())
                                    .add(new String[]{String.valueOf(pop), p[1], ar, p[4], p[5], p[17]});
                        }
                    }
                }

                ensureCountries(byIso.keySet());
                Map<String, Country> countries = countriesByIso();
                Set<String> keys = existingCityKeys();
                int added = 0, failed = 0;

                for (Map.Entry<String, List<String[]>> e : byIso.entrySet()) {
                    Country co = countries.get(e.getKey());
                    if (co == null) continue;
                    int coId = co.getId();
                    int method = methodIdFor(coId);
                    List<String[]> list = e.getValue();
                    list.sort((a, b) -> Long.compare(Long.parseLong(b[0]), Long.parseLong(a[0])));
                    int kept = 0;
                    for (String[] r : list) {
                        if (kept >= 25) break;
                        String zone = validZone(r[5]) ? r[5] : defaultTz(e.getKey());
                        if (zone.isEmpty() || !validZone(zone)) continue;
                        if (!keys.add(coId + "|" + normalize(r[1]))) { kept++; continue; }
                        try {
                            City c = new City();
                            c.setNameFr(r[1]);
                            c.setNameAr(r[2]);
                            c.setNameEn(r[1]);
                            c.setLatitude(Double.parseDouble(r[3]));
                            c.setLongitude(Double.parseDouble(r[4]));
                            c.setTimezone(zone);
                            c.setCountryId(coId);
                            c.setMethodId(method);
                            cityDao.insert(c);
                            added++;
                            kept++;
                        } catch (SQLException ex) {
                            failed++;
                            lastError[0] = ex.getMessage();
                        }
                    }
                }
                return new int[]{added, failed};
            }

            @Override protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    int[] r = get();
                    loadData();
                    audit.logCurrentUser("CITY_IMPORT_WORLD", "city", "Import GeoNames : " + r[0] + " ville(s), " + r[1] + " échec(s)");
                    if (r[1] > 0) {
                        flash(r[0] + " ajoutée(s), " + r[1] + " échec(s).", Skin.AMBER);
                        SaUi.message(CountryCityManagementPanel.this, "Import partiel",
                                r[0] + " ville(s) ajoutée(s), " + r[1] + " échec(s).\nDernière erreur :\n" + lastError[0], true);
                    } else {
                        flash(r[0] + " ville(s) ajoutée(s).", Skin.GREEN);
                    }
                } catch (Exception ex) {
                    Throwable t = ex.getCause() != null ? ex.getCause() : ex;
                    loadData();
                    SaUi.message(CountryCityManagementPanel.this, "Import impossible",
                            "Téléchargement ou import échoué (vérifiez la connexion internet) :\n" + t.getMessage(), true);
                }
            }
        }.execute();
    }

    /** Import CSV : code_pays;nom_fr;nom_ar;nom_en;latitude;longitude;fuseau (fuseau facultatif si connu du pays). */
    private void importCitiesCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Importer des villes (code_pays;nom_fr;nom_ar;nom_en;latitude;longitude;fuseau)");
        fc.setFileFilter(new FileNameExtensionFilter("Fichiers CSV (*.csv)", "csv"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        List<String[]> rows = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> neededIso = new LinkedHashSet<>();
        int lineNo = 0;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(fc.getSelectedFile()), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.replace("\ufeff", "").trim();
                if (line.isEmpty()) continue;
                String[] p = line.split("[;\\t]", -1);
                if (p.length < 5) p = line.split(",", -1);
                if (first) {
                    first = false;
                    if (p[0].trim().length() > 3 || normalize(p[0]).startsWith("code") || normalize(p[0]).startsWith("pays")) continue;
                }
                String iso = p[0].trim().toUpperCase(Locale.ROOT);
                String f = p.length > 1 ? p[1].trim() : "";
                if (!WORLD.containsKey(iso)) {
                    errors.add("Ligne " + lineNo + " : code pays inconnu (« " + p[0].trim() + " »).");
                    continue;
                }
                if (f.isEmpty()) {
                    errors.add("Ligne " + lineNo + " : nom français manquant.");
                    continue;
                }
                String a = p.length > 2 && !p[2].trim().isEmpty() ? p[2].trim() : f;
                String n = p.length > 3 && !p[3].trim().isEmpty() ? p[3].trim() : f;
                Double la = p.length > 4 ? parseCoord(p[4], 90) : null;
                Double lo = p.length > 5 ? parseCoord(p[5], 180) : null;
                if (la == null || lo == null || (la == 0 && lo == 0)) {
                    errors.add("Ligne " + lineNo + " : latitude / longitude invalides (« " + f + " »).");
                    continue;
                }
                String zone = p.length > 6 && !p[6].trim().isEmpty() ? p[6].trim() : defaultTz(iso);
                if (zone.isEmpty() || !validZone(zone)) {
                    errors.add("Ligne " + lineNo + " : fuseau horaire manquant ou invalide (« " + f + " »).");
                    continue;
                }
                rows.add(new String[]{iso, f, a, n, String.valueOf(la), String.valueOf(lo), zone});
                neededIso.add(iso);
            }
        } catch (Exception ex) {
            SaUi.message(this, "Erreur", "Lecture impossible : " + ex.getMessage(), true);
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        ensureCountries(neededIso);
        Map<String, Country> byIso = countriesByIso();
        Set<String> keys = existingCityKeys();
        int added = 0, dup = 0;

        for (String[] r : rows) {
            Country co = byIso.get(r[0]);
            if (co == null) {
                errors.add("Pays « " + r[0] + " » introuvable pour « " + r[1] + " ».");
                continue;
            }
            int coId = co.getId();
            if (!keys.add(coId + "|" + normalize(r[1]))) {
                dup++;
                continue;
            }
            try {
                City c = new City();
                c.setNameFr(r[1]);
                c.setNameAr(r[2]);
                c.setNameEn(r[3]);
                c.setLatitude(Double.parseDouble(r[4]));
                c.setLongitude(Double.parseDouble(r[5]));
                c.setTimezone(r[6]);
                c.setCountryId(coId);
                c.setMethodId(methodIdFor(coId));
                cityDao.insert(c);
                added++;
            } catch (SQLException ex) {
                errors.add("« " + r[1] + " » : " + ex.getMessage());
            }
        }
        setCursor(Cursor.getDefaultCursor());

        loadData();
        audit.logCurrentUser("CITY_IMPORT_CSV", "city",
                "Import CSV : " + added + " ajoutée(s), " + dup + " doublon(s), " + errors.size() + " erreur(s)");

        StringBuilder sb = new StringBuilder(added + " ville(s) ajoutée(s), " + dup + " doublon(s) ignoré(s)");
        if (errors.isEmpty()) {
            flash(added + " ville(s) importée(s).", Skin.GREEN);
            SaUi.message(this, "Import terminé", sb.append('.').toString(), false);
        } else {
            sb.append(", ").append(errors.size()).append(" ligne(s) rejetée(s) :\n\n");
            for (int i = 0; i < Math.min(10, errors.size()); i++) sb.append("• ").append(errors.get(i)).append('\n');
            if (errors.size() > 10) sb.append("… et ").append(errors.size() - 10).append(" autre(s).");
            flash(added + " importée(s), " + errors.size() + " rejetée(s).", Skin.AMBER);
            SaUi.message(this, "Import terminé avec des erreurs", sb.toString(), true);
        }
    }
}
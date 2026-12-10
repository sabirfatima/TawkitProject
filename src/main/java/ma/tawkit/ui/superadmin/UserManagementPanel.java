package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.AuditService;
import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.AuditLogDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.AuditLog;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;
import ma.tawkit.ui.superadmin.SaUi.Btn;
import ma.tawkit.ui.theme.Skin;
import ma.tawkit.utils.ValidationUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/**
 * Gestion des utilisateurs (clients) – Super administration.
 * Même design et mêmes contrôles que la gestion des super administrateurs.
 *
 * 1. Statistiques       : total, actifs, inactifs, verrouillés
 * 2. Recherche          : instantanée (nom, email, ville, pays) + filtres statut / ville
 * 3. Ajouter / Modifier : validation en direct (username, email strict, mot de passe, pays → ville)
 * 4. Activer/Désactiver, Réinitialiser le mot de passe, Supprimer
 * 5. Historique         : actions du client sélectionné
 * 6. Import / Export CSV (compte rendu détaillé des lignes rejetées)
 */
public class UserManagementPanel extends JPanel {

    private static final String ROLE_CLIENT = "USER";
    private static final String ALL_CITIES = "Toutes les villes";
    private static final String NO_CITY = "Non affectée";

    private static final String[] COLUMNS = {
            "ID", "Nom d'utilisateur", "Email", "Ville", "Pays", "Inscrit le", "Dernière connexion", "Statut"
    };
    private static final int COL_ID = 0, COL_CITY = 3, COL_COUNTRY = 4, COL_CREATED = 5, COL_LOGIN = 6, COL_STATUS = 7;

    private final AppUserDao userDao = new AppUserDao();
    private final CityDao cityDao = new CityDao();
    private final CountryDao countryDao = new CountryDao();
    private final AuditLogDao auditDao = new AuditLogDao();
    private final AuditService audit = new AuditService();

    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return switch (c) {
                case COL_ID -> Integer.class;
                case COL_CREATED, COL_LOGIN -> LocalDateTime.class;
                default -> String.class;
            };
        }
    };

    private final JTable table = new JTable(model) {
        @Override
        public String getToolTipText(MouseEvent e) {
            int r = rowAtPoint(e.getPoint());
            int c = columnAtPoint(e.getPoint());
            if (r < 0 || c != COL_LOGIN) return null;
            Integer id = (Integer) model.getValueAt(convertRowIndexToModel(r), COL_ID);
            return "Dernière activité : " + SaUi.dateTime(lastActivity.get(id), "aucune");
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getRowCount() == 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(Skin.font(Font.PLAIN, 14));
                g2.setColor(Skin.MUTED);
                String msg = model.getRowCount() == 0 ? "Aucun utilisateur." : "Aucun résultat pour cette recherche.";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(msg, (getWidth() - fm.stringWidth(msg)) / 2, 70);
                g2.dispose();
            }
        }
    };

    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);

    private final SearchField searchField = new SearchField();
    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{"Tous les statuts", "Actifs", "Inactifs", "Verrouillés"});
    private final JComboBox<String> cityFilter = new JComboBox<>();
    private final JLabel countLabel = SaUi.label(" ", Font.PLAIN, 12, Skin.MUTED);
    private final JLabel flash = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);
    private final javax.swing.Timer flashTimer = new javax.swing.Timer(4500, e -> flash.setText(" "));
    private final javax.swing.Timer searchTimer = new javax.swing.Timer(120, e -> applyFilter());

    private final SaUi.StatCard totalCard = new SaUi.StatCard("UTILISATEURS", "Comptes au total", Skin.GOLD);
    private final SaUi.StatCard activeCard = new SaUi.StatCard("COMPTES ACTIFS", "Accès autorisé", Skin.GREEN);
    private final SaUi.StatCard inactiveCard = new SaUi.StatCard("COMPTES INACTIFS", "Accès suspendu", Skin.AMBER);
    private final SaUi.StatCard lockedCard = new SaUi.StatCard("VERROUILLÉS", "Trop d'échecs de connexion", Skin.DANGER);

    private final Btn addBtn = new Btn("+ Ajouter un utilisateur", Skin.GREEN);
    private final Btn editBtn = new Btn("Modifier", Skin.BLUE);
    private final Btn toggleBtn = new Btn("Activer / Désactiver", new Color(200, 140, 50));
    private final Btn resetBtn = new Btn("Mot de passe", new Color(120, 90, 200));
    private final Btn historyBtn = new Btn("Historique", Skin.TEAL);
    private final Btn deleteBtn = new Btn("Supprimer", Skin.DANGER);
    private final Btn importBtn = new Btn("Importer CSV", new Color(45, 85, 115));
    private final Btn exportBtn = new Btn("Exporter CSV", new Color(45, 85, 115));

    private List<AppUser> accounts = new ArrayList<>();
    private Map<Integer, String> cityNames = new LinkedHashMap<>();
    private Map<Integer, String> countryNames = new LinkedHashMap<>();
    private Map<Integer, Integer> cityCountry = new HashMap<>();
    private Map<Integer, LocalDateTime> lastLogin = new HashMap<>();
    private Map<Integer, LocalDateTime> lastActivity = new HashMap<>();

    public UserManagementPanel() {
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(createHeader());
        top.add(Box.createVerticalStrut(14));
        top.add(createStats());
        top.add(Box.createVerticalStrut(14));
        top.add(createToolbar());

        add(top, BorderLayout.NORTH);
        add(createTable(), BorderLayout.CENTER);
        add(createActions(), BorderLayout.SOUTH);

        loadData();
    }

    /** Appelé de l'extérieur (navigation) pour recharger les données. */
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

        JLabel title = SaUi.label("Gestion des utilisateurs", Font.BOLD, 26, Skin.TEXT);
        JLabel sub = SaUi.label("Consulter, rechercher et gérer les comptes clients de Tawkit.", Font.PLAIN, 13, Skin.MUTED);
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

    private JComponent createStats() {
        JPanel row = new JPanel(new GridLayout(1, 4, 14, 0));
        row.setOpaque(false);
        row.add(totalCard);
        row.add(activeCard);
        row.add(inactiveCard);
        row.add(lockedCard);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        return row;
    }

    private JComponent createToolbar() {
        searchField.setToolTipText("Recherche instantanée par nom, email, ville ou pays (Ctrl+F)");
        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(() -> {
            searchTimer.restart();
            searchField.repaint();
        }));
        searchTimer.setRepeats(false);
        flashTimer.setRepeats(false);

        SaUi.styleCombo(statusFilter);
        statusFilter.setPreferredSize(new Dimension(160, 38));
        statusFilter.addActionListener(e -> applyFilter());

        SaUi.styleCombo(cityFilter);
        cityFilter.setPreferredSize(new Dimension(180, 38));
        cityFilter.addActionListener(e -> applyFilter());

        Btn refresh = new Btn("Actualiser", new Color(70, 84, 112));
        refresh.addActionListener(e -> {
            loadData();
            flash("Liste actualisée.", Skin.GREEN);
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(searchField);
        left.add(statusFilter);
        left.add(cityFilter);
        left.add(countLabel);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(left, BorderLayout.WEST);
        p.add(refresh, BorderLayout.EAST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "find");
        getActionMap().put("find", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                searchField.requestFocusInWindow();
                searchField.selectAll();
            }
        });
        return p;
    }

    private JComponent createTable() {
        table.putClientProperty("skin.skip", Boolean.TRUE);
        table.setRowSorter(sorter);
        table.setRowHeight(42);
        table.setFont(Skin.font(Font.PLAIN, 14));
        table.setBackground(Skin.SURFACE);
        table.setForeground(Skin.TEXT);
        table.setGridColor(new Color(34, 48, 78));
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(new Color(37, 99, 235, 170));
        table.setSelectionForeground(Color.WHITE);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 42));
        table.getTableHeader().setFont(Skin.font(Font.BOLD, 13));

        sorter.setSortKeys(List.of(new RowSorter.SortKey(COL_ID, SortOrder.ASCENDING)));

        Renderer r = new Renderer();
        for (int i = 0; i < COLUMNS.length; i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(r);
        }
        int[] widths = {60, 160, 240, 130, 130, 110, 170, 110};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) editAccount();
            }
        });

        JScrollPane sp = new JScrollPane(table);
        sp.putClientProperty("skin.skip", Boolean.TRUE);
        sp.setBorder(new LineBorder(Skin.BORDER, 1, true));
        sp.getViewport().setBackground(Skin.SURFACE);
        sp.setBackground(Skin.SURFACE);
        Skin.thinScrollBars(sp);
        return sp;
    }

    private JComponent createActions() {
        addBtn.addActionListener(e -> addAccount());
        editBtn.addActionListener(e -> editAccount());
        toggleBtn.addActionListener(e -> toggleAccount());
        resetBtn.addActionListener(e -> resetPassword());
        historyBtn.addActionListener(e -> showHistory());
        deleteBtn.addActionListener(e -> deleteAccount());
        importBtn.addActionListener(e -> importCsv());
        exportBtn.addActionListener(e -> exportCsv());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        left.setOpaque(false);
        left.add(importBtn);
        left.add(exportBtn);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        right.setOpaque(false);
        right.add(historyBtn);
        right.add(resetBtn);
        right.add(toggleBtn);
        right.add(editBtn);
        right.add(deleteBtn);
        right.add(addBtn);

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
        Integer keep = selectedId();
        try {
            accounts = new ArrayList<>();
            for (AppUser u : userDao.findAll()) {
                if (ROLE_CLIENT.equalsIgnoreCase(u.getRole())) accounts.add(u);
            }
            cityNames = new LinkedHashMap<>();
            cityCountry = new HashMap<>();
            for (City c : cityDao.findAll()) {
                if (c.getNameFr() == null) continue;
                int cid = c.getId();
                int coid = c.getCountryId();
                cityNames.put(cid, c.getNameFr());
                cityCountry.put(cid, coid);
            }
            countryNames = new LinkedHashMap<>();
            for (Country co : countryDao.findAll()) {
                if (co.getNameFr() == null) continue;
                int id = co.getId();
                countryNames.put(id, co.getNameFr());
            }
            lastLogin = auditDao.lastLoginByUser();
            lastActivity = auditDao.lastActivityByUser();
        } catch (SQLException ex) {
            SaUi.message(this, "Erreur", "Chargement impossible : " + ex.getMessage(), true);
            return;
        }

        reloadCityFilter();

        model.setRowCount(0);
        int active = 0, inactive = 0, locked = 0;
        for (AppUser a : accounts) {
            model.addRow(new Object[]{
                    a.getId(), a.getUsername(), a.getEmail(), cityOf(a), countryOf(a),
                    a.getCreatedAt(), lastLogin.get(a.getId()), statusOf(a)
            });
            if (isLocked(a)) locked++;
            if (a.isActive()) active++;
            else inactive++;
        }
        totalCard.setValue(accounts.size());
        activeCard.setValue(active);
        inactiveCard.setValue(inactive);
        lockedCard.setValue(locked);

        applyFilter();
        if (keep != null) selectById(keep);
        updateButtons();
    }

    /** Le filtre ne propose que les villes réellement utilisées par au moins un compte. */
    private void reloadCityFilter() {
        Object previous = cityFilter.getSelectedItem();
        ActionListener[] ls = cityFilter.getActionListeners();
        for (ActionListener l : ls) cityFilter.removeActionListener(l);
        cityFilter.removeAllItems();
        cityFilter.addItem(ALL_CITIES);
        cityFilter.addItem(NO_CITY);

        Set<String> used = new TreeSet<>(Comparator.comparing(UserManagementPanel::normalize));
        for (AppUser a : accounts) {
            String c = cityOf(a);
            if (!NO_CITY.equals(c)) used.add(c);
        }
        for (String n : used) cityFilter.addItem(n);

        if (previous != null) cityFilter.setSelectedItem(previous);
        if (cityFilter.getSelectedItem() == null) cityFilter.setSelectedIndex(0);
        for (ActionListener l : ls) cityFilter.addActionListener(l);
    }

    private String cityOf(AppUser a) {
        Integer id = a.getCityId();
        if (id == null || id <= 0) return NO_CITY;
        return cityNames.getOrDefault(id, NO_CITY);
    }

    private String countryOf(AppUser a) {
        Integer id = a.getCityId();
        if (id == null || id <= 0) return "";
        Integer coid = cityCountry.get(id);
        return coid == null ? "" : countryNames.getOrDefault(coid, "");
    }

    private static boolean isLocked(AppUser a) {
        return a.getLockedUntil() != null && a.getLockedUntil().isAfter(LocalDateTime.now());
    }

    private static String statusOf(AppUser a) {
        if (!a.isActive()) return "Inactif";
        return isLocked(a) ? "Verrouillé" : "Actif";
    }

    private Integer selectedId() {
        int row = table.getSelectedRow();
        return row < 0 ? null : (Integer) model.getValueAt(table.convertRowIndexToModel(row), COL_ID);
    }

    private void selectById(int id) {
        for (int i = 0; i < table.getRowCount(); i++) {
            if ((Integer) model.getValueAt(table.convertRowIndexToModel(i), COL_ID) == id) {
                table.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    private AppUser selectedAccount() {
        Integer id = selectedId();
        if (id == null) {
            flash("Sélectionnez d'abord un utilisateur dans le tableau.", Skin.AMBER);
            return null;
        }
        for (AppUser a : accounts) {
            if (a.getId() == id) return a;
        }
        return null;
    }

    private void updateButtons() {
        Integer id = selectedId();
        boolean sel = id != null;
        editBtn.setEnabled(sel);
        toggleBtn.setEnabled(sel);
        resetBtn.setEnabled(sel);
        historyBtn.setEnabled(sel);
        deleteBtn.setEnabled(sel);
        exportBtn.setEnabled(table.getRowCount() > 0);

        String text = "Activer / Désactiver";
        if (sel) {
            for (AppUser a : accounts) {
                if (a.getId() == id) text = a.isActive() ? "Désactiver" : "Activer";
            }
        }
        toggleBtn.setText(text);
    }

    private void flash(String text, Color color) {
        flash.setForeground(color);
        flash.setText(text);
        flashTimer.restart();
    }

    // =====================================================================
    //  RECHERCHE / FILTRES
    // =====================================================================

    private static String normalize(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private void applyFilter() {
        String q = normalize(searchField.getText());
        String[] terms = q.isEmpty() ? new String[0] : q.split("\\s+");
        int status = statusFilter.getSelectedIndex();
        String city = (String) cityFilter.getSelectedItem();

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                String st = (String) e.getValue(COL_STATUS);
                if (status == 1 && !"Actif".equals(st)) return false;
                if (status == 2 && !"Inactif".equals(st)) return false;
                if (status == 3 && !"Verrouillé".equals(st)) return false;

                String c = (String) e.getValue(COL_CITY);
                if (city != null && !ALL_CITIES.equals(city) && !city.equals(c)) return false;

                String hay = normalize(e.getStringValue(1) + " " + e.getStringValue(2) + " " + c
                        + " " + e.getStringValue(COL_COUNTRY));
                for (String t : terms) {
                    if (!hay.contains(t)) return false;
                }
                return true;
            }
        });

        int shown = table.getRowCount();
        int total = model.getRowCount();
        countLabel.setText(shown == total
                ? total + (total > 1 ? " comptes" : " compte")
                : shown + " sur " + total);
        updateButtons();
    }

    /** Champ de recherche : loupe à gauche, croix pour effacer à droite, Échap pour vider. */
    private static final class SearchField extends SaUi.Field {

        SearchField() {
            super("Rechercher nom, email, ville ou pays…", 24);
            setPadding(36, 32);
            setPreferredSize(new Dimension(340, 38));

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

    // =====================================================================
    //  RENDU DU TABLEAU
    // =====================================================================

    private final class Renderer extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            String text;
            if (v instanceof LocalDateTime d) {
                text = col == COL_CREATED ? d.format(SaUi.DATE) : d.format(SaUi.DATE_TIME);
            } else if (v == null) {
                text = col == COL_LOGIN ? "Jamais connecté" : "";
            } else {
                text = String.valueOf(v);
            }
            boolean noCountry = col == COL_COUNTRY && text.isEmpty();
            if (noCountry) text = "—";

            super.getTableCellRendererComponent(t, text, sel, false, row, col);
            setBorder(new EmptyBorder(0, 14, 0, 10));
            setHorizontalAlignment(col == COL_ID ? SwingConstants.CENTER : SwingConstants.LEFT);
            setFont(Skin.font(Font.PLAIN, 14));
            setBackground(sel ? t.getSelectionBackground()
                    : row % 2 == 0 ? Skin.SURFACE : new Color(22, 33, 57));
            setForeground(sel ? Color.WHITE : Skin.TEXT);

            if (col == COL_LOGIN && v == null) {
                setForeground(sel ? Color.WHITE : Skin.MUTED);
                setFont(Skin.font(Font.ITALIC, 13));
            }
            if ((col == COL_CITY && NO_CITY.equals(v)) || noCountry) {
                setForeground(sel ? Color.WHITE : Skin.MUTED);
                setFont(Skin.font(Font.ITALIC, 13));
            }
            if (col == COL_STATUS) {
                setFont(Skin.font(Font.BOLD, 13));
                if (!sel) {
                    setForeground("Actif".equals(v) ? new Color(52, 200, 130)
                            : "Verrouillé".equals(v) ? Skin.DANGER : Skin.AMBER);
                }
                setText("●  " + text);
            }
            return this;
        }
    }

    // =====================================================================
    //  AJOUTER / MODIFIER
    // =====================================================================

    private void addAccount() {
        if (accountForm(null)) loadData();
    }

    private void editAccount() {
        AppUser a = selectedAccount();
        if (a != null && accountForm(a)) loadData();
    }

    /** Ville / pays affiché dans les listes déroulantes des formulaires. */
    private record CityItem(Integer id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * Formulaire d'ajout (existing == null) ou de modification.
     * Contrôles en direct : nom d'utilisateur, email strict, mot de passe.
     */
    private boolean accountForm(AppUser existing) {

        boolean add = existing == null;
        int selfId = add ? 0 : existing.getId();

        SaUi.Field username = new SaUi.Field("ex. widad_client", 24);
        SaUi.Field email = new SaUi.Field("ex. nom@gmail.com", 24);
        SaUi.PasswordBox password = new SaUi.PasswordBox();
        SaUi.PasswordBox confirm = new SaUi.PasswordBox();
        SaUi.StrengthBar strength = new SaUi.StrengthBar();

        SaUi.limit(username, 20, true);
        SaUi.limit(email, ValidationUtils.EMAIL_MAX_LENGTH, true);

        JLabel usernameErr = SaUi.errorLabel();
        JLabel emailErr = SaUi.errorLabel();
        JLabel passwordErr = SaUi.errorLabel();
        JLabel confirmErr = SaUi.errorLabel();

        // Pays -> Ville : la liste des villes dépend du pays choisi
        JComboBox<CityItem> countryBox = new JComboBox<>();
        SaUi.styleCombo(countryBox);
        countryBox.addItem(new CityItem(null, "— Choisir un pays —"));
        List<Map.Entry<Integer, String>> countryList = new ArrayList<>(countryNames.entrySet());
        countryList.sort(Comparator.comparing((Map.Entry<Integer, String> en) -> normalize(en.getValue())));
        // on ne montre que les pays qui ont au moins une ville, plus celui du compte modifié
        Set<Integer> countriesWithCities = new HashSet<>(cityCountry.values());
        Integer ownCountry = null;
        if (!add && existing.getCityId() != null) ownCountry = cityCountry.get(existing.getCityId());
        for (Map.Entry<Integer, String> en : countryList) {
            if (countriesWithCities.contains(en.getKey()) || en.getKey().equals(ownCountry)) {
                countryBox.addItem(new CityItem(en.getKey(), en.getValue()));
            }
        }

        JLabel cityHint = SaUi.label(" ", Font.PLAIN, 11, Skin.MUTED);
        cityHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        cityHint.setBorder(new EmptyBorder(0, 2, 6, 0));

        JComboBox<CityItem> cityBox = new JComboBox<>();
        SaUi.styleCombo(cityBox);
        Runnable fillCities = () -> {
            CityItem co = (CityItem) countryBox.getSelectedItem();
            cityBox.removeAllItems();
            cityBox.addItem(new CityItem(null, NO_CITY));
            boolean hasCountry = co != null && co.id() != null;
            int n = 0;
            if (hasCountry) {
                List<Map.Entry<Integer, String>> list = new ArrayList<>();
                for (Map.Entry<Integer, String> en : cityNames.entrySet()) {
                    if (co.id().equals(cityCountry.get(en.getKey()))) list.add(en);
                }
                list.sort(Comparator.comparing((Map.Entry<Integer, String> en) -> normalize(en.getValue())));
                for (Map.Entry<Integer, String> en : list) cityBox.addItem(new CityItem(en.getKey(), en.getValue()));
                n = list.size();
            }
            cityBox.setEnabled(hasCountry && n > 0);
            if (!hasCountry) {
                cityHint.setForeground(Skin.MUTED);
                cityHint.setText("Choisissez d'abord un pays pour afficher ses villes.");
            } else if (n == 0) {
                cityHint.setForeground(Skin.AMBER);
                cityHint.setText("Aucune ville enregistrée pour ce pays : ajoutez-en dans « Pays et villes ».");
            } else {
                cityHint.setForeground(Skin.MUTED);
                cityHint.setText(n + " ville(s) disponible(s) pour « " + co.name() + " ».");
            }
        };
        countryBox.addActionListener(e -> fillCities.run());
        fillCities.run();

        JCheckBox activeBox = new JCheckBox("Compte actif (peut se connecter)", true);
        activeBox.setOpaque(false);
        activeBox.setForeground(Skin.TEXT);
        activeBox.setFont(Skin.font(Font.PLAIN, 13));
        activeBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (!add) {
            username.setText(existing.getUsername());
            email.setText(existing.getEmail());
            activeBox.setSelected(existing.isActive());
            Integer cid = existing.getCityId();
            Integer coid = cid == null ? null : cityCountry.get(cid);
            for (int i = 0; i < countryBox.getItemCount(); i++) {
                if (Objects.equals(countryBox.getItemAt(i).id(), coid)) {
                    countryBox.setSelectedIndex(i);
                    break;
                }
            }
            for (int i = 0; i < cityBox.getItemCount(); i++) {
                if (Objects.equals(cityBox.getItemAt(i).id(), cid)) {
                    cityBox.setSelectedIndex(i);
                    break;
                }
            }
        }

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(SaUi.fieldBlock("Nom d'utilisateur", username, usernameErr));
        form.add(SaUi.fieldBlock("Adresse email", email, emailErr));
        JPanel geo = new JPanel(new GridLayout(1, 2, 12, 0));
        geo.setOpaque(false);
        geo.setAlignmentX(Component.LEFT_ALIGNMENT);
        geo.add(SaUi.fieldBlock("Pays", countryBox, SaUi.errorLabel()));
        geo.add(SaUi.fieldBlock("Ville", cityBox, SaUi.errorLabel()));
        form.add(geo);
        form.add(cityHint);

        if (add) {
            Btn generate = new Btn("Générer", new Color(70, 84, 112));
            generate.setBorder(new EmptyBorder(8, 14, 8, 14));
            generate.setToolTipText("Génère un mot de passe valide de " + ValidationUtils.PASSWORD_MAX_LENGTH + " caractères");

            JPanel pwRow = new JPanel(new BorderLayout(8, 0));
            pwRow.setOpaque(false);
            pwRow.add(password, BorderLayout.CENTER);
            pwRow.add(generate, BorderLayout.EAST);

            form.add(SaUi.fieldBlock("Mot de passe", pwRow, passwordErr));
            JPanel sb = new JPanel(new BorderLayout());
            sb.setOpaque(false);
            sb.add(strength, BorderLayout.CENTER);
            sb.setAlignmentX(Component.LEFT_ALIGNMENT);
            form.add(sb);
            form.add(SaUi.fieldBlock("Confirmer le mot de passe", confirm, confirmErr));

            generate.addActionListener(e -> {
                String pw = SaUi.generatePassword();
                password.setText(pw);
                confirm.setText(pw);
                password.reveal(true);
                confirm.reveal(true);
            });

            String rule = ValidationUtils.PASSWORD_MIN_LENGTH == ValidationUtils.PASSWORD_MAX_LENGTH
                    ? "Mot de passe : exactement " + ValidationUtils.PASSWORD_MAX_LENGTH + " caractères"
                    : "Mot de passe : " + ValidationUtils.PASSWORD_MIN_LENGTH + " à " + ValidationUtils.PASSWORD_MAX_LENGTH + " caractères";
            JLabel hint = SaUi.label(rule + ", avec au moins une lettre et un chiffre.", Font.PLAIN, 11, Skin.MUTED);
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);
            hint.setBorder(new EmptyBorder(2, 2, 0, 0));
            form.add(hint);
        } else {
            form.add(Box.createVerticalStrut(4));
            form.add(activeBox);
        }

        body.add(form, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this,
                add ? "Ajouter un utilisateur" : "Modifier l'utilisateur",
                add ? "Le compte pourra s'authentifier sur l'application Tawkit." : "Compte n° " + existing.getId(),
                body, 580);

        Btn cancel = new Btn("Annuler", new Color(70, 84, 112));
        Btn ok = new Btn(add ? "Créer le compte" : "Enregistrer", Skin.BLUE);
        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        cancel.addActionListener(e -> dialog.dispose());

        boolean[] touched = new boolean[4];
        boolean[] saved = {false};

        Runnable validate = () -> {
            String u = username.getText().trim();
            String m = email.getText().trim();
            String pw = password.getText();
            String cf = confirm.getText();

            String uErr = ValidationUtils.isValidUsername(u) ? null
                    : "3 à 20 caractères : lettres, chiffres ou _ uniquement.";
            // un email déjà enregistré et inchangé n'est pas re-contrôlé
            String mErr = !add && m.equalsIgnoreCase(existing.getEmail()) ? null : ValidationUtils.emailError(m);
            String pErr = add ? ValidationUtils.passwordError(pw) : null;
            String cErr = add && pErr == null && !pw.equals(cf) ? "Les deux mots de passe ne correspondent pas." : null;

            boolean showU = touched[0] || !u.isEmpty();
            boolean showM = touched[1] || !m.isEmpty();
            boolean showP = touched[2] || !pw.isEmpty();
            boolean showC = touched[3] || !cf.isEmpty();

            SaUi.showError(usernameErr, showU ? uErr : null);
            SaUi.showError(emailErr, showM ? mErr : null);
            SaUi.showError(passwordErr, showP ? pErr : null);
            SaUi.showError(confirmErr, showC ? cErr : null);
            username.setError(showU && uErr != null);
            email.setError(showM && mErr != null);
            password.setError(showP && pErr != null);
            confirm.setError(showC && cErr != null);
            strength.update(pw);

            ok.setEnabled(uErr == null && mErr == null && pErr == null && cErr == null);
        };

        username.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        email.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        password.onChange(validate);
        confirm.onChange(validate);

        javax.swing.text.JTextComponent[] fields = {username, email, password.inner(), confirm.inner()};
        for (int i = 0; i < fields.length; i++) {
            int idx = i;
            fields[i].addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    touched[idx] = true;
                    validate.run();
                }
            });
        }

        ok.addActionListener(e -> {
            String u = username.getText().trim();
            String m = email.getText().trim();
            CityItem city = (CityItem) cityBox.getSelectedItem();
            Integer cityId = city == null ? null : city.id();

            try {
                boolean bad = false;
                if (userDao.usernameExists(u, selfId)) {
                    SaUi.showError(usernameErr, "Ce nom d'utilisateur est déjà utilisé.");
                    username.setError(true);
                    bad = true;
                }
                if (userDao.emailExists(m, selfId)) {
                    SaUi.showError(emailErr, "Cette adresse email est déjà utilisée.");
                    email.setError(true);
                    bad = true;
                }
                if (bad) return;

                if (add) {
                    AppUser n = new AppUser();
                    n.setUsername(u);
                    n.setEmail(m);
                    n.setPasswordHash(PasswordHasher.hash(password.getText()));
                    n.setRole(ROLE_CLIENT);
                    n.setCityId(cityId);
                    n.setActive(true);
                    userDao.insert(n);
                    audit.logCurrentUser("USER_CREATE", "app_user", "Création de l'utilisateur « " + u + " »");
                    flash("Utilisateur « " + u + " » créé.", Skin.GREEN);
                } else {
                    AppUser fresh = userDao.findById(existing.getId());
                    if (fresh == null) throw new SQLException("Compte introuvable.");
                    String before = fresh.getUsername() + " / " + fresh.getEmail();
                    fresh.setUsername(u);
                    fresh.setEmail(m);
                    fresh.setCityId(cityId);
                    fresh.setActive(activeBox.isSelected());
                    userDao.update(fresh);
                    audit.logCurrentUser("USER_UPDATE", "app_user",
                            "Modification de « " + before + " » → « " + u + " / " + m + " »");
                    flash("Compte « " + u + " » modifié.", Skin.GREEN);

                    // vérification : la ville a-t-elle vraiment été écrite en base ?
                    if (cityId != null) {
                        AppUser check = userDao.findById(existing.getId());
                        Integer back = check == null ? null : check.getCityId();
                        if (back == null || !back.equals(cityId)) {
                            SaUi.message(dialog, "Ville non enregistrée",
                                    "Le compte a été modifié mais la ville n'a pas été enregistrée en base.\n"
                                            + "Vérifiez que AppUserDao.update() écrit bien la colonne city_id.", true);
                        }
                    }
                }
                saved[0] = true;
                dialog.dispose();

            } catch (Exception ex) {
                SaUi.message(dialog, "Erreur", "Opération impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        for (JLabel l : new JLabel[]{usernameErr, emailErr, passwordErr, confirmErr}) {
            if (add) l.setText(" ");
        }
        dialog.getRootPane().setDefaultButton(ok);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(username::requestFocusInWindow);
        dialog.setVisible(true);
        return saved[0];
    }

    // =====================================================================
    //  ACTIVER / DÉSACTIVER
    // =====================================================================

    private void toggleAccount() {
        AppUser a = selectedAccount();
        if (a == null) return;

        boolean deactivate = a.isActive();
        String verb = deactivate ? "désactiver" : "activer";
        boolean yes = SaUi.confirm(this, deactivate ? "Désactiver le compte" : "Activer le compte",
                "Voulez-vous vraiment " + verb + " le compte « " + a.getUsername() + " » ?"
                        + (deactivate ? "\nIl ne pourra plus se connecter." : ""),
                deactivate ? "Désactiver" : "Activer",
                deactivate ? Skin.AMBER : Skin.GREEN);
        if (!yes) return;

        try {
            AppUser fresh = userDao.findById(a.getId());
            if (fresh == null) throw new SQLException("Compte introuvable.");
            fresh.setActive(!deactivate);
            userDao.update(fresh);
            audit.logCurrentUser(deactivate ? "USER_DEACTIVATE" : "USER_ACTIVATE", "app_user",
                    (deactivate ? "Désactivation" : "Activation") + " du compte « " + a.getUsername() + " »");
            flash("Compte « " + a.getUsername() + (deactivate ? " » désactivé." : " » activé."),
                    deactivate ? Skin.AMBER : Skin.GREEN);
            loadData();
        } catch (SQLException ex) {
            SaUi.message(this, "Action impossible", ex.getMessage(), true);
        }
    }

    // =====================================================================
    //  SUPPRIMER
    // =====================================================================

    private void deleteAccount() {
        AppUser a = selectedAccount();
        if (a == null) return;

        boolean yes = SaUi.confirm(this, "Supprimer l'utilisateur",
                "Supprimer définitivement le compte « " + a.getUsername() + " » ?\nCette action est irréversible.",
                "Supprimer", Skin.DANGER);
        if (!yes) return;

        try {
            userDao.delete(a.getId());
            audit.logCurrentUser("USER_DELETE", "app_user",
                    "Suppression de l'utilisateur « " + a.getUsername() + " » (" + a.getEmail() + ")");
            flash("Utilisateur « " + a.getUsername() + " » supprimé.", Skin.AMBER);
            loadData();
        } catch (SQLException ex) {
            SaUi.message(this, "Suppression impossible",
                    "Le compte est probablement lié à d'autres données (réservations, etc.).\nConseil : désactivez-le plutôt.\n\n"
                            + ex.getMessage(), true);
        }
    }

    // =====================================================================
    //  RÉINITIALISER LE MOT DE PASSE
    // =====================================================================

    private void resetPassword() {
        AppUser a = selectedAccount();
        if (a == null) return;

        SaUi.PasswordBox password = new SaUi.PasswordBox();
        SaUi.PasswordBox confirm = new SaUi.PasswordBox();
        SaUi.StrengthBar strength = new SaUi.StrengthBar();
        JLabel passwordErr = SaUi.errorLabel();
        JLabel confirmErr = SaUi.errorLabel();

        Btn generate = new Btn("Générer", new Color(70, 84, 112));
        generate.setBorder(new EmptyBorder(8, 14, 8, 14));
        Btn copy = new Btn("Copier", new Color(70, 84, 112));
        copy.setBorder(new EmptyBorder(8, 14, 8, 14));

        JPanel pwRow = new JPanel(new BorderLayout(8, 0));
        pwRow.setOpaque(false);
        pwRow.add(password, BorderLayout.CENTER);
        JPanel pwBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pwBtns.setOpaque(false);
        pwBtns.add(generate);
        pwBtns.add(copy);
        pwRow.add(pwBtns, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(SaUi.fieldBlock("Nouveau mot de passe", pwRow, passwordErr));
        JPanel sb = new JPanel(new BorderLayout());
        sb.setOpaque(false);
        sb.add(strength, BorderLayout.CENTER);
        sb.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(sb);
        form.add(SaUi.fieldBlock("Confirmer le mot de passe", confirm, confirmErr));

        JLabel hint = SaUi.label("Le compte sera aussi débloqué (échecs de connexion remis à zéro).",
                Font.PLAIN, 11, Skin.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setBorder(new EmptyBorder(2, 2, 0, 0));
        form.add(hint);
        body.add(form, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this, "Réinitialiser le mot de passe",
                "Compte : " + a.getUsername(), body, 500);

        Btn cancel = new Btn("Annuler", new Color(70, 84, 112));
        Btn ok = new Btn("Réinitialiser", new Color(120, 90, 200));
        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        cancel.addActionListener(e -> dialog.dispose());

        Runnable validate = () -> {
            String pw = password.getText();
            String cf = confirm.getText();
            String pErr = ValidationUtils.passwordError(pw);
            String cErr = pErr == null && !pw.equals(cf) ? "Les deux mots de passe ne correspondent pas." : null;
            boolean showP = !pw.isEmpty();
            boolean showC = !cf.isEmpty();
            SaUi.showError(passwordErr, showP ? pErr : null);
            SaUi.showError(confirmErr, showC ? cErr : null);
            password.setError(showP && pErr != null);
            confirm.setError(showC && cErr != null);
            strength.update(pw);
            ok.setEnabled(pErr == null && cErr == null);
        };
        password.onChange(validate);
        confirm.onChange(validate);

        generate.addActionListener(e -> {
            String pw = SaUi.generatePassword();
            password.setText(pw);
            confirm.setText(pw);
            password.reveal(true);
            confirm.reveal(true);
        });
        copy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(password.getText()), null);
            copy.setText("Copié ✓");
        });

        ok.addActionListener(e -> {
            try {
                userDao.updatePassword(a.getId(), PasswordHasher.hash(password.getText()));
                audit.logCurrentUser("USER_PASSWORD_RESET", "app_user",
                        "Réinitialisation du mot de passe de « " + a.getUsername() + " »");
                dialog.dispose();
                flash("Mot de passe de « " + a.getUsername() + " » réinitialisé.", Skin.GREEN);
                loadData();
            } catch (SQLException ex) {
                SaUi.message(dialog, "Erreur", "Réinitialisation impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        passwordErr.setText(" ");
        confirmErr.setText(" ");
        dialog.getRootPane().setDefaultButton(ok);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(() -> password.inner().requestFocusInWindow());
        dialog.setVisible(true);
    }

    // =====================================================================
    //  HISTORIQUE
    // =====================================================================

    private void showHistory() {
        AppUser a = selectedAccount();
        if (a == null) return;

        List<AuditLog> logs;
        int total;
        try {
            logs = auditDao.findByUserId(a.getId(), 500);
            total = auditDao.countByUserId(a.getId());
        } catch (SQLException ex) {
            SaUi.message(this, "Erreur", "Historique indisponible : " + ex.getMessage(), true);
            return;
        }

        DefaultTableModel hm = new DefaultTableModel(new Object[]{"Date", "Action", "Cible", "Détails"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        JTable ht = new JTable(hm);
        ht.putClientProperty("skin.skip", Boolean.TRUE);
        ht.setRowHeight(34);
        ht.setFont(Skin.font(Font.PLAIN, 13));
        ht.setBackground(Skin.SURFACE);
        ht.setForeground(Skin.TEXT);
        ht.setGridColor(new Color(34, 48, 78));
        ht.setShowVerticalLines(false);
        ht.setFillsViewportHeight(true);
        ht.setSelectionBackground(new Color(37, 99, 235, 170));
        ht.getTableHeader().setReorderingAllowed(false);
        ht.getTableHeader().setPreferredSize(new Dimension(0, 36));
        ht.getTableHeader().setFont(Skin.font(Font.BOLD, 12));
        int[] w = {130, 235, 90, 320};
        for (int i = 0; i < w.length; i++) ht.getColumnModel().getColumn(i).setPreferredWidth(w[i]);

        DefaultTableCellRenderer cr = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean f, int r, int c) {
                super.getTableCellRendererComponent(t, v, sel, false, r, c);
                setBorder(new EmptyBorder(0, 10, 0, 8));
                setBackground(sel ? t.getSelectionBackground() : r % 2 == 0 ? Skin.SURFACE : new Color(22, 33, 57));
                String action = String.valueOf(t.getValueAt(r, 1));
                setForeground(sel ? Color.WHITE
                        : c == 1 && (action.startsWith("Échec") || action.startsWith("Connexion refusée")
                        || action.startsWith("Connexion bloquée")) ? Skin.DANGER
                        : c == 0 ? Skin.MUTED : Skin.TEXT);
                setToolTipText(v == null ? null : String.valueOf(v));
                return this;
            }
        };
        for (int i = 0; i < 4; i++) ht.getColumnModel().getColumn(i).setCellRenderer(cr);

        JComboBox<String> actionFilter = new JComboBox<>();
        SaUi.styleCombo(actionFilter);
        actionFilter.setPreferredSize(new Dimension(230, 36));
        actionFilter.addItem("Toutes les actions");
        Set<String> labels = new TreeSet<>();
        for (AuditLog l : logs) labels.add(SaUi.actionLabel(l.getAction()));
        for (String s : labels) actionFilter.addItem(s);

        TableRowSorter<DefaultTableModel> hs = new TableRowSorter<>(hm);
        ht.setRowSorter(hs);
        JLabel counter = SaUi.label(" ", Font.PLAIN, 12, Skin.MUTED);

        for (AuditLog l : logs) {
            hm.addRow(new Object[]{
                    SaUi.dateTime(l.getCreatedAt(), ""), SaUi.actionLabel(l.getAction()),
                    l.getEntity() == null ? "" : l.getEntity(),
                    l.getDetails() == null ? "" : l.getDetails()});
        }

        Runnable refilter = () -> {
            int idx = actionFilter.getSelectedIndex();
            String sel = (String) actionFilter.getSelectedItem();
            hs.setRowFilter(idx <= 0 ? null : RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(sel) + "$", 1));
            counter.setText(ht.getRowCount() + " action(s) affichée(s)"
                    + (total > logs.size() ? " — " + logs.size() + " plus récentes sur " + total : ""));
        };
        actionFilter.addActionListener(e -> refilter.run());
        refilter.run();

        JScrollPane sp = new JScrollPane(ht);
        sp.putClientProperty("skin.skip", Boolean.TRUE);
        sp.setBorder(new LineBorder(Skin.BORDER, 1, true));
        sp.getViewport().setBackground(Skin.SURFACE);
        sp.setPreferredSize(new Dimension(780, 340));
        Skin.thinScrollBars(sp);

        JPanel summary = new JPanel(new GridLayout(1, 3, 12, 0));
        summary.setOpaque(false);
        summary.add(summaryBox("Dernière connexion", SaUi.dateTime(lastLogin.get(a.getId()), "Jamais connecté")));
        summary.add(summaryBox("Dernière activité", SaUi.dateTime(lastActivity.get(a.getId()), "Aucune")));
        summary.add(summaryBox("Actions enregistrées", String.valueOf(total)));

        JPanel tools = new JPanel(new BorderLayout(10, 0));
        tools.setOpaque(false);
        tools.setBorder(new EmptyBorder(12, 0, 8, 0));
        tools.add(actionFilter, BorderLayout.WEST);
        tools.add(counter, BorderLayout.CENTER);
        counter.setBorder(new EmptyBorder(0, 8, 0, 0));

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(false);
        north.add(summary, BorderLayout.NORTH);
        north.add(tools, BorderLayout.SOUTH);
        body.add(north, BorderLayout.NORTH);
        body.add(sp, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this, "Historique de « " + a.getUsername() + " »",
                "Actions effectuées par cet utilisateur", body, 830);
        Btn close = new Btn("Fermer", Skin.BLUE);
        close.addActionListener(e -> dialog.dispose());
        body.add(SaUi.buttonRow(close), BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static JComponent summaryBox(String title, String value) {
        Skin.Card c = new Skin.Card(new BorderLayout(), new Color(19, 29, 50), Skin.BORDER, 14);
        c.setBorder(new EmptyBorder(10, 14, 10, 14));
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.add(SaUi.label(title, Font.PLAIN, 11, Skin.MUTED));
        JLabel v = SaUi.label(value, Font.BOLD, 14, Skin.GOLD);
        v.setBorder(new EmptyBorder(3, 0, 0, 0));
        box.add(v);
        c.add(box, BorderLayout.CENTER);
        return c;
    }

    // =====================================================================
    //  EXPORT / IMPORT CSV
    // =====================================================================

    private static String csv(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"");
        // protection contre l'injection de formules Excel
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return v.contains(";") || v.contains("\"") || v.contains("\n") ? "\"" + v + "\"" : v;
    }

    /** Exporte les lignes actuellement affichées (filtres appliqués). */
    private void exportCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Exporter les utilisateurs (CSV Excel)");
        fc.setFileFilter(new FileNameExtensionFilter("Fichiers CSV (*.csv)", "csv"));
        fc.setSelectedFile(new File("utilisateurs_tawkit.csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = fc.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }
        if (file.exists() && !SaUi.confirm(this, "Fichier existant",
                "Le fichier « " + file.getName() + " » existe déjà. Le remplacer ?", "Remplacer", Skin.AMBER)) {
            return;
        }

        int count = 0;
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            pw.write('\ufeff');
            pw.println("ID;NomUtilisateur;Email;Ville;Pays;InscritLe;DerniereConnexion;Statut");
            for (int i = 0; i < table.getRowCount(); i++) {
                int m = table.convertRowIndexToModel(i);
                LocalDateTime created = (LocalDateTime) model.getValueAt(m, COL_CREATED);
                LocalDateTime login = (LocalDateTime) model.getValueAt(m, COL_LOGIN);
                pw.println(String.join(";",
                        String.valueOf(model.getValueAt(m, COL_ID)),
                        csv((String) model.getValueAt(m, 1)),
                        csv((String) model.getValueAt(m, 2)),
                        csv((String) model.getValueAt(m, COL_CITY)),
                        csv((String) model.getValueAt(m, COL_COUNTRY)),
                        created == null ? "" : created.format(SaUi.DATE_TIME),
                        login == null ? "" : login.format(SaUi.DATE_TIME),
                        csv((String) model.getValueAt(m, COL_STATUS))));
                count++;
            }
        } catch (IOException ex) {
            SaUi.message(this, "Erreur", "Export impossible : " + ex.getMessage(), true);
            return;
        }
        audit.logCurrentUser("USER_EXPORT", "app_user", "Exportation de " + count + " utilisateur(s)");
        flash(count + " utilisateur(s) exporté(s) : " + file.getName(), Skin.GREEN);
    }

    /** Format : nom_utilisateur;email;mot_de_passe(optionnel);ville(optionnelle). */
    private void importCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Importer des utilisateurs (username;email;motdepasse;ville)");
        fc.setFileFilter(new FileNameExtensionFilter("Fichiers CSV (*.csv)", "csv"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Set<String> usedNames = new HashSet<>();
        Set<String> usedMails = new HashSet<>();
        for (AppUser u : accounts) {
            if (u.getUsername() != null) usedNames.add(u.getUsername().toLowerCase(Locale.ROOT));
            if (u.getEmail() != null) usedMails.add(u.getEmail().toLowerCase(Locale.ROOT));
        }
        Map<String, Integer> cityByName = new HashMap<>();
        for (Map.Entry<Integer, String> en : cityNames.entrySet()) {
            cityByName.putIfAbsent(normalize(en.getValue()), en.getKey());
        }

        int imported = 0, lineNo = 0;
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(fc.getSelectedFile()), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.replace("\ufeff", "").trim();
                if (line.isEmpty()) continue;
                if (first) {
                    first = false;
                    if (line.toLowerCase(Locale.ROOT).contains("email")) continue;
                }

                String[] p = line.split("[;,]", -1);
                if (p.length < 2) {
                    errors.add("Ligne " + lineNo + " : colonnes insuffisantes.");
                    continue;
                }
                String username = p[0].trim();
                String email = p[1].trim();
                String rawPwd = p.length >= 3 ? p[2].trim() : "";
                String cityName = p.length >= 4 ? p[3].trim() : "";

                if (!ValidationUtils.isValidUsername(username)) {
                    errors.add("Ligne " + lineNo + " : nom d'utilisateur invalide (« " + username + " »).");
                    continue;
                }
                String mErr = ValidationUtils.emailError(email);
                if (mErr != null) {
                    errors.add("Ligne " + lineNo + " : " + mErr);
                    continue;
                }
                if (!usedNames.add(username.toLowerCase(Locale.ROOT))) {
                    errors.add("Ligne " + lineNo + " : nom d'utilisateur déjà utilisé (« " + username + " »).");
                    continue;
                }
                if (!usedMails.add(email.toLowerCase(Locale.ROOT))) {
                    errors.add("Ligne " + lineNo + " : email déjà utilisé (« " + email + " »).");
                    continue;
                }
                if (rawPwd.isEmpty()) {
                    rawPwd = SaUi.generatePassword();
                } else if (ValidationUtils.passwordError(rawPwd) != null) {
                    errors.add("Ligne " + lineNo + " : mot de passe non conforme.");
                    continue;
                }

                AppUser u = new AppUser();
                u.setUsername(username);
                u.setEmail(email);
                u.setPasswordHash(PasswordHasher.hash(rawPwd));
                u.setRole(ROLE_CLIENT);
                u.setActive(true);
                if (!cityName.isEmpty()) {
                    Integer cid = cityByName.get(normalize(cityName));
                    if (cid == null) {
                        warnings.add("Ligne " + lineNo + " : ville « " + cityName + " » introuvable (compte importé sans ville).");
                    }
                    u.setCityId(cid);
                }
                try {
                    userDao.insert(u);
                    imported++;
                } catch (SQLException ex) {
                    errors.add("Ligne " + lineNo + " : " + ex.getMessage());
                }
            }
        } catch (Exception ex) {
            SaUi.message(this, "Erreur", "Import impossible : " + ex.getMessage(), true);
            return;
        }

        loadData();
        audit.logCurrentUser("USER_IMPORT", "app_user",
                "Importation de " + imported + " utilisateur(s), " + errors.size() + " ligne(s) rejetée(s)");

        if (errors.isEmpty() && warnings.isEmpty()) {
            flash(imported + " utilisateur(s) importé(s).", Skin.GREEN);
            SaUi.message(this, "Import réussi", imported + " utilisateur(s) importé(s) avec succès.", false);
        } else {
            StringBuilder sb = new StringBuilder(imported + " importé(s), " + errors.size() + " ligne(s) rejetée(s)");
            if (!warnings.isEmpty()) sb.append(", ").append(warnings.size()).append(" sans ville");
            sb.append(" :\n\n");
            List<String> all = new ArrayList<>(errors);
            all.addAll(warnings);
            for (int i = 0; i < Math.min(10, all.size()); i++) sb.append("• ").append(all.get(i)).append('\n');
            if (all.size() > 10) sb.append("… et ").append(all.size() - 10).append(" autre(s).");
            flash(imported + " importé(s), " + errors.size() + " rejeté(s).", Skin.AMBER);
            SaUi.message(this, "Import terminé avec des remarques", sb.toString(), !errors.isEmpty());
        }
    }
}
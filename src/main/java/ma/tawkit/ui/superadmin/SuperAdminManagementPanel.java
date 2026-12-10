package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.AuditService;
import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.AuditLogDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.AuditLog;
import ma.tawkit.ui.theme.Skin;
import ma.tawkit.ui.superadmin.SaUi.Btn;
import ma.tawkit.utils.ValidationUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.sql.SQLException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/**
 * Gestion des super administrateurs (écran « Administrateurs » du menu).
 *
 * 1. Statistiques       : total et comptes actifs (+ inactifs, verrouillés)
 * 2. Recherche          : instantanée, par nom d'utilisateur ou email, + filtre de statut
 * 3. Ajouter            : nouveau compte Super Admin
 * 4. Modifier           : nom d'utilisateur et email
 * 5. Activer/Désactiver : gère l'accès
 * 6. Réinitialiser le mot de passe
 * 7. Historique         : actions effectuées par le Super Admin sélectionné
 * 8. Dernière connexion : colonne du tableau (+ dernière activité en infobulle)
 */
public class SuperAdminManagementPanel extends JPanel {

    private static final String[] COLUMNS = {
            "ID", "Nom d'utilisateur", "Email", "Créé le", "Dernière connexion", "Statut"
    };
    private static final int COL_ID = 0, COL_CREATED = 3, COL_LOGIN = 4, COL_STATUS = 5;

    private final AppUserDao userDao = new AppUserDao();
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
                String msg = model.getRowCount() == 0
                        ? "Aucun super administrateur."
                        : "Aucun résultat pour cette recherche.";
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
    private final JLabel countLabel = SaUi.label(" ", Font.PLAIN, 12, Skin.MUTED);
    private final JLabel flash = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);
    private final javax.swing.Timer flashTimer = new javax.swing.Timer(4500, e -> flash.setText(" "));
    private final javax.swing.Timer searchTimer = new javax.swing.Timer(120, e -> applyFilter());

    private final SaUi.StatCard totalCard = new SaUi.StatCard("SUPER ADMINS", "Comptes au total", Skin.GOLD);
    private final SaUi.StatCard activeCard = new SaUi.StatCard("COMPTES ACTIFS", "Accès autorisé", Skin.GREEN);
    private final SaUi.StatCard inactiveCard = new SaUi.StatCard("COMPTES INACTIFS", "Accès suspendu", Skin.AMBER);
    private final SaUi.StatCard lockedCard = new SaUi.StatCard("VERROUILLÉS", "Trop d'échecs de connexion", Skin.DANGER);

    private final Btn addBtn = new Btn("+ Ajouter un super administrateur", Skin.GREEN);
    private final Btn editBtn = new Btn("Modifier", Skin.BLUE);
    private final Btn toggleBtn = new Btn("Activer / Désactiver", new Color(200, 140, 50));
    private final Btn resetBtn = new Btn("Réinitialiser le mot de passe", new Color(120, 90, 200));
    private final Btn historyBtn = new Btn("Historique", Skin.TEAL);

    private List<AppUser> accounts = new ArrayList<>();
    private Map<Integer, LocalDateTime> lastLogin = new HashMap<>();
    private Map<Integer, LocalDateTime> lastActivity = new HashMap<>();

    public SuperAdminManagementPanel() {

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

    // =====================================================================
    //  CONSTRUCTION
    // =====================================================================

    private JComponent createHeader() {

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = SaUi.label("Gestion des super administrateurs", Font.BOLD, 26, Skin.TEXT);
        JLabel sub = SaUi.label("Gérer les comptes ayant un accès complet à Tawkit.", Font.PLAIN, 13, Skin.MUTED);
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

        searchField.setToolTipText("Recherche instantanée par nom d'utilisateur ou email (Ctrl+F)");
        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(() -> {
            searchTimer.restart();
            searchField.repaint();
        }));
        searchTimer.setRepeats(false);
        flashTimer.setRepeats(false);

        SaUi.styleCombo(statusFilter);
        statusFilter.setPreferredSize(new Dimension(170, 38));
        statusFilter.addActionListener(e -> applyFilter());

        Btn refresh = new Btn("Actualiser", new Color(70, 84, 112));
        refresh.addActionListener(e -> {
            loadData();
            flash("Liste actualisée.", Skin.GREEN);
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(searchField);
        left.add(statusFilter);
        left.add(countLabel);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(left, BorderLayout.WEST);
        p.add(refresh, BorderLayout.EAST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        // Ctrl+F : donne le focus à la recherche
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
        int[] widths = {60, 190, 300, 120, 170, 110};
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

        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        p.setOpaque(false);
        p.add(historyBtn);
        p.add(resetBtn);
        p.add(toggleBtn);
        p.add(editBtn);
        p.add(addBtn);
        updateButtons();
        return p;
    }

    // =====================================================================
    //  DONNÉES
    // =====================================================================

    private void loadData() {

        Integer keep = selectedId();

        try {
            accounts = userDao.findAllSuperAdmins();
            lastLogin = auditDao.lastLoginByUser();
            lastActivity = auditDao.lastActivityByUser();
        } catch (SQLException ex) {
            SaUi.message(this, "Erreur", "Chargement impossible : " + ex.getMessage(), true);
            return;
        }

        model.setRowCount(0);
        for (AppUser a : accounts) {
            model.addRow(new Object[]{
                    a.getId(), a.getUsername(), a.getEmail(),
                    a.getCreatedAt(), lastLogin.get(a.getId()), statusOf(a)
            });
        }

        int active = 0, inactive = 0, locked = 0;
        for (AppUser a : accounts) {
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
            flash("Sélectionnez d'abord un super administrateur dans le tableau.", Skin.AMBER);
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
    //  RECHERCHE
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

        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {

                String st = (String) e.getValue(COL_STATUS);
                if (status == 1 && !"Actif".equals(st)) return false;
                if (status == 2 && !"Inactif".equals(st)) return false;
                if (status == 3 && !"Verrouillé".equals(st)) return false;

                String hay = normalize(e.getStringValue(1) + " " + e.getStringValue(2));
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
            super("Rechercher un nom d'utilisateur ou un email…", 26);
            setPadding(36, 32);
            setPreferredSize(new Dimension(360, 38));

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
    //  3 + 4. AJOUTER / MODIFIER
    // =====================================================================

    private void addAccount() {
        if (accountForm(null)) loadData();
    }

    private void editAccount() {
        AppUser a = selectedAccount();
        if (a != null && accountForm(a)) loadData();
    }

    /**
     * Formulaire d'ajout (existing == null) ou de modification.
     * Contrôles en direct : nom d'utilisateur, email strict, mot de passe.
     */
    private boolean accountForm(AppUser existing) {

        boolean add = existing == null;
        int selfId = add ? 0 : existing.getId();

        SaUi.Field username = new SaUi.Field("ex. widad_admin", 24);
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

        if (!add) {
            username.setText(existing.getUsername());
            email.setText(existing.getEmail());
        }

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(SaUi.fieldBlock("Nom d'utilisateur", username, usernameErr));
        form.add(SaUi.fieldBlock("Adresse email", email, emailErr));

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
        }

        body.add(form, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this,
                add ? "Ajouter un super administrateur" : "Modifier le super administrateur",
                add ? "Le compte aura un accès complet à Tawkit." : "Compte n° " + existing.getId(),
                body, 480);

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
            // un email déjà enregistré et inchangé n'est pas re-contrôlé (ex. admin@salat.local du jeu d'essai)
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
                    n.setRole("SUPER_ADMIN");
                    userDao.insert(n);
                    audit.logCurrentUser("SUPERADMIN_CREATE", "app_user", "Création du super admin « " + u + " »");
                    flash("Super administrateur « " + u + " » créé.", Skin.GREEN);
                } else {
                    AppUser fresh = userDao.findById(existing.getId());
                    if (fresh == null) throw new SQLException("Compte introuvable.");
                    String before = fresh.getUsername() + " / " + fresh.getEmail();
                    fresh.setUsername(u);
                    fresh.setEmail(m);
                    userDao.update(fresh);
                    audit.logCurrentUser("SUPERADMIN_UPDATE", "app_user",
                            "Modification de « " + before + " » → « " + u + " / " + m + " »");
                    syncSession(fresh);
                    flash("Compte « " + u + " » modifié.", Skin.GREEN);
                }
                saved[0] = true;
                dialog.dispose();

            } catch (Exception ex) {
                SaUi.message(dialog, "Erreur", "Opération impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        // on n'affiche pas d'erreur tant que l'utilisateur n'a rien tapé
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

    /** Si le compte modifié est celui connecté, met la session à jour. */
    private void syncSession(AppUser changed) {
        User cur = SessionManager.getCurrentUser();
        if (cur != null && cur.id() == changed.getId()) {
            SessionManager.setCurrentUser(new User(cur.id(), changed.getUsername(), changed.getEmail(),
                    cur.role(), cur.cityId(), cur.active()));
        }
    }

    // =====================================================================
    //  5. ACTIVER / DÉSACTIVER
    // =====================================================================

    private void toggleAccount() {

        AppUser a = selectedAccount();
        if (a == null) return;

        boolean deactivate = a.isActive();
        User cur = SessionManager.getCurrentUser();

        if (deactivate && cur != null && cur.id() == a.getId()) {
            SaUi.message(this, "Action refusée",
                    "Vous ne pouvez pas désactiver votre propre compte : vous perdriez l'accès à l'application.", true);
            return;
        }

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
            userDao.update(fresh); // refuse de désactiver le dernier super admin actif
            audit.logCurrentUser(deactivate ? "SUPERADMIN_DEACTIVATE" : "SUPERADMIN_ACTIVATE", "app_user",
                    (deactivate ? "Désactivation" : "Activation") + " du compte « " + a.getUsername() + " »");
            flash("Compte « " + a.getUsername() + (deactivate ? " » désactivé." : " » activé."),
                    deactivate ? Skin.AMBER : Skin.GREEN);
            loadData();
        } catch (SQLException ex) {
            SaUi.message(this, "Action impossible", ex.getMessage(), true);
        }
    }

    // =====================================================================
    //  6. RÉINITIALISER LE MOT DE PASSE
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
                audit.logCurrentUser("SUPERADMIN_PASSWORD_RESET", "app_user",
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
    //  7. HISTORIQUE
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

        // résumé : dernière connexion / dernière activité / nombre d'actions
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
                "Actions effectuées par ce super administrateur", body, 830);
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
}

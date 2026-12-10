package ma.tawkit.ui.admin;
import ma.tawkit.api.HolidayApiService;
import ma.tawkit.dao.HolidayDao;
import ma.tawkit.model.Holiday;
import ma.tawkit.ui.superadmin.SaUi;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HolidayManagementPanel extends JPanel {

    private final HolidayDao dao = new HolidayDao();
    private final HolidayApiService apiService = new HolidayApiService();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{
                    "ID", "Type", "Pays ID",
                    "Nom français", "Nom arabe", "Nom anglais",
                    "Jour hijri", "Mois hijri",
                    "Jour grég.", "Mois grég."
            }, 0) {

        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    private final SaUi.StatCard totalCard = new SaUi.StatCard(
            "JOURS FÉRIÉS", "Événements enregistrés", Skin.BLUE);
    private final SaUi.StatCard islamicCard = new SaUi.StatCard(
            "ISLAMIQUES", "Calendrier hégirien", Skin.GOLD);
    private final SaUi.StatCard nationalCard = new SaUi.StatCard(
            "NATIONAUX", "Fêtes civiles / nationales", Skin.GREEN);
    private final SaUi.StatCard visibleCard = new SaUi.StatCard(
            "AFFICHÉS", "Résultats du filtre", Skin.AMBER);

    private final SaUi.Field searchField = new SaUi.Field("Rechercher (nom FR, AR, EN, ID pays)...", 24);
    private final JComboBox<String> typeFilter = new JComboBox<>(new String[]{"TOUS", "ISLAMIC", "NATIONAL"});

    private List<Holiday> allHolidays = new ArrayList<>();
    private String savedCalendarificKey = "";

    public HolidayManagementPanel() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 20, 16, 20));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildCenterCard(), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);

        styleTable();
        wireEvents();
        loadData();
    }

    private JPanel buildHeader() {
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = SaUi.label("Gestion des jours fériés", Font.BOLD, 22, Skin.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = SaUi.label(
                "Synchronisation automatique via API (AlAdhan, Calendarific, Nager.Date) et gestion des jours fériés",
                Font.PLAIN, 12, Skin.MUTED);
        subtitle.setBorder(new EmptyBorder(3, 0, 0, 0));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        titles.add(title);
        titles.add(subtitle);
        top.add(titles, BorderLayout.NORTH);

        JPanel stats = new JPanel(new GridLayout(1, 4, 12, 0));
        stats.setOpaque(false);
        stats.add(totalCard);
        stats.add(islamicCard);
        stats.add(nationalCard);
        stats.add(visibleCard);
        top.add(stats, BorderLayout.CENTER);

        return top;
    }

    private JComponent buildCenterCard() {
        Skin.Card card = new Skin.Card(new BorderLayout(0, 10), new Color(19, 29, 50, 235), Skin.BORDER, 18);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);

        SaUi.styleCombo(typeFilter);
        typeFilter.setPreferredSize(new Dimension(165, 36));

        searchField.setPreferredSize(new Dimension(260, 36));

        JPanel rightFilters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightFilters.setOpaque(false);
        rightFilters.add(SaUi.label("Type :", Font.BOLD, 12, Skin.MUTED));
        rightFilters.add(typeFilter);

        filterBar.add(searchField, BorderLayout.CENTER);
        filterBar.add(rightFilters, BorderLayout.EAST);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));

        card.add(filterBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        return card;
    }

    private JPanel buildBottomBar() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        SaUi.Btn syncApi = new SaUi.Btn("Synchroniser API", Skin.GREEN);
        SaUi.Btn add = new SaUi.Btn("+ Ajouter", Skin.BLUE);
        SaUi.Btn edit = new SaUi.Btn("Modifier", new Color(46, 111, 198));
        SaUi.Btn del = new SaUi.Btn("Supprimer", Skin.DANGER);
        SaUi.Btn refresh = new SaUi.Btn("Actualiser", new Color(55, 68, 96));

        actions.add(syncApi);
        actions.add(add);
        actions.add(edit);
        actions.add(del);
        actions.add(refresh);

        syncApi.addActionListener(e -> openApiSyncDialog());
        add.addActionListener(e -> addHoliday());
        edit.addActionListener(e -> editHoliday());
        del.addActionListener(e -> deleteHoliday());
        refresh.addActionListener(e -> loadData());

        return actions;
    }

    private void openApiSyncDialog() {
        JComboBox<HolidayApiService.Source> sourceBox =
                new JComboBox<>(HolidayApiService.Source.values());
        SaUi.styleCombo(sourceBox);

        SaUi.Field yearField = new SaUi.Field("Année (ex. 2026)", 10);
        yearField.setText(String.valueOf(LocalDate.now().getYear()));

        SaUi.Field countryCodeField = new SaUi.Field("Code ISO pays (ex. MA, FR, US)", 10);
        countryCodeField.setText("MA");

        SaUi.Field countryIdField = new SaUi.Field("ID pays en base (optionnel)", 10);

        SaUi.Field apiKeyField = new SaUi.Field("Clé API Calendarific (optionnel)", 20);
        apiKeyField.setText(savedCalendarificKey);

        JLabel errLabel = SaUi.errorLabel();

        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 6));
        grid.setOpaque(false);
        grid.add(SaUi.fieldBlock("Source API", sourceBox, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Année grégorienne", yearField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Code pays (Nager / Calendarific)", countryCodeField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("ID pays (colonne country_id)", countryIdField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Clé API Calendarific", apiKeyField, SaUi.errorLabel()));
        grid.add(new JPanel() {{ setOpaque(false); }});

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(grid, BorderLayout.CENTER);
        body.add(errLabel, BorderLayout.SOUTH);

        JDialog dialog = SaUi.dialog(
                this,
                "Synchronisation automatique des jours fériés",
                "Récupère et enregistre les fêtes depuis les APIs externes",
                body,
                580
        );

        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn runSync = new SaUi.Btn("Lancer la synchro", Skin.GREEN);

        cancel.addActionListener(e -> dialog.dispose());
        runSync.addActionListener(e -> {
            try {
                int year = Integer.parseInt(yearField.getText().trim());
                if (year < 1900 || year > 2100) {
                    SaUi.showError(errLabel, "Entrez une année valide entre 1900 et 2100.");
                    return;
                }
                Integer countryId = integerOrNull(countryIdField.getText());
                HolidayApiService.Source selectedSource =
                        (HolidayApiService.Source) sourceBox.getSelectedItem();
                String code = countryCodeField.getText().trim().toUpperCase(Locale.ROOT);
                String apiKey = apiKeyField.getText().trim();
                savedCalendarificKey = apiKey;

                dialog.dispose();
                startBackgroundSync(selectedSource, code, countryId, year, apiKey);
            } catch (NumberFormatException ex) {
                SaUi.showError(errLabel, "L'année et l'ID pays doivent être des nombres valides.");
            }
        });

        body.add(SaUi.buttonRow(cancel, runSync), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(runSync);
        dialog.setVisible(true);
    }

    private void startBackgroundSync(HolidayApiService.Source source, String countryCode,
                                     Integer countryId, int year, String apiKey) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<int[], Void>() {
            @Override
            protected int[] doInBackground() throws Exception {
                List<Holiday> fetched = apiService.fetchHolidays(source, countryCode, countryId, year, apiKey);
                List<Holiday> existing = dao.findAll();

                int inserted = 0;
                int skipped = 0;

                for (Holiday candidate : fetched) {
                    if (isDuplicate(candidate, existing)) {
                        skipped++;
                        continue;
                    }
                    dao.insert(candidate);
                    existing.add(candidate);
                    inserted++;
                }
                return new int[]{fetched.size(), inserted, skipped};
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    int[] stats = get();
                    AdminAudit.log(
                            "SYNC_API",
                            "HOLIDAY",
                            "Synchro API (" + source.name() + ", " + year + ") : +" + stats[1] + " ajoutés"
                    );
                    loadData();
                    SaUi.message(
                            HolidayManagementPanel.this,
                            "Synchronisation terminée",
                            "Événements récupérés : " + stats[0]
                                    + "\nNouveaux enregistrés : " + stats[1]
                                    + "\nDéjà présents (ignorés) : " + stats[2],
                            false
                    );
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    error(cause);
                }
            }
        }.execute();
    }

    private boolean isDuplicate(Holiday a, List<Holiday> existing) {
        String nameA = safe(a.getNameEn()).isEmpty() ? safe(a.getNameFr()) : safe(a.getNameEn());
        for (Holiday b : existing) {
            String nameB = safe(b.getNameEn()).isEmpty() ? safe(b.getNameFr()) : safe(b.getNameEn());
            boolean sameName = !nameA.isEmpty() && nameA.equalsIgnoreCase(nameB);
            boolean sameType = safe(a.getType()).equalsIgnoreCase(safe(b.getType()));
            boolean sameGreg = java.util.Objects.equals(a.getGregDay(), b.getGregDay())
                    && java.util.Objects.equals(a.getGregMonth(), b.getGregMonth());
            boolean sameHijri = java.util.Objects.equals(a.getHijriDay(), b.getHijriDay())
                    && java.util.Objects.equals(a.getHijriMonth(), b.getHijriMonth());

            if (sameName && sameType && (sameGreg || sameHijri)) {
                return true;
            }
        }
        return false;
    }

    private void styleTable() {
        table.setRowHeight(32);
        table.setFont(Skin.font(Font.PLAIN, 13));
        table.setForeground(Skin.TEXT);
        table.setBackground(new Color(15, 23, 42));
        table.setSelectionBackground(Skin.BLUE);
        table.setSelectionForeground(Color.WHITE);
        table.setGridColor(Skin.BORDER);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(Skin.font(Font.BOLD, 12));
        table.getTableHeader().setBackground(new Color(22, 34, 58));
        table.getTableHeader().setForeground(Skin.GOLD);
        table.getTableHeader().setPreferredSize(new Dimension(0, 36));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);

        for (int i = 0; i < table.getColumnCount(); i++) {
            if (i == 0 || i == 1 || i == 2 || i >= 6) {
                table.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
            }
        }
    }

    private void wireEvents() {
        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(this::applyFilter));
        typeFilter.addActionListener(e -> applyFilter());

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    editHoliday();
                }
            }
        });
    }

    private void loadData() {
        try {
            allHolidays = dao.findAll();
            updateStats();
            applyFilter();
        } catch (SQLException ex) {
            allHolidays = new ArrayList<>();
            model.setRowCount(0);
            updateStats();
            error(ex);
        }
    }

    private void updateStats() {
        int total = allHolidays.size();
        int islamic = 0;
        int national = 0;

        for (Holiday h : allHolidays) {
            String t = h.getType() == null ? "" : h.getType().trim().toUpperCase(Locale.ROOT);
            if ("ISLAMIC".equals(t)) {
                islamic++;
            } else if ("NATIONAL".equals(t)) {
                national++;
            }
        }

        totalCard.setValue(total);
        islamicCard.setValue(islamic);
        nationalCard.setValue(national);
    }

    private void applyFilter() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        String selectedType = String.valueOf(typeFilter.getSelectedItem());

        model.setRowCount(0);
        int shown = 0;

        for (Holiday h : allHolidays) {
            String type = h.getType() == null ? "" : h.getType().trim().toUpperCase(Locale.ROOT);
            if (!"TOUS".equals(selectedType) && !selectedType.equals(type)) {
                continue;
            }

            if (!query.isEmpty()) {
                String fr = safe(h.getNameFr()).toLowerCase(Locale.ROOT);
                String ar = safe(h.getNameAr()).toLowerCase(Locale.ROOT);
                String en = safe(h.getNameEn()).toLowerCase(Locale.ROOT);
                String cid = h.getCountryId() == null ? "" : String.valueOf(h.getCountryId());
                if (!fr.contains(query) && !ar.contains(query) && !en.contains(query) && !cid.contains(query)) {
                    continue;
                }
            }

            model.addRow(new Object[]{
                    h.getId(),
                    h.getType(),
                    h.getCountryId(),
                    h.getNameFr(),
                    h.getNameAr(),
                    h.getNameEn(),
                    h.getHijriDay(),
                    h.getHijriMonth(),
                    h.getGregDay(),
                    h.getGregMonth()
            });
            shown++;
        }

        visibleCard.setValue(shown);
    }

    private Holiday ask(Holiday h) {
        JComboBox<String> typeBox = new JComboBox<>(new String[]{"ISLAMIC", "NATIONAL"});
        SaUi.styleCombo(typeBox);
        if (h != null && h.getType() != null && !h.getType().isBlank()) {
            String currentType = h.getType().trim().toUpperCase(Locale.ROOT);
            if ("ISLAMIC".equals(currentType) || "NATIONAL".equals(currentType)) {
                typeBox.setSelectedItem(currentType);
            } else {
                typeBox.addItem(currentType);
                typeBox.setSelectedItem(currentType);
            }
        }

        SaUi.Field country = new SaUi.Field("ID du pays (optionnel)", 12);
        country.setText(h == null || h.getCountryId() == null ? "" : h.getCountryId().toString());

        SaUi.Field fr = new SaUi.Field("Nom en français", 20);
        fr.setText(h == null ? "" : safe(h.getNameFr()));

        SaUi.Field ar = new SaUi.Field("الاسم بالعربية", 20);
        ar.setText(h == null ? "" : safe(h.getNameAr()));

        SaUi.Field en = new SaUi.Field("Name in English", 20);
        en.setText(h == null ? "" : safe(h.getNameEn()));

        SaUi.Field hd = new SaUi.Field("1..30", 8);
        hd.setText(h == null || h.getHijriDay() == null ? "" : h.getHijriDay().toString());

        SaUi.Field hm = new SaUi.Field("1..12", 8);
        hm.setText(h == null || h.getHijriMonth() == null ? "" : h.getHijriMonth().toString());

        SaUi.Field gd = new SaUi.Field("1..31", 8);
        gd.setText(h == null || h.getGregDay() == null ? "" : h.getGregDay().toString());

        SaUi.Field gm = new SaUi.Field("1..12", 8);
        gm.setText(h == null || h.getGregMonth() == null ? "" : h.getGregMonth().toString());

        JLabel errLabel = SaUi.errorLabel();

        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 6));
        grid.setOpaque(false);

        grid.add(SaUi.fieldBlock("Type", typeBox, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("ID du pays (facultatif)", country, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom français *", fr, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom arabe", ar, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom anglais", en, SaUi.errorLabel()));
        grid.add(new JPanel() {{ setOpaque(false); }});
        grid.add(SaUi.fieldBlock("Jour hijri", hd, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Mois hijri", hm, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Jour grégorien", gd, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Mois grégorien", gm, SaUi.errorLabel()));

        Holiday[] result = new Holiday[1];

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(grid, BorderLayout.CENTER);
        body.add(errLabel, BorderLayout.SOUTH);

        JDialog dialog = SaUi.dialog(
                this,
                h == null ? "Ajouter un jour férié" : "Modifier le jour férié",
                "Renseignez les informations de l'événement",
                body,
                560
        );

        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn save = new SaUi.Btn("Enregistrer", Skin.BLUE);

        cancel.addActionListener(e -> dialog.dispose());
        save.addActionListener(e -> {
            try {
                String nameFrVal = fr.getText().trim();
                if (nameFrVal.isEmpty()) {
                    fr.setError(true);
                    SaUi.showError(errLabel, "Le nom français est obligatoire.");
                    return;
                }
                fr.setError(false);

                Integer cId = integerOrNull(country.getText());
                Integer hDay = integerOrNull(hd.getText());
                Integer hMonth = integerOrNull(hm.getText());
                Integer gDay = integerOrNull(gd.getText());
                Integer gMonth = integerOrNull(gm.getText());

                if (hDay != null && (hDay < 1 || hDay > 30)) {
                    SaUi.showError(errLabel, "Le jour hijri doit être compris entre 1 et 30.");
                    return;
                }
                if (hMonth != null && (hMonth < 1 || hMonth > 12)) {
                    SaUi.showError(errLabel, "Le mois hijri doit être compris entre 1 et 12.");
                    return;
                }
                if (gDay != null && (gDay < 1 || gDay > 31)) {
                    SaUi.showError(errLabel, "Le jour grégorien doit être compris entre 1 et 31.");
                    return;
                }
                if (gMonth != null && (gMonth < 1 || gMonth > 12)) {
                    SaUi.showError(errLabel, "Le mois grégorien doit être compris entre 1 et 12.");
                    return;
                }

                Holiday x = h == null ? new Holiday() : h;
                x.setType(String.valueOf(typeBox.getSelectedItem()).trim().toUpperCase(Locale.ROOT));
                x.setCountryId(cId);
                x.setNameFr(nameFrVal);
                x.setNameAr(ar.getText().trim());
                x.setNameEn(en.getText().trim());
                x.setHijriDay(hDay);
                x.setHijriMonth(hMonth);
                x.setGregDay(gDay);
                x.setGregMonth(gMonth);

                result[0] = x;
                dialog.dispose();
            } catch (NumberFormatException ex) {
                SaUi.showError(errLabel, "Les champs numériques (ID pays, jours, mois) doivent contenir des nombres valides.");
            }
        });

        body.add(SaUi.buttonRow(cancel, save), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(save);
        dialog.setVisible(true);

        return result[0];
    }

    private void addHoliday() {
        Holiday h = ask(null);
        if (h == null) {
            return;
        }

        try {
            dao.insert(h);
            AdminAudit.log("CREATE", "HOLIDAY", "Ajout du jour férié : " + h.getNameFr());
            SaUi.message(this, "Succès", "Jour férié ajouté avec succès !", false);
            loadData();
        } catch (SQLException e) {
            error(e);
        }
    }

    private void editHoliday() {
        int r = table.getSelectedRow();
        if (r < 0) {
            warn();
            return;
        }

        try {
            int id = (int) model.getValueAt(r, 0);
            Holiday h = dao.findById(id);
            if (h == null) {
                SaUi.message(this, "Introuvable", "Jour férié introuvable.", true);
                return;
            }

            Holiday x = ask(h);
            if (x != null) {
                dao.update(x);
                AdminAudit.log("UPDATE", "HOLIDAY", "Modification du jour férié : " + x.getNameFr());
                SaUi.message(this, "Succès", "Jour férié modifié avec succès !", false);
                loadData();
            }
        } catch (SQLException e) {
            error(e);
        }
    }

    private void deleteHoliday() {
        int r = table.getSelectedRow();
        if (r < 0) {
            warn();
            return;
        }

        int id = (int) model.getValueAt(r, 0);
        String name = safe(String.valueOf(model.getValueAt(r, 3)));

        boolean ok = SaUi.confirm(
                this,
                "Confirmation",
                "Supprimer le jour férié « " + name + " » ?",
                "Supprimer",
                Skin.DANGER
        );
        if (!ok) {
            return;
        }

        try {
            dao.delete(id);
            AdminAudit.log("DELETE", "HOLIDAY", "Suppression du jour férié : " + name);
            SaUi.message(this, "Succès", "Jour férié supprimé avec succès !", false);
            loadData();
        } catch (SQLException e) {
            error(e);
        }
    }

    private Integer integerOrNull(String s) {
        return s.trim().isEmpty() ? null : Integer.valueOf(s.trim());
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private void warn() {
        SaUi.message(this, "Attention", "Sélectionnez une ligne dans le tableau.", false);
    }

    private void error(Throwable e) {
        SaUi.message(this, "Erreur", e.getMessage(), true);
    }
}
package ma.tawkit.ui.admin;

import ma.tawkit.api.ReligiousContentApiService;
import ma.tawkit.dao.SurahDao;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.Surah;
import ma.tawkit.ui.superadmin.SaUi;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ReligiousContentPanel extends JPanel {

    private final ReligiousContentApiService apiService = new ReligiousContentApiService();

    private final DefaultTableModel surahModel = new DefaultTableModel(
            new Object[]{"ID", "Nom arabe", "Nom français", "Nom anglais", "Versets", "Révélation"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final DefaultTableModel hadithModel = new DefaultTableModel(
            new Object[]{"ID", "Livre", "Numéro", "Texte arabe", "Texte français", "Texte anglais", "Source"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable surahTable = new JTable(surahModel);
    private final JTable hadithTable = new JTable(hadithModel);

    private final SaUi.StatCard totalSurahsCard = new SaUi.StatCard(
            "SOURATES", "Chapitres du Coran", Skin.BLUE);
    private final SaUi.StatCard totalAyahsCard = new SaUi.StatCard(
            "VERSETS", "Total des versets", Skin.GOLD);
    private final SaUi.StatCard meccanCard = new SaUi.StatCard(
            "MECQUOISES", "Révélation à La Mecque", Skin.GREEN);
    private final SaUi.StatCard medinanCard = new SaUi.StatCard(
            "MÉDINOISES", "Révélation à Médine", Skin.AMBER);

    private final SaUi.StatCard totalHadithsCard = new SaUi.StatCard(
            "HADITHS", "Paroles enregistrées", Skin.BLUE);
    private final SaUi.StatCard booksCountCard = new SaUi.StatCard(
            "RECUEILS", "Sources / livres distincts", Skin.GOLD);
    private final SaUi.StatCard visibleHadithsCard = new SaUi.StatCard(
            "AFFICHÉS", "Résultats du filtre", Skin.GREEN);

    private final SaUi.Field surahSearchField = new SaUi.Field("Rechercher une sourate (FR, AR, EN)...", 24);
    private final JComboBox<String> revelationFilter =
            new JComboBox<>(new String[]{"TOUTES", "MECCAN", "MÉDINÉ"});

    private final SaUi.Field hadithSearchField =
            new SaUi.Field("Rechercher un hadith (texte, numéro, source)...", 26);

    private final List<Object[]> allSurahRows = new ArrayList<>();
    private final List<Object[]> allHadithRows = new ArrayList<>();

    private String savedSunnahApiKey = "";

    public ReligiousContentPanel() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 20, 16, 20));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildTabs(), BorderLayout.CENTER);

        styleTable(surahTable, new int[]{0, 4, 5});
        styleTable(hadithTable, new int[]{0, 2});

        wireEvents();
        loadSurahs();
        loadHadiths();
    }

    private JPanel buildHeader() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JLabel title = SaUi.label("Gestion du contenu religieux", Font.BOLD, 22, Skin.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = SaUi.label(
                "Synchronisation automatique via AlQuran Cloud et Sunnah.com API, et gestion des sourates & hadiths",
                Font.PLAIN, 12, Skin.MUTED);
        subtitle.setBorder(new EmptyBorder(3, 0, 0, 0));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        top.add(title);
        top.add(subtitle);
        return top;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Skin.font(Font.BOLD, 13));
        tabs.setBackground(new Color(19, 29, 50));
        tabs.setForeground(Skin.TEXT);

        tabs.addTab("Sourates (AlQuran Cloud)", buildSurahTab());
        tabs.addTab("Hadiths (Sunnah.com)", buildHadithTab());
        return tabs;
    }

    private JPanel buildSurahTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 12));
        tab.setOpaque(false);
        tab.setBorder(new EmptyBorder(12, 0, 0, 0));

        JPanel stats = new JPanel(new GridLayout(1, 4, 12, 0));
        stats.setOpaque(false);
        stats.add(totalSurahsCard);
        stats.add(totalAyahsCard);
        stats.add(meccanCard);
        stats.add(medinanCard);

        Skin.Card card = new Skin.Card(new BorderLayout(0, 10), new Color(19, 29, 50, 235), Skin.BORDER, 18);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);

        SaUi.styleCombo(revelationFilter);
        revelationFilter.setPreferredSize(new Dimension(160, 36));
        surahSearchField.setPreferredSize(new Dimension(260, 36));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(SaUi.label("Révélation :", Font.BOLD, 12, Skin.MUTED));
        right.add(revelationFilter);

        filterBar.add(surahSearchField, BorderLayout.CENTER);
        filterBar.add(right, BorderLayout.EAST);

        JScrollPane scroll = new JScrollPane(surahTable);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));

        card.add(filterBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        SaUi.Btn syncApi = new SaUi.Btn("Synchroniser API", Skin.GREEN);
        SaUi.Btn add = new SaUi.Btn("+ Ajouter une sourate", Skin.BLUE);
        SaUi.Btn del = new SaUi.Btn("Supprimer", Skin.DANGER);
        SaUi.Btn refresh = new SaUi.Btn("Actualiser", new Color(55, 68, 96));

        actions.add(syncApi);
        actions.add(add);
        actions.add(del);
        actions.add(refresh);

        syncApi.addActionListener(e -> syncSurahsFromApi());
        add.addActionListener(e -> addSurah());
        del.addActionListener(e -> deleteSurah());
        refresh.addActionListener(e -> loadSurahs());

        tab.add(stats, BorderLayout.NORTH);
        tab.add(card, BorderLayout.CENTER);
        tab.add(actions, BorderLayout.SOUTH);
        return tab;
    }

    private JPanel buildHadithTab() {
        JPanel tab = new JPanel(new BorderLayout(0, 12));
        tab.setOpaque(false);
        tab.setBorder(new EmptyBorder(12, 0, 0, 0));

        JPanel stats = new JPanel(new GridLayout(1, 3, 12, 0));
        stats.setOpaque(false);
        stats.add(totalHadithsCard);
        stats.add(booksCountCard);
        stats.add(visibleHadithsCard);

        Skin.Card card = new Skin.Card(new BorderLayout(0, 10), new Color(19, 29, 50, 235), Skin.BORDER, 18);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));

        hadithSearchField.setPreferredSize(new Dimension(260, 36));

        JScrollPane scroll = new JScrollPane(hadithTable);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));

        card.add(hadithSearchField, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        SaUi.Btn syncApi = new SaUi.Btn("Importer API Sunnah.com", Skin.GREEN);
        SaUi.Btn add = new SaUi.Btn("+ Ajouter un hadith", Skin.BLUE);
        SaUi.Btn del = new SaUi.Btn("Supprimer", Skin.DANGER);
        SaUi.Btn refresh = new SaUi.Btn("Actualiser", new Color(55, 68, 96));

        actions.add(syncApi);
        actions.add(add);
        actions.add(del);
        actions.add(refresh);

        syncApi.addActionListener(e -> openSunnahSyncDialog());
        add.addActionListener(e -> addHadith());
        del.addActionListener(e -> deleteHadith());
        refresh.addActionListener(e -> loadHadiths());

        tab.add(stats, BorderLayout.NORTH);
        tab.add(card, BorderLayout.CENTER);
        tab.add(actions, BorderLayout.SOUTH);
        return tab;
    }

    private void styleTable(JTable table, int[] centeredCols) {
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

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        for (int col : centeredCols) {
            if (col < table.getColumnCount()) {
                table.getColumnModel().getColumn(col).setCellRenderer(center);
            }
        }
    }

    private void wireEvents() {
        surahSearchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(this::applySurahFilter));
        revelationFilter.addActionListener(e -> applySurahFilter());
        hadithSearchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(this::applyHadithFilter));
    }

    private void loadSurahs() {
        allSurahRows.clear();
        String q = "SELECT id, name_ar, name_fr, name_en, ayah_count, revelation_type FROM surah ORDER BY id";

        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement s = c.prepareStatement(q);
             ResultSet r = s.executeQuery()) {

            while (r.next()) {
                allSurahRows.add(new Object[]{
                        r.getInt(1),
                        safe(r.getString(2)),
                        safe(r.getString(3)),
                        safe(r.getString(4)),
                        r.getInt(5),
                        safe(r.getString(6))
                });
            }
            updateSurahStats();
            applySurahFilter();
        } catch (SQLException e) {
            updateSurahStats();
            applySurahFilter();
            error(e);
        }
    }

    private void updateSurahStats() {
        int count = allSurahRows.size();
        int ayahs = 0;
        int meccan = 0;
        int medinan = 0;

        for (Object[] row : allSurahRows) {
            ayahs += (int) row[4];
            String rev = String.valueOf(row[5]).toUpperCase(Locale.ROOT);
            if (rev.contains("MEC")) meccan++;
            else if (rev.contains("MÉD") || rev.contains("MED")) medinan++;
        }

        totalSurahsCard.setValue(count);
        totalAyahsCard.setValue(ayahs);
        meccanCard.setValue(meccan);
        medinanCard.setValue(medinan);
    }

    private void applySurahFilter() {
        String query = surahSearchField.getText().trim().toLowerCase(Locale.ROOT);
        String selectedRev = String.valueOf(revelationFilter.getSelectedItem());
        surahModel.setRowCount(0);

        for (Object[] row : allSurahRows) {
            String rev = String.valueOf(row[5]).toUpperCase(Locale.ROOT);
            if (!"TOUTES".equals(selectedRev)) {
                if ("MECCAN".equals(selectedRev) && !rev.contains("MEC")) continue;
                if ("MÉDINÉ".equals(selectedRev) && !rev.contains("MÉD") && !rev.contains("MED")) continue;
            }
            if (!query.isEmpty()) {
                String haystack = (row[1] + " " + row[2] + " " + row[3] + " " + row[0]).toLowerCase(Locale.ROOT);
                if (!haystack.contains(query)) continue;
            }
            surahModel.addRow(row);
        }
    }

    private void syncSurahsFromApi() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<int[], Void>() {
            @Override
            protected int[] doInBackground() throws Exception {
                List<ReligiousContentApiService.SurahItem> fetched = apiService.fetchSurahs();
                int inserted = 0;
                int skipped = 0;

                String checkSql = "SELECT COUNT(*) FROM surah WHERE id = ? OR LOWER(name_en) = LOWER(?) OR LOWER(name_ar) = LOWER(?)";
                String insertSql = "INSERT INTO surah (id, name_ar, name_fr, name_en, ayah_count, revelation_type) VALUES (?,?,?,?,?,?)";

                try (Connection c = DatabaseManager.getConnection();
                     PreparedStatement checkStmt = c.prepareStatement(checkSql);
                     PreparedStatement insStmt = c.prepareStatement(insertSql)) {

                    for (ReligiousContentApiService.SurahItem item : fetched) {
                        checkStmt.setInt(1, item.number);
                        checkStmt.setString(2, item.nameEn);
                        checkStmt.setString(3, item.nameAr);
                        try (ResultSet rs = checkStmt.executeQuery()) {
                            if (rs.next() && rs.getInt(1) > 0) {
                                skipped++;
                                continue;
                            }
                        }

                        insStmt.setInt(1, item.number);
                        insStmt.setString(2, item.nameAr);
                        insStmt.setString(3, item.nameFr);
                        insStmt.setString(4, item.nameEn);
                        insStmt.setInt(5, item.ayahCount);
                        insStmt.setString(6, item.revelationType);
                        insStmt.executeUpdate();
                        inserted++;
                    }
                }
                // Le texte des versets : sans lui, l'utilisateur ne peut pas lire la sourate
                int verses = new SurahDao().fillMissingAyahs(
                        apiService.fetchVerses("quran-uthmani"),
                        apiService.fetchVerses("fr.hamidullah"),
                        apiService.fetchVerses("en.ahmedali"));
                return new int[]{fetched.size(), inserted, skipped, verses};
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    int[] stats = get();
                    AdminAudit.log("SYNC_API", "SURAH", "Synchro AlQuran Cloud : +" + stats[1] + " sourates");
                    loadSurahs();
                    SaUi.message(
                            ReligiousContentPanel.this,
                            "Synchronisation terminée",
                            "Sourates récupérées : " + stats[0]
                                    + "\nNouvelles ajoutées : " + stats[1]
                                    + "\nDéjà présentes : " + stats[2]
                                    + "\nVersets ajoutés : " + stats[3],
                            false
                    );
                } catch (Exception ex) {
                    loadSurahs();
                    error(ex.getCause() != null ? ex.getCause() : ex);
                }
            }
        }.execute();
    }

    private void loadHadiths() {
        allHadithRows.clear();
        String q = "SELECT h.id, b.name_fr, h.number, h.text_ar, h.text_fr, h.text_en, h.source "
                + "FROM hadith h LEFT JOIN hadith_book b ON b.id = h.book_id ORDER BY h.id";

        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement s = c.prepareStatement(q);
             ResultSet r = s.executeQuery()) {

            while (r.next()) {
                allHadithRows.add(new Object[]{
                        r.getInt(1),
                        safe(r.getString(2)),
                        r.getInt(3),
                        safe(r.getString(4)),
                        safe(r.getString(5)),
                        safe(r.getString(6)),
                        safe(r.getString(7))
                });
            }
            updateHadithStats();
            applyHadithFilter();
        } catch (SQLException e) {
            updateHadithStats();
            applyHadithFilter();
            error(e);
        }
    }

    private void updateHadithStats() {
        totalHadithsCard.setValue(allHadithRows.size());
        Set<String> distinctSources = new HashSet<>();
        for (Object[] row : allHadithRows) {
            String book = String.valueOf(row[1]).trim();
            String src = String.valueOf(row[6]).trim();
            if (!book.isEmpty()) distinctSources.add(book);
            else if (!src.isEmpty()) distinctSources.add(src);
        }
        booksCountCard.setValue(distinctSources.size());
    }

    private void applyHadithFilter() {
        String query = hadithSearchField.getText().trim().toLowerCase(Locale.ROOT);
        hadithModel.setRowCount(0);
        int shown = 0;

        for (Object[] row : allHadithRows) {
            if (!query.isEmpty()) {
                String haystack = (row[1] + " " + row[2] + " " + row[3] + " " + row[4] + " " + row[5] + " " + row[6])
                        .toLowerCase(Locale.ROOT);
                if (!haystack.contains(query)) continue;
            }
            hadithModel.addRow(row);
            shown++;
        }
        visibleHadithsCard.setValue(shown);
    }

    private void openSunnahSyncDialog() {
        JComboBox<String> collectionBox = new JComboBox<>(
                new String[]{"bukhari", "muslim", "tirmidhi", "abudawud", "nasai", "ibnmajah"});
        SaUi.styleCombo(collectionBox);

        SaUi.Field bookNumField = new SaUi.Field("N° de livre / chapitre (ex. 1)", 8);
        bookNumField.setText("1");

        SaUi.Field limitField = new SaUi.Field("Nombre max (1..50)", 8);
        limitField.setText("15");

        SaUi.Field bookIdField = new SaUi.Field("ID livre en base (optionnel)", 10);

        SaUi.Field apiKeyField = new SaUi.Field("Clé API Sunnah.com (optionnel)", 22);
        apiKeyField.setText(savedSunnahApiKey);

        JLabel errLabel = SaUi.errorLabel();

        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 6));
        grid.setOpaque(false);
        grid.add(SaUi.fieldBlock("Recueil Sunnah.com", collectionBox, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Numéro du livre", bookNumField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Limite de hadiths", limitField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("ID hadith_book (facultatif)", bookIdField, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Clé API Sunnah.com (si vide : pack intégré)", apiKeyField, SaUi.errorLabel()));
        grid.add(new JPanel() {{ setOpaque(false); }});

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(grid, BorderLayout.CENTER);
        body.add(errLabel, BorderLayout.SOUTH);

        JDialog dialog = SaUi.dialog(
                this,
                "Importer des hadiths",
                "Sunnah.com API (avec clé) ou pack de hadiths authentiques (sans clé)",
                body,
                560
        );

        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn importBtn = new SaUi.Btn("Importer", Skin.GREEN);

        cancel.addActionListener(e -> dialog.dispose());
        importBtn.addActionListener(e -> {
            try {
                int bookNum = Integer.parseInt(bookNumField.getText().trim());
                int limit = Integer.parseInt(limitField.getText().trim());
                Integer bookId = integerOrNull(bookIdField.getText());
                String col = String.valueOf(collectionBox.getSelectedItem());
                String apiKey = apiKeyField.getText().trim();
                savedSunnahApiKey = apiKey;

                dialog.dispose();
                startSunnahBackgroundImport(apiKey, col, bookNum, limit, bookId);
            } catch (NumberFormatException ex) {
                SaUi.showError(errLabel, "Les champs numériques doivent contenir des entiers valides.");
            }
        });

        body.add(SaUi.buttonRow(cancel, importBtn), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(importBtn);
        dialog.setVisible(true);
    }

    private Integer resolveBookId(Connection c, Integer requestedBookId) throws SQLException {
        if (requestedBookId != null) {
            return requestedBookId;
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM hadith_book ORDER BY id ASC LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        throw new SQLException(
                "Aucun livre trouvé dans 'hadith_book'. Insérez un livre dans hadith_book ou saisissez un 'ID hadith_book'."
        );
    }

    private void startSunnahBackgroundImport(String apiKey, String collection, int bookNumber,
                                             int limit, Integer bookId) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<int[], Void>() {
            @Override
            protected int[] doInBackground() throws Exception {
                List<ReligiousContentApiService.HadithItem> fetched;
                if (apiKey != null && !apiKey.isBlank()) {
                    fetched = apiService.fetchHadithsFromSunnah(apiKey, collection, bookNumber, limit);
                } else {
                    fetched = defaultStarterHadiths(collection, bookNumber);
                }

                int inserted = 0;
                int skipped = 0;

                String checkSql = "SELECT COUNT(*) FROM hadith WHERE number = ? AND LOWER(source) = LOWER(?)";
                String insertSql = "INSERT INTO hadith (book_id, number, text_ar, text_fr, text_en, source) VALUES (?,?,?,?,?,?)";

                try (Connection c = DatabaseManager.getConnection();
                     PreparedStatement checkStmt = c.prepareStatement(checkSql);
                     PreparedStatement insStmt = c.prepareStatement(insertSql)) {

                    int resolvedBookId = resolveBookId(c, bookId);

                    for (ReligiousContentApiService.HadithItem item : fetched) {
                        checkStmt.setInt(1, item.number);
                        checkStmt.setString(2, item.source);
                        try (ResultSet rs = checkStmt.executeQuery()) {
                            if (rs.next() && rs.getInt(1) > 0) {
                                skipped++;
                                continue;
                            }
                        }

                        insStmt.setInt(1, resolvedBookId);
                        insStmt.setInt(2, item.number);
                        insStmt.setString(3, item.textAr);
                        insStmt.setString(4, item.textFr);
                        insStmt.setString(5, item.textEn);
                        insStmt.setString(6, item.source);
                        insStmt.executeUpdate();
                        inserted++;
                    }
                }
                return new int[]{fetched.size(), inserted, skipped};
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    int[] stats = get();
                    AdminAudit.log("SYNC_API", "HADITH",
                            "Import hadiths (" + collection + " #" + bookNumber + ") : +" + stats[1]);
                    loadHadiths();
                    SaUi.message(
                            ReligiousContentPanel.this,
                            "Import terminé",
                            "Hadiths traités : " + stats[0]
                                    + "\nNouveaux enregistrés : " + stats[1]
                                    + "\nDéjà présents : " + stats[2],
                            false
                    );
                } catch (Exception ex) {
                    error(ex.getCause() != null ? ex.getCause() : ex);
                }
            }
        }.execute();
    }

    private List<ReligiousContentApiService.HadithItem> defaultStarterHadiths(String collection, int bookNumber) {
        List<ReligiousContentApiService.HadithItem> list = new ArrayList<>();
        String src = "Sahih Al-Bukhari (Pack initial - " + collection + " #" + bookNumber + ")";

        ReligiousContentApiService.HadithItem h1 = new ReligiousContentApiService.HadithItem();
        h1.number = 1;
        h1.textAr = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى";
        h1.textFr = "Les actes ne valent que par les intentions, et chacun n'a que ce qu'il a eu l'intention de faire.";
        h1.textEn = "Actions are judged by intentions, and each person will have what they intended.";
        h1.source = src;
        list.add(h1);

        ReligiousContentApiService.HadithItem h2 = new ReligiousContentApiService.HadithItem();
        h2.number = 2;
        h2.textAr = "خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ";
        h2.textFr = "Le meilleur d'entre vous est celui qui apprend le Coran et l'enseigne.";
        h2.textEn = "The best of you are those who learn the Quran and teach it.";
        h2.source = src;
        list.add(h2);

        ReligiousContentApiService.HadithItem h3 = new ReligiousContentApiService.HadithItem();
        h3.number = 3;
        h3.textAr = "الْكَلِمَةُ الطَّيِّبَةُ صَدَقَةٌ";
        h3.textFr = "Une bonne parole est une aumône.";
        h3.textEn = "A good word is a charity.";
        h3.source = src;
        list.add(h3);

        return list;
    }

    private void addSurah() {
        SurahDao surahDao = new SurahDao();
        SaUi.Field number = new SaUi.Field("Numéro *", 10);
        SaUi.Field ar = new SaUi.Field("الاسم بالعربية *", 18);
        SaUi.Field fr = new SaUi.Field("Nom en français *", 18);
        SaUi.Field en = new SaUi.Field("Name in English", 18);
        JComboBox<String> typeBox = new JComboBox<>(new String[]{"MECCAN", "MÉDINÉ"});
        SaUi.styleCombo(typeBox);
        JTextArea arabic = verseArea();
        arabic.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        JTextArea french = verseArea();
        JTextArea english = verseArea();
        try {
            number.setText(String.valueOf(surahDao.nextFreeId()));
        } catch (SQLException e) {
            error(e);
            return;
        }

        JLabel errLabel = SaUi.errorLabel();
        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 6));
        grid.setOpaque(false);
        grid.add(SaUi.fieldBlock("Numéro *", number, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom arabe *", ar, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom français *", fr, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Nom anglais", en, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Révélation", typeBox, SaUi.errorLabel()));

        JPanel verses = new JPanel(new GridLayout(0, 1, 0, 4));
        verses.setOpaque(false);
        verses.add(SaUi.fieldBlock("Versets en arabe * (un verset par ligne)", new JScrollPane(arabic), SaUi.errorLabel()));
        verses.add(SaUi.fieldBlock("Traduction française (facultatif, une ligne par verset)", new JScrollPane(french), SaUi.errorLabel()));
        verses.add(SaUi.fieldBlock("Traduction anglaise (facultatif, une ligne par verset)", new JScrollPane(english), SaUi.errorLabel()));

        JPanel form = new JPanel(new BorderLayout(0, 6));
        form.setOpaque(false);
        form.add(grid, BorderLayout.NORTH);
        form.add(verses, BorderLayout.CENTER);

        boolean[] saved = {false};
        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn ok = new SaUi.Btn("Enregistrer", Skin.BLUE);
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(errLabel, BorderLayout.NORTH);
        south.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(form, BorderLayout.CENTER);
        body.add(south, BorderLayout.SOUTH);

        // Créée une fois le contenu complet : la hauteur tient compte des boutons
        JDialog dialog = SaUi.dialog(this, "Nouvelle sourate", "Ajouter une sourate et ses versets", body, 620);

        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            try {
                if (ar.getText().trim().isEmpty() || fr.getText().trim().isEmpty()) {
                    SaUi.showError(errLabel, "Les noms arabe et français sont obligatoires.");
                    return;
                }
                int id = Integer.parseInt(number.getText().trim());
                List<String> arLines = lines(arabic.getText());
                List<String> frLines = lines(french.getText());
                List<String> enLines = lines(english.getText());
                if (id <= 0 || arLines.isEmpty()) {
                    SaUi.showError(errLabel, "Il faut un numéro positif et au moins un verset en arabe.");
                    return;
                }
                if ((!frLines.isEmpty() && frLines.size() != arLines.size())
                        || (!enLines.isEmpty() && enLines.size() != arLines.size())) {
                    SaUi.showError(errLabel, "Chaque traduction doit avoir " + arLines.size() + " ligne(s), ou rester vide.");
                    return;
                }
                if (surahDao.findById(id) != null) {
                    SaUi.showError(errLabel, "Le numéro " + id + " est déjà utilisé.");
                    return;
                }

                Surah surah = new Surah();
                surah.setId(id);
                surah.setNameAr(ar.getText().trim());
                surah.setNameFr(fr.getText().trim());
                surah.setNameEn(en.getText().trim().isEmpty() ? fr.getText().trim() : en.getText().trim());
                surah.setRevelationType(String.valueOf(typeBox.getSelectedItem()));
                surahDao.insertWithAyahs(surah, arLines, frLines, enLines);

                AdminAudit.log("CREATE", "SURAH", "Ajout de la sourate : " + fr.getText().trim());
                saved[0] = true;
                dialog.dispose();
            } catch (NumberFormatException ex) {
                SaUi.showError(errLabel, "Le numéro doit être un nombre valide.");
            } catch (SQLException ex) {
                SaUi.showError(errLabel, ex.getMessage());
            }
        });

        dialog.getRootPane().setDefaultButton(ok);
        dialog.setVisible(true);

        if (saved[0]) loadSurahs();
    }

    private static JTextArea verseArea() {
        JTextArea area = new JTextArea(3, 40);
        area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        area.setBackground(new Color(11, 18, 32));
        area.setForeground(Skin.TEXT);
        area.setCaretColor(Skin.TEXT);
        area.setBorder(new EmptyBorder(6, 8, 6, 8));
        return area;
    }

    private static List<String> lines(String text) {
        return text.lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
    }

    private void deleteSurah() {
        int r = surahTable.getSelectedRow();
        if (r < 0) {
            SaUi.message(this, "Attention", "Sélectionnez une sourate.", false);
            return;
        }

        int id = (int) surahModel.getValueAt(r, 0);
        String name = String.valueOf(surahModel.getValueAt(r, 2));

        if (!SaUi.confirm(this, "Confirmation", "Supprimer la sourate « " + name + " » et ses versets ?",
                "Supprimer", Skin.DANGER)) {
            return;
        }

        try {
            if (new SurahDao().deleteWithAyahs(id)) {
                AdminAudit.log("DELETE", "SURAH", "Suppression de la sourate : " + name);
            }
            loadSurahs();
        } catch (SQLException e) {
            error(e);
        }
    }

    private void addHadith() {
        SaUi.Field book = new SaUi.Field("ID livre (optionnel)", 10);
        SaUi.Field number = new SaUi.Field("Numéro *", 10);
        SaUi.Field ar = new SaUi.Field("النص العربي", 20);
        SaUi.Field fr = new SaUi.Field("Texte français", 20);
        SaUi.Field en = new SaUi.Field("English text", 20);
        SaUi.Field source = new SaUi.Field("Source (ex. Sahih Al-Bukhari)", 20);

        JLabel errLabel = SaUi.errorLabel();
        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 6));
        grid.setOpaque(false);
        grid.add(SaUi.fieldBlock("ID livre (hadith_book)", book, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Numéro *", number, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Texte arabe", ar, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Texte français", fr, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Texte anglais", en, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Source", source, SaUi.errorLabel()));

        boolean[] saved = {false};
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(grid, BorderLayout.CENTER);
        body.add(errLabel, BorderLayout.SOUTH);

        JDialog dialog = SaUi.dialog(this, "Nouveau hadith", "Ajouter un hadith manuellement", body, 540);
        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn ok = new SaUi.Btn("Enregistrer", Skin.BLUE);

        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            try {
                int num = Integer.parseInt(number.getText().trim());
                if (ar.getText().trim().isEmpty()) {
                    SaUi.showError(errLabel, "Le texte arabe est obligatoire.");
                    return;
                }
                Integer requestedBookId = integerOrNull(book.getText());

                String q = "INSERT INTO hadith (book_id, number, text_ar, text_fr, text_en, source) VALUES (?,?,?,?,?,?)";
                try (Connection c = DatabaseManager.getConnection()) {
                    int resolvedBookId = resolveBookId(c, requestedBookId);
                    try (PreparedStatement s = c.prepareStatement(q)) {
                        s.setInt(1, resolvedBookId);
                        s.setInt(2, num);
                        s.setString(3, ar.getText().trim());
                        s.setString(4, fr.getText().trim());
                        s.setString(5, en.getText().trim());
                        s.setString(6, source.getText().trim());
                        s.executeUpdate();
                    }
                }

                AdminAudit.log("CREATE", "HADITH", "Ajout du hadith numéro : " + num);
                saved[0] = true;
                dialog.dispose();
            } catch (NumberFormatException ex) {
                SaUi.showError(errLabel, "Le numéro et l'ID du livre doivent être des nombres valides.");
            } catch (SQLException ex) {
                SaUi.showError(errLabel, ex.getMessage());
            }
        });

        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.setVisible(true);

        if (saved[0]) loadHadiths();
    }

    private void deleteHadith() {
        int r = hadithTable.getSelectedRow();
        if (r < 0) {
            SaUi.message(this, "Attention", "Sélectionnez un hadith.", false);
            return;
        }

        int id = (int) hadithModel.getValueAt(r, 0);
        int number = (int) hadithModel.getValueAt(r, 2);

        if (!SaUi.confirm(this, "Confirmation", "Supprimer le hadith n° " + number + " ?", "Supprimer", Skin.DANGER)) {
            return;
        }

        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement s = c.prepareStatement("DELETE FROM hadith WHERE id=?")) {
            s.setInt(1, id);
            if (s.executeUpdate() > 0) {
                AdminAudit.log("DELETE", "HADITH", "Suppression du hadith numéro : " + number);
            }
            loadHadiths();
        } catch (SQLException e) {
            error(e);
        }
    }

    private Integer integerOrNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : Integer.valueOf(s.trim());
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private void error(Throwable e) {
        SaUi.message(this, "Erreur - contenu religieux", e.getMessage(), true);
    }
}
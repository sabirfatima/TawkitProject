package ma.tawkit.ui.superadmin;

import ma.tawkit.api.HespressScraper;
import ma.tawkit.api.HespressScraper.ScrapedArticle;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.dao.AnnouncementDao;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.ui.admin.AdminAudit;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NationalAnnouncementPanel extends JPanel {

    private final AnnouncementDao dao = new AnnouncementDao();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{
                    "ID", "Titre", "Date début", "Date fin",
                    "Media", "Source", "Statut", "Créé par"
            }, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    private final SaUi.StatCard totalCard = new SaUi.StatCard(
            "TOTAL", "Annonces nationales", Skin.BLUE);
    private final SaUi.StatCard pendingCard = new SaUi.StatCard(
            "EN ATTENTE", "Statut PENDING", Skin.AMBER);
    private final SaUi.StatCard approvedCard = new SaUi.StatCard(
            "APPROUVÉES", "Statut APPROVED / ACTIVE", Skin.GREEN);
    private final SaUi.StatCard rejectedCard = new SaUi.StatCard(
            "REFUSÉES", "Statut REJECTED", Skin.DANGER);

    private final SaUi.Field searchField =
            new SaUi.Field("Rechercher une annonce (titre, source, statut)...", 26);
    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{"TOUS", "PENDING", "APPROVED", "ACTIVE", "REJECTED"});

    private final List<Object[]> allRows = new ArrayList<>();

    public NationalAnnouncementPanel() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 20, 16, 20));

        add(buildTopSection(), BorderLayout.NORTH);
        add(buildTableCard(), BorderLayout.CENTER);
        add(buildActionsBar(), BorderLayout.SOUTH);

        styleTable();
        wireEvents();
        loadData();
    }

    private JPanel buildTopSection() {
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel title = SaUi.label("Gestion des annonces nationales", Font.BOLD, 22, Skin.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = SaUi.label(
                "Création manuelle, import Hespress et modération des annonces nationales Tawkit",
                Font.PLAIN, 12, Skin.MUTED);
        subtitle.setBorder(new EmptyBorder(3, 0, 0, 0));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        header.add(title);
        header.add(subtitle);

        JPanel stats = new JPanel(new GridLayout(1, 4, 12, 0));
        stats.setOpaque(false);
        stats.add(totalCard);
        stats.add(pendingCard);
        stats.add(approvedCard);
        stats.add(rejectedCard);

        top.add(header, BorderLayout.NORTH);
        top.add(stats, BorderLayout.CENTER);
        return top;
    }

    private Skin.Card buildTableCard() {
        Skin.Card card = new Skin.Card(new BorderLayout(0, 10), new Color(19, 29, 50, 235), Skin.BORDER, 18);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);

        SaUi.styleCombo(statusFilter);
        statusFilter.setPreferredSize(new Dimension(160, 36));
        searchField.setPreferredSize(new Dimension(260, 36));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(SaUi.label("Statut :", Font.BOLD, 12, Skin.MUTED));
        right.add(statusFilter);

        filterBar.add(searchField, BorderLayout.CENTER);
        filterBar.add(right, BorderLayout.EAST);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        Skin.thinScrollBars(scroll);

        card.add(filterBar, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionsBar() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttons.setOpaque(false);

        SaUi.Btn addButton = new SaUi.Btn("+ Ajouter manuellement", Skin.BLUE);
        SaUi.Btn importButton = new SaUi.Btn("Importer depuis Hespress", Skin.GREEN);
        SaUi.Btn approveButton = new SaUi.Btn("Approuver", Skin.GREEN);
        SaUi.Btn rejectButton = new SaUi.Btn("Refuser", Skin.AMBER);
        SaUi.Btn deleteButton = new SaUi.Btn("Supprimer", Skin.DANGER);
        SaUi.Btn refreshButton = new SaUi.Btn("Actualiser", new Color(55, 68, 96));

        buttons.add(addButton);
        buttons.add(importButton);
        buttons.add(approveButton);
        buttons.add(rejectButton);
        buttons.add(deleteButton);
        buttons.add(refreshButton);

        addButton.addActionListener(e -> addAnnouncement());
        importButton.addActionListener(e -> importFromHespress());
        approveButton.addActionListener(e -> approveAnnouncement());
        rejectButton.addActionListener(e -> rejectAnnouncement());
        deleteButton.addActionListener(e -> deleteAnnouncement());
        refreshButton.addActionListener(e -> loadData());

        return buttons;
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

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);
        for (int col : new int[]{0, 2, 3, 4, 6, 7}) {
            if (col < table.getColumnCount()) {
                table.getColumnModel().getColumn(col).setCellRenderer(center);
            }
        }
    }

    private void wireEvents() {
        searchField.getDocument().addDocumentListener(new SaUi.SimpleDocListener(this::applyFilter));
        statusFilter.addActionListener(e -> applyFilter());
    }

    // CHARGER LES ANNONCES NATIONALES
    private void loadData() {
        allRows.clear();

        String sql = """
                SELECT id, title_fr, start_date, end_date,
                       media_type, source_type, status, created_by
                FROM announcement
                WHERE city_id IS NULL
                ORDER BY id DESC
                """;

        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                allRows.add(new Object[]{
                        result.getInt("id"),
                        safe(result.getString("title_fr")),
                        result.getDate("start_date"),
                        result.getDate("end_date"),
                        safe(result.getString("media_type")),
                        safe(result.getString("source_type")),
                        safe(result.getString("status")),
                        result.getObject("created_by")
                });
            }

            updateStats();
            applyFilter();

        } catch (SQLException e) {
            updateStats();
            applyFilter();
            showError(e);
        }
    }

    private void updateStats() {
        int total = allRows.size();
        int pending = 0;
        int approved = 0;
        int rejected = 0;

        for (Object[] row : allRows) {
            String st = String.valueOf(row[6]).toUpperCase(Locale.ROOT);
            if ("PENDING".equals(st)) {
                pending++;
            } else if ("APPROVED".equals(st) || "ACTIVE".equals(st)) {
                approved++;
            } else if ("REJECTED".equals(st)) {
                rejected++;
            }
        }

        totalCard.setValue(total);
        pendingCard.setValue(pending);
        approvedCard.setValue(approved);
        rejectedCard.setValue(rejected);
    }

    private void applyFilter() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        String selectedStatus = String.valueOf(statusFilter.getSelectedItem());
        model.setRowCount(0);

        for (Object[] row : allRows) {
            String st = String.valueOf(row[6]).toUpperCase(Locale.ROOT);
            if (!"TOUS".equals(selectedStatus) && !selectedStatus.equalsIgnoreCase(st)) {
                continue;
            }
            if (!query.isEmpty()) {
                String haystack = (row[0] + " " + row[1] + " " + row[4] + " " + row[5] + " " + row[6] + " " + row[7])
                        .toLowerCase(Locale.ROOT);
                if (!haystack.contains(query)) {
                    continue;
                }
            }
            model.addRow(row);
        }
    }

    // AJOUT MANUEL
    private void addAnnouncement() {
        SaUi.Field titleFr = new SaUi.Field("Titre français *", 22);
        SaUi.Field titleAr = new SaUi.Field("العنوان بالعربية", 22);
        SaUi.Field titleEn = new SaUi.Field("English title", 22);

        JTextArea bodyFr = new JTextArea(3, 24);
        JTextArea bodyAr = new JTextArea(3, 24);
        JTextArea bodyEn = new JTextArea(3, 24);
        styleTextArea(bodyFr);
        styleTextArea(bodyAr);
        styleTextArea(bodyEn);

        SaUi.Field startDate = new SaUi.Field("AAAA-MM-JJ", 14);
        startDate.setText(LocalDate.now().toString());

        SaUi.Field endDate = new SaUi.Field("AAAA-MM-JJ", 14);
        endDate.setText(LocalDate.now().plusDays(30).toString());

        SaUi.Field mediaUrl = new SaUi.Field("https://... (optionnel)", 22);
        SaUi.Field targetUrl = new SaUi.Field("https://... (optionnel)", 22);

        JLabel errLabel = SaUi.errorLabel();

        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 8));
        grid.setOpaque(false);
        grid.add(SaUi.fieldBlock("Titre français *", titleFr, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Titre arabe", titleAr, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Titre anglais", titleEn, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Date début (AAAA-MM-JJ)", startDate, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("Date fin (AAAA-MM-JJ)", endDate, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("URL image (optionnel)", mediaUrl, SaUi.errorLabel()));
        grid.add(SaUi.fieldBlock("URL source (optionnel)", targetUrl, SaUi.errorLabel()));
        grid.add(new JPanel() {{ setOpaque(false); }});

        JPanel areas = new JPanel(new GridLayout(0, 1, 0, 8));
        areas.setOpaque(false);
        areas.add(SaUi.fieldBlock("Contenu français *", wrapArea(bodyFr), SaUi.errorLabel()));
        areas.add(SaUi.fieldBlock("Contenu arabe", wrapArea(bodyAr), SaUi.errorLabel()));
        areas.add(SaUi.fieldBlock("Contenu anglais", wrapArea(bodyEn), SaUi.errorLabel()));

        JPanel form = new JPanel(new BorderLayout(0, 10));
        form.setOpaque(false);
        form.add(grid, BorderLayout.NORTH);
        form.add(areas, BorderLayout.CENTER);

        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.setBorder(null);
        formScroll.setPreferredSize(new Dimension(620, 440));
        Skin.thinScrollBars(formScroll);

        boolean[] saved = {false};

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(formScroll, BorderLayout.CENTER);
        body.add(errLabel, BorderLayout.SOUTH);

        JDialog dialog = SaUi.dialog(
                this,
                "Nouvelle annonce nationale",
                "Créer une annonce nationale manuellement",
                body,
                660
        );

        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn saveBtn = new SaUi.Btn("Enregistrer", Skin.BLUE);

        cancel.addActionListener(e -> dialog.dispose());
        saveBtn.addActionListener(e -> {
            if (titleFr.getText().trim().isEmpty() || bodyFr.getText().trim().isEmpty()) {
                SaUi.showError(errLabel, "Le titre et le contenu français sont obligatoires.");
                return;
            }

            try {
                LocalDate start = LocalDate.parse(startDate.getText().trim());
                LocalDate end = LocalDate.parse(endDate.getText().trim());

                if (end.isBefore(start)) {
                    SaUi.showError(errLabel, "La date de fin doit être après la date de début.");
                    return;
                }

                var user = SessionManager.getCurrentUser();
                Integer userId = user == null ? null : user.id();

                dao.insertManual(
                        titleFr.getText().trim(),
                        titleAr.getText().trim(),
                        titleEn.getText().trim(),
                        bodyFr.getText().trim(),
                        bodyAr.getText().trim(),
                        bodyEn.getText().trim(),
                        start,
                        end,
                        userId,
                        emptyToNull(mediaUrl.getText()),
                        emptyToNull(targetUrl.getText())
                );

                AdminAudit.log(
                        "CREATE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Création de l'annonce nationale : " + titleFr.getText().trim()
                );

                saved[0] = true;
                dialog.dispose();

            } catch (Exception ex) {
                SaUi.showError(errLabel, ex.getMessage());
            }
        });

        body.add(SaUi.buttonRow(cancel, saveBtn), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(saveBtn);
        dialog.setVisible(true);

        if (saved[0]) {
            loadData();
            SaUi.message(this, "Succès", "Annonce ajoutée avec succès !", false);
        }
    }

    // IMPORTER LES ARTICLES DE HESPRESS
    private void importFromHespress() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<List<ScrapedArticle>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<ScrapedArticle> doInBackground() throws Exception {
                HespressScraper scraper = new HespressScraper();
                return scraper.scrapeLatest(20);
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    List<ScrapedArticle> articles = get();

                    if (articles == null || articles.isEmpty()) {
                        SaUi.message(
                                NationalAnnouncementPanel.this,
                                "Import Hespress",
                                "Aucun article trouvé sur Hespress.",
                                false
                        );
                        return;
                    }

                    showImportPreview(articles);

                } catch (Exception e) {
                    showError(e.getCause() != null ? e.getCause() : e);
                }
            }
        };

        worker.execute();
    }

    // PREVIEW AVANT IMPORTATION
    private void showImportPreview(List<ScrapedArticle> articles) {
        String[] columns = {
                "Importer", "Titre", "Date", "Image URL", "Article URL"
        };

        DefaultTableModel previewModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 0;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return column == 0 ? Boolean.class : String.class;
            }
        };

        for (ScrapedArticle article : articles) {
            previewModel.addRow(new Object[]{
                    true,
                    article.title(),
                    article.publishedDate(),
                    article.imageUrl(),
                    article.articleUrl()
            });
        }

        JTable previewTable = new JTable(previewModel);
        previewTable.setRowHeight(30);
        previewTable.setFont(Skin.font(Font.PLAIN, 12));
        previewTable.setForeground(Skin.TEXT);
        previewTable.setBackground(new Color(15, 23, 42));
        previewTable.setSelectionBackground(Skin.BLUE);
        previewTable.setSelectionForeground(Color.WHITE);
        previewTable.setGridColor(Skin.BORDER);
        previewTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        previewTable.getTableHeader().setReorderingAllowed(false);
        previewTable.getTableHeader().setFont(Skin.font(Font.BOLD, 12));
        previewTable.getTableHeader().setBackground(new Color(22, 34, 58));
        previewTable.getTableHeader().setForeground(Skin.GOLD);

        previewTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        previewTable.getColumnModel().getColumn(1).setPreferredWidth(260);
        previewTable.getColumnModel().getColumn(2).setPreferredWidth(110);
        previewTable.getColumnModel().getColumn(3).setPreferredWidth(240);
        previewTable.getColumnModel().getColumn(4).setPreferredWidth(300);

        JScrollPane scrollPane = new JScrollPane(previewTable);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        scrollPane.setPreferredSize(new Dimension(860, 340));
        Skin.thinScrollBars(scrollPane);

        boolean[] confirmed = {false};

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);
        body.add(scrollPane, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(
                this,
                "Prévisualisation Hespress",
                "Sélectionnez les articles à importer comme annonces nationales",
                body,
                900
        );

        SaUi.Btn cancel = new SaUi.Btn("Annuler", new Color(70, 84, 112));
        SaUi.Btn ok = new SaUi.Btn("Importer la sélection", Skin.GREEN);

        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            confirmed[0] = true;
            dialog.dispose();
        });

        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.setVisible(true);

        if (!confirmed[0]) return;

        int imported = 0;
        int duplicates = 0;
        int errors = 0;

        var user = SessionManager.getCurrentUser();
        Integer userId = user == null ? null : user.id();

        for (int i = 0; i < previewModel.getRowCount(); i++) {
            boolean selected = Boolean.TRUE.equals(previewModel.getValueAt(i, 0));
            if (!selected) continue;

            try {
                if (dao.insertScraped(articles.get(i), userId)) {
                    imported++;
                } else {
                    duplicates++;
                }
            } catch (SQLException e) {
                errors++;
                e.printStackTrace();
            }
        }

        if (imported > 0) {
            AdminAudit.log(
                    "CREATE",
                    "NATIONAL_ANNOUNCEMENT",
                    "Import Hespress : " + imported + " article(s)"
            );
        }

        loadData();

        SaUi.message(
                this,
                "Résultat de l'importation",
                "Articles importés : " + imported
                        + "\nDoublons ignorés : " + duplicates
                        + "\nErreurs : " + errors,
                errors > 0
        );
    }

    // APPROUVER UNE ANNONCE
    private void approveAnnouncement() {
        int row = table.getSelectedRow();
        if (row < 0) {
            SaUi.message(this, "Attention", "Sélectionnez une annonce.", false);
            return;
        }

        row = table.convertRowIndexToModel(row);
        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));
        String status = String.valueOf(model.getValueAt(row, 6));

        if (!"PENDING".equalsIgnoreCase(status)) {
            SaUi.message(
                    this,
                    "Action impossible",
                    "Seules les annonces en attente (PENDING) peuvent être approuvées.",
                    false
            );
            return;
        }

        var user = SessionManager.getCurrentUser();
        if (user == null) {
            SaUi.message(this, "Session", "Utilisateur non connecté.", true);
            return;
        }

        if (!SaUi.confirm(
                this,
                "Confirmation d'approbation",
                "Voulez-vous approuver cette annonce ?\n" + title,
                "Approuver",
                Skin.GREEN
        )) {
            return;
        }

        try {
            boolean approved = dao.approveNational(id, user.id());
            if (approved) {
                AdminAudit.log(
                        "UPDATE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Approbation de l'annonce nationale : " + title
                );
                loadData();
                SaUi.message(this, "Succès", "Annonce approuvée avec succès !", false);
            } else {
                loadData();
                SaUi.message(
                        this,
                        "Information",
                        "Cette annonce a déjà été traitée ou n'est plus en attente.",
                        false
                );
            }
        } catch (SQLException e) {
            showError(e);
        }
    }

    // REFUSER UNE ANNONCE
    private void rejectAnnouncement() {
        int row = table.getSelectedRow();
        if (row < 0) {
            SaUi.message(this, "Attention", "Sélectionnez une annonce.", false);
            return;
        }

        row = table.convertRowIndexToModel(row);
        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));
        String status = String.valueOf(model.getValueAt(row, 6));

        if (!"PENDING".equalsIgnoreCase(status)) {
            SaUi.message(
                    this,
                    "Action impossible",
                    "Seules les annonces en attente (PENDING) peuvent être refusées.",
                    false
            );
            return;
        }

        if (!SaUi.confirm(
                this,
                "Confirmation de refus",
                "Voulez-vous vraiment refuser cette annonce ?\n" + title,
                "Refuser",
                Skin.AMBER
        )) {
            return;
        }

        try {
            boolean rejected = dao.rejectNational(id);
            if (rejected) {
                AdminAudit.log(
                        "UPDATE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Refus de l'annonce nationale : " + title
                );
                loadData();
                SaUi.message(this, "Succès", "Annonce refusée.", false);
            } else {
                loadData();
                SaUi.message(
                        this,
                        "Information",
                        "Cette annonce a déjà été traitée ou n'est plus en attente.",
                        false
                );
            }
        } catch (SQLException e) {
            showError(e);
        }
    }

    // SUPPRIMER UNE ANNONCE NATIONALE
    private void deleteAnnouncement() {
        int row = table.getSelectedRow();
        if (row < 0) {
            SaUi.message(this, "Attention", "Sélectionnez une annonce.", false);
            return;
        }

        row = table.convertRowIndexToModel(row);
        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));

        if (!SaUi.confirm(
                this,
                "Confirmation",
                "Supprimer l'annonce nationale « " + title + " » ?",
                "Supprimer",
                Skin.DANGER
        )) {
            return;
        }

        try {
            dao.deleteNational(id);
            AdminAudit.log(
                    "DELETE",
                    "NATIONAL_ANNOUNCEMENT",
                    "Suppression de l'annonce nationale : " + title
            );
            loadData();
            SaUi.message(this, "Succès", "Annonce supprimée avec succès !", false);
        } catch (SQLException e) {
            showError(e);
        }
    }

    private void styleTextArea(JTextArea area) {
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Skin.font(Font.PLAIN, 13));
        area.setForeground(Skin.TEXT);
        area.setBackground(new Color(15, 23, 42));
        area.setCaretColor(Skin.GOLD);
    }

    private JScrollPane wrapArea(JTextArea area) {
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        sp.setPreferredSize(new Dimension(240, 68));
        Skin.thinScrollBars(sp);
        return sp;
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty()
                ? null : value.trim();
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private void showError(Throwable e) {
        SaUi.message(
                this,
                "Erreur - annonces nationales",
                e.getMessage(),
                true
        );
    }
}
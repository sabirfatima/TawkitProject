
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.dao.AnnouncementDao;
import ma.tawkit.api.HespressScraper;
import ma.tawkit.api.HespressScraper.ScrapedArticle;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.ui.admin.AdminAudit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.List;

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

    public NationalAnnouncementPanel() {

        setLayout(new BorderLayout(12, 12));
        setBorder(new EmptyBorder(15, 15, 15, 15));

        JLabel title = new JLabel("Gestion des annonces nationales");
        title.setFont(new Font("Arial", Font.BOLD, 22));

        add(title, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton addButton = new JButton("Ajouter manuellement");
        JButton importButton = new JButton("Importer depuis Hespress");
        JButton approveButton = new JButton("Approuver");
        JButton rejectButton = new JButton("Refuser");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        buttons.add(addButton);
        buttons.add(importButton);
        buttons.add(approveButton);
        buttons.add(rejectButton);
        buttons.add(deleteButton);
        buttons.add(refreshButton);

        add(buttons, BorderLayout.SOUTH);

        addButton.addActionListener(e -> addAnnouncement());
        importButton.addActionListener(e -> importFromHespress());
        approveButton.addActionListener(e -> approveAnnouncement());
        rejectButton.addActionListener(e -> rejectAnnouncement());
        deleteButton.addActionListener(e -> deleteAnnouncement());
        refreshButton.addActionListener(e -> loadData());

        loadData();
    }

    // CHARGER LES ANNONCES NATIONALES
    private void loadData() {

        model.setRowCount(0);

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
                model.addRow(new Object[]{
                        result.getInt("id"),
                        result.getString("title_fr"),
                        result.getDate("start_date"),
                        result.getDate("end_date"),
                        result.getString("media_type"),
                        result.getString("source_type"),
                        result.getString("status"),
                        result.getObject("created_by")
                });
            }

        } catch (SQLException e) {
            showError(e);
        }
    }

    // AJOUT MANUEL
    private void addAnnouncement() {

        JTextField titleFr = new JTextField();
        JTextField titleAr = new JTextField();
        JTextField titleEn = new JTextField();

        JTextArea bodyFr = new JTextArea(3, 25);
        JTextArea bodyAr = new JTextArea(3, 25);
        JTextArea bodyEn = new JTextArea(3, 25);

        JTextField startDate = new JTextField(
                java.time.LocalDate.now().toString());
        JTextField endDate = new JTextField(
                java.time.LocalDate.now().plusDays(30).toString());

        JTextField mediaUrl = new JTextField();
        JTextField targetUrl = new JTextField();

        Object[] fields = {
                "Titre français :", titleFr,
                "Titre arabe :", titleAr,
                "Titre anglais :", titleEn,
                "Contenu français :", new JScrollPane(bodyFr),
                "Contenu arabe :", new JScrollPane(bodyAr),
                "Contenu anglais :", new JScrollPane(bodyEn),
                "Date début (AAAA-MM-JJ) :", startDate,
                "Date fin (AAAA-MM-JJ) :", endDate,
                "URL image (optionnel) :", mediaUrl,
                "URL source (optionnel) :", targetUrl
        };

        int choice = JOptionPane.showConfirmDialog(
                this, fields,
                "Nouvelle annonce nationale",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (choice != JOptionPane.OK_OPTION) return;

        if (titleFr.getText().trim().isEmpty()
                || bodyFr.getText().trim().isEmpty()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Le titre et le contenu français sont obligatoires."
            );
            return;
        }

        try {
            java.time.LocalDate start =
                    java.time.LocalDate.parse(startDate.getText().trim());

            java.time.LocalDate end =
                    java.time.LocalDate.parse(endDate.getText().trim());

            if (end.isBefore(start)) {
                JOptionPane.showMessageDialog(
                        this,
                        "La date de fin doit être après la date de début."
                );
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
                    "Création de l'annonce nationale : "
                            + titleFr.getText().trim()
            );

            JOptionPane.showMessageDialog(
                    this, "Annonce ajoutée avec succès !");

            loadData();

        } catch (Exception e) {
            showError(e);
        }
    }

    // IMPORTER LES ARTICLES DE HESPRESS
    private void importFromHespress() {

        SwingWorker<List<ScrapedArticle>, Void> worker =
                new SwingWorker<>() {

            @Override
            protected List<ScrapedArticle> doInBackground()
                    throws Exception {

                HespressScraper scraper = new HespressScraper();
                return scraper.scrapeLatest(20);
            }

            @Override
            protected void done() {

                try {
                    List<ScrapedArticle> articles = get();

                    if (articles == null || articles.isEmpty()) {
                        JOptionPane.showMessageDialog(
                                NationalAnnouncementPanel.this,
                                "Aucun article trouvé sur Hespress."
                        );
                        return;
                    }

                    showImportPreview(articles);

                } catch (Exception e) {
                    showError(e);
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

        DefaultTableModel previewModel =
                new DefaultTableModel(columns, 0) {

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
        previewTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        previewTable.getColumnModel().getColumn(0).setPreferredWidth(65);
        previewTable.getColumnModel().getColumn(1).setPreferredWidth(240);
        previewTable.getColumnModel().getColumn(2).setPreferredWidth(100);
        previewTable.getColumnModel().getColumn(3).setPreferredWidth(250);
        previewTable.getColumnModel().getColumn(4).setPreferredWidth(300);

        JScrollPane scrollPane = new JScrollPane(previewTable);
        scrollPane.setPreferredSize(new Dimension(850, 350));

        int choice = JOptionPane.showConfirmDialog(
                this,
                scrollPane,
                "Prévisualisation des articles Hespress",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (choice != JOptionPane.OK_OPTION) return;

        int imported = 0;
        int duplicates = 0;
        int errors = 0;

        var user = SessionManager.getCurrentUser();
        Integer userId = user == null ? null : user.id();

        for (int i = 0; i < previewModel.getRowCount(); i++) {

            boolean selected = Boolean.TRUE.equals(
                    previewModel.getValueAt(i, 0));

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

        JOptionPane.showMessageDialog(
                this,
                "Résultat de l'importation :\n"
                        + "Articles importés : " + imported + "\n"
                        + "Doublons ignorés : " + duplicates + "\n"
                        + "Erreurs : " + errors
        );
    }

    // APPROUVER UNE ANNONCE
    private void approveAnnouncement() {

        int row = table.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(
                    this, "Sélectionnez une annonce.");
            return;
        }

        row = table.convertRowIndexToModel(row);

        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));
        String status = String.valueOf(model.getValueAt(row, 6));

        if (!"PENDING".equalsIgnoreCase(status)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Seules les annonces en attente (PENDING) peuvent être approuvées."
            );
            return;
        }

        var user = SessionManager.getCurrentUser();

        if (user == null) {
            JOptionPane.showMessageDialog(
                    this, "Utilisateur non connecté.");
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous approuver cette annonce ?\n" + title,
                "Confirmation d'approbation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) return;

        try {
            boolean approved = dao.approveNational(id, user.id());

            if (approved) {
                AdminAudit.log(
                        "UPDATE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Approbation de l'annonce nationale : " + title
                );

                JOptionPane.showMessageDialog(
                        this, "Annonce approuvée avec succès !");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Cette annonce a déjà été traitée ou n'est plus en attente."
                );
            }

            loadData();

        } catch (SQLException e) {
            showError(e);
        }
    }

    // REFUSER UNE ANNONCE
    private void rejectAnnouncement() {

        int row = table.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(
                    this, "Sélectionnez une annonce.");
            return;
        }

        row = table.convertRowIndexToModel(row);

        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));
        String status = String.valueOf(model.getValueAt(row, 6));

        if (!"PENDING".equalsIgnoreCase(status)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Seules les annonces en attente (PENDING) peuvent être refusées."
            );
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment refuser cette annonce ?\n" + title,
                "Confirmation de refus",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) return;

        try {
            boolean rejected = dao.rejectNational(id);

            if (rejected) {
                AdminAudit.log(
                        "UPDATE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Refus de l'annonce nationale : " + title
                );

                JOptionPane.showMessageDialog(
                        this, "Annonce refusée.");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Cette annonce a déjà été traitée ou n'est plus en attente."
                );
            }

            loadData();

        } catch (SQLException e) {
            showError(e);
        }
    }

    // SUPPRIMER UNE ANNONCE NATIONALE
    private void deleteAnnouncement() {

        int row = table.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(
                    this, "Sélectionnez une annonce.");
            return;
        }

        row = table.convertRowIndexToModel(row);

        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Supprimer l'annonce nationale \"" + title + "\" ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) return;

        try {
            dao.deleteNational(id);

            AdminAudit.log(
                    "DELETE",
                    "NATIONAL_ANNOUNCEMENT",
                    "Suppression de l'annonce nationale : " + title
            );

            JOptionPane.showMessageDialog(
                    this, "Annonce supprimée avec succès !");

            loadData();

        } catch (SQLException e) {
            showError(e);
        }
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty()
                ? null : value.trim();
    }

    private void showError(Exception e) {
        JOptionPane.showMessageDialog(
                this,
                e.getMessage(),
                "Erreur - annonces nationales",
                JOptionPane.ERROR_MESSAGE
        );
    }
}

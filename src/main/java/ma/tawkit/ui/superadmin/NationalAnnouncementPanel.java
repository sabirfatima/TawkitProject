
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.ui.admin.AdminAudit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class NationalAnnouncementPanel extends JPanel {

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Titre", "Date début", "Date fin", "Créé par"}, 0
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

        JButton addButton = new JButton("Ajouter une annonce");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        buttons.add(addButton);
        buttons.add(deleteButton);
        buttons.add(refreshButton);

        add(buttons, BorderLayout.SOUTH);

        addButton.addActionListener(e -> addAnnouncement());
        deleteButton.addActionListener(e -> deleteAnnouncement());
        refreshButton.addActionListener(e -> loadData());

        loadData();
    }

    // Afficher uniquement les annonces nationales
    private void loadData() {
        model.setRowCount(0);

        String sql =
                "SELECT id, title_fr, start_date, end_date, created_by " +
                "FROM announcement " +
                "WHERE city_id IS NULL " +
                "ORDER BY id DESC";

        try (
                Connection connection = DatabaseManager.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet result = statement.executeQuery()
        ) {
            while (result.next()) {
                model.addRow(new Object[]{
                        result.getInt("id"),
                        result.getString("title_fr"),
                        result.getDate("start_date"),
                        result.getDate("end_date"),
                        result.getObject("created_by")
                });
            }

        } catch (SQLException e) {
            showError(e);
        }
    }

    // Ajouter une annonce nationale
    private void addAnnouncement() {

        JTextField titleFr = new JTextField();
        JTextField titleAr = new JTextField();
        JTextField titleEn = new JTextField();

        JTextArea bodyFr = new JTextArea(3, 20);
        JTextArea bodyAr = new JTextArea(3, 20);
        JTextArea bodyEn = new JTextArea(3, 20);

        JTextField startDate = new JTextField("2026-11-20");
        JTextField endDate = new JTextField("2026-11-30");

        Object[] fields = {
                "Titre français :", titleFr,
                "Titre arabe :", titleAr,
                "Titre anglais :", titleEn,
                "Contenu français :", new JScrollPane(bodyFr),
                "Contenu arabe :", new JScrollPane(bodyAr),
                "Contenu anglais :", new JScrollPane(bodyEn),
                "Date début (AAAA-MM-JJ) :", startDate,
                "Date fin (AAAA-MM-JJ) :", endDate
        };

        int choice = JOptionPane.showConfirmDialog(
                this,
                fields,
                "Nouvelle annonce nationale",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        if (titleFr.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le titre français est obligatoire.");
            return;
        }

        if (bodyFr.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le contenu français est obligatoire.");
            return;
        }

        try {
            Date start = Date.valueOf(startDate.getText().trim());
            Date end = Date.valueOf(endDate.getText().trim());

            if (end.before(start)) {
                JOptionPane.showMessageDialog(
                        this,
                        "La date de fin doit être après la date de début."
                );
                return;
            }

            String sql =
                    "INSERT INTO announcement " +
                    "(city_id, title_fr, title_ar, title_en, " +
                    "body_fr, body_ar, body_en, start_date, end_date, created_by) " +
                    "VALUES (NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (
                    Connection connection = DatabaseManager.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)
            ) {
                statement.setString(1, titleFr.getText().trim());
                statement.setString(2, titleAr.getText().trim());
                statement.setString(3, titleEn.getText().trim());
                statement.setString(4, bodyFr.getText().trim());
                statement.setString(5, bodyAr.getText().trim());
                statement.setString(6, bodyEn.getText().trim());
                statement.setDate(7, start);
                statement.setDate(8, end);

                var user = SessionManager.getCurrentUser();

                if (user == null) {
                    statement.setNull(9, Types.INTEGER);
                } else {
                    statement.setInt(9, user.id());
                }

                statement.executeUpdate();
            }

            AdminAudit.log(
                    "CREATE",
                    "NATIONAL_ANNOUNCEMENT",
                    "Création de l'annonce nationale : " + titleFr.getText().trim()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Annonce nationale ajoutée avec succès !"
            );

            loadData();

        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Format de date invalide. Utilisez AAAA-MM-JJ."
            );
        } catch (SQLException e) {
            showError(e);
        }
    }

    // Supprimer une annonce nationale
    private void deleteAnnouncement() {

        int row = table.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez une annonce.");
            return;
        }

        int id = (int) model.getValueAt(row, 0);
        String title = String.valueOf(model.getValueAt(row, 1));

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Supprimer l'annonce nationale \"" + title + "\" ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        String sql =
                "DELETE FROM announcement " +
                "WHERE id = ? AND city_id IS NULL";

        try (
                Connection connection = DatabaseManager.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setInt(1, id);

            int rows = statement.executeUpdate();

            if (rows > 0) {
                AdminAudit.log(
                        "DELETE",
                        "NATIONAL_ANNOUNCEMENT",
                        "Suppression de l'annonce nationale : " + title
                );

                JOptionPane.showMessageDialog(
                        this,
                        "Annonce supprimée avec succès !"
                );
            }

            loadData();

        } catch (SQLException e) {
            showError(e);
        }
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

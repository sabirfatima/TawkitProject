
package ma.tawkit.ui.admin;

import ma.tawkit.database.DatabaseManager;
import ma.tawkit.auth.SessionManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class AnnouncementManagementPanel extends JPanel {

    private final DefaultTableModel model = new DefaultTableModel(
        new Object[]{"ID", "Ville ID", "Titre", "Début", "Fin", "Créé par"}, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    public AnnouncementManagementPanel() {

        setLayout(new BorderLayout(8, 8));

        add(new JLabel("Gestion des annonces"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel p = new JPanel();

        JButton a = new JButton("Ajouter");
        JButton d = new JButton("Supprimer");
        JButton r = new JButton("Actualiser");

        p.add(a);
        p.add(d);
        p.add(r);

        add(p, BorderLayout.SOUTH);

        a.addActionListener(e -> addAnnouncement());
        d.addActionListener(e -> deleteAnnouncement());
        r.addActionListener(e -> loadData());

        loadData();
    }

    // Charger les annonces
    private void loadData() {

        model.setRowCount(0);

        String q = "SELECT id, city_id, title_fr, start_date, end_date, created_by "
                 + "FROM announcement ORDER BY id DESC";

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(q);
            ResultSet r = s.executeQuery()
        ) {

            while (r.next()) {
                model.addRow(new Object[]{
                    r.getInt(1),
                    r.getObject(2),
                    r.getString(3),
                    r.getDate(4),
                    r.getDate(5),
                    r.getObject(6)
                });
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Ajouter une annonce
    private void addAnnouncement() {

        JTextField city = new JTextField();
        JTextField title = new JTextField();
        JTextField titleAr = new JTextField();
        JTextField titleEn = new JTextField();
        JTextField body = new JTextField();
        JTextField start = new JTextField("2026-11-20");
        JTextField end = new JTextField("2026-11-30");

        Object[] f = {
            "ID ville (facultatif)", city,
            "Titre français", title,
            "Titre arabe", titleAr,
            "Titre anglais", titleEn,
            "Texte français", body,
            "Date début (AAAA-MM-JJ)", start,
            "Date fin (AAAA-MM-JJ)", end
        };

        if (JOptionPane.showConfirmDialog(
                this, f, "Nouvelle annonce",
                JOptionPane.OK_CANCEL_OPTION
            ) != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            String q = "INSERT INTO announcement"
                     + "(city_id, title_fr, title_ar, title_en, body_fr, "
                     + "start_date, end_date, created_by) "
                     + "VALUES(?,?,?,?,?,?,?,?)";

            try (
                Connection c = DatabaseManager.getConnection();
                PreparedStatement s = c.prepareStatement(q)
            ) {

                if (city.getText().trim().isEmpty()) {
                    s.setNull(1, Types.INTEGER);
                } else {
                    s.setInt(1, Integer.parseInt(city.getText().trim()));
                }

                s.setString(2, title.getText());
                s.setString(3, titleAr.getText());
                s.setString(4, titleEn.getText());
                s.setString(5, body.getText());

                s.setDate(6, Date.valueOf(start.getText().trim()));
                s.setDate(7, Date.valueOf(end.getText().trim()));

                var u = SessionManager.getCurrentUser();

                if (u == null) {
                    s.setNull(8, Types.INTEGER);
                } else {
                    s.setInt(8, u.id());
                }

                s.executeUpdate();
            }

            // Enregistrer l'action dans le journal d'audit
            AdminAudit.log(
                "CREATE",
                "ANNOUNCEMENT",
                "Ajout de l'annonce : " + title.getText()
            );

            JOptionPane.showMessageDialog(
                this, "Annonce ajoutée avec succès !"
            );

            loadData();

        } catch (Exception e) {
            error(e);
        }
    }

    // Supprimer une annonce
    private void deleteAnnouncement() {

        int r = table.getSelectedRow();

        if (r < 0) {
            JOptionPane.showMessageDialog(
                this, "Sélectionnez une annonce."
            );
            return;
        }

        int id = (int) model.getValueAt(r, 0);
        String title = String.valueOf(model.getValueAt(r, 2));

        if (JOptionPane.showConfirmDialog(
                this,
                "Supprimer cette annonce ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) {
            return;
        }

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(
                "DELETE FROM announcement WHERE id=?"
            )
        ) {

            s.setInt(1, id);

            int rows = s.executeUpdate();

            if (rows > 0) {

                // Enregistrer la suppression dans le journal d'audit
                AdminAudit.log(
                    "DELETE",
                    "ANNOUNCEMENT",
                    "Suppression de l'annonce : " + title
                );

                JOptionPane.showMessageDialog(
                    this, "Annonce supprimée avec succès !"
                );
            }

            loadData();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Afficher les erreurs
    private void error(Exception e) {

        JOptionPane.showMessageDialog(
            this,
            e.getMessage(),
            "Erreur - annonces",
            JOptionPane.ERROR_MESSAGE
        );
    }
}

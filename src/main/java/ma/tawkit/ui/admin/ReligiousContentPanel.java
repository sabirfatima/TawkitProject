
package ma.tawkit.ui.admin;

import ma.tawkit.database.DatabaseManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class ReligiousContentPanel extends JPanel {

    private final DefaultTableModel surahModel = new DefaultTableModel(
        new Object[]{"ID", "Nom arabe", "Nom français", "Nom anglais",
                     "Nombre de versets", "Révélation"}, 0
    ) {
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final DefaultTableModel hadithModel = new DefaultTableModel(
        new Object[]{"ID", "Livre", "Numéro", "Texte arabe",
                     "Texte français", "Texte anglais", "Source"}, 0
    ) {
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable surahTable = new JTable(surahModel);
    private final JTable hadithTable = new JTable(hadithModel);

    public ReligiousContentPanel() {

        setLayout(new BorderLayout(8, 8));
        add(new JLabel("Gestion du contenu religieux"), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();

        tabs.addTab("Sourates", buildSurahTab());
        tabs.addTab("Hadiths", buildHadithTab());

        add(tabs, BorderLayout.CENTER);

        loadSurahs();
        loadHadiths();
    }

    private JPanel buildSurahTab() {

        JPanel p = new JPanel(new BorderLayout());

        p.add(new JScrollPane(surahTable), BorderLayout.CENTER);

        JPanel b = new JPanel();

        JButton a = new JButton("Ajouter une sourate");
        JButton d = new JButton("Supprimer");

        b.add(a);
        b.add(d);

        p.add(b, BorderLayout.SOUTH);

        a.addActionListener(e -> addSurah());
        d.addActionListener(e -> deleteSurah());

        return p;
    }

    private JPanel buildHadithTab() {

        JPanel p = new JPanel(new BorderLayout());

        p.add(new JScrollPane(hadithTable), BorderLayout.CENTER);

        JPanel b = new JPanel();

        JButton a = new JButton("Ajouter un hadith");
        JButton d = new JButton("Supprimer");

        b.add(a);
        b.add(d);

        p.add(b, BorderLayout.SOUTH);

        a.addActionListener(e -> addHadith());
        d.addActionListener(e -> deleteHadith());

        return p;
    }

    // Charger les sourates
    private void loadSurahs() {

        surahModel.setRowCount(0);

        String q = "SELECT id, name_ar, name_fr, name_en, "
                 + "ayah_count, revelation_type FROM surah ORDER BY id";

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(q);
            ResultSet r = s.executeQuery()
        ) {

            while (r.next()) {
                surahModel.addRow(new Object[]{
                    r.getInt(1),
                    r.getString(2),
                    r.getString(3),
                    r.getString(4),
                    r.getInt(5),
                    r.getString(6)
                });
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Charger les hadiths
    private void loadHadiths() {

        hadithModel.setRowCount(0);

        String q = "SELECT h.id, b.name_fr, h.number, h.text_ar, "
                 + "h.text_fr, h.text_en, h.source "
                 + "FROM hadith h "
                 + "LEFT JOIN hadith_book b ON b.id = h.book_id "
                 + "ORDER BY h.id";

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(q);
            ResultSet r = s.executeQuery()
        ) {

            while (r.next()) {
                hadithModel.addRow(new Object[]{
                    r.getInt(1),
                    r.getString(2),
                    r.getInt(3),
                    r.getString(4),
                    r.getString(5),
                    r.getString(6),
                    r.getString(7)
                });
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Ajouter une sourate
    private void addSurah() {

        JTextField ar = new JTextField();
        JTextField fr = new JTextField();
        JTextField en = new JTextField();
        JTextField count = new JTextField();
        JTextField type = new JTextField("MECCAN");

        Object[] f = {
            "Nom arabe", ar,
            "Nom français", fr,
            "Nom anglais", en,
            "Nombre de versets", count,
            "Type de révélation", type
        };

        if (JOptionPane.showConfirmDialog(
                this, f, "Nouvelle sourate",
                JOptionPane.OK_CANCEL_OPTION
            ) != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            String q = "INSERT INTO surah"
                     + "(name_ar, name_fr, name_en, ayah_count, revelation_type) "
                     + "VALUES(?,?,?,?,?)";

            try (
                Connection c = DatabaseManager.getConnection();
                PreparedStatement s = c.prepareStatement(q)
            ) {

                s.setString(1, ar.getText());
                s.setString(2, fr.getText());
                s.setString(3, en.getText());
                s.setInt(4, Integer.parseInt(count.getText()));
                s.setString(5, type.getText());

                s.executeUpdate();
            }

            AdminAudit.log(
                "CREATE",
                "SURAH",
                "Ajout de la sourate : " + fr.getText()
            );

            loadSurahs();

        } catch (Exception e) {
            error(e);
        }
    }

    // Supprimer une sourate
    private void deleteSurah() {

        int r = surahTable.getSelectedRow();

        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez une sourate.");
            return;
        }

        int id = (int) surahModel.getValueAt(r, 0);
        String name = String.valueOf(surahModel.getValueAt(r, 2));

        if (JOptionPane.showConfirmDialog(
                this, "Supprimer cette sourate ?",
                "Confirmation", JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) {
            return;
        }

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(
                "DELETE FROM surah WHERE id=?"
            )
        ) {

            s.setInt(1, id);

            int rows = s.executeUpdate();

            if (rows > 0) {
                AdminAudit.log(
                    "DELETE",
                    "SURAH",
                    "Suppression de la sourate : " + name
                );
            }

            loadSurahs();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Ajouter un hadith
    private void addHadith() {

        JTextField book = new JTextField();
        JTextField number = new JTextField();
        JTextField ar = new JTextField();
        JTextField fr = new JTextField();
        JTextField en = new JTextField();
        JTextField source = new JTextField();

        Object[] f = {
            "ID du livre (hadith_book)", book,
            "Numéro", number,
            "Texte arabe", ar,
            "Texte français", fr,
            "Texte anglais", en,
            "Source", source
        };

        if (JOptionPane.showConfirmDialog(
                this, f, "Nouveau hadith",
                JOptionPane.OK_CANCEL_OPTION
            ) != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            String q = "INSERT INTO hadith"
                     + "(book_id, number, text_ar, text_fr, text_en, source) "
                     + "VALUES(?,?,?,?,?,?)";

            try (
                Connection c = DatabaseManager.getConnection();
                PreparedStatement s = c.prepareStatement(q)
            ) {

                s.setInt(1, Integer.parseInt(book.getText()));
                s.setInt(2, Integer.parseInt(number.getText()));
                s.setString(3, ar.getText());
                s.setString(4, fr.getText());
                s.setString(5, en.getText());
                s.setString(6, source.getText());

                s.executeUpdate();
            }

            AdminAudit.log(
                "CREATE",
                "HADITH",
                "Ajout du hadith numéro : " + number.getText()
            );

            loadHadiths();

        } catch (Exception e) {
            error(e);
        }
    }

    // Supprimer un hadith
    private void deleteHadith() {

        int r = hadithTable.getSelectedRow();

        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un hadith.");
            return;
        }

        int id = (int) hadithModel.getValueAt(r, 0);
        int number = (int) hadithModel.getValueAt(r, 2);

        if (JOptionPane.showConfirmDialog(
                this, "Supprimer ce hadith ?",
                "Confirmation", JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) {
            return;
        }

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(
                "DELETE FROM hadith WHERE id=?"
            )
        ) {

            s.setInt(1, id);

            int rows = s.executeUpdate();

            if (rows > 0) {
                AdminAudit.log(
                    "DELETE",
                    "HADITH",
                    "Suppression du hadith numéro : " + number
                );
            }

            loadHadiths();

        } catch (SQLException e) {
            error(e);
        }
    }

    private void error(Exception e) {

        JOptionPane.showMessageDialog(
            this,
            e.getMessage(),
            "Erreur - contenu religieux",
            JOptionPane.ERROR_MESSAGE
        );
    }
}


package ma.tawkit.ui.admin;

import ma.tawkit.dao.HolidayDao;
import ma.tawkit.model.Holiday;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public class HolidayManagementPanel extends JPanel {

    private final HolidayDao dao = new HolidayDao();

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

    public HolidayManagementPanel() {

        setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("Gestion des jours fériés");
        title.setFont(new Font("Arial", Font.BOLD, 22));

        add(title, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton add = new JButton("Ajouter");
        JButton edit = new JButton("Modifier");
        JButton del = new JButton("Supprimer");
        JButton refresh = new JButton("Actualiser");

        actions.add(add);
        actions.add(edit);
        actions.add(del);
        actions.add(refresh);

        add(actions, BorderLayout.SOUTH);

        add.addActionListener(e -> addHoliday());
        edit.addActionListener(e -> editHoliday());
        del.addActionListener(e -> deleteHoliday());
        refresh.addActionListener(e -> loadData());

        loadData();
    }

    // Charger les jours fériés
    private void loadData() {

        model.setRowCount(0);

        try {
            List<Holiday> list = dao.findAll();

            for (Holiday h : list) {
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
            }

        } catch (SQLException ex) {
            error(ex);
        }
    }

    // Formulaire d'ajout et de modification
    private Holiday ask(Holiday h) {

        JTextField type = new JTextField(
                h == null ? "ISLAMIC" : h.getType()
        );

        JTextField country = new JTextField(
                h == null || h.getCountryId() == null
                        ? ""
                        : h.getCountryId().toString()
        );

        JTextField fr = new JTextField(
                h == null ? "" : safe(h.getNameFr())
        );

        JTextField ar = new JTextField(
                h == null ? "" : safe(h.getNameAr())
        );

        JTextField en = new JTextField(
                h == null ? "" : safe(h.getNameEn())
        );

        JTextField hd = new JTextField(
                h == null || h.getHijriDay() == null
                        ? "" : h.getHijriDay().toString()
        );

        JTextField hm = new JTextField(
                h == null || h.getHijriMonth() == null
                        ? "" : h.getHijriMonth().toString()
        );

        JTextField gd = new JTextField(
                h == null || h.getGregDay() == null
                        ? "" : h.getGregDay().toString()
        );

        JTextField gm = new JTextField(
                h == null || h.getGregMonth() == null
                        ? "" : h.getGregMonth().toString()
        );

        Object[] fields = {
                "Type (ISLAMIC ou NATIONAL)", type,
                "ID du pays (facultatif)", country,
                "Nom français", fr,
                "Nom arabe", ar,
                "Nom anglais", en,
                "Jour hijri", hd,
                "Mois hijri", hm,
                "Jour grégorien", gd,
                "Mois grégorien", gm
        };

        if (JOptionPane.showConfirmDialog(
                this,
                fields,
                h == null ? "Ajouter un jour férié" : "Modifier le jour férié",
                JOptionPane.OK_CANCEL_OPTION
        ) != JOptionPane.OK_OPTION) {
            return null;
        }

        try {
            Holiday x = h == null ? new Holiday() : h;

            x.setType(type.getText().trim().toUpperCase());
            x.setCountryId(integerOrNull(country.getText()));

            x.setNameFr(fr.getText().trim());
            x.setNameAr(ar.getText().trim());
            x.setNameEn(en.getText().trim());

            x.setHijriDay(integerOrNull(hd.getText()));
            x.setHijriMonth(integerOrNull(hm.getText()));

            x.setGregDay(integerOrNull(gd.getText()));
            x.setGregMonth(integerOrNull(gm.getText()));

            return x;

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Les champs numériques doivent contenir des nombres."
            );
            return null;
        }
    }

    // Ajouter un jour férié
    private void addHoliday() {

        Holiday h = ask(null);

        if (h == null) {
            return;
        }

        try {
            dao.insert(h);

            AdminAudit.log(
                    "CREATE",
                    "HOLIDAY",
                    "Ajout du jour férié : " + h.getNameFr()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Jour férié ajouté avec succès !"
            );

            loadData();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Modifier un jour férié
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
                JOptionPane.showMessageDialog(
                        this,
                        "Jour férié introuvable."
                );
                return;
            }

            Holiday x = ask(h);

            if (x != null) {
                dao.update(x);

                AdminAudit.log(
                        "UPDATE",
                        "HOLIDAY",
                        "Modification du jour férié : " + x.getNameFr()
                );

                JOptionPane.showMessageDialog(
                        this,
                        "Jour férié modifié avec succès !"
                );

                loadData();
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Supprimer un jour férié
    private void deleteHoliday() {

        int r = table.getSelectedRow();

        if (r < 0) {
            warn();
            return;
        }

        int id = (int) model.getValueAt(r, 0);
        String name = safe(String.valueOf(model.getValueAt(r, 3)));

        if (JOptionPane.showConfirmDialog(
                this,
                "Supprimer ce jour férié ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        ) != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            dao.delete(id);

            AdminAudit.log(
                    "DELETE",
                    "HOLIDAY",
                    "Suppression du jour férié : " + name
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Jour férié supprimé avec succès !"
            );

            loadData();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Convertir une chaîne en Integer ou null
    private Integer integerOrNull(String s) {
        return s.trim().isEmpty() ? null : Integer.valueOf(s.trim());
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private void warn() {
        JOptionPane.showMessageDialog(
                this,
                "Sélectionnez une ligne."
        );
    }

    private void error(Exception e) {
        JOptionPane.showMessageDialog(
                this,
                e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }
}

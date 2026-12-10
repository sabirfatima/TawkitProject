
package ma.tawkit.ui.admin;

import ma.tawkit.dao.ReciterDao;
import ma.tawkit.model.Reciter;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

public class ReciterManagementPanel extends JPanel {

    private final ReciterDao dao = new ReciterDao();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Nom", "URL audio", "Actif"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    public ReciterManagementPanel() {

        setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("Gestion des récitateurs");
        title.setFont(new Font("Arial", Font.BOLD, 22));

        add(title, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton a = new JButton("Ajouter");
        JButton m = new JButton("Modifier");
        JButton d = new JButton("Supprimer");
        JButton r = new JButton("Actualiser");

        p.add(a);
        p.add(m);
        p.add(d);
        p.add(r);

        add(p, BorderLayout.SOUTH);

        a.addActionListener(e -> addReciter());
        m.addActionListener(e -> editReciter());
        d.addActionListener(e -> deleteReciter());
        r.addActionListener(e -> loadData());

        loadData();
    }

    // Charger les récitateurs
    private void loadData() {

        model.setRowCount(0);

        try {
            for (Reciter x : dao.findAll()) {
                model.addRow(new Object[]{
                        x.getId(),
                        x.getName(),
                        x.getAudioBaseUrl(),
                        x.isActive()
                });
            }
        } catch (SQLException e) {
            error(e);
        }
    }

    // Formulaire d'ajout et de modification
    private Reciter ask(Reciter old) {

        JTextField name = new JTextField(
                old == null ? "" : old.getName()
        );

        JTextField url = new JTextField(
                old == null ? "" : old.getAudioBaseUrl()
        );

        JCheckBox active = new JCheckBox(
                "Récitateur actif",
                old == null || old.isActive()
        );

        Object[] f = {
                "Nom", name,
                "URL de base audio", url,
                active
        };

        if (JOptionPane.showConfirmDialog(
                this,
                f,
                old == null ? "Ajouter" : "Modifier",
                JOptionPane.OK_CANCEL_OPTION
        ) != JOptionPane.OK_OPTION) {
            return null;
        }

        if (name.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Le nom est obligatoire."
            );
            return null;
        }

        Reciter x = old == null ? new Reciter() : old;

        x.setName(name.getText().trim());
        x.setAudioBaseUrl(url.getText().trim());
        x.setActive(active.isSelected());

        return x;
    }

    // Ajouter un réciteur
    private void addReciter() {

        Reciter x = ask(null);

        if (x == null) {
            return;
        }

        try {
            dao.insert(x);

            AdminAudit.log(
                    "CREATE",
                    "RECITER",
                    "Ajout du réciteur : " + x.getName()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Réciteur ajouté avec succès !"
            );

            loadData();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Modifier un réciteur
    private void editReciter() {

        int r = table.getSelectedRow();

        if (r < 0) {
            warn();
            return;
        }

        try {
            int id = (int) model.getValueAt(r, 0);

            Reciter x = dao.findById(id);

            if (x == null) {
                JOptionPane.showMessageDialog(
                        this,
                        "Réciteur introuvable."
                );
                return;
            }

            x = ask(x);

            if (x != null) {
                dao.update(x);

                AdminAudit.log(
                        "UPDATE",
                        "RECITER",
                        "Modification du réciteur : " + x.getName()
                );

                JOptionPane.showMessageDialog(
                        this,
                        "Réciteur modifié avec succès !"
                );

                loadData();
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Supprimer un réciteur
    private void deleteReciter() {

        int r = table.getSelectedRow();

        if (r < 0) {
            warn();
            return;
        }

        int id = (int) model.getValueAt(r, 0);
        String name = String.valueOf(model.getValueAt(r, 1));

        if (JOptionPane.showConfirmDialog(
                this,
                "Supprimer ce réciteur ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        ) != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            dao.delete(id);

            AdminAudit.log(
                    "DELETE",
                    "RECITER",
                    "Suppression du réciteur : " + name
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Réciteur supprimé avec succès !"
            );

            loadData();

        } catch (SQLException e) {
            error(e);
        }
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


package ma.tawkit.ui.admin;

import ma.tawkit.database.DatabaseManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class SettingsManagementPanel extends JPanel {

    private final DefaultTableModel model = new DefaultTableModel(
        new Object[]{"Clé", "Valeur"}, 0
    ) {
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    public SettingsManagementPanel() {

        setLayout(new BorderLayout(8, 8));

        add(new JLabel("Paramètres de l'application"), BorderLayout.NORTH);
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

        a.addActionListener(e -> save(null));
        m.addActionListener(e -> edit());
        d.addActionListener(e -> delete());
        r.addActionListener(e -> loadData());

        loadData();
    }

    // Charger les paramètres
    private void loadData() {

        model.setRowCount(0);

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(
                "SELECT key, value FROM app_setting ORDER BY key"
            );
            ResultSet r = s.executeQuery()
        ) {

            while (r.next()) {
                model.addRow(new Object[]{
                    r.getString(1),
                    r.getString(2)
                });
            }

        } catch (SQLException e) {
            error(e);
        }
    }

    // Ajouter ou modifier un paramètre
    private void save(String oldKey) {

        JTextField key = new JTextField(oldKey == null ? "" : oldKey);
        JTextField value = new JTextField();

        if (oldKey != null) {

            int row = table.getSelectedRow();

            value.setText(String.valueOf(model.getValueAt(row, 1)));
            key.setEditable(false);
        }

        Object[] f = {
            "Clé", key,
            "Valeur", value
        };

        if (JOptionPane.showConfirmDialog(
                this,
                f,
                oldKey == null ? "Ajouter un paramètre" : "Modifier le paramètre",
                JOptionPane.OK_CANCEL_OPTION
            ) != JOptionPane.OK_OPTION) {
            return;
        }

        if (key.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "La clé est obligatoire.");
            return;
        }

        String sql = oldKey == null
                ? "INSERT INTO app_setting(key, value) VALUES(?, ?)"
                : "UPDATE app_setting SET value = ? WHERE key = ?";

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(sql)
        ) {

            if (oldKey == null) {

                s.setString(1, key.getText().trim());
                s.setString(2, value.getText());

            } else {

                s.setString(1, value.getText());
                s.setString(2, oldKey);
            }

            int rows = s.executeUpdate();

            if (rows > 0) {

                // Audit : création
                if (oldKey == null) {

                    AdminAudit.log(
                        "CREATE",
                        "SETTING",
                        "Ajout du paramètre : " + key.getText().trim()
                    );

                } else {

                    // Audit : modification
                    AdminAudit.log(
                        "UPDATE",
                        "SETTING",
                        "Modification du paramètre : " + oldKey
                    );
                }
            }

            loadData();

        } catch (SQLException e) {
            error(e);
        }
    }

    // Modifier un paramètre
    private void edit() {

        int r = table.getSelectedRow();

        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un paramètre.");
            return;
        }

        save(String.valueOf(model.getValueAt(r, 0)));
    }

    // Supprimer un paramètre
    private void delete() {

        int r = table.getSelectedRow();

        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez un paramètre.");
            return;
        }

        String k = String.valueOf(model.getValueAt(r, 0));

        if (JOptionPane.showConfirmDialog(
                this,
                "Supprimer " + k + " ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) {
            return;
        }

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(
                "DELETE FROM app_setting WHERE key = ?"
            )
        ) {

            s.setString(1, k);

            int rows = s.executeUpdate();

            if (rows > 0) {

                // Audit : suppression
                AdminAudit.log(
                    "DELETE",
                    "SETTING",
                    "Suppression du paramètre : " + k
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
            "Erreur - paramètres",
            JOptionPane.ERROR_MESSAGE
        );
    }
}

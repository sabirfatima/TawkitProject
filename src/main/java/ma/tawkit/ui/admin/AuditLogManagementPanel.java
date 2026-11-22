
package ma.tawkit.ui.admin;

import ma.tawkit.database.DatabaseManager;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.sql.*;

public class AuditLogManagementPanel extends JPanel {

    private final DefaultTableModel model = new DefaultTableModel(
        new Object[]{
            "ID", "Utilisateur ID", "Action",
            "Entité", "Détails", "Date"
        }, 0
    ) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };

    private final JTable table = new JTable(model);

    private final JTextField searchField = new JTextField(15);
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);

    private final JComboBox<String> actionFilter = new JComboBox<>(
        new String[]{
            "Toutes",
            "CREATE",
            "UPDATE",
            "DELETE",
            "ACTIVATE",
            "DEACTIVATE"
        }
    );

    public AuditLogManagementPanel() {

        setLayout(new BorderLayout(8, 8));

        JLabel title = new JLabel(
            "Journal d'audit — consultation uniquement"
        );

        add(title, BorderLayout.NORTH);

        // Tableau
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Zone des filtres
        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        filterPanel.add(new JLabel("Recherche :"));
        filterPanel.add(searchField);

        filterPanel.add(new JLabel("Action :"));
        filterPanel.add(actionFilter);

        filterPanel.add(new JLabel("Du (AAAA-MM-JJ) :"));
        filterPanel.add(startDateField);

        filterPanel.add(new JLabel("Au (AAAA-MM-JJ) :"));
        filterPanel.add(endDateField);

        JButton searchButton = new JButton("Rechercher");
        JButton refreshButton = new JButton("Actualiser");
        JButton exportButton = new JButton("Exporter CSV");

        filterPanel.add(searchButton);
        filterPanel.add(refreshButton);
        filterPanel.add(exportButton);

        add(filterPanel, BorderLayout.SOUTH);

        // Événements
        searchButton.addActionListener(e -> loadData());

        refreshButton.addActionListener(e -> {
            searchField.setText("");
            actionFilter.setSelectedIndex(0);
            startDateField.setText("");
            endDateField.setText("");
            loadData();
        });

        exportButton.addActionListener(e -> exportCSV());

        loadData();
    }

    // Charger les journaux avec les filtres
    private void loadData() {

        model.setRowCount(0);

        String search = searchField.getText().trim();
        String action = (String) actionFilter.getSelectedItem();

        String startDate = startDateField.getText().trim();
        String endDate = endDateField.getText().trim();

        LocalDate start = null;
        LocalDate end = null;

        try {

            if (!startDate.isEmpty()) {
                start = LocalDate.parse(startDate);
            }

            if (!endDate.isEmpty()) {
                end = LocalDate.parse(endDate);
            }

            if (start != null && end != null && end.isBefore(start)) {
                JOptionPane.showMessageDialog(
                    this,
                    "La date de fin doit être supérieure ou égale à la date de début."
                );
                return;
            }

        } catch (Exception e) {

            JOptionPane.showMessageDialog(
                this,
                "Format de date invalide.\nUtilisez AAAA-MM-JJ (exemple : 2026-11-20).",
                "Date invalide",
                JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        StringBuilder sql = new StringBuilder(
            "SELECT id, user_id, action, entity, details, created_at " +
            "FROM audit_log WHERE 1=1 "
        );

        if (!search.isEmpty()) {
            sql.append(
                "AND (CAST(id AS TEXT) ILIKE ? " +
                "OR CAST(user_id AS TEXT) ILIKE ? " +
                "OR action ILIKE ? " +
                "OR entity ILIKE ? " +
                "OR details ILIKE ?) "
            );
        }

        if (action != null && !action.equals("Toutes")) {
            sql.append("AND action = ? ");
        }

        if (start != null) {
            sql.append("AND created_at >= ? ");
        }

        if (end != null) {
            sql.append("AND created_at < ? ");
        }

        sql.append("ORDER BY created_at DESC LIMIT 500");

        try (
            Connection c = DatabaseManager.getConnection();
            PreparedStatement s = c.prepareStatement(sql.toString())
        ) {

            int index = 1;

            if (!search.isEmpty()) {

                String pattern = "%" + search + "%";

                for (int i = 0; i < 5; i++) {
                    s.setString(index++, pattern);
                }
            }

            if (action != null && !action.equals("Toutes")) {
                s.setString(index++, action);
            }

            if (start != null) {
                s.setTimestamp(
                    index++,
                    Timestamp.valueOf(start.atStartOfDay())
                );
            }

            if (end != null) {
                s.setTimestamp(
                    index,
                    Timestamp.valueOf(end.plusDays(1).atStartOfDay())
                );
            }

            try (ResultSet r = s.executeQuery()) {

                while (r.next()) {

                    model.addRow(new Object[]{
                        r.getLong("id"),
                        r.getObject("user_id"),
                        r.getString("action"),
                        r.getString("entity"),
                        r.getString("details"),
                        r.getTimestamp("created_at")
                    });
                }
            }

        } catch (SQLException e) {

            JOptionPane.showMessageDialog(
                this,
                "Impossible de charger le journal.\n" + e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    // Exporter les résultats affichés en CSV
    private void exportCSV() {

        if (model.getRowCount() == 0) {

            JOptionPane.showMessageDialog(
                this,
                "Aucun journal à exporter."
            );

            return;
        }

        JFileChooser chooser = new JFileChooser();

        chooser.setSelectedFile(
            new java.io.File("journal_audit.csv")
        );

        int result = chooser.showSaveDialog(this);

        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        java.io.File file = chooser.getSelectedFile();

        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new java.io.File(file.getAbsolutePath() + ".csv");
        }

        try (
            BufferedWriter writer = Files.newBufferedWriter(
                file.toPath(),
                StandardCharsets.UTF_8
            )
        ) {

            // BOM pour faciliter l'ouverture dans Excel
            writer.write('\uFEFF');

            // En-têtes
            for (int col = 0; col < model.getColumnCount(); col++) {

                if (col > 0) {
                    writer.write(";");
                }

                writer.write(csvValue(model.getColumnName(col)));
            }

            writer.newLine();

            // Données
            for (int row = 0; row < model.getRowCount(); row++) {

                for (int col = 0; col < model.getColumnCount(); col++) {

                    if (col > 0) {
                        writer.write(";");
                    }

                    Object value = model.getValueAt(row, col);

                    writer.write(
                        csvValue(value == null ? "" : value.toString())
                    );
                }

                writer.newLine();
            }

            JOptionPane.showMessageDialog(
                this,
                "Exportation réussie :\n" + file.getAbsolutePath(),
                "Export CSV",
                JOptionPane.INFORMATION_MESSAGE
            );

        } catch (IOException e) {

            JOptionPane.showMessageDialog(
                this,
                "Erreur pendant l'exportation : " + e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    // Préparer une valeur au format CSV
    private String csvValue(String value) {

        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}

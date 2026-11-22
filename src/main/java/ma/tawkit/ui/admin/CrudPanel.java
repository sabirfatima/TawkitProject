
package ma.tawkit.ui.admin;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public abstract class CrudPanel extends JPanel {

    protected JTable table;
    protected DefaultTableModel tableModel;

    protected CrudPanel(String title, String[] columns) {

        setLayout(new BorderLayout(10, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // 1. Titre
        JLabel titleLabel = new JLabel(title);
        AdminTheme.styleTitle(titleLabel);

        add(titleLabel, BorderLayout.NORTH);

        // 2. Tableau non modifiable directement
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(tableModel);
        table.setRowHeight(28);
        table.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        add(new JScrollPane(table), BorderLayout.CENTER);

        // 3. Boutons
        JPanel buttonPanel = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        JButton addButton = new JButton("Ajouter");
        JButton editButton = new JButton("Modifier");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        AdminTheme.stylePrimaryButton(addButton);

        buttonPanel.add(addButton);
        buttonPanel.add(editButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(refreshButton);

        add(buttonPanel, BorderLayout.SOUTH);

        // 4. Actions
        addButton.addActionListener(e -> onAdd());
        editButton.addActionListener(e -> onEdit());
        deleteButton.addActionListener(e -> onDelete());
        refreshButton.addActionListener(e -> onRefresh());
    }

    // Méthodes à définir dans les classes enfants
    protected abstract void onAdd();

    protected abstract void onEdit();

    protected abstract void onDelete();

    protected abstract void onRefresh();

    // Récupérer la ligne sélectionnée
    protected int getSelectedModelRow() {

        int selectedRow = table.getSelectedRow();

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez sélectionner une ligne."
            );
            return -1;
        }

        return table.convertRowIndexToModel(selectedRow);
    }

    // Accéder au tableau
    public JTable getTable() {
        return table;
    }

    // Accéder au modèle du tableau
    public DefaultTableModel getTableModel() {
        return tableModel;
    }
}

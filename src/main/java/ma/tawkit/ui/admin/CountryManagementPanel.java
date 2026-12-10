
package ma.tawkit.ui.admin;

import ma.tawkit.dao.CountryDao;
import ma.tawkit.model.Country;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public class CountryManagementPanel extends JPanel {

    private CountryDao countryDao;
    private JTable countryTable;
    private DefaultTableModel tableModel;

    public CountryManagementPanel() {

        countryDao = new CountryDao();

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel title = new JLabel("Gestion des pays");
        title.setFont(new Font("Arial", Font.BOLD, 22));

        add(title, BorderLayout.NORTH);

        String[] columns = {
                "ID", "Code ISO", "Nom français",
                "Nom arabe", "Nom anglais"
        };

        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        countryTable = new JTable(tableModel);
        countryTable.setRowHeight(28);

        add(new JScrollPane(countryTable), BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton addButton = new JButton("Ajouter");
        JButton editButton = new JButton("Modifier");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        buttonPanel.add(addButton);
        buttonPanel.add(editButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(refreshButton);

        add(buttonPanel, BorderLayout.SOUTH);

        addButton.addActionListener(e -> addCountry());
        editButton.addActionListener(e -> editCountry());
        deleteButton.addActionListener(e -> deleteCountry());
        refreshButton.addActionListener(e -> loadCountries());

        loadCountries();
    }

    // Charger les pays
    private void loadCountries() {

        tableModel.setRowCount(0);

        try {
            List<Country> countries = countryDao.findAll();

            for (Country country : countries) {

                Object[] row = {
                        country.getId(),
                        country.getIsoCode(),
                        country.getNameFr(),
                        country.getNameAr(),
                        country.getNameEn()
                };

                tableModel.addRow(row);
            }

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors du chargement des pays : " + e.getMessage()
            );
        }
    }

    // Ajouter un pays
    private void addCountry() {

        JTextField isoField = new JTextField();
        JTextField frField = new JTextField();
        JTextField arField = new JTextField();
        JTextField enField = new JTextField();

        Object[] fields = {
                "Code ISO :", isoField,
                "Nom français :", frField,
                "Nom arabe :", arField,
                "Nom anglais :", enField
        };

        int result = JOptionPane.showConfirmDialog(
                this,
                fields,
                "Ajouter un pays",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        if (isoField.getText().isBlank()
                || frField.getText().isBlank()
                || arField.getText().isBlank()
                || enField.getText().isBlank()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Tous les champs sont obligatoires."
            );
            return;
        }

        Country country = new Country();

        country.setIsoCode(isoField.getText().trim());
        country.setNameFr(frField.getText().trim());
        country.setNameAr(arField.getText().trim());
        country.setNameEn(enField.getText().trim());

        try {
            countryDao.insert(country);

            AdminAudit.log(
                    "CREATE",
                    "COUNTRY",
                    "Ajout du pays : " + country.getNameFr()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Pays ajouté avec succès !"
            );

            loadCountries();

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors de l'ajout : " + e.getMessage()
            );
        }
    }

    // Modifier un pays
    private void editCountry() {

        int selectedRow = countryTable.getSelectedRow();

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(
                    this,
                    "Sélectionne un pays."
            );
            return;
        }

        int modelRow = countryTable.convertRowIndexToModel(selectedRow);

        int id = (int) tableModel.getValueAt(modelRow, 0);

        JTextField isoField = new JTextField(
                tableModel.getValueAt(modelRow, 1).toString()
        );

        JTextField frField = new JTextField(
                tableModel.getValueAt(modelRow, 2).toString()
        );

        JTextField arField = new JTextField(
                tableModel.getValueAt(modelRow, 3).toString()
        );

        JTextField enField = new JTextField(
                tableModel.getValueAt(modelRow, 4).toString()
        );

        Object[] fields = {
                "Code ISO :", isoField,
                "Nom français :", frField,
                "Nom arabe :", arField,
                "Nom anglais :", enField
        };

        int result = JOptionPane.showConfirmDialog(
                this,
                fields,
                "Modifier un pays",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        if (isoField.getText().isBlank()
                || frField.getText().isBlank()
                || arField.getText().isBlank()
                || enField.getText().isBlank()) {

            JOptionPane.showMessageDialog(
                    this,
                    "Tous les champs sont obligatoires."
            );
            return;
        }

        Country country = new Country();

        country.setId(id);
        country.setIsoCode(isoField.getText().trim());
        country.setNameFr(frField.getText().trim());
        country.setNameAr(arField.getText().trim());
        country.setNameEn(enField.getText().trim());

        try {
            countryDao.update(country);

            AdminAudit.log(
                    "UPDATE",
                    "COUNTRY",
                    "Modification du pays : " + country.getNameFr()
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Pays modifié avec succès !"
            );

            loadCountries();

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors de la modification : " + e.getMessage()
            );
        }
    }

    // Supprimer un pays
    private void deleteCountry() {

        int selectedRow = countryTable.getSelectedRow();

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(
                    this,
                    "Sélectionne un pays."
            );
            return;
        }

        int modelRow = countryTable.convertRowIndexToModel(selectedRow);

        int id = (int) tableModel.getValueAt(modelRow, 0);
        String countryName = tableModel.getValueAt(modelRow, 2).toString();

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Veux-tu vraiment supprimer ce pays ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            countryDao.delete(id);

            AdminAudit.log(
                    "DELETE",
                    "COUNTRY",
                    "Suppression du pays : " + countryName
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Pays supprimé avec succès !"
            );

            loadCountries();

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Impossible de supprimer ce pays : " + e.getMessage()
            );
        }
    }
}

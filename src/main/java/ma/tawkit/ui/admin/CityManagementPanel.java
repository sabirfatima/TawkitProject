
package ma.tawkit.ui.admin;

import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public class CityManagementPanel extends JPanel {

    private CityDao cityDao;
    private CountryDao countryDao;

    private JTable cityTable;
    private DefaultTableModel tableModel;

    public CityManagementPanel() {

        cityDao = new CityDao();
        countryDao = new CountryDao();

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel title = new JLabel("Gestion des villes");
        title.setFont(new Font("Arial", Font.BOLD, 22));

        add(title, BorderLayout.NORTH);

        String[] columns = {
                "ID", "Pays ID", "Méthode ID",
                "Nom français", "Nom arabe",
                "Nom anglais", "Latitude",
                "Longitude", "Fuseau horaire"
        };

        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        cityTable = new JTable(tableModel);
        cityTable.setRowHeight(28);

        add(new JScrollPane(cityTable), BorderLayout.CENTER);

        JPanel buttons = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        JButton addButton = new JButton("Ajouter");
        JButton editButton = new JButton("Modifier");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        buttons.add(addButton);
        buttons.add(editButton);
        buttons.add(deleteButton);
        buttons.add(refreshButton);

        add(buttons, BorderLayout.SOUTH);

        addButton.addActionListener(e -> addCity());
        editButton.addActionListener(e -> editCity());
        deleteButton.addActionListener(e -> deleteCity());
        refreshButton.addActionListener(e -> loadCities());

        loadCities();
    }

    private void loadCities() {

        tableModel.setRowCount(0);

        try {
            List<City> cities = cityDao.findAll();

            for (City city : cities) {

                Object[] row = {
                        city.getId(),
                        city.getCountryId(),
                        city.getMethodId(),
                        city.getNameFr(),
                        city.getNameAr(),
                        city.getNameEn(),
                        city.getLatitude(),
                        city.getLongitude(),
                        city.getTimezone()
                };

                tableModel.addRow(row);
            }

        } catch (SQLException e) {
            showError("Erreur de chargement : " + e.getMessage());
        }
    }

    private void addCity() {
        showCityDialog(null);
    }

    private void editCity() {

        int selectedRow = cityTable.getSelectedRow();

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(
                    this, "Sélectionne une ville."
            );
            return;
        }

        int row = cityTable.convertRowIndexToModel(selectedRow);
        int id = (int) tableModel.getValueAt(row, 0);

        try {
            City city = cityDao.findById(id);

            if (city != null) {
                showCityDialog(city);
            }

        } catch (SQLException e) {
            showError("Erreur : " + e.getMessage());
        }
    }

    private void showCityDialog(City existingCity) {

        JTextField methodField = new JTextField();
        JTextField frField = new JTextField();
        JTextField arField = new JTextField();
        JTextField enField = new JTextField();
        JTextField latitudeField = new JTextField();
        JTextField longitudeField = new JTextField();
        JTextField timezoneField = new JTextField();

        JComboBox<Country> countryCombo = new JComboBox<>();

        try {
            List<Country> countries = countryDao.findAll();

            for (Country country : countries) {
                countryCombo.addItem(country);
            }

        } catch (SQLException e) {
            showError("Impossible de charger les pays : " + e.getMessage());
            return;
        }

        if (existingCity != null) {

            methodField.setText(String.valueOf(existingCity.getMethodId()));
            frField.setText(existingCity.getNameFr());
            arField.setText(existingCity.getNameAr());
            enField.setText(existingCity.getNameEn());
            latitudeField.setText(String.valueOf(existingCity.getLatitude()));
            longitudeField.setText(String.valueOf(existingCity.getLongitude()));
            timezoneField.setText(existingCity.getTimezone());

            for (int i = 0; i < countryCombo.getItemCount(); i++) {
                Country country = countryCombo.getItemAt(i);

                if (country.getId() == existingCity.getCountryId()) {
                    countryCombo.setSelectedIndex(i);
                    break;
                }
            }
        }

        Object[] fields = {
                "Pays :", countryCombo,
                "ID méthode de calcul :", methodField,
                "Nom français :", frField,
                "Nom arabe :", arField,
                "Nom anglais :", enField,
                "Latitude :", latitudeField,
                "Longitude :", longitudeField,
                "Fuseau horaire :", timezoneField
        };

        String dialogTitle = existingCity == null
                ? "Ajouter une ville"
                : "Modifier une ville";

        int result = JOptionPane.showConfirmDialog(
                this,
                fields,
                dialogTitle,
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            Country selectedCountry =
                    (Country) countryCombo.getSelectedItem();

            if (selectedCountry == null) {
                showError("Sélectionne un pays.");
                return;
            }

            if (methodField.getText().isBlank()
                    || frField.getText().isBlank()
                    || arField.getText().isBlank()
                    || enField.getText().isBlank()
                    || latitudeField.getText().isBlank()
                    || longitudeField.getText().isBlank()
                    || timezoneField.getText().isBlank()) {

                showError("Tous les champs sont obligatoires.");
                return;
            }

            City city = existingCity == null
                    ? new City()
                    : existingCity;

            city.setCountryId(selectedCountry.getId());
            city.setMethodId(Integer.parseInt(methodField.getText().trim()));
            city.setNameFr(frField.getText().trim());
            city.setNameAr(arField.getText().trim());
            city.setNameEn(enField.getText().trim());
            city.setLatitude(Double.parseDouble(latitudeField.getText().trim()));
            city.setLongitude(Double.parseDouble(longitudeField.getText().trim()));
            city.setTimezone(timezoneField.getText().trim());

            if (existingCity == null) {

                cityDao.insert(city);

                AdminAudit.log(
                        "CREATE",
                        "CITY",
                        "Ajout de la ville : " + city.getNameFr()
                );

                JOptionPane.showMessageDialog(this, "Ville ajoutée !");

            } else {

                cityDao.update(city);

                AdminAudit.log(
                        "UPDATE",
                        "CITY",
                        "Modification de la ville : " + city.getNameFr()
                );

                JOptionPane.showMessageDialog(this, "Ville modifiée !");
            }

            loadCities();

        } catch (NumberFormatException e) {
            showError("Vérifie les nombres saisis.");
        } catch (SQLException e) {
            showError("Erreur base de données : " + e.getMessage());
        }
    }

    private void deleteCity() {

        int selectedRow = cityTable.getSelectedRow();

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(
                    this, "Sélectionne une ville."
            );
            return;
        }

        int row = cityTable.convertRowIndexToModel(selectedRow);
        int id = (int) tableModel.getValueAt(row, 0);

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Veux-tu vraiment supprimer cette ville ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {

            cityDao.delete(id);

            AdminAudit.log(
                    "DELETE",
                    "CITY",
                    "Suppression de la ville ID : " + id
            );

            JOptionPane.showMessageDialog(this, "Ville supprimée !");
            loadCities();

        } catch (SQLException e) {
            showError("Erreur de suppression : " + e.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }
}

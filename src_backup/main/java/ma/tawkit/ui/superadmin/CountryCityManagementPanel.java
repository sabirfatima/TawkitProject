
package ma.tawkit.ui.superadmin;

import ma.tawkit.dao.CountryDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.model.Country;
import ma.tawkit.model.City;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CountryCityManagementPanel extends JPanel {

    private final CountryDao countryDao = new CountryDao();
    private final CityDao cityDao = new CityDao();

    private final Color background = ThemeManager.getColor("background");
    private final Color surface = ThemeManager.getColor("surface");
    private final Color textColor = ThemeManager.getColor("text");
    private final Color borderColor = ThemeManager.getColor("border");
    private final Color primary = ThemeManager.getColor("primary");

    private final DefaultTableModel countryModel = new DefaultTableModel(
            new Object[]{"ID", "Code ISO", "Nom français", "Nom arabe", "Nom anglais"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final DefaultTableModel cityModel = new DefaultTableModel(
            new Object[]{"ID", "Ville", "Pays", "Méthode ID",
                    "Latitude", "Longitude", "Fuseau horaire"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable countryTable = new JTable(countryModel);
    private final JTable cityTable = new JTable(cityModel);

    private List<Country> countries = new ArrayList<>();
    private List<City> cities = new ArrayList<>();

    public CountryCityManagementPanel() {
        setLayout(new BorderLayout(0, 15));
        setBackground(background);

        add(createHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Pays", createCountryTab());
        tabs.addTab("Villes", createCityTab());

        add(tabs, BorderLayout.CENTER);

        loadCountries();
        loadCities();
    }

    // ================= HEADER =================

    private JPanel createHeader() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(background);

        JLabel title = new JLabel("Organisation géographique");
        title.setFont(new Font("Arial", Font.BOLD, 25));
        title.setForeground(textColor);

        JLabel subtitle = new JLabel(
                "Gestion des pays, des villes et de leurs informations géographiques."
        );
        subtitle.setFont(new Font("Arial", Font.PLAIN, 13));
        subtitle.setForeground(Color.GRAY);

        panel.add(title);
        panel.add(Box.createVerticalStrut(6));
        panel.add(subtitle);

        return panel;
    }

    // ================= ONGLET PAYS =================

    private JPanel createCountryTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 12));
        panel.setBackground(background);
        panel.setBorder(new EmptyBorder(15, 5, 5, 5));

        configureTable(countryTable);

        JScrollPane scroll = new JScrollPane(countryTable);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setBackground(background);

        JButton refresh = createButton("Actualiser");
        JButton add = createButton("Ajouter un pays");
        JButton edit = createButton("Modifier");
        JButton delete = createButton("Supprimer");

        add.setBackground(primary);
        add.setForeground(Color.WHITE);

        refresh.addActionListener(e -> loadCountries());
        add.addActionListener(e -> addCountry());
        edit.addActionListener(e -> editCountry());
        delete.addActionListener(e -> deleteCountry());

        actions.add(refresh);
        actions.add(add);
        actions.add(edit);
        actions.add(delete);

        panel.add(scroll, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);

        return panel;
    }

    // ================= ONGLET VILLES =================

    private JPanel createCityTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 12));
        panel.setBackground(background);
        panel.setBorder(new EmptyBorder(15, 5, 5, 5));

        configureTable(cityTable);

        JScrollPane scroll = new JScrollPane(cityTable);
        scroll.setBorder(BorderFactory.createLineBorder(borderColor));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setBackground(background);

        JButton refresh = createButton("Actualiser");
        JButton add = createButton("Ajouter une ville");
        JButton edit = createButton("Modifier");
        JButton delete = createButton("Supprimer");

        add.setBackground(primary);
        add.setForeground(Color.WHITE);

        refresh.addActionListener(e -> {
            loadCountries();
            loadCities();
        });
        add.addActionListener(e -> addCity());
        edit.addActionListener(e -> editCity());
        delete.addActionListener(e -> deleteCity());

        actions.add(refresh);
        actions.add(add);
        actions.add(edit);
        actions.add(delete);

        panel.add(scroll, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);

        return panel;
    }

    // ================= STYLE =================

    private void configureTable(JTable table) {
        table.setRowHeight(30);
        table.setFont(new Font("Arial", Font.PLAIN, 12));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setFont(new Font("Arial", Font.BOLD, 12));
        table.getTableHeader().setBackground(surface);
        table.getTableHeader().setForeground(textColor);
        table.getTableHeader().setReorderingAllowed(false);
    }

    private JButton createButton(String title) {
        JButton button = new JButton(title);
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(new EmptyBorder(10, 14, 10, 14));
        return button;
    }

    // ================= CHARGEMENT =================

    private void loadCountries() {
        try {
            countries = countryDao.findAll();
            countryModel.setRowCount(0);

            for (Country country : countries) {
                countryModel.addRow(new Object[]{
                        country.getId(),
                        country.getIsoCode(),
                        country.getNameFr(),
                        country.getNameAr(),
                        country.getNameEn()
                });
            }
        } catch (SQLException e) {
            showError("Impossible de charger les pays.", e);
        }
    }

    private void loadCities() {
        try {
            cities = cityDao.findAll();
            cityModel.setRowCount(0);

            for (City city : cities) {
                cityModel.addRow(new Object[]{
                        city.getId(),
                        city.getNameFr(),
                        getCountryName(city.getCountryId()),
                        city.getMethodId(),
                        city.getLatitude(),
                        city.getLongitude(),
                        city.getTimezone()
                });
            }
        } catch (SQLException e) {
            showError("Impossible de charger les villes.", e);
        }
    }

    private String getCountryName(int countryId) {
        for (Country country : countries) {
            if (country.getId() == countryId) {
                return country.getNameFr();
            }
        }
        return "Pays inconnu";
    }

    // ================= AJOUT PAYS =================

    private void addCountry() {
        JTextField iso = new JTextField();
        JTextField nameFr = new JTextField();
        JTextField nameAr = new JTextField();
        JTextField nameEn = new JTextField();

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(new JLabel("Code ISO :"));
        form.add(iso);
        form.add(new JLabel("Nom français :"));
        form.add(nameFr);
        form.add(new JLabel("Nom arabe :"));
        form.add(nameAr);
        form.add(new JLabel("Nom anglais :"));
        form.add(nameEn);

        int result = JOptionPane.showConfirmDialog(
                this, form, "Ajouter un pays",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) return;

        if (iso.getText().trim().isEmpty()
                || nameFr.getText().trim().isEmpty()) {
            showMessage("Le code ISO et le nom français sont obligatoires.");
            return;
        }

        if (!iso.getText().trim().matches("[A-Za-z]{2,3}")) {
            showMessage("Le code ISO doit contenir 2 ou 3 lettres.");
            return;
        }

        Country country = new Country();
        country.setIsoCode(iso.getText().trim().toUpperCase());
        country.setNameFr(nameFr.getText().trim());
        country.setNameAr(nameAr.getText().trim());
        country.setNameEn(nameEn.getText().trim());

        try {
            countryDao.insert(country);
            showMessage("Pays ajouté avec succès.");
            loadCountries();
            loadCities();
        } catch (SQLException e) {
            showError("Erreur lors de l'ajout du pays.", e);
        }
    }

    // ================= MODIFICATION PAYS =================

    private void editCountry() {
        Country country = getSelectedCountry();

        if (country == null) {
            showMessage("Sélectionnez un pays.");
            return;
        }

        JTextField iso = new JTextField(country.getIsoCode());
        JTextField nameFr = new JTextField(country.getNameFr());
        JTextField nameAr = new JTextField(country.getNameAr());
        JTextField nameEn = new JTextField(country.getNameEn());

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(new JLabel("Code ISO :"));
        form.add(iso);
        form.add(new JLabel("Nom français :"));
        form.add(nameFr);
        form.add(new JLabel("Nom arabe :"));
        form.add(nameAr);
        form.add(new JLabel("Nom anglais :"));
        form.add(nameEn);

        int result = JOptionPane.showConfirmDialog(
                this, form, "Modifier un pays",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) return;

        if (iso.getText().trim().isEmpty()
                || nameFr.getText().trim().isEmpty()) {
            showMessage("Le code ISO et le nom français sont obligatoires.");
            return;
        }

        country.setIsoCode(iso.getText().trim().toUpperCase());
        country.setNameFr(nameFr.getText().trim());
        country.setNameAr(nameAr.getText().trim());
        country.setNameEn(nameEn.getText().trim());

        try {
            countryDao.update(country);
            showMessage("Pays modifié avec succès.");
            loadCountries();
            loadCities();
        } catch (SQLException e) {
            showError("Erreur lors de la modification du pays.", e);
        }
    }

    // ================= SUPPRESSION PAYS =================

    private void deleteCountry() {
        Country country = getSelectedCountry();

        if (country == null) {
            showMessage("Sélectionnez un pays.");
            return;
        }

        int result = JOptionPane.showConfirmDialog(
                this,
                "Supprimer le pays " + country.getNameFr() + " ?\n"
                        + "La suppression peut être refusée si des villes y sont liées.",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (result != JOptionPane.YES_OPTION) return;

        try {
            countryDao.delete(country.getId());
            showMessage("Pays supprimé.");
            loadCountries();
            loadCities();
        } catch (SQLException e) {
            showError(
                    "Impossible de supprimer ce pays. Vérifiez s'il possède des villes associées.",
                    e
            );
        }
    }

    // ================= AJOUT VILLE =================

    private void addCity() {
        if (countries.isEmpty()) {
            showMessage("Ajoutez d'abord un pays.");
            return;
        }

        JTextField nameFr = new JTextField();
        JTextField nameAr = new JTextField();
        JTextField nameEn = new JTextField();
        JTextField methodId = new JTextField("1");
        JTextField latitude = new JTextField();
        JTextField longitude = new JTextField();
        JTextField timezone = new JTextField("Africa/Casablanca");

        JComboBox<CountryChoice> countryCombo = createCountryCombo();

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(new JLabel("Pays :"));
        form.add(countryCombo);
        form.add(new JLabel("Nom français :"));
        form.add(nameFr);
        form.add(new JLabel("Nom arabe :"));
        form.add(nameAr);
        form.add(new JLabel("Nom anglais :"));
        form.add(nameEn);
        form.add(new JLabel("ID méthode de calcul :"));
        form.add(methodId);
        form.add(new JLabel("Latitude :"));
        form.add(latitude);
        form.add(new JLabel("Longitude :"));
        form.add(longitude);
        form.add(new JLabel("Fuseau horaire :"));
        form.add(timezone);

        int result = JOptionPane.showConfirmDialog(
                this, form, "Ajouter une ville",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) return;

        try {
            City city = new City();

            city.setCountryId(
                    ((CountryChoice) countryCombo.getSelectedItem()).country.getId()
            );
            city.setNameFr(required(nameFr, "Nom français"));
            city.setNameAr(nameAr.getText().trim());
            city.setNameEn(nameEn.getText().trim());
            city.setMethodId(Integer.parseInt(methodId.getText().trim()));
            city.setLatitude(Double.parseDouble(latitude.getText().trim()));
            city.setLongitude(Double.parseDouble(longitude.getText().trim()));
            city.setTimezone(required(timezone, "Fuseau horaire"));

            validateCoordinates(city);

            cityDao.insert(city);
            showMessage("Ville ajoutée avec succès.");
            loadCities();

        } catch (NumberFormatException e) {
            showMessage("La méthode, la latitude et la longitude doivent être numériques.");
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (SQLException e) {
            showError("Erreur lors de l'ajout de la ville.", e);
        }
    }

    // ================= MODIFICATION VILLE =================

    private void editCity() {
        City city = getSelectedCity();

        if (city == null) {
            showMessage("Sélectionnez une ville.");
            return;
        }

        JComboBox<CountryChoice> countryCombo = createCountryCombo();
        selectCountry(countryCombo, city.getCountryId());

        JTextField nameFr = new JTextField(city.getNameFr());
        JTextField nameAr = new JTextField(city.getNameAr());
        JTextField nameEn = new JTextField(city.getNameEn());
        JTextField methodId = new JTextField(String.valueOf(city.getMethodId()));
        JTextField latitude = new JTextField(String.valueOf(city.getLatitude()));
        JTextField longitude = new JTextField(String.valueOf(city.getLongitude()));
        JTextField timezone = new JTextField(city.getTimezone());

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(new JLabel("Pays :"));
        form.add(countryCombo);
        form.add(new JLabel("Nom français :"));
        form.add(nameFr);
        form.add(new JLabel("Nom arabe :"));
        form.add(nameAr);
        form.add(new JLabel("Nom anglais :"));
        form.add(nameEn);
        form.add(new JLabel("ID méthode de calcul :"));
        form.add(methodId);
        form.add(new JLabel("Latitude :"));
        form.add(latitude);
        form.add(new JLabel("Longitude :"));
        form.add(longitude);
        form.add(new JLabel("Fuseau horaire :"));
        form.add(timezone);

        int result = JOptionPane.showConfirmDialog(
                this, form, "Modifier une ville",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) return;

        try {
            CountryChoice selected =
                    (CountryChoice) countryCombo.getSelectedItem();

            if (selected == null) {
                throw new IllegalArgumentException("Sélectionnez un pays.");
            }

            city.setCountryId(selected.country.getId());
            city.setNameFr(required(nameFr, "Nom français"));
            city.setNameAr(nameAr.getText().trim());
            city.setNameEn(nameEn.getText().trim());
            city.setMethodId(Integer.parseInt(methodId.getText().trim()));
            city.setLatitude(Double.parseDouble(latitude.getText().trim()));
            city.setLongitude(Double.parseDouble(longitude.getText().trim()));
            city.setTimezone(required(timezone, "Fuseau horaire"));

            validateCoordinates(city);

            cityDao.update(city);
            showMessage("Ville modifiée avec succès.");
            loadCities();

        } catch (NumberFormatException e) {
            showMessage("La méthode, la latitude et la longitude doivent être numériques.");
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (SQLException e) {
            showError("Erreur lors de la modification de la ville.", e);
        }
    }

    // ================= SUPPRESSION VILLE =================

    private void deleteCity() {
        City city = getSelectedCity();

        if (city == null) {
            showMessage("Sélectionnez une ville.");
            return;
        }

        int result = JOptionPane.showConfirmDialog(
                this,
                "Supprimer la ville " + city.getNameFr() + " ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (result != JOptionPane.YES_OPTION) return;

        try {
            cityDao.delete(city.getId());
            showMessage("Ville supprimée.");
            loadCities();
        } catch (SQLException e) {
            showError("Impossible de supprimer cette ville.", e);
        }
    }

    // ================= OUTILS =================

    private Country getSelectedCountry() {
        int row = countryTable.getSelectedRow();

        if (row == -1) return null;

        int modelRow = countryTable.convertRowIndexToModel(row);
        int id = (int) countryModel.getValueAt(modelRow, 0);

        for (Country country : countries) {
            if (country.getId() == id) return country;
        }

        return null;
    }

    private City getSelectedCity() {
        int row = cityTable.getSelectedRow();

        if (row == -1) return null;

        int modelRow = cityTable.convertRowIndexToModel(row);
        int id = (int) cityModel.getValueAt(modelRow, 0);

        for (City city : cities) {
            if (city.getId() == id) return city;
        }

        return null;
    }

    private JComboBox<CountryChoice> createCountryCombo() {
        JComboBox<CountryChoice> combo = new JComboBox<>();

        for (Country country : countries) {
            combo.addItem(new CountryChoice(country));
        }

        return combo;
    }

    private void selectCountry(
            JComboBox<CountryChoice> combo,
            int countryId
    ) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            CountryChoice choice = combo.getItemAt(i);

            if (choice.country.getId() == countryId) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private String required(JTextField field, String label) {
        String value = field.getText().trim();

        if (value.isEmpty()) {
            throw new IllegalArgumentException(label + " est obligatoire.");
        }

        return value;
    }

    private void validateCoordinates(City city) {
        if (city.getLatitude() < -90 || city.getLatitude() > 90) {
            throw new IllegalArgumentException("Latitude invalide : valeur entre -90 et 90.");
        }

        if (city.getLongitude() < -180 || city.getLongitude() > 180) {
            throw new IllegalArgumentException("Longitude invalide : valeur entre -180 et 180.");
        }
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(
                this, message, "Gestion géographique",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void showError(String message, Exception e) {
        JOptionPane.showMessageDialog(
                this,
                message + "\n" + e.getMessage(),
                "Erreur",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private static class CountryChoice {
        private final Country country;

        private CountryChoice(Country country) {
            this.country = country;
        }

        @Override
        public String toString() {
            return country.getNameFr();
        }
    }
}

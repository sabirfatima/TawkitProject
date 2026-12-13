package ma.tawkit.ui.admin;

import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;
import ma.tawkit.service.AladhanMethods;
import ma.tawkit.service.PrayerApiService;
import ma.tawkit.service.PrayerScheduleService;
import ma.tawkit.service.PrayerScheduleService.Adjustment;
import ma.tawkit.service.PrayerScheduleService.Result;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator.PrayerTimes;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Horaires de prière automatiques : récupérés par API (Aladhan) pour chaque ville des pays gérés dans
 * « Pays et villes », avec la méthode du pays. L'admin peut synchroniser une ville ou un pays entier,
 * choisir une autre méthode et ajouter une correction fine en minutes (optionnelle).
 */
public class PrayerScheduleManagementPanel extends JPanel {

    private static final String[] NAMES = {"Fajr", "Chourouk", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH);

    private static final CalculationMethod AUTO = new CalculationMethod();

    static {
        AUTO.setId(0);
        AUTO.setName("Automatique (selon le pays)");
    }

    private final JComboBox<Country> countryBox = new JComboBox<>();
    private final JComboBox<City> cityBox = new JComboBox<>();
    private final JComboBox<CalculationMethod> methodBox = new JComboBox<>();
    private final JSpinner[] spinners = new JSpinner[NAMES.length];
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Jour", "Fajr", "Chourouk", "Dhuhr", "Asr", "Maghrib", "Isha", "Source"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel apiLabel = new JLabel(" ");
    private final JLabel status = new JLabel(" ");
    private final JButton save = new JButton("Enregistrer");
    private final JButton syncCity = new JButton("Synchroniser la ville");
    private final JButton syncCountry = new JButton("Synchroniser le pays");
    private final JButton stop = new JButton("Arrêter");

    private final Map<Integer, List<City>> citiesByCountry = new HashMap<>();
    private final Runnable apiListener = () -> SwingUtilities.invokeLater(this::preview);
    private volatile boolean stopRequested;
    private boolean loading;

    public PrayerScheduleManagementPanel() {
        super(new BorderLayout(10, 15));
        setBackground(AdminTheme.background());

        JLabel title = new JLabel("Horaires de prière (automatiques par API)");
        AdminTheme.styleTitle(title);

        countryBox.setRenderer(renderer(v -> v instanceof Country c ? c.getNameFr() + " (" + c.getIsoCode() + ")" : ""));
        cityBox.setRenderer(renderer(v -> v instanceof City c ? c.getNameFr() : ""));
        methodBox.setRenderer(renderer(v -> v instanceof CalculationMethod m ? m.getName() : ""));

        JPanel choices = row();
        choices.add(new JLabel("Pays :"));
        choices.add(countryBox);
        choices.add(new JLabel("Ville :"));
        choices.add(cityBox);
        choices.add(new JLabel("Méthode :"));
        choices.add(methodBox);

        JPanel minutes = row();
        minutes.add(new JLabel("Correction fine en minutes (optionnelle) :"));
        for (int i = 0; i < NAMES.length; i++) {
            spinners[i] = new JSpinner(new SpinnerNumberModel(0, -30, 30, 1));
            spinners[i].addChangeListener(e -> preview());
            minutes.add(new JLabel(NAMES[i]));
            minutes.add(spinners[i]);
        }

        JPanel actions = row();
        AdminTheme.stylePrimaryButton(syncCity);
        AdminTheme.stylePrimaryButton(syncCountry);
        stop.setVisible(false);
        actions.add(syncCity);
        actions.add(syncCountry);
        actions.add(stop);
        actions.add(apiLabel);

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 8));
        top.setOpaque(false);
        top.add(title);
        top.add(choices);
        top.add(minutes);
        top.add(actions);
        add(top, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(28);
        add(new JScrollPane(table), BorderLayout.CENTER);

        AdminTheme.stylePrimaryButton(save);
        JPanel bottom = row();
        bottom.add(save);
        bottom.add(status);
        add(bottom, BorderLayout.SOUTH);

        save.addActionListener(e -> save());
        syncCity.addActionListener(e -> syncSelectedCity());
        syncCountry.addActionListener(e -> syncWholeCountry());
        stop.addActionListener(e -> stopRequested = true);
        countryBox.addActionListener(e -> fillCities());
        cityBox.addActionListener(e -> loadCity());
        methodBox.addActionListener(e -> preview());
        load();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        PrayerApiService.addListener(apiListener);
    }

    @Override
    public void removeNotify() {
        PrayerApiService.removeListener(apiListener);
        stopRequested = true;
        super.removeNotify();
    }

    private static JPanel row() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        p.setOpaque(false);
        return p;
    }

    private static ListCellRenderer<Object> renderer(java.util.function.Function<Object, String> label) {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list, label.apply(value), index, selected, focus);
            }
        };
    }

    // ------------------------------------------------------------------ chargement

    private void load() {
        loading = true;
        try {
            methodBox.addItem(AUTO);
            new CalculationMethodDao().findAll().forEach(methodBox::addItem);

            List<Country> countries = new CountryDao().findAll();
            countries.sort(Comparator.comparing(Country::getNameFr));
            for (City c : new CityDao().findAll()) {
                citiesByCountry.computeIfAbsent(c.getCountryId(), k -> new java.util.ArrayList<>()).add(c);
            }
            countries.forEach(countryBox::addItem);
        } catch (SQLException e) {
            error(e);
        } finally {
            loading = false;
        }
        fillCities();
    }

    private void fillCities() {
        if (loading) return;
        Country country = (Country) countryBox.getSelectedItem();
        loading = true;
        try {
            cityBox.removeAllItems();
            if (country != null) {
                List<City> list = new java.util.ArrayList<>(citiesByCountry.getOrDefault(country.getId(), List.of()));
                list.sort(Comparator.comparing(City::getNameFr));
                list.forEach(cityBox::addItem);
            }
        } finally {
            loading = false;
        }
        loadCity();
    }

    private void loadCity() {
        City city = (City) cityBox.getSelectedItem();
        if (loading || city == null) {
            if (city == null) model.setRowCount(0);
            return;
        }
        loading = true;
        save.setEnabled(false);
        try {
            methodBox.setSelectedItem(AUTO);
            for (int i = 0; i < methodBox.getItemCount(); i++) {
                if (city.getMethodId() > 0 && methodBox.getItemAt(i).getId() == city.getMethodId()) {
                    methodBox.setSelectedIndex(i);
                }
            }
            Adjustment a = PrayerScheduleService.findAdjustment(city.getId());
            int[] values = {a.fajr(), a.sunrise(), a.dhuhr(), a.asr(), a.maghrib(), a.isha()};
            for (int i = 0; i < values.length; i++) spinners[i].setValue(values[i]);
            save.setEnabled(true);
            status.setText(" ");
        } catch (SQLException e) {
            error(e);
        } finally {
            loading = false;
        }
        preview();
    }

    private Adjustment adjustment() {
        int[] v = new int[spinners.length];
        for (int i = 0; i < v.length; i++) v[i] = (Integer) spinners[i].getValue();
        return new Adjustment(v[0], v[1], v[2], v[3], v[4], v[5]);
    }

    // ------------------------------------------------------------------ aperçu

    private void preview() {
        City city = (City) cityBox.getSelectedItem();
        if (loading || city == null) return;
        model.setRowCount(0);
        LocalDate today;
        try {
            today = LocalDate.now(ZoneId.of(city.getTimezone()));
        } catch (Exception e) {
            today = LocalDate.now();
        }
        Adjustment adjustment = adjustment();
        for (int i = 0; i < 14; i++) {
            LocalDate date = today.plusDays(i);
            Result r = PrayerScheduleService.calculateDetailed(city, date, adjustment);
            PrayerTimes t = r.times();
            model.addRow(new Object[]{date.format(DAY), t.fajr().format(TIME), t.sunrise().format(TIME),
                    t.dhuhr().format(TIME), t.asr().format(TIME), t.maghrib().format(TIME),
                    t.isha().format(TIME), r.fromApi() ? "API Aladhan" : "Calcul local (en attente de l'API)"});
        }
        updateApiLabel(city);
    }

    private void updateApiLabel(City city) {
        String method = AladhanMethods.label(PrayerApiService.methodFor(city));
        long ok = PrayerApiService.lastSuccessAt();
        String error = PrayerApiService.lastError();
        String state;
        if (error != null) {
            state = "API indisponible : " + error + " (calcul local utilisé)";
        } else if (ok > 0) {
            state = "dernière réponse de l'API à "
                    + LocalTime.ofInstant(Instant.ofEpochMilli(ok), ZoneId.systemDefault()).format(TIME);
        } else {
            state = "en attente de la première réponse de l'API";
        }
        apiLabel.setText("Méthode utilisée : " + method + " — " + state);
    }

    // ------------------------------------------------------------------ actions

    private void save() {
        City city = (City) cityBox.getSelectedItem();
        CalculationMethod method = (CalculationMethod) methodBox.getSelectedItem();
        if (city == null || method == null) {
            status.setText("Choisissez une ville et une méthode.");
            return;
        }
        try {
            Adjustment a = adjustment();
            PrayerScheduleService.save(city.getId(), method.getId(), a);
            city.setMethodId(method.getId());
            AdminAudit.log("PRAYER_SETTINGS_UPDATED", "city",
                    city.getNameFr() + " : " + method.getName() + " " + a);
            status.setText("Enregistré. Récupération des horaires auprès de l'API…");
            syncSelectedCity();
        } catch (SQLException e) {
            error(e);
        }
    }

    private void setBusy(boolean busy) {
        syncCity.setEnabled(!busy);
        syncCountry.setEnabled(!busy);
        save.setEnabled(!busy);
    }

    private void syncSelectedCity() {
        City city = (City) cityBox.getSelectedItem();
        if (city == null) return;
        setBusy(true);
        status.setText("Récupération des horaires de " + city.getNameFr() + " auprès de l'API…");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                YearMonth now = YearMonth.now();
                int days = PrayerApiService.syncMonth(city, now);
                days += PrayerApiService.syncMonth(city, now.plusMonths(1));
                return days;
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    status.setText(get() + " jours reçus de l'API pour " + city.getNameFr() + ".");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable c = e.getCause();
                    status.setText("Échec : " + (c instanceof IOException ? c.getMessage() : c));
                }
                preview();
            }
        }.execute();
    }

    private void syncWholeCountry() {
        Country country = (Country) countryBox.getSelectedItem();
        if (country == null) return;
        List<City> cities = citiesByCountry.getOrDefault(country.getId(), List.of());
        if (cities.isEmpty()) {
            status.setText("Aucune ville pour ce pays (voir « Pays et villes »).");
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Récupérer les horaires du mois pour " + cities.size() + " ville(s) de "
                        + country.getNameFr() + " ?\nUne requête est faite par ville, une par une "
                        + "(environ " + Math.max(1, cities.size() / 3) + " secondes).",
                "Synchroniser le pays", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) return;

        stopRequested = false;
        setBusy(true);
        stop.setVisible(true);
        new SwingWorker<int[], String>() {
            @Override
            protected int[] doInBackground() throws Exception {
                int ok = 0;
                int failed = 0;
                YearMonth month = YearMonth.now();
                for (City city : cities) {
                    if (stopRequested) break;
                    try {
                        PrayerApiService.syncMonth(city, month);
                        ok++;
                    } catch (IOException e) {
                        failed++;
                        if (e.getMessage() != null && e.getMessage().contains("429")) {
                            publish("Limite de l'API atteinte : arrêt.");
                            break;
                        }
                    }
                    publish("Synchronisation : " + (ok + failed) + " / " + cities.size()
                            + " ville(s), " + failed + " échec(s)");
                    Thread.sleep(300); // reste raisonnable avec l'API gratuite
                }
                return new int[]{ok, failed};
            }

            @Override
            protected void process(List<String> chunks) {
                status.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                stop.setVisible(false);
                setBusy(false);
                try {
                    int[] r = get();
                    status.setText("Terminé : " + r[0] + " ville(s) synchronisée(s), " + r[1] + " échec(s)"
                            + (stopRequested ? " (arrêté)." : "."));
                    AdminAudit.log("PRAYER_API_SYNC", "country",
                            country.getNameFr() + " : " + r[0] + " ok, " + r[1] + " échec(s)");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    status.setText("Échec : " + e.getCause());
                }
                preview();
            }
        }.execute();
    }

    private void error(SQLException e) {
        status.setText("Erreur : " + e.getMessage() + " (sql/admin_features.sql exécuté ?)");
    }
}

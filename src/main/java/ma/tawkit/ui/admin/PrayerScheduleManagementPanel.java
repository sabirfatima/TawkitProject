package ma.tawkit.ui.admin;

import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.service.PrayerScheduleService;
import ma.tawkit.service.PrayerScheduleService.Adjustment;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator.PrayerTimes;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Horaires calculés automatiquement ; l'admin choisit la méthode et corrige à la minute, par ville. */
public class PrayerScheduleManagementPanel extends JPanel {

    private static final String[] NAMES = {"Fajr", "Chourouk", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH);

    private final JComboBox<City> cityBox = new JComboBox<>();
    private final JComboBox<CalculationMethod> methodBox = new JComboBox<>();
    private final JSpinner[] spinners = new JSpinner[NAMES.length];
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Jour", "Fajr", "Chourouk", "Dhuhr", "Asr", "Maghrib", "Isha"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel status = new JLabel(" ");
    private final JButton save = new JButton("Enregistrer et transmettre");
    private boolean loading;

    public PrayerScheduleManagementPanel() {
        super(new BorderLayout(10, 15));
        setBackground(AdminTheme.background());

        JLabel title = new JLabel("Horaires de prière (calcul automatique)");
        AdminTheme.styleTitle(title);

        cityBox.setRenderer(renderer(v -> v instanceof City c ? c.getNameFr() : ""));
        methodBox.setRenderer(renderer(v -> v instanceof CalculationMethod m ? m.getName() : ""));

        JPanel choices = row();
        choices.add(new JLabel("Ville :"));
        choices.add(cityBox);
        choices.add(new JLabel("Méthode :"));
        choices.add(methodBox);

        JPanel minutes = row();
        minutes.add(new JLabel("Correction en minutes :"));
        for (int i = 0; i < NAMES.length; i++) {
            spinners[i] = new JSpinner(new SpinnerNumberModel(0, -30, 30, 1));
            spinners[i].addChangeListener(e -> preview());
            minutes.add(new JLabel(NAMES[i]));
            minutes.add(spinners[i]);
        }

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 8));
        top.setOpaque(false);
        top.add(title);
        top.add(choices);
        top.add(minutes);
        add(top, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(28);
        add(new JScrollPane(table), BorderLayout.CENTER);

        AdminTheme.stylePrimaryButton(save);
        save.addActionListener(e -> save());
        JPanel bottom = row();
        bottom.add(save);
        bottom.add(status);
        add(bottom, BorderLayout.SOUTH);

        cityBox.addActionListener(e -> loadCity());
        methodBox.addActionListener(e -> preview());
        load();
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

    private void load() {
        try {
            loading = true;
            new CalculationMethodDao().findAll().forEach(methodBox::addItem);
            List<City> cities = new CityDao().findAll();
            cities.sort(Comparator.comparing(City::getNameFr));
            cities.forEach(cityBox::addItem);
        } catch (SQLException e) {
            error(e);
        } finally {
            loading = false;
        }
        loadCity();
    }

    private void loadCity() {
        City city = (City) cityBox.getSelectedItem();
        if (loading || city == null) return;
        loading = true;
        save.setEnabled(false);
        try {
            methodBox.setSelectedIndex(-1);
            for (int i = 0; i < methodBox.getItemCount(); i++) {
                if (methodBox.getItemAt(i).getId() == city.getMethodId()) methodBox.setSelectedIndex(i);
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
        CalculationMethod method = (CalculationMethod) methodBox.getSelectedItem();
        for (int i = 0; i < 14; i++) {
            LocalDate date = today.plusDays(i);
            PrayerTimes t = PrayerScheduleService.preview(city, method, adjustment(), date);
            model.addRow(new Object[]{date.format(DAY), t.fajr().format(TIME), t.sunrise().format(TIME),
                    t.dhuhr().format(TIME), t.asr().format(TIME), t.maghrib().format(TIME),
                    t.isha().format(TIME)});
        }
    }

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
            status.setText("Enregistré. Les utilisateurs de " + city.getNameFr() + " reçoivent ces horaires.");
        } catch (SQLException e) {
            error(e);
        }
    }

    private void error(SQLException e) {
        status.setText("Erreur : " + e.getMessage() + " (sql/admin_features.sql exécuté ?)");
    }
}

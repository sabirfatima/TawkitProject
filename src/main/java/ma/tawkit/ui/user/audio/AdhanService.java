package ma.tawkit.ui.user.audio;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CalculationMethodDao;
import ma.tawkit.dao.CityDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.CalculationMethod;
import ma.tawkit.model.City;
import ma.tawkit.ui.user.UserSettings;
import ma.tawkit.ui.user.prayer.PrayerTimeCalculator;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/** Vérifie chaque seconde si c'est l'heure d'une prière, sur n'importe quelle page. */
public class AdhanService {

    private final Component parent;
    private final Timer timer = new Timer(1000, e -> tick());
    private String lastPlayed = "";

    private City city;
    private double fajrAngle = 19.0, ishaAngle = 17.0;
    private long cityLoadedAt = 0;

    public AdhanService(Component parent) {
        this.parent = parent;
    }

    public void start() { timer.start(); }

    public void stop() {
        timer.stop();
        AudioPlayer.stop();
    }

    /** La ville est relue toutes les 30 s pour suivre les changements de l'admin ou de l'utilisateur. */
    private void loadCity() {
        if (System.currentTimeMillis() - cityLoadedAt < 30_000) return;
        cityLoadedAt = System.currentTimeMillis();
        try {
            User user = SessionManager.getCurrentUser();
            CityDao dao = new CityDao();
            City c = (user != null && user.cityId() != null) ? dao.findById(user.cityId()) : null;
            if (c == null) {
                List<City> all = dao.findAll();
                if (!all.isEmpty()) c = all.get(0);
            }
            city = c;
            if (c != null && c.getMethodId() > 0) {
                CalculationMethod m = new CalculationMethodDao().findById(c.getMethodId());
                if (m != null && m.getFajrAngle() > 0) fajrAngle = m.getFajrAngle();
                if (m != null && m.getIshaAngle() > 0) ishaAngle = m.getIshaAngle();
            }
        } catch (Exception e) {
            System.err.println("AdhanService : " + e.getMessage());
        }
    }

    private void tick() {
        loadCity();
        if (city == null) return;

        ZoneId zone;
        try {
            zone = ZoneId.of(city.getTimezone());
        } catch (Exception e) {
            zone = ZoneId.systemDefault();
        }
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDate today = now.toLocalDate();
        PrayerTimeCalculator.PrayerTimes t = PrayerTimeCalculator.calculate(today,
                city.getLatitude(), city.getLongitude(), city.getTimezone(), fajrAngle, ishaAngle);

        String[] keys = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        LocalTime[] times = {t.fajr(), t.dhuhr(), t.asr(), t.maghrib(), t.isha()};
        for (int i = 0; i < keys.length; i++) {
            LocalDateTime at = today.atTime(times[i]);
            String id = city.getId() + ":" + today + ":" + keys[i];
            if (!now.isBefore(at) && now.isBefore(at.plusSeconds(60)) && !id.equals(lastPlayed)) {
                lastPlayed = id;
                if (AdminSettings.isEnabled("adhan_enabled")) ring(keys[i]);
            }
        }
    }

    private void ring(String prayerKey) {
        String title = tr("Adhan", "Adhan", "الأذان");
        String text = tr("C'est l'heure de la prière : ", "It is time for prayer: ", "حان وقت الصلاة: ")
                + I18n.get("user", "user.prayer." + prayerKey);
        JOptionPane pane = new JOptionPane(text, JOptionPane.INFORMATION_MESSAGE, JOptionPane.DEFAULT_OPTION,
                null, new Object[]{tr("Arrêter", "Stop", "إيقاف")});
        JDialog dialog = pane.createDialog(parent, title);
        dialog.setModal(false);
        pane.addPropertyChangeListener(JOptionPane.VALUE_PROPERTY, e -> {
            AudioPlayer.stop();
            dialog.dispose();
        });
        dialog.setVisible(true);
        playAdhan(error -> {
            if (error != null) {
                pane.setMessage(text + "\n" + error);
                dialog.pack();
            }
        });
    }

    /** Priorité : fichier choisi par l'utilisateur, puis lien de l'admin, puis fichier de l'application. */
    public static void playAdhan(java.util.function.Consumer<String> onEnd) {
        String source = null;
        String file = UserSettings.getAdhanFile();
        if (!file.isBlank() && new File(file).isFile()) {
            source = new File(file).toURI().toString();
        } else {
            String adminUrl = AdminSettings.get("adhan_url", "").trim();
            URL bundled = AdhanService.class.getResource("/audio/adhan.mp3");
            if (!adminUrl.isEmpty()) source = adminUrl;
            else if (bundled != null) source = bundled.toExternalForm();
        }
        if (source == null) {
            Toolkit.getDefaultToolkit().beep();
            onEnd.accept(tr("Aucun fichier adhan : choisissez-en un dans les Paramètres.",
                    "No adhan file: choose one in Settings.", "لا يوجد ملف أذان: اختر ملفا من الإعدادات."));
            return;
        }
        AudioPlayer.play(List.of(source), onEnd);
    }

    private static String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }
}

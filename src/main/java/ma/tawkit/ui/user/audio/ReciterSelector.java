package ma.tawkit.ui.user.audio;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.ReciterDao;
import ma.tawkit.dao.UserPreferenceDao;
import ma.tawkit.model.Reciter;
import ma.tawkit.model.UserPreference;

import javax.swing.*;
import java.awt.*;

/** Liste des récitateurs ACTIFS de l'admin. Le choix est enregistré dans user_preference.reciter_id. */
public class ReciterSelector extends JComboBox<Reciter> {

    public ReciterSelector() {
        setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                Object shown = value instanceof Reciter r ? r.getName() : "-";
                return super.getListCellRendererComponent(list, shown, index, selected, focus);
            }
        });
        load();
        addActionListener(e -> save());
        ma.tawkit.ui.user.LiveLists.refreshOnOpen(this, ReciterSelector::available, Reciter::getId);
    }

    public Reciter selected() {
        return (Reciter) getSelectedItem();
    }

    private void load() {
        try {
            User user = SessionManager.getCurrentUser();
            UserPreference pref = user == null ? null : new UserPreferenceDao().findById(user.id());
            Reciter chosen = null;
            for (Reciter r : available()) {
                addItem(r);
                if (pref != null && pref.getReciterId() != null && pref.getReciterId() == r.getId()) chosen = r;
            }
            if (chosen != null) setSelectedItem(chosen);
        } catch (Exception e) {
            System.err.println("ReciterSelector : " + e.getMessage());
        }
    }

    /** Récitateurs actifs et dotés d'une adresse audio, par ordre alphabétique. */
    private static java.util.List<Reciter> available() throws java.sql.SQLException {
        return new ReciterDao().findAll().stream()
                .filter(r -> r.isActive() && r.getAudioBaseUrl() != null && !r.getAudioBaseUrl().isBlank())
                .sorted(java.util.Comparator.comparing(Reciter::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private void save() {
        User user = SessionManager.getCurrentUser();
        Reciter r = selected();
        if (user == null || r == null) return;
        try {
            UserPreferenceDao dao = new UserPreferenceDao();
            UserPreference pref = dao.findById(user.id());
            if (pref != null) {
                pref.setReciterId(r.getId());
                dao.update(pref);
            } else {
                // Compte sans préférences : on les crée pour ne pas perdre le choix
                pref = new UserPreference();
                pref.setUserId(user.id());
                pref.setLanguage(ma.tawkit.i18n.I18n.getCurrentLanguage());
                pref.setTheme("light");
                pref.setTimeFormat(24);
                pref.setNotifications(true);
                pref.setQuoteMode("RANDOM");
                pref.setQuoteDurationSec(30);
                pref.setPlayMode("CONTINUOUS");
                pref.setVolume(70);
                pref.setFontSize(18);
                pref.setReciterId(r.getId());
                dao.insert(pref);
            }
        } catch (Exception e) {
            System.err.println("ReciterSelector : " + e.getMessage());
        }
    }
}

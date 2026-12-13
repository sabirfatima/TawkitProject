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
    }

    public Reciter selected() {
        return (Reciter) getSelectedItem();
    }

    private void load() {
        try {
            User user = SessionManager.getCurrentUser();
            UserPreference pref = user == null ? null : new UserPreferenceDao().findById(user.id());
            Reciter chosen = null;
            for (Reciter r : new ReciterDao().findAll()) {
                if (!r.isActive() || r.getAudioBaseUrl() == null || r.getAudioBaseUrl().isBlank()) continue;
                addItem(r);
                if (pref != null && pref.getReciterId() != null && pref.getReciterId() == r.getId()) chosen = r;
            }
            if (chosen != null) setSelectedItem(chosen);
        } catch (Exception e) {
            System.err.println("ReciterSelector : " + e.getMessage());
        }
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
            }
        } catch (Exception e) {
            System.err.println("ReciterSelector : " + e.getMessage());
        }
    }
}

package ma.tawkit.ui.user.audio;

import ma.tawkit.dao.SurahDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.Reciter;
import ma.tawkit.model.Surah;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Barre d'écoute sous le texte du Coran. */
public class ReciterBar extends JPanel {

    private final Supplier<Surah> surah;
    private final ReciterSelector selector = new ReciterSelector();
    private final JButton playButton = new JButton();
    private final JLabel status = new JLabel();
    private boolean playing = false;
    private int request = 0;

    public ReciterBar(Supplier<Surah> surah) {
        super(new FlowLayout(FlowLayout.LEADING, 10, 0));
        this.surah = surah;
        setOpaque(false);
        ThemeManager.styleButton(playButton);
        status.setForeground(ThemeManager.getColor("text"));
        add(selector);
        add(playButton);
        add(status);
        playButton.addActionListener(e -> {
            if (playing) stop(); else start();
        });
        selector.addActionListener(e -> stop());
        stop();
    }

    private void start() {
        Reciter r = selector.selected();
        Surah s = surah.get();
        if (r == null || s == null) {
            status.setText(tr("Aucun récitateur actif.", "No active reciter.", "لا يوجد قارئ مفعل."));
            return;
        }
        try {
            List<String> urls = urls(r.getAudioBaseUrl().trim(), s);
            int mine = ++request;
            playing = true;
            playButton.setText(tr("Arrêter", "Stop", "إيقاف"));
            status.setText("");
            AudioPlayer.play(urls, error -> {
                if (mine != request) return;
                stopped();
                if (error != null) {
                    status.setText(tr("Lecture impossible : ", "Cannot play: ", "تعذر التشغيل: ") + error);
                }
            });
        } catch (Exception e) {
            status.setText(e.getMessage());
        }
    }

    /**
     * Format de l'admin : un fichier par verset, numéroté sur tout le Coran (1.mp3 à 6236.mp3).
     * Si l'adresse contient "audio-surah", c'est un fichier par sourate (1.mp3 à 114.mp3).
     */
    private static List<String> urls(String base, Surah s) throws Exception {
        if (!base.endsWith("/")) base += "/";
        if (base.contains("audio-surah")) return List.of(base + s.getId() + ".mp3");
        int before = 0;
        for (Surah other : new SurahDao().findAll()) {
            if (other.getId() < s.getId()) before += other.getAyahCount();
        }
        List<String> list = new ArrayList<>();
        for (int n = 1; n <= s.getAyahCount(); n++) list.add(base + (before + n) + ".mp3");
        return list;
    }

    public void stop() {
        request++;
        if (playing) AudioPlayer.stop();
        stopped();
    }

    private void stopped() {
        playing = false;
        playButton.setText(tr("Écouter la sourate", "Play the surah", "استمع إلى السورة"));
        status.setText("");
    }

    @Override
    public void removeNotify() {
        stop();
        super.removeNotify();
    }

    private static String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }
}

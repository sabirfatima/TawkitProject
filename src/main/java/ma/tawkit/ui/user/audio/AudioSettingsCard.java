package ma.tawkit.ui.user.audio;

import ma.tawkit.i18n.I18n;
import ma.tawkit.ui.theme.ThemeManager;
import ma.tawkit.ui.user.UserSettings;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;

/** Carte « Audio » de la page Paramètres : récitateur et adhan. */
public class AudioSettingsCard extends JPanel {

    private final Runnable languageListener = () -> SwingUtilities.invokeLater(this::refreshTexts);
    private final JLabel title = new JLabel();
    private final JLabel reciterLabel = new JLabel();
    private final JLabel adhanLabel = new JLabel();
    private final JLabel fileLabel = new JLabel();
    private final JButton choose = new JButton();
    private final JButton reset = new JButton();
    private final JButton test = new JButton();
    private final JButton stop = new JButton();

    public AudioSettingsCard() {
        super(new GridLayout(0, 1, 0, 8));
        setBackground(ThemeManager.getColor("surface"));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.getColor("border"), 1, true),
                new EmptyBorder(18, 20, 18, 20)));

        title.setFont(new Font("SansSerif", Font.BOLD, 17));
        title.setForeground(ThemeManager.getColor("primary"));
        for (JLabel l : new JLabel[]{reciterLabel, adhanLabel, fileLabel}) {
            l.setForeground(ThemeManager.getColor("text"));
        }

        add(title);
        add(row(reciterLabel, new ReciterSelector()));
        add(row(adhanLabel, choose, reset, test, stop));
        add(fileLabel);

        for (JButton b : new JButton[]{choose, reset, test, stop}) ThemeManager.styleButton(b);
        choose.addActionListener(e -> chooseFile());
        reset.addActionListener(e -> {
            UserSettings.setAdhanFile("");
            refreshTexts();
        });
        test.addActionListener(e -> AdhanService.playAdhan(error -> {
            if (error != null) fileLabel.setText(error);
        }));
        stop.addActionListener(e -> AudioPlayer.stop());
        refreshTexts();
    }

    private static JPanel row(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 0));
        p.setOpaque(false);
        for (JComponent c : parts) p.add(c);
        return p;
    }

    private void chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("MP3", "mp3"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            UserSettings.setAdhanFile(chooser.getSelectedFile().getAbsolutePath());
            refreshTexts();
        }
    }

    public void refreshTexts() {
        title.setText(tr("Audio", "Audio", "الصوت"));
        reciterLabel.setText(tr("Récitateur du Coran", "Quran reciter", "قارئ القرآن"));
        adhanLabel.setText(tr("Adhan", "Adhan", "الأذان"));
        choose.setText(tr("Choisir un MP3", "Choose an MP3", "اختر ملف MP3"));
        reset.setText(tr("Par défaut", "Default", "الافتراضي"));
        test.setText(tr("Tester", "Test", "تجربة"));
        stop.setText(tr("Arrêter", "Stop", "إيقاف"));
        String file = UserSettings.getAdhanFile();
        fileLabel.setText(file.isBlank()
                ? tr("Adhan par défaut", "Default adhan", "الأذان الافتراضي")
                : new File(file).getName());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        I18n.addLanguageChangeListener(languageListener);
    }

    @Override
    public void removeNotify() {
        I18n.removeLanguageChangeListener(languageListener);
        AudioPlayer.stop();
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

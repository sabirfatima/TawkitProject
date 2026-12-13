package ma.tawkit.ui.admin;

import ma.tawkit.service.AladhanClient;
import ma.tawkit.service.AladhanClient.HijriDay;
import ma.tawkit.service.HijriSyncService;
import ma.tawkit.service.HijriSyncService.Snapshot;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

/**
 * Calendrier hégirien automatique : la date vient de l'API Aladhan et se met à jour chaque jour.
 * Cet écran ne sert qu'à voir la date reçue et à relancer la synchronisation.
 */
public class HijriManagementPanel extends JPanel {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Date grégorienne", "Date hégirienne (API)", "Mois"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel apiToday = new JLabel(" ");
    private final JLabel localToday = new JLabel(" ");
    private final JLabel offsetLabel = new JLabel(" ");
    private final JLabel syncLabel = new JLabel(" ");
    private final JLabel status = new JLabel(" ");
    private final JButton sync = new JButton("Synchroniser maintenant");

    public HijriManagementPanel() {
        super(new BorderLayout(10, 15));
        setBackground(AdminTheme.background());

        JLabel title = new JLabel("Calendrier hégirien (automatique par API)");
        AdminTheme.styleTitle(title);

        JLabel info = new JLabel("Source : API Aladhan. La date est vérifiée chaque jour et appliquée "
                + "à tous les utilisateurs, sans réglage manuel.");

        JPanel facts = new JPanel(new GridLayout(0, 1, 0, 4));
        facts.setOpaque(false);
        facts.add(apiToday);
        facts.add(localToday);
        facts.add(offsetLabel);
        facts.add(syncLabel);

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 8));
        top.setOpaque(false);
        top.add(title);
        top.add(info);
        top.add(facts);
        add(top, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(28);
        add(new JScrollPane(table), BorderLayout.CENTER);

        AdminTheme.stylePrimaryButton(sync);
        sync.addActionListener(e -> refresh());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.setOpaque(false);
        bottom.add(sync);
        bottom.add(status);
        add(bottom, BorderLayout.SOUTH);

        localToday.setText("Calcul local (sans API) : "
                + HijriUtils.format(HijriUtils.today(), Locale.FRENCH));
        refresh();
    }

    private record Loaded(Snapshot snapshot, List<HijriDay> days) { }

    private void refresh() {
        sync.setEnabled(false);
        status.setText("Synchronisation avec l'API…");
        new SwingWorker<Loaded, Void>() {
            @Override
            protected Loaded doInBackground() throws Exception {
                Snapshot snapshot = HijriSyncService.syncNow();
                List<HijriDay> days = new ArrayList<>(AladhanClient.fetchHijriMonth(YearMonth.now()));
                days.addAll(AladhanClient.fetchHijriMonth(YearMonth.now().plusMonths(1)));
                return new Loaded(snapshot, days);
            }

            @Override
            protected void done() {
                sync.setEnabled(true);
                try {
                    show(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    String msg = cause instanceof IOException ? cause.getMessage() : String.valueOf(cause);
                    status.setText("API injoignable : " + msg);
                    syncLabel.setText("Le calendrier intégré à l'application reste utilisé jusqu'à la prochaine synchronisation.");
                }
            }
        }.execute();
    }

    private void show(Loaded loaded) {
        Snapshot s = loaded.snapshot();
        apiToday.setText("Aujourd'hui selon l'API : " + s.api().label()
                + (s.api().monthAr() != null ? "  (" + s.api().monthAr() + ")" : ""));
        offsetLabel.setText("Écart avec le calcul local : "
                + (s.offset() == 0 ? "aucun" : (s.offset() > 0 ? "+" : "") + s.offset() + " jour(s), appliqué automatiquement"));
        syncLabel.setText("Dernière synchronisation : " + LocalTime.now().format(HOUR));

        model.setRowCount(0);
        LocalDate from = LocalDate.now();
        for (HijriDay d : loaded.days()) {
            if (d.gregorian().isBefore(from)) continue;
            model.addRow(new Object[]{d.gregorian().format(DAY), d.label(), d.monthAr()});
        }
        status.setText("Synchronisé avec l'API Aladhan.");
        AdminAudit.log("HIJRI_SYNC", "app_setting",
                "API : " + s.api().label() + ", écart " + s.offset() + " jour(s)");
    }
}

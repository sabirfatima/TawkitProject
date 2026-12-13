package ma.tawkit.ui.admin;

import ma.tawkit.service.HijriSettings;
import ma.tawkit.utils.HijriUtils;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** L'admin avance ou recule le calendrier hégirien ; la même date s'affiche chez les utilisateurs. */
public class HijriManagementPanel extends JPanel {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    private final JSpinner offset = new JSpinner(new SpinnerNumberModel(HijriSettings.offset(), -2, 2, 1));
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Date grégorienne", "Date hégirienne"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel status = new JLabel(" ");

    public HijriManagementPanel() {
        super(new BorderLayout(10, 15));
        setBackground(AdminTheme.background());

        JLabel title = new JLabel("Calendrier hégirien");
        AdminTheme.styleTitle(title);

        JPanel choice = new JPanel(new FlowLayout(FlowLayout.LEFT));
        choice.setOpaque(false);
        choice.add(new JLabel("Correction en jours (selon l'observation de la lune) :"));
        choice.add(offset);

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 8));
        top.setOpaque(false);
        top.add(title);
        top.add(choice);
        add(top, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(28);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JButton save = new JButton("Enregistrer et transmettre");
        AdminTheme.stylePrimaryButton(save);
        save.addActionListener(e -> save());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.setOpaque(false);
        bottom.add(save);
        bottom.add(status);
        add(bottom, BorderLayout.SOUTH);

        offset.addChangeListener(e -> {
            status.setText("Aperçu non enregistré.");
            preview();
        });
        preview();
    }

    private void preview() {
        model.setRowCount(0);
        int days = (Integer) offset.getValue();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 30; i++) {
            LocalDate date = today.plusDays(i);
            model.addRow(new Object[]{date.format(DAY), HijriUtils.format(
                    HijriUtils.adjustDate(HijriUtils.toHijri(date), days), Locale.FRENCH)});
        }
    }

    private void save() {
        try {
            int value = (Integer) offset.getValue();
            HijriSettings.save(value);
            AdminAudit.log("HIJRI_OFFSET_UPDATED", "app_setting", "hijri_day_offset = " + value);
            status.setText("Enregistré. Tous les utilisateurs voient cette date.");
        } catch (SQLException e) {
            status.setText("Erreur : " + e.getMessage());
        }
    }
}

package ma.tawkit.ui.user.qibla;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.CityDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.City;
import ma.tawkit.ui.base.BasePanel;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

/** Qibla page: a compass whose needle points to Mecca from the selected city. */
public class QiblaPanel extends BasePanel {

    private final CityDao cityDao = new CityDao();
    private final JComboBox<City> cityCombo = new JComboBox<>();
    private final CompassView compass = new CompassView();
    private final JLabel titleLabel = new JLabel();
    private final JLabel angleLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel hintLabel = new JLabel("", SwingConstants.CENTER);
    private boolean updating = false;

    public QiblaPanel() {
        setLayout(new BorderLayout(0, 16));
        setBorder(new EmptyBorder(24, 24, 24, 24));

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 24f));
        titleLabel.setForeground(ThemeManager.getColor("text"));
        titleLabel.setText(tr("Direction de la Qibla", "Qibla direction", "اتجاه القبلة"));

        cityCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof City c) setText(ma.tawkit.ui.user.LiveLists.label(c));
                return this;
            }
        });

        JPanel top = new JPanel(new BorderLayout(16, 0));
        top.setOpaque(false);
        top.add(titleLabel, BorderLayout.CENTER);
        top.add(cityCombo, BorderLayout.EAST);

        angleLabel.setFont(angleLabel.getFont().deriveFont(Font.BOLD, 22f));
        angleLabel.setForeground(ThemeManager.getColor("primary"));
        hintLabel.setForeground(ThemeManager.getColor("text"));
        hintLabel.setText(tr("L'angle est mesuré depuis le nord, dans le sens des aiguilles d'une montre.",
                "The angle is measured from north, clockwise.",
                "الزاوية مقاسة من الشمال في اتجاه عقارب الساعة."));

        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 4));
        bottom.setOpaque(false);
        bottom.add(angleLabel);
        bottom.add(hintLabel);

        add(top, BorderLayout.NORTH);
        add(compass, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        loadCities();
        ma.tawkit.ui.user.LiveLists.refreshOnOpen(cityCombo, ma.tawkit.ui.user.LiveLists::cities, City::getId);
        cityCombo.addActionListener(e -> {
            if (!updating) showCity((City) cityCombo.getSelectedItem());
        });
    }

    private void loadCities() {
        User user = SessionManager.getCurrentUser();
        try {
            List<City> cities = ma.tawkit.ui.user.LiveLists.cities();
            updating = true;
            cityCombo.removeAllItems();
            City selected = null;
            for (City c : cities) {
                cityCombo.addItem(c);
                if (user != null && user.cityId() != null && user.cityId().intValue() == c.getId()) {
                    selected = c;
                }
            }
            if (selected == null && !cities.isEmpty()) selected = cities.get(0);
            if (selected != null) cityCombo.setSelectedItem(selected);
            updating = false;
            showCity(selected);
        } catch (SQLException e) {
            updating = false;
            angleLabel.setText(tr("Erreur base de données", "Database error", "خطأ في قاعدة البيانات"));
            e.printStackTrace();
        }
    }

    private void showCity(City city) {
        if (city == null) return;
        double angle = QiblaCalculator.bearing(city.getLatitude(), city.getLongitude());
        compass.setAngle(angle);
        angleLabel.setText(String.format("%s : %.1f°", cityName(city), angle));
    }

    /** ADAPTER ICI si besoin : nom de la ville selon la langue. */
    private String cityName(City c) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> c.getNameAr();
            case "en" -> c.getNameEn();
            default -> c.getNameFr();
        };
    }

    private String tr(String fr, String en, String ar) {
        return switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
    }

    // ------------------------------------------------------------------ compass

    private class CompassView extends JComponent {
        private double angle = 0;

        void setAngle(double angle) {
            this.angle = angle;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight()) - 20;
            if (size < 60) { g2.dispose(); return; }
            int cx = getWidth() / 2, cy = getHeight() / 2, r = size / 2;

            Color surface = ThemeManager.getColor("surface");
            Color primary = ThemeManager.getColor("primary");
            Color text = ThemeManager.getColor("text");
            Color border = ThemeManager.getColor("border");

            // dial
            g2.setColor(surface);
            g2.fillOval(cx - r, cy - r, 2 * r, 2 * r);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(3f));
            g2.drawOval(cx - r, cy - r, 2 * r, 2 * r);

            // ticks every 30 degrees
            g2.setStroke(new BasicStroke(1.5f));
            for (int deg = 0; deg < 360; deg += 30) {
                double a = Math.toRadians(deg);
                int x1 = cx + (int) ((r - 10) * Math.sin(a));
                int y1 = cy - (int) ((r - 10) * Math.cos(a));
                int x2 = cx + (int) ((r - 2) * Math.sin(a));
                int y2 = cy - (int) ((r - 2) * Math.cos(a));
                g2.drawLine(x1, y1, x2, y2);
            }

            // cardinal letters
            g2.setColor(text);
            g2.setFont(getFont().deriveFont(Font.BOLD, Math.max(12f, r / 8f)));
            drawCentered(g2, tr("N", "N", "ش"), cx, cy - r + 28);
            drawCentered(g2, tr("E", "E", "ق"), cx + r - 28, cy);
            drawCentered(g2, tr("S", "S", "ج"), cx, cy + r - 28);
            drawCentered(g2, tr("O", "W", "غ"), cx - r + 28, cy);

            // needle (rotated around the centre)
            g2.translate(cx, cy);
            g2.rotate(Math.toRadians(angle));
            int len = (int) (r * 0.72);
            int w = Math.max(8, r / 12);
            g2.setColor(primary);
            g2.fillPolygon(new int[]{0, w, -w}, new int[]{-len, 0, 0}, 3);
            g2.setStroke(new BasicStroke(2f));
            g2.drawPolygon(new int[]{w, 0, -w}, new int[]{0, len / 2, 0}, 3);
            // small square at the tip = the Kaaba
            g2.fillRect(-6, -len - 14, 12, 12);
            g2.dispose();
        }

        private void drawCentered(Graphics2D g2, String s, int x, int y) {
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(s, x - fm.stringWidth(s) / 2, y + fm.getAscent() / 2 - 2);
        }
    }
}
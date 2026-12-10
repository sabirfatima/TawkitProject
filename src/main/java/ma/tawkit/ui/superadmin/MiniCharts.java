package ma.tawkit.ui.superadmin;

import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Petits graphiques dessinés en Java2D (aucune bibliothèque externe). */
public final class MiniCharts {

    private MiniCharts() {
    }

    // =====================================================================
    //  Courbe : connexions réussies / échecs
    // =====================================================================

    public static class LineChart extends JComponent {

        private List<String> labels = new ArrayList<>();
        private int[] success = new int[0];
        private int[] failed = new int[0];
        private String emptyText = "Aucune connexion enregistrée sur la période";

        public LineChart() {
            setPreferredSize(new Dimension(300, 200));
            setOpaque(false);
        }

        public void setData(List<String> labels, int[] success, int[] failed) {
            this.labels = new ArrayList<>(labels);
            this.success = success.clone();
            this.failed = failed.clone();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int left = 34, right = 24, top = 26, bottom = 26;
            int cw = w - left - right;
            int ch = h - top - bottom;
            if (cw < 20 || ch < 20) {
                g2.dispose();
                return;
            }

            int max = 5;
            int total = 0;
            for (int v : success) { max = Math.max(max, v); total += v; }
            for (int v : failed) { max = Math.max(max, v); total += v; }
            max = ((max + 4) / 5) * 5;

            g2.setFont(Skin.font(Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();

            // grille + axe Y
            for (int i = 0; i <= 4; i++) {
                int y = top + ch - (ch * i) / 4;
                g2.setColor(Skin.alpha(Skin.BORDER, 150));
                g2.drawLine(left, y, left + cw, y);
                g2.setColor(Skin.MUTED);
                String t = String.valueOf((max * i) / 4);
                g2.drawString(t, left - 8 - fm.stringWidth(t), y + fm.getAscent() / 2 - 1);
            }

            int n = Math.min(labels.size(), Math.min(success.length, failed.length));

            // légende
            int lx = left;
            lx = legend(g2, lx, 12, Skin.GREEN, "Réussies");
            legend(g2, lx + 14, 12, Skin.DANGER, "Échecs");

            if (n < 2) {
                g2.dispose();
                return;
            }

            // axe X
            g2.setColor(Skin.MUTED);
            for (int i = 0; i < n; i++) {
                int x = left + (cw * i) / (n - 1);
                String t = labels.get(i);
                int tx = Math.min(w - 2 - fm.stringWidth(t), Math.max(2, x - fm.stringWidth(t) / 2));
                g2.drawString(t, tx, top + ch + 17);
            }

            if (total == 0) {
                g2.setColor(Skin.MUTED);
                g2.drawString(emptyText, left + (cw - fm.stringWidth(emptyText)) / 2, top + ch / 2);
                g2.dispose();
                return;
            }

            drawSeries(g2, failed, n, max, left, top, cw, ch, Skin.DANGER);
            drawSeries(g2, success, n, max, left, top, cw, ch, Skin.GREEN);
            g2.dispose();
        }

        private int legend(Graphics2D g2, int x, int y, Color c, String text) {
            g2.setColor(c);
            g2.fill(new Ellipse2D.Double(x, y - 4, 8, 8));
            g2.setColor(Skin.TEXT);
            g2.drawString(text, x + 14, y + 4);
            return x + 14 + g2.getFontMetrics().stringWidth(text);
        }

        private void drawSeries(Graphics2D g2, int[] data, int n, int max,
                                int left, int top, int cw, int ch, Color color) {
            double[] xs = new double[n];
            double[] ys = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = left + (double) cw * i / (n - 1);
                ys[i] = top + ch - (double) ch * data[i] / max;
            }

            Path2D area = new Path2D.Double();
            area.moveTo(xs[0], top + ch);
            for (int i = 0; i < n; i++) area.lineTo(xs[i], ys[i]);
            area.lineTo(xs[n - 1], top + ch);
            area.closePath();
            g2.setPaint(new GradientPaint(0, top, Skin.alpha(color, 90), 0, top + ch, Skin.alpha(color, 0)));
            g2.fill(area);

            Path2D line = new Path2D.Double();
            line.moveTo(xs[0], ys[0]);
            for (int i = 1; i < n; i++) line.lineTo(xs[i], ys[i]);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(line);

            g2.setStroke(new BasicStroke(1f));
            for (int i = 0; i < n; i++) {
                g2.setColor(Skin.SURFACE);
                g2.fill(new Ellipse2D.Double(xs[i] - 4, ys[i] - 4, 8, 8));
                g2.setColor(color);
                g2.draw(new Ellipse2D.Double(xs[i] - 4, ys[i] - 4, 8, 8));
            }
        }
    }

    // =====================================================================
    //  Anneau : répartition des rôles
    // =====================================================================

    public static class Donut extends JComponent {

        private Map<String, Integer> data = new LinkedHashMap<>();
        private final Map<String, Color> colors = new LinkedHashMap<>();

        public Donut() {
            setPreferredSize(new Dimension(300, 200));
            setOpaque(false);
        }

        public void setColor(String key, Color color) {
            colors.put(key, color);
        }

        public void setData(Map<String, Integer> data) {
            this.data = new LinkedHashMap<>(data);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int total = 0;
            for (int v : data.values()) total += v;

            int size = Math.min(getHeight() - 10, getWidth() / 2 - 10);
            if (size < 40) {
                g2.dispose();
                return;
            }
            int x = 10;
            int y = (getHeight() - size) / 2;
            float thick = Math.max(14f, size * 0.17f);

            g2.setStroke(new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            double inset = thick / 2.0;
            Shape ring = new Ellipse2D.Double(x + inset, y + inset, size - thick, size - thick);
            g2.setColor(Skin.alpha(Skin.BORDER, 160));
            g2.draw(ring);

            if (total > 0) {
                double start = 90;
                for (Map.Entry<String, Integer> e : data.entrySet()) {
                    if (e.getValue() <= 0) continue;
                    double extent = -360.0 * e.getValue() / total;
                    g2.setColor(colors.getOrDefault(e.getKey(), Skin.BLUE));
                    g2.draw(new Arc2D.Double(x + inset, y + inset, size - thick, size - thick,
                            start, extent + (data.size() > 1 ? 1.5 : 0), Arc2D.OPEN));
                    start += extent;
                }
            }

            // centre
            g2.setColor(Skin.TEXT);
            g2.setFont(Skin.font(Font.BOLD, Math.max(18, size / 5)));
            FontMetrics fm = g2.getFontMetrics();
            String t = String.valueOf(total);
            g2.drawString(t, x + (size - fm.stringWidth(t)) / 2, y + size / 2 + fm.getAscent() / 3);
            g2.setColor(Skin.MUTED);
            g2.setFont(Skin.font(Font.PLAIN, 11));
            fm = g2.getFontMetrics();
            String sub = "comptes";
            g2.drawString(sub, x + (size - fm.stringWidth(sub)) / 2, y + size / 2 + size / 5 + 2);

            // légende
            int lx = x + size + 24;
            int ly = y + Math.max(0, (size - data.size() * 30) / 2) + 14;
            g2.setFont(Skin.font(Font.PLAIN, 12));
            for (Map.Entry<String, Integer> e : data.entrySet()) {
                g2.setColor(colors.getOrDefault(e.getKey(), Skin.BLUE));
                g2.fill(new Ellipse2D.Double(lx, ly - 8, 10, 10));
                g2.setColor(Skin.TEXT);
                g2.drawString(label(e.getKey()), lx + 18, ly);
                g2.setColor(Skin.MUTED);
                int pct = total == 0 ? 0 : Math.round(100f * e.getValue() / total);
                g2.drawString(e.getValue() + " · " + pct + " %", lx + 18, ly + 14);
                ly += 32;
            }
            g2.dispose();
        }

        private static String label(String role) {
            return switch (role) {
                case "SUPER_ADMIN" -> "Super administrateurs";
        
                case "USER" -> "Utilisateurs";
                default -> role;
            };
        }
    }
}

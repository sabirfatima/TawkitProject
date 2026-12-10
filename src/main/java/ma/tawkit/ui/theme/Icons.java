package ma.tawkit.ui.theme;

import java.awt.*;
import java.awt.geom.*;

/**
 * Icônes vectorielles dessinées en Java2D.
 * Elles remplacent les symboles Unicode (qui s'affichaient en carrés □ avec la police Arial).
 */
public final class Icons {

    public enum Type {
        DASHBOARD, ADMINS, USERS, GLOBE, ROLES, AUDIT, SECURITY, SETTINGS,
        ANNOUNCE, MAIL, TASKS, MEETING, MENU, LOGOUT, BELL, LOCK, REFRESH,
        HOLIDAY, RECITER, BOOK
    }

    private Icons() {
    }

    /** Dessine l'icône dans un carré de "size" pixels dont le coin haut-gauche est (x, y). */
    public static void paint(Graphics2D g, Type type, int x, int y, int size, Color color) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.translate(x, y);
        double s = size / 24.0;
        g2.scale(s, s);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (type) {
            case DASHBOARD -> {
                g2.draw(new RoundRectangle2D.Double(3, 3, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(14, 3, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(3, 14, 7, 7, 2, 2));
                g2.draw(new RoundRectangle2D.Double(14, 14, 7, 7, 2, 2));
            }
            case ADMINS -> {
                person(g2, 10, 8, 1.0);
                g2.fill(diamond(19, 5, 3));
            }
            case USERS -> {
                person(g2, 9, 8, 0.9);
                g2.draw(new Arc2D.Double(12.5, 4, 7, 7, 90, -180, Arc2D.OPEN));
                g2.draw(new Arc2D.Double(14, 13, 8, 8, 90, -90, Arc2D.OPEN));
            }
            case GLOBE -> {
                g2.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g2.draw(new Ellipse2D.Double(8, 3, 8, 18));
                g2.draw(new Line2D.Double(3, 12, 21, 12));
            }
            case ROLES -> {
                g2.draw(new Ellipse2D.Double(3.5, 11.5, 8, 8));
                g2.draw(new Line2D.Double(10, 13, 20, 4));
                g2.draw(new Line2D.Double(16, 8, 19, 11));
            }
            case AUDIT -> {
                g2.draw(new Ellipse2D.Double(3, 3, 18, 18));
                Path2D p = new Path2D.Double();
                p.moveTo(12, 7);
                p.lineTo(12, 12);
                p.lineTo(16, 14);
                g2.draw(p);
            }
            case SECURITY -> {
                Path2D p = new Path2D.Double();
                p.moveTo(12, 3);
                p.lineTo(20, 6);
                p.lineTo(20, 12);
                p.curveTo(20, 17, 16, 20, 12, 21);
                p.curveTo(8, 20, 4, 17, 4, 12);
                p.lineTo(4, 6);
                p.closePath();
                g2.draw(p);
            }
            case SETTINGS -> {
                g2.draw(new Line2D.Double(4, 7, 20, 7));
                g2.draw(new Line2D.Double(4, 12, 20, 12));
                g2.draw(new Line2D.Double(4, 17, 20, 17));
                g2.fill(new Ellipse2D.Double(14, 4.5, 5, 5));
                g2.fill(new Ellipse2D.Double(6, 9.5, 5, 5));
                g2.fill(new Ellipse2D.Double(13, 14.5, 5, 5));
            }
            case ANNOUNCE -> {
                Path2D p = new Path2D.Double();
                p.moveTo(4, 10);
                p.lineTo(8, 10);
                p.lineTo(16, 5);
                p.lineTo(16, 19);
                p.lineTo(8, 14);
                p.lineTo(4, 14);
                p.closePath();
                g2.draw(p);
                g2.draw(new Line2D.Double(7, 14, 8.5, 20));
                g2.draw(new Arc2D.Double(14, 8, 7, 8, 90, -180, Arc2D.OPEN));
            }
            case MAIL -> {
                g2.draw(new RoundRectangle2D.Double(3, 5, 18, 14, 3, 3));
                Path2D p = new Path2D.Double();
                p.moveTo(3.5, 6.5);
                p.lineTo(12, 13);
                p.lineTo(20.5, 6.5);
                g2.draw(p);
            }
            case TASKS -> {
                g2.draw(new RoundRectangle2D.Double(4, 4, 16, 16, 4, 4));
                Path2D p = new Path2D.Double();
                p.moveTo(8, 12);
                p.lineTo(11, 15);
                p.lineTo(16, 9);
                g2.draw(p);
            }
            case MEETING -> {
                g2.draw(new RoundRectangle2D.Double(3, 5, 18, 16, 3, 3));
                g2.draw(new Line2D.Double(3, 10, 21, 10));
                g2.draw(new Line2D.Double(8, 3, 8, 7));
                g2.draw(new Line2D.Double(16, 3, 16, 7));
            }
            case MENU -> {
                g2.draw(new Line2D.Double(4, 6, 20, 6));
                g2.draw(new Line2D.Double(4, 12, 20, 12));
                g2.draw(new Line2D.Double(4, 18, 20, 18));
            }
            case LOGOUT -> {
                Path2D door = new Path2D.Double();
                door.moveTo(10, 4);
                door.lineTo(5, 4);
                door.lineTo(5, 20);
                door.lineTo(10, 20);
                g2.draw(door);
                g2.draw(new Line2D.Double(10, 12, 20, 12));
                Path2D head = new Path2D.Double();
                head.moveTo(16, 8);
                head.lineTo(20, 12);
                head.lineTo(16, 16);
                g2.draw(head);
            }
            case BELL -> {
                Path2D p = new Path2D.Double();
                p.moveTo(6, 17);
                p.lineTo(6, 11);
                p.curveTo(6, 6, 18, 6, 18, 11);
                p.lineTo(18, 17);
                p.lineTo(20, 17);
                p.moveTo(4, 17);
                p.lineTo(6, 17);
                g2.draw(p);
                g2.draw(new Arc2D.Double(10, 18, 4, 3, 180, 180, Arc2D.OPEN));
            }
            case LOCK -> {
                g2.draw(new RoundRectangle2D.Double(5, 11, 14, 10, 3, 3));
                g2.draw(new Arc2D.Double(8, 3, 8, 12, 0, 180, Arc2D.OPEN));
            }
            case HOLIDAY -> {
                g2.draw(new RoundRectangle2D.Double(3, 5, 18, 16, 3, 3));
                g2.draw(new Line2D.Double(3, 10, 21, 10));
                g2.draw(new Line2D.Double(8, 3, 8, 7));
                g2.draw(new Line2D.Double(16, 3, 16, 7));
                g2.fill(diamond(12, 15.5, 3));
            }
            case RECITER -> {
                g2.draw(new Arc2D.Double(4, 3, 16, 16, 0, 180, Arc2D.OPEN));
                g2.draw(new RoundRectangle2D.Double(3, 12, 4.5, 8, 2, 2));
                g2.draw(new RoundRectangle2D.Double(16.5, 12, 4.5, 8, 2, 2));
            }
            case BOOK -> {
                Path2D p = new Path2D.Double();
                p.moveTo(12, 6);
                p.curveTo(9, 4, 6, 4, 3, 5);
                p.lineTo(3, 19);
                p.curveTo(6, 18, 9, 18, 12, 20);
                p.curveTo(15, 18, 18, 18, 21, 19);
                p.lineTo(21, 5);
                p.curveTo(18, 4, 15, 4, 12, 6);
                p.closePath();
                g2.draw(p);
                g2.draw(new Line2D.Double(12, 6, 12, 20));
            }
            case REFRESH -> {
                g2.draw(new Arc2D.Double(4, 4, 16, 16, 40, 270, Arc2D.OPEN));
                Path2D head = new Path2D.Double();
                head.moveTo(17, 2.5);
                head.lineTo(18, 7.5);
                head.lineTo(13, 8);
                g2.draw(head);
            }
        }
        g2.dispose();
    }

    public static javax.swing.Icon icon(Type type, int size, Color color) {
        return new javax.swing.Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                paint((Graphics2D) g, type, x, y, size, color);
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static void person(Graphics2D g2, double cx, double top, double k) {
        double r = 3.6 * k;
        g2.draw(new Ellipse2D.Double(cx - r, top - r, 2 * r, 2 * r));
        g2.draw(new Arc2D.Double(cx - 6.5 * k, top + 6 * k, 13 * k, 13 * k, 0, 180, Arc2D.OPEN));
    }

    private static Shape diamond(double cx, double cy, double r) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r, cy);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r, cy);
        p.closePath();
        return p;
    }
}

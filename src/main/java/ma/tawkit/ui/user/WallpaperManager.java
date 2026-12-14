package ma.tawkit.ui.user;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.i18n.I18n;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.prefs.Preferences;

/**
 * Wallpapers of the USER interface.
 * One single choice for the whole application: UserFrame and DashboardPanel paint it.
 * The choice is stored with Java Preferences (key "wallpaper_id").
 *
 * Built-in wallpapers: the mosque photo and wallpapers drawn by code.
 * Custom wallpaper: an image chosen from the device, copied into <user home>/.tawkit/
 * Its id is "custom:<number>" and changes at every new image (so the caches refresh).
 */
public final class WallpaperManager {

    public record Option(String id, String fr, String en, String ar) {
        public String label() {
            return switch (I18n.getCurrentLanguage()) {
                case "ar" -> ar;
                case "en" -> en;
                default -> fr;
            };
        }
    }

    public static final String DEFAULT_ID = "mosque";

    private static final String PREF_NODE = "ma/tawkit";
    private static final String PREF_KEY = "wallpaper_id";
    private static final String PREF_CUSTOM_ID = "wallpaper_custom_id";
    private static final String PREF_CUSTOM_PATH = "wallpaper_custom_path";
    private static final String CUSTOM_PREFIX = "custom:";
    private static final String DB_PREFIX = "db:";
    private static final Map<String, BufferedImage> DB_IMAGES = new ConcurrentHashMap<>();
    private static final String PHOTO_RESOURCE = "/images/mosque_bg.jpg";

    private static final List<Option> OPTIONS = List.of(
            new Option("mosque",  "Mosquée",            "Mosque",            "المسجد"),
            new Option("emerald", "Émeraude",           "Emerald",           "زمردي"),
            new Option("pattern", "Motif géométrique",  "Geometric pattern", "زخرفة هندسية"),
            new Option("night",   "Nuit",               "Night",             "ليل"),
            new Option("sand",    "Sable",              "Sand",              "رمل")
    );

    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static String selectedId;
    private static String publishedId;
    private static long publishedReadAt;
    private static BufferedImage photo;
    private static boolean photoTried;
    private static BufferedImage customImage;
    private static String customImagePath;

    private WallpaperManager() { }

    // ------------------------------------------------------------------ choice

    /** Fonds intégrés + fonds approuvés par l'admin (lus dans la base). */
    public static List<Option> options() {
        List<Option> all = new java.util.ArrayList<>(OPTIONS);
        try {
            for (var w : new ma.tawkit.dao.WallpaperDao().findApproved()) {
                all.add(new Option(DB_PREFIX + w.id(), w.name(), w.name(), w.name()));
            }
        } catch (java.sql.SQLException e) {
            System.err.println("WallpaperManager: fonds de l'admin indisponibles : " + e.getMessage());
        }
        return all;
    }

    /**
     * The user's own choice. A signed-in user who never chose one gets the latest wallpaper
     * published by the super admin; visitors (and empty databases) get the built-in default.
     */
    public static synchronized String getSelectedId() {
        if (selectedId == null) {
            String saved = null;
            try {
                saved = Preferences.userRoot().node(PREF_NODE).get(PREF_KEY, null);
            } catch (Exception e) {
                System.err.println("WallpaperManager: lecture du choix impossible : " + e.getMessage());
            }
            if (saved != null && isKnown(saved)) selectedId = saved;
        }
        return selectedId != null ? selectedId : publishedDefault();
    }

    /** Re-read at most every 30 s: this is called at each repaint. */
    private static String publishedDefault() {
        if (!SessionManager.isLoggedIn()) return DEFAULT_ID;
        long now = System.currentTimeMillis();
        if (publishedId == null || now - publishedReadAt > 30_000) {
            publishedReadAt = now;
            publishedId = DEFAULT_ID;
            try {
                Integer latest = new ma.tawkit.dao.WallpaperDao().findLatestApprovedId();
                if (latest != null) publishedId = DB_PREFIX + latest;
            } catch (java.sql.SQLException e) {
                System.err.println("WallpaperManager: fond publié indisponible : " + e.getMessage());
            }
        }
        return publishedId;
    }

    /** Saves the choice and tells every listener (UserFrame repaints, the settings page updates...). */
    public static void select(String id) {
        if (!isKnown(id)) return;
        synchronized (WallpaperManager.class) {
            selectedId = id;
        }
        try {
            Preferences p = Preferences.userRoot().node(PREF_NODE);
            p.put(PREF_KEY, id);
            p.flush();
        } catch (Exception e) {
            System.err.println("WallpaperManager: sauvegarde du choix impossible : " + e.getMessage());
        }
        for (Runnable r : LISTENERS) r.run();
    }

    public static void addChangeListener(Runnable r) {
        LISTENERS.add(r);
    }

    public static void removeChangeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static boolean isKnown(String id) {
        if (id == null) return false;
        for (Option o : options()) if (o.id().equals(id)) return true;
        return id.equals(getCustomId());
    }

    // ------------------------------------------------------------------ custom image (from the device)

    /** Id of the image chosen from the device, or null if there is none (or if the file disappeared). */
    public static String getCustomId() {
        try {
            Preferences p = Preferences.userRoot().node(PREF_NODE);
            String id = p.get(PREF_CUSTOM_ID, null);
            String path = p.get(PREF_CUSTOM_PATH, null);
            if (id != null && path != null && new File(path).isFile()) {
                return id;
            }
        } catch (Exception e) {
            System.err.println("WallpaperManager: lecture de l'image perso impossible : " + e.getMessage());
        }
        return null;
    }

    private static File customFile() {
        try {
            String path = Preferences.userRoot().node(PREF_NODE).get(PREF_CUSTOM_PATH, null);
            return (path == null || path.isBlank()) ? null : new File(path);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Copies the image chosen by the user into <user home>/.tawkit/ and selects it.
     * Returns false if the file is not a readable image (or is bigger than 20 MB).
     */
    public static boolean selectCustom(File source) {
        try {
            if (source == null || !source.isFile()) return false;
            if (source.length() > 20L * 1024 * 1024) return false;
            if (ImageIO.read(source) == null) return false;

            String lower = source.getName().toLowerCase(Locale.ROOT);
            String ext = lower.endsWith(".png") ? "png" : "jpg";

            Path dir = Path.of(System.getProperty("user.home"), ".tawkit");
            Files.createDirectories(dir);

            String stamp = String.valueOf(System.currentTimeMillis());
            Path target = dir.resolve("wallpaper-" + stamp + "." + ext);
            Files.copy(source.toPath(), target, StandardCopyOption.REPLACE_EXISTING);

            File old = customFile();

            Preferences p = Preferences.userRoot().node(PREF_NODE);
            p.put(PREF_CUSTOM_PATH, target.toString());
            p.put(PREF_CUSTOM_ID, CUSTOM_PREFIX + stamp);
            p.flush();

            // Remove the previous custom copy (only if it is one of ours, inside .tawkit)
            if (old != null && old.isFile()
                    && dir.toFile().equals(old.getParentFile())
                    && !old.toPath().equals(target)) {
                old.delete();
            }

            synchronized (WallpaperManager.class) {
                customImage = null;
                customImagePath = null;
            }

            select(CUSTOM_PREFIX + stamp);
            return true;
        } catch (Exception e) {
            System.err.println("WallpaperManager: image perso impossible : " + e.getMessage());
            return false;
        }
    }

    private static BufferedImage loadShared(String id) {
        return DB_IMAGES.computeIfAbsent(id, key -> {
            try {
                byte[] data = new ma.tawkit.dao.WallpaperDao()
                        .loadImage(Integer.parseInt(key.substring(DB_PREFIX.length())));
                return data == null ? null : ImageIO.read(new java.io.ByteArrayInputStream(data));
            } catch (Exception e) {
                System.err.println("WallpaperManager: image partagée illisible : " + e.getMessage());
                return null;
            }
        });
    }

    private static synchronized BufferedImage loadCustom() {
        File f = customFile();
        if (f == null || !f.isFile()) return null;
        if (customImage == null || !f.getPath().equals(customImagePath)) {
            try {
                customImage = ImageIO.read(f);
                customImagePath = f.getPath();
            } catch (Exception e) {
                System.err.println("WallpaperManager: lecture de l'image perso : " + e.getMessage());
                customImage = null;
            }
        }
        return customImage;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the wallpaper at the requested size (used for the window and for the small previews). */
    public static BufferedImage render(String id, int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        String key = (id == null) ? DEFAULT_ID : id;
        if (key.startsWith(CUSTOM_PREFIX)) {
            key = "custom";
        }

        if (key.startsWith(DB_PREFIX)) {
            BufferedImage shared = loadShared(key);
            if (shared != null) {
                drawCover(g, shared, w, h);
                g.dispose();
                return img;
            }
            key = DEFAULT_ID; // image supprimée par l'admin
        }

        switch (key) {
            case "emerald" -> gradient(g, w, h,
                    new Color(0x0B2A1E), new Color(0x155738), new Color(0x0F3828));
            case "pattern" -> {
                gradient(g, w, h, new Color(0x0B2A1E), new Color(0x13503A), new Color(0x0F3828));
                drawStars(g, w, h);
            }
            case "night" -> gradient(g, w, h,
                    new Color(0x0A1612), new Color(0x10303A), new Color(0x183A56));
            case "sand" -> gradient(g, w, h,
                    new Color(0xF1E8D2), new Color(0xE4D3A6), new Color(0xD9C48E));
            case "custom" -> {
                BufferedImage c = loadCustom();
                if (c != null) {
                    drawCover(g, c, w, h);
                } else {
                    gradient(g, w, h, new Color(0x0B2A1E), new Color(0x155738), new Color(0x0F3828));
                }
            }
            default -> {
                BufferedImage p = loadPhoto();
                if (p != null) {
                    drawCover(g, p, w, h);
                } else {
                    gradient(g, w, h, new Color(0x0B2A1E), new Color(0x155738), new Color(0x0F3828));
                }
            }
        }
        g.dispose();
        return img;
    }

    private static void gradient(Graphics2D g, int w, int h, Color a, Color b, Color c) {
        g.setPaint(new LinearGradientPaint(
                0, 0, Math.max(1, w), Math.max(1, h),
                new float[]{0f, 0.55f, 1f}, new Color[]{a, b, c}));
        g.fillRect(0, 0, w, h);
    }

    /** Islamic 8-point stars (two squares) repeated on a grid, thin golden lines. */
    private static void drawStars(Graphics2D g, int w, int h) {
        int cell = Math.max(70, Math.min(w, h) / 6);
        double r = cell * 0.36;
        g.setStroke(new BasicStroke(1.3f));
        for (int row = 0; row * cell < h + cell; row++) {
            for (int col = 0; col * cell < w + cell; col++) {
                double cx = col * cell + cell / 2.0;
                double cy = row * cell + cell / 2.0;
                g.setColor(new Color(201, 168, 76, 70));
                for (int k = 0; k < 2; k++) {
                    Path2D p = new Path2D.Double();
                    double start = k == 0 ? Math.PI / 4 : 0;
                    for (int i = 0; i < 4; i++) {
                        double a = start + i * Math.PI / 2;
                        double x = cx + r * Math.cos(a);
                        double y = cy + r * Math.sin(a);
                        if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                    }
                    p.closePath();
                    g.draw(p);
                }
                g.setColor(new Color(201, 168, 76, 45));
                double cr = cell * 0.06;
                g.draw(new java.awt.geom.Ellipse2D.Double(cx + cell / 2.0 - cr, cy + cell / 2.0 - cr, 2 * cr, 2 * cr));
            }
        }
    }

    /** Fills the whole area with the image, keeping its proportions (the edges are cropped). */
    private static void drawCover(Graphics2D g, BufferedImage src, int w, int h) {
        double scale = Math.max(w / (double) src.getWidth(), h / (double) src.getHeight());
        int dw = (int) Math.ceil(src.getWidth() * scale);
        int dh = (int) Math.ceil(src.getHeight() * scale);
        g.drawImage(src, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
    }

    private static synchronized BufferedImage loadPhoto() {
        if (!photoTried) {
            photoTried = true;
            try (InputStream is = WallpaperManager.class.getResourceAsStream(PHOTO_RESOURCE)) {
                if (is != null) photo = ImageIO.read(is);
            } catch (Exception e) {
                System.err.println("WallpaperManager: photo impossible à lire : " + e.getMessage());
            }
        }
        return photo;
    }
}
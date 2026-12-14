package ma.tawkit.ui.admin;

import ma.tawkit.auth.Role;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.WallpaperDao;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** L'admin ajoute des fonds d'écran et approuve ceux que les utilisateurs peuvent choisir. */
public class WallpaperManagementPanel extends JPanel {

    private record Item(WallpaperDao.Entry entry, Icon thumbnail) {}

    private final WallpaperDao dao = new WallpaperDao();
    private final DefaultListModel<Item> model = new DefaultListModel<>();
    private final JList<Item> list = new JList<>(model);
    private final JLabel status = new JLabel(" ");
    private final List<JButton> buttons = new ArrayList<>();

    public WallpaperManagementPanel() {
        super(new BorderLayout(10, 15));
        setBackground(AdminTheme.background());

        JLabel title = new JLabel("Fonds d'écran proposés aux utilisateurs");
        AdminTheme.styleTitle(title);
        add(title, BorderLayout.NORTH);

        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(-1);
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setCellRenderer((l, item, index, selected, focus) -> {
            JLabel cell = new JLabel(item.entry().name(), item.thumbnail(), SwingConstants.CENTER);
            cell.setVerticalTextPosition(SwingConstants.BOTTOM);
            cell.setHorizontalTextPosition(SwingConstants.CENTER);
            cell.setText("<html><center>" + escape(item.entry().name()) + "<br>"
                    + (item.entry().approved() ? "✔ Approuvé" : "En attente") + "</center></html>");
            cell.setPreferredSize(new Dimension(190, 150));
            cell.setOpaque(true);
            cell.setBackground(selected ? l.getSelectionBackground() : l.getBackground());
            cell.setForeground(selected ? l.getSelectionForeground() : l.getForeground());
            return cell;
        });
        add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.setOpaque(false);
        addButton(bar, "Ajouter des images…", this::chooseFiles, true);
        addButton(bar, "Approuver la sélection", () -> setApproved(true), true);
        addButton(bar, "Retirer l'approbation", () -> setApproved(false), false);
        addButton(bar, "Supprimer", this::deleteSelection, false);
        addButton(bar, "Actualiser", this::reload, false);
        bar.add(status);
        add(bar, BorderLayout.SOUTH);

        reload();
    }

    private void addButton(JPanel bar, String text, Runnable action, boolean primary) {
        JButton b = new JButton(text);
        if (primary) AdminTheme.stylePrimaryButton(b);
        b.addActionListener(e -> action.run());
        buttons.add(b);
        bar.add(b);
    }

    private void chooseFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File[] files = chooser.getSelectedFiles();

        run("Envoi des images…", () -> {
            User user = SessionManager.getCurrentUser();
            // Un ajout du superadmin est publié tout de suite ; celui d'un admin attend une approbation.
            boolean publish = SessionManager.hasRole(Role.SUPER_ADMIN);
            List<String> refused = new ArrayList<>();
            for (File f : files) {
                byte[] data = prepare(f);
                if (data == null) {
                    refused.add(f.getName());
                    continue;
                }
                String name = f.getName().replaceFirst("\\.[^.]+$", "");
                if (name.length() > 150) name = name.substring(0, 150);
                dao.insert(name, data, user != null && user.id() > 0 ? user.id() : null, publish);
                AdminAudit.log("WALLPAPER_ADDED", "wallpaper", name);
            }
            return refused.isEmpty()
                    ? (publish ? "Images ajoutées et publiées aux utilisateurs." : "Images ajoutées. Approuvez-les pour les publier.")
                    : "Images refusées (illisibles ou plus de 20 Mo) : " + String.join(", ", refused);
        });
    }

    /** Réduit l'image à 1920 x 1080 environ et la convertit en JPEG ; null si refusée. */
    static byte[] prepare(File file) throws IOException {
        if (file.length() > 20L * 1024 * 1024) return null;
        BufferedImage source = ImageIO.read(file);
        if (source == null) return null;
        double scale = Math.min(1.0, Math.max(1920.0 / source.getWidth(), 1080.0 / source.getHeight()));
        int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage target = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, Color.BLACK, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(target, "jpg", out);
        return out.toByteArray();
    }

    private void setApproved(boolean approved) {
        List<Item> selection = list.getSelectedValuesList();
        if (selection.isEmpty()) {
            status.setText("Sélectionnez une ou plusieurs images.");
            return;
        }
        run("Mise à jour…", () -> {
            for (Item item : selection) {
                dao.setApproved(item.entry().id(), approved);
                AdminAudit.log(approved ? "WALLPAPER_APPROVED" : "WALLPAPER_UNAPPROVED",
                        "wallpaper", item.entry().name());
            }
            return selection.size() + " image(s) mise(s) à jour.";
        });
    }

    private void deleteSelection() {
        List<Item> selection = list.getSelectedValuesList();
        if (selection.isEmpty()) {
            status.setText("Sélectionnez une ou plusieurs images.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Supprimer " + selection.size() + " image(s) ?",
                "Confirmation", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        run("Suppression…", () -> {
            for (Item item : selection) {
                dao.delete(item.entry().id());
                AdminAudit.log("WALLPAPER_DELETED", "wallpaper", item.entry().name());
            }
            return selection.size() + " image(s) supprimée(s).";
        });
    }

    private void reload() {
        run("Chargement…", () -> " ");
    }

    private interface Task {
        String run() throws Exception;
    }

    /** Exécute l'action puis recharge la liste, sans bloquer l'interface. */
    private void run(String busy, Task task) {
        status.setText(busy);
        buttons.forEach(b -> b.setEnabled(false));
        new SwingWorker<List<Item>, Void>() {
            private String message;

            @Override
            protected List<Item> doInBackground() throws Exception {
                message = task.run();
                List<Item> items = new ArrayList<>();
                for (WallpaperDao.Entry entry : dao.findAll()) {
                    byte[] data = dao.loadImage(entry.id());
                    BufferedImage img = data == null ? null : ImageIO.read(new ByteArrayInputStream(data));
                    Icon icon = img == null ? null
                            : new ImageIcon(img.getScaledInstance(170, 96, Image.SCALE_SMOOTH));
                    items.add(new Item(entry, icon));
                }
                return items;
            }

            @Override
            protected void done() {
                buttons.forEach(b -> b.setEnabled(true));
                try {
                    List<Item> items = get();
                    model.clear();
                    items.forEach(model::addElement);
                    status.setText(message);
                } catch (Exception e) {
                    status.setText(" ");
                    JOptionPane.showMessageDialog(WallpaperManagementPanel.this,
                            "Erreur : " + e.getMessage()
                                    + "\nAvez-vous exécuté sql/admin_features.sql ?",
                            "Fonds d'écran", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }
}

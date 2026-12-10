package ma.tawkit.ui.admin;

import ma.tawkit.dao.ReciterDao;
import ma.tawkit.model.Reciter;
import ma.tawkit.ui.superadmin.SaUi;
import ma.tawkit.ui.superadmin.SaUi.Btn;
import ma.tawkit.ui.theme.Skin;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Gestion des récitateurs.
 * - statistiques, recherche instantanée, filtre de statut
 * - liste de cartes (Voir / Modifier / Supprimer)
 * - « Écouter un extrait » : lecture réelle d'un fichier audio
 * - fenêtres au même design que l'écran « Administrateurs »
 */
public class ReciterManagementPanel extends JPanel {

    // ===== Palette locale (cartes) =====
    private static final Color CARD      = new Color(30, 41, 70);
    private static final Color GREEN_BG  = new Color(20, 70, 55);
    private static final Color AMBER_BG  = new Color(80, 60, 20);
    private static final Color PLAY_BLUE = new Color(125, 170, 255);
    private static final Color GREY_BTN  = new Color(70, 84, 112);

    private enum Filter { TOUS, ACTIFS, INACTIFS }

    private final ReciterDao dao = new ReciterDao();

    private final SearchField search = new SearchField();
    private final JPanel list = new JPanel();
    private final JPanel stats = new JPanel(new GridLayout(1, 4, 14, 0));
    private final JLabel countBadge = SaUi.label(" ", Font.BOLD, 13, Skin.GREEN);
    private final JLabel flash = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);
    private final javax.swing.Timer flashTimer = new javax.swing.Timer(4500, e -> flash.setText(" "));

    private List<Reciter> all = new ArrayList<>();
    private Filter filter = Filter.TOUS;

    public ReciterManagementPanel() {

        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        flashTimer.setRepeats(false);

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(createHeader());
        top.add(Box.createVerticalStrut(14));
        stats.setOpaque(false);
        stats.setAlignmentX(LEFT_ALIGNMENT);
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        top.add(stats);
        top.add(Box.createVerticalStrut(14));
        top.add(createToolbar());
        top.add(Box.createVerticalStrut(14));
        top.add(createListHeader());
        add(top, BorderLayout.NORTH);

        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(list, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.putClientProperty("skin.skip", Boolean.TRUE);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        Skin.thinScrollBars(scroll);
        add(scroll, BorderLayout.CENTER);

        Btn addBtn = new Btn("+ Ajouter un récitateur", Skin.GREEN);
        Btn refresh = new Btn("Actualiser", GREY_BTN);
        addBtn.addActionListener(e -> addReciter());
        refresh.addActionListener(e -> {
            loadData();
            flash("Liste actualisée.", Skin.GREEN);
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        bottom.setOpaque(false);
        bottom.add(addBtn);
        bottom.add(refresh);
        add(bottom, BorderLayout.SOUTH);

        loadData();
    }

    // =====================================================================
    //  CONSTRUCTION
    // =====================================================================

    private JComponent createHeader() {
        JLabel title = SaUi.label("Gestion des récitateurs", Font.BOLD, 26, Skin.TEXT);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(title, BorderLayout.WEST);
        p.add(flash, BorderLayout.EAST);
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    private JComponent createToolbar() {

        search.getDocument().addDocumentListener(new SaUi.SimpleDocListener(() -> {
            render();
            search.repaint();
        }));

        Btn filterBtn = new Btn("Filtrer", Skin.BLUE);
        filterBtn.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            String[] labels = {"Tous", "Actifs", "Désactivés"};
            for (Filter f : Filter.values()) {
                JMenuItem item = new JMenuItem((filter == f ? "✓  " : "     ") + labels[f.ordinal()]);
                item.addActionListener(ev -> {
                    filter = f;
                    render();
                });
                menu.add(item);
            }
            menu.show(filterBtn, 0, filterBtn.getHeight());
        });

        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        p.add(search, BorderLayout.CENTER);
        p.add(filterBtn, BorderLayout.EAST);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return p;
    }

    private JComponent createListHeader() {
        JPanel h = new JPanel(new BorderLayout());
        h.setOpaque(false);
        h.setAlignmentX(LEFT_ALIGNMENT);
        h.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        h.add(SaUi.label("Liste des récitateurs", Font.BOLD, 17, Skin.TEXT), BorderLayout.WEST);
        h.add(countBadge, BorderLayout.EAST);
        return h;
    }

    private JPanel statCard(String label, String value, Color accent) {
        Skin.Card p = new Skin.Card(new BorderLayout(), CARD, Skin.BORDER, 18);
        JPanel in = new JPanel();
        in.setOpaque(false);
        in.setLayout(new BoxLayout(in, BoxLayout.Y_AXIS));
        in.setBorder(new EmptyBorder(14, 18, 14, 18));

        JLabel l = SaUi.label(label, Font.PLAIN, 14, Skin.MUTED);
        JLabel v = SaUi.label(value, Font.BOLD, 28, Skin.TEXT);
        JPanel bar = new JPanel();
        bar.setBackground(accent);
        bar.setPreferredSize(new Dimension(28, 3));
        bar.setMaximumSize(new Dimension(28, 3));
        l.setAlignmentX(LEFT_ALIGNMENT);
        v.setAlignmentX(LEFT_ALIGNMENT);
        bar.setAlignmentX(LEFT_ALIGNMENT);

        in.add(l);
        in.add(Box.createVerticalStrut(4));
        in.add(v);
        in.add(Box.createVerticalStrut(8));
        in.add(bar);
        p.add(in, BorderLayout.CENTER);
        return p;
    }

    private JPanel reciterCard(Reciter x) {

        Skin.Card card = new Skin.Card(new BorderLayout(0, 10), CARD, Skin.BORDER, 18) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        card.setBorder(new EmptyBorder(14, 16, 12, 16));
        card.setAlignmentX(LEFT_ALIGNMENT);

        // --- haut : avatar, nom, badge ---
        JPanel head = new JPanel(new BorderLayout(14, 0));
        head.setOpaque(false);

        JLabel avatar = new JLabel(initial(x.getName()), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(51, 70, 110));
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setPreferredSize(new Dimension(56, 56));
        avatar.setForeground(Skin.TEXT);
        avatar.setFont(Skin.font(Font.BOLD, 20));

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.add(Box.createVerticalGlue());
        texts.add(SaUi.label(x.getName(), Font.BOLD, 17, Skin.TEXT));
        texts.add(SaUi.label(shortUrl(x.getAudioBaseUrl()), Font.PLAIN, 14, Skin.MUTED));
        texts.add(Box.createVerticalGlue());

        JLabel badge = SaUi.label(x.isActive() ? "Actif" : "Désactivé", Font.BOLD, 13,
                x.isActive() ? Skin.GREEN : Skin.AMBER);
        Skin.Card badgeBox = new Skin.Card(new FlowLayout(FlowLayout.CENTER, 12, 4),
                x.isActive() ? GREEN_BG : AMBER_BG, x.isActive() ? GREEN_BG : AMBER_BG, 12);
        badgeBox.add(badge);
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        badgeWrap.setOpaque(false);
        badgeWrap.add(badgeBox);

        head.add(avatar, BorderLayout.WEST);
        head.add(texts, BorderLayout.CENTER);
        head.add(badgeWrap, BorderLayout.EAST);

        // --- bas : extrait + actions ---
        JButton play = linkButton("Écouter un extrait", PLAY_BLUE);
        play.setIcon(mediaIcon(false, PLAY_BLUE));
        play.setIconTextGap(8);
        play.addActionListener(e -> togglePlay(x.getAudioBaseUrl(), playing -> {
            play.setText(playing ? "Arrêter la lecture" : "Écouter un extrait");
            play.setIcon(mediaIcon(playing, PLAY_BLUE));
        }));

        JButton view = linkButton("Voir", new Color(96, 165, 250));
        JButton edit = linkButton("Modifier", new Color(96, 165, 250));
        JButton del = linkButton("Supprimer", Skin.DANGER);
        view.addActionListener(e -> showDetails(x));
        edit.addActionListener(e -> editReciter(x.getId()));
        del.addActionListener(e -> deleteReciter(x.getId(), x.getName()));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(view);
        actions.add(edit);
        actions.add(del);

        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        foot.add(play, BorderLayout.WEST);
        foot.add(actions, BorderLayout.EAST);

        JSeparator sep = new JSeparator();
        sep.setForeground(new Color(60, 75, 110));
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(sep, BorderLayout.NORTH);
        south.add(foot, BorderLayout.CENTER);

        card.add(head, BorderLayout.NORTH);
        card.add(south, BorderLayout.CENTER);
        return card;
    }

    // =====================================================================
    //  DONNÉES
    // =====================================================================

    private void loadData() {
        try {
            all = dao.findAll();
        } catch (SQLException e) {
            SaUi.message(this, "Erreur", "Chargement impossible : " + e.getMessage(), true);
            return;
        }
        render();
    }

    private void render() {

        long actifs = all.stream().filter(Reciter::isActive).count();
        long inactifs = all.size() - actifs;
        long sourates = actifs * 114;

        stats.removeAll();
        stats.add(statCard("Total récitateurs", String.valueOf(all.size()), Skin.BLUE));
        stats.add(statCard("Actifs", String.valueOf(actifs), Skin.GREEN));
        stats.add(statCard("Désactivés", String.valueOf(inactifs), Skin.AMBER));
        stats.add(statCard("Sourates disponibles", String.format("%,d", sourates), new Color(167, 139, 250)));

        String q = search.getText().trim().toLowerCase();
        list.removeAll();
        int shown = 0;
        for (Reciter x : all) {
            if (filter == Filter.ACTIFS && !x.isActive()) continue;
            if (filter == Filter.INACTIFS && x.isActive()) continue;
            if (!q.isEmpty() && !x.getName().toLowerCase().contains(q)) continue;
            list.add(reciterCard(x));
            list.add(Box.createVerticalStrut(10));
            shown++;
        }
        if (shown == 0) {
            JLabel empty = SaUi.label(all.isEmpty() ? "Aucun récitateur pour le moment."
                    : "Aucun résultat pour cette recherche.", Font.PLAIN, 14, Skin.MUTED);
            empty.setBorder(new EmptyBorder(20, 4, 0, 0));
            list.add(empty);
        }

        countBadge.setText(shown + (shown > 1 ? " récitateurs affichés" : " récitateur affiché"));
        stats.revalidate();
        stats.repaint();
        list.revalidate();
        list.repaint();
    }

    private void flash(String text, Color color) {
        flash.setForeground(color);
        flash.setText(text);
        flashTimer.restart();
    }

    // =====================================================================
    //  AJOUTER / MODIFIER / SUPPRIMER
    // =====================================================================

    private void addReciter() {
        if (reciterForm(null)) loadData();
    }

    private void editReciter(int id) {
        try {
            Reciter x = dao.findById(id);
            if (x == null) {
                SaUi.message(this, "Erreur", "Récitateur introuvable.", true);
                return;
            }
            if (reciterForm(x)) loadData();
        } catch (SQLException e) {
            SaUi.message(this, "Erreur", e.getMessage(), true);
        }
    }

    private void deleteReciter(int id, String name) {

        boolean yes = SaUi.confirm(this, "Supprimer le récitateur",
                "Voulez-vous vraiment supprimer « " + name + " » ?\nCette action est définitive.",
                "Supprimer", Skin.DANGER);
        if (!yes) return;

        try {
            dao.delete(id);
            AdminAudit.log("DELETE", "RECITER", "Suppression du réciteur : " + name);
            flash("Récitateur « " + name + " » supprimé.", Skin.AMBER);
            loadData();
        } catch (SQLException e) {
            SaUi.message(this, "Suppression impossible", e.getMessage(), true);
        }
    }

    /** Formulaire d'ajout (existing == null) ou de modification. Retourne true si enregistré. */
    private boolean reciterForm(Reciter existing) {

        boolean add = existing == null;

        SaUi.Field name = new SaUi.Field("ex. Mishary Alafasy", 24);
        SaUi.Field url = new SaUi.Field("ex. https://cdn.islamic.network/quran/audio/128/ar.alafasy/", 24);
        JCheckBox active = new JCheckBox("Récitateur actif (disponible dans l'application)",
                add || existing.isActive());
        active.setOpaque(false);
        active.setForeground(Skin.TEXT);
        active.setFont(Skin.font(Font.PLAIN, 13));
        active.setFocusPainted(false);
        active.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel nameErr = SaUi.errorLabel();
        JLabel urlErr = SaUi.errorLabel();

        if (!add) {
            name.setText(existing.getName());
            url.setText(existing.getAudioBaseUrl());
        }

        Btn test = new Btn("Écouter", GREY_BTN);
        test.setBorder(new EmptyBorder(8, 14, 8, 14));
        test.setToolTipText("Teste l'URL en jouant un court extrait");
        test.addActionListener(e -> togglePlay(normalizeBase(url.getText().trim()),
                playing -> test.setText(playing ? "Arrêter" : "Écouter")));

        JPanel urlRow = new JPanel(new BorderLayout(8, 0));
        urlRow.setOpaque(false);
        urlRow.add(url, BorderLayout.CENTER);
        urlRow.add(test, BorderLayout.EAST);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(SaUi.fieldBlock("Nom du récitateur", name, nameErr));
        form.add(SaUi.fieldBlock("URL de base audio", urlRow, urlErr));
        form.add(active);

        JLabel hint = SaUi.label("L'URL doit pointer vers un dossier contenant des fichiers numérotés (1.mp3, 2.mp3…).",
                Font.PLAIN, 11, Skin.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setBorder(new EmptyBorder(8, 2, 0, 0));
        form.add(hint);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(form, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this,
                add ? "Ajouter un récitateur" : "Modifier le récitateur",
                add ? "Il sera disponible pour la lecture audio du Coran." : "Récitateur n° " + existing.getId(),
                body, 520);

        Btn cancel = new Btn("Annuler", GREY_BTN);
        Btn ok = new Btn(add ? "Ajouter" : "Enregistrer", Skin.BLUE);
        body.add(SaUi.buttonRow(cancel, ok), BorderLayout.SOUTH);
        cancel.addActionListener(e -> dialog.dispose());
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                AudioPreview.stop();
            }
        });

        boolean[] touched = new boolean[2];
        boolean[] saved = {false};

        Runnable validate = () -> {
            String n = name.getText().trim();
            String u = url.getText().trim();
            String nErr = n.length() < 2 || n.length() > 60 ? "Le nom doit contenir entre 2 et 60 caractères." : null;
            String uErr = urlError(u);
            boolean showN = touched[0] || !n.isEmpty();
            boolean showU = touched[1] || !u.isEmpty();
            SaUi.showError(nameErr, showN ? nErr : null);
            SaUi.showError(urlErr, showU ? uErr : null);
            name.setError(showN && nErr != null);
            url.setError(showU && uErr != null);
            ok.setEnabled(nErr == null && uErr == null);
            test.setEnabled(uErr == null);
        };
        name.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        url.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));

        javax.swing.text.JTextComponent[] fields = {name, url};
        for (int i = 0; i < fields.length; i++) {
            int idx = i;
            fields[i].addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    touched[idx] = true;
                    validate.run();
                }
            });
        }

        ok.addActionListener(e -> {
            String n = name.getText().trim();
            String u = normalizeBase(url.getText().trim());
            try {
                if (add) {
                    Reciter x = new Reciter();
                    x.setName(n);
                    x.setAudioBaseUrl(u);
                    x.setActive(active.isSelected());
                    dao.insert(x);
                    AdminAudit.log("CREATE", "RECITER", "Ajout du réciteur : " + n);
                    flash("Récitateur « " + n + " » ajouté.", Skin.GREEN);
                } else {
                    existing.setName(n);
                    existing.setAudioBaseUrl(u);
                    existing.setActive(active.isSelected());
                    dao.update(existing);
                    AdminAudit.log("UPDATE", "RECITER", "Modification du réciteur : " + n);
                    flash("Récitateur « " + n + " » modifié.", Skin.GREEN);
                }
                saved[0] = true;
                dialog.dispose();
            } catch (SQLException ex) {
                SaUi.message(dialog, "Erreur", "Opération impossible : " + ex.getMessage(), true);
            }
        });

        validate.run();
        if (add) {
            nameErr.setText(" ");
            urlErr.setText(" ");
        }
        dialog.getRootPane().setDefaultButton(ok);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(name::requestFocusInWindow);
        dialog.setVisible(true);
        return saved[0];
    }

    // =====================================================================
    //  VOIR
    // =====================================================================

    private void showDetails(Reciter x) {

        JPanel row = new JPanel(new GridLayout(1, 2, 12, 0));
        row.setOpaque(false);
        row.add(infoBox("Nom", x.getName(), Skin.GOLD));
        row.add(infoBox("Statut", "●  " + (x.isActive() ? "Actif" : "Désactivé"),
                x.isActive() ? Skin.GREEN : Skin.AMBER));

        JPanel rows = new JPanel(new GridLayout(0, 1, 0, 10));
        rows.setOpaque(false);
        rows.add(row);
        rows.add(infoBox("URL de base audio", x.getAudioBaseUrl(), Skin.TEXT));
        rows.add(infoBox("Fichier utilisé pour l'extrait", sampleUrl(x.getAudioBaseUrl()), Skin.MUTED));

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(rows, BorderLayout.CENTER);

        JDialog dialog = SaUi.dialog(this, "Détails du récitateur",
                "Récitateur n° " + x.getId(), body, 600);

        Btn listen = new Btn("Écouter un extrait", Skin.TEAL);
        Btn close = new Btn("Fermer", Skin.BLUE);
        body.add(SaUi.buttonRow(listen, close), BorderLayout.SOUTH);

        listen.addActionListener(e -> togglePlay(x.getAudioBaseUrl(),
                playing -> listen.setText(playing ? "Arrêter la lecture" : "Écouter un extrait")));
        close.addActionListener(e -> dialog.dispose());
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                AudioPreview.stop();
            }
        });

        dialog.getRootPane().setDefaultButton(close);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static JComponent infoBox(String title, String value, Color valueColor) {
        Skin.Card c = new Skin.Card(new BorderLayout(), new Color(19, 29, 50), Skin.BORDER, 14);
        c.setBorder(new EmptyBorder(10, 14, 10, 14));
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        JLabel t = SaUi.label(title, Font.PLAIN, 11, Skin.MUTED);
        JLabel v = SaUi.label(value == null || value.isBlank() ? "—" : value, Font.BOLD, 13, valueColor);
        v.setBorder(new EmptyBorder(3, 0, 0, 0));
        t.setAlignmentX(LEFT_ALIGNMENT);
        v.setAlignmentX(LEFT_ALIGNMENT);
        box.add(t);
        box.add(v);
        c.add(box, BorderLayout.CENTER);
        return c;
    }

    // =====================================================================
    //  LECTURE AUDIO
    // =====================================================================

    /** Démarre ou arrête l'extrait. ui.accept(true) = en cours, ui.accept(false) = au repos. */
    private void togglePlay(String baseUrl, Consumer<Boolean> ui) {

        if (AudioPreview.isActive()) {
            AudioPreview.stop();
            return;
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            flash("Aucune URL audio renseignée.", Skin.AMBER);
            return;
        }

        ui.accept(true);
        AudioPreview.play(baseUrl,
                err -> SwingUtilities.invokeLater(() -> {
                    ui.accept(false);
                    SaUi.message(this, "Lecture impossible", err, true);
                }),
                () -> SwingUtilities.invokeLater(() -> ui.accept(false)));
    }

    private static String normalizeBase(String u) {
        return u.isEmpty() || u.endsWith("/") ? u : u + "/";
    }

    private static String sampleUrl(String base) {
        return base == null || base.isBlank() ? "" : normalizeBase(base.trim()) + AudioPreview.SAMPLE;
    }

    /**
     * Lecture d'un court fichier MP3.
     * - avec la bibliothèque JLayer : lecture directe dans l'application
     * - sans JLayer : le fichier est téléchargé puis ouvert avec le lecteur du système
     */
    private static final class AudioPreview {

        /** Fichier lu pour l'extrait : 1.mp3 = premier verset (Al-Fatiha). */
        static final String SAMPLE = "1.mp3";

        private static volatile Thread worker;
        private static volatile Object player;
        private static volatile boolean cancelled;

        static boolean isActive() {
            Thread t = worker;
            return t != null && t.isAlive();
        }

        static void stop() {
            cancelled = true;
            Object p = player;
            if (p != null) {
                try {
                    p.getClass().getMethod("close").invoke(p);
                } catch (Exception ignored) {
                }
            }
        }

        static void play(String base, Consumer<String> onError, Runnable onEnd) {
            cancelled = false;
            worker = new Thread(() -> {
                try {
                    String fileUrl = sampleUrl(base);
                    HttpURLConnection c = (HttpURLConnection) new URL(fileUrl).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(15000);
                    c.setRequestProperty("User-Agent", "Tawkit/2.0");

                    int code = c.getResponseCode();
                    if (code != 200) {
                        onError.accept("Fichier audio inaccessible (HTTP " + code + ").\n" + fileUrl
                                + "\n\nVérifiez l'URL de base : elle doit pointer vers un dossier "
                                + "contenant des fichiers numérotés (1.mp3, 2.mp3…).");
                        return;
                    }

                    Class<?> jlayer = null;
                    try {
                        jlayer = Class.forName("javazoom.jl.player.Player");
                    } catch (ClassNotFoundException ignored) {
                    }

                    if (jlayer != null) {
                        try (InputStream in = new BufferedInputStream(c.getInputStream())) {
                            Object p = jlayer.getConstructor(InputStream.class).newInstance(in);
                            player = p;
                            if (!cancelled) jlayer.getMethod("play").invoke(p);
                        }
                    } else {
                        File f = File.createTempFile("tawkit-extrait-", ".mp3");
                        f.deleteOnExit();
                        try (InputStream in = c.getInputStream()) {
                            Files.copy(in, f.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }
                        if (!cancelled) Desktop.getDesktop().open(f);
                    }
                } catch (Exception e) {
                    if (!cancelled) onError.accept("Lecture impossible : " + e.getMessage());
                } finally {
                    player = null;
                    onEnd.run();
                }
            }, "tawkit-audio");
            worker.setDaemon(true);
            worker.start();
        }
    }

    // =====================================================================
    //  UTILITAIRES
    // =====================================================================

    private static String urlError(String u) {
        if (u.isEmpty()) return "L'URL de base est obligatoire.";
        try {
            URI uri = new URI(u);
            String s = uri.getScheme();
            if (uri.getHost() == null || s == null
                    || !(s.equalsIgnoreCase("http") || s.equalsIgnoreCase("https"))) {
                return "URL invalide : elle doit commencer par https://";
            }
        } catch (URISyntaxException e) {
            return "URL invalide (espaces ou caractères interdits).";
        }
        return null;
    }

    private static String initial(String name) {
        return name == null || name.isBlank() ? "?" : name.substring(0, 1).toUpperCase();
    }

    private static String shortUrl(String url) {
        if (url == null || url.isBlank()) return "Aucune URL audio";
        try {
            String host = new URI(url).getHost();
            return host != null ? host : url;
        } catch (Exception e) {
            return url;
        }
    }

    private static JButton linkButton(String text, Color fg) {
        JButton b = new JButton(text);
        b.setForeground(fg);
        b.setFont(Skin.font(Font.PLAIN, 14));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(4, 6, 4, 6));
        return b;
    }

    /** Icône lecture (triangle) ou arrêt (carré), dessinée : aucun souci de police. */
    private static Icon mediaIcon(boolean stop, Color c) {
        return new Icon() {
            @Override
            public int getIconWidth() {
                return 14;
            }

            @Override
            public int getIconHeight() {
                return 14;
            }

            @Override
            public void paintIcon(Component comp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(c);
                if (stop) g2.fillRoundRect(x + 2, y + 2, 10, 10, 3, 3);
                else g2.fillPolygon(new int[]{x + 2, x + 2, x + 12}, new int[]{y + 1, y + 13, y + 7}, 3);
                g2.dispose();
            }
        };
    }

    /** Champ de recherche : loupe à gauche, croix pour effacer, Échap pour vider. */
    private static final class SearchField extends JTextField {

        private final String placeholder = "Rechercher un récitateur…";

        SearchField() {
            super(26);
            setOpaque(false);
            setForeground(Skin.TEXT);
            setCaretColor(Skin.GOLD);
            setFont(Skin.font(Font.PLAIN, 14));
            setBorder(new EmptyBorder(8, 36, 8, 32));
            setPreferredSize(new Dimension(360, 38));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!getText().isEmpty() && e.getX() > getWidth() - 30) {
                        setText("");
                        requestFocusInWindow();
                    }
                }
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    boolean onClear = !getText().isEmpty() && e.getX() > getWidth() - 30;
                    setCursor(Cursor.getPredefinedCursor(onClear ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
                }
            });
            getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clear");
            getActionMap().put("clear", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    setText("");
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(19, 29, 50));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.setColor(hasFocus() ? Skin.GOLD : Skin.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();

            super.paintComponent(g);

            Graphics2D gIcon = (Graphics2D) g.create();
            gIcon.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cy = getHeight() / 2;
            if (getText().isEmpty() && !isFocusOwner()) {
                gIcon.setColor(Skin.MUTED);
                gIcon.setFont(Skin.font(Font.PLAIN, 13));
                gIcon.drawString(placeholder, 36, cy + gIcon.getFontMetrics().getAscent() / 2 - 2);
            }
            gIcon.setColor(hasFocus() ? Skin.GOLD : Skin.MUTED);
            gIcon.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            gIcon.drawOval(13, cy - 8, 11, 11);
            gIcon.drawLine(22, cy + 1, 27, cy + 6);
            if (!getText().isEmpty()) {
                int x = getWidth() - 20;
                gIcon.setColor(Skin.MUTED);
                gIcon.drawLine(x - 4, cy - 4, x + 4, cy + 4);
                gIcon.drawLine(x - 4, cy + 4, x + 4, cy - 4);
            }
            gIcon.dispose();
        }
    }
}
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.AuditService;
import ma.tawkit.auth.PasswordHasher;
import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.AuditLogDao;
import ma.tawkit.model.AppUser;
import ma.tawkit.model.AuditLog;
import ma.tawkit.ui.superadmin.SaUi.Btn;
import ma.tawkit.ui.theme.Skin;
import ma.tawkit.utils.ValidationUtils;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Profil du super administrateur connecté (ouvert en cliquant sur son nom en bas du menu).
 *
 * Trois onglets :
 *  - Informations : identité, dates de connexion, modification du nom et de l'email
 *  - Sécurité     : changement du mot de passe (ancien mot de passe obligatoire)
 *  - Activité     : ses dernières actions
 */
public final class SuperAdminProfileDialog {

    private final AppUserDao userDao = new AppUserDao();
    private final AuditLogDao auditDao = new AuditLogDao();
    private final AuditService audit = new AuditService();

    private final Component owner;
    private final Runnable onChanged;

    private JDialog dialog;
    private JLabel nameLabel;
    private JLabel emailLabel;
    private AvatarBadge avatar;

    private SuperAdminProfileDialog(Component owner, Runnable onChanged) {
        this.owner = owner;
        this.onChanged = onChanged;
    }

    /** Ouvre le profil du super admin connecté. onChanged est appelé après une modification. */
    public static void open(Component owner, Runnable onChanged) {
        User cur = SessionManager.getCurrentUser();
        if (cur == null) return;
        new SuperAdminProfileDialog(owner, onChanged).show(cur);
    }

    // =====================================================================

    private void show(User cur) {

        AppUser me;
        List<LocalDateTime> logins;
        List<AuditLog> recent;
        int actions;

        try {
            me = userDao.findById(cur.id());
            if (me == null) throw new SQLException("Compte introuvable.");
            logins = auditDao.recentLogins(cur.id(), 2);
            recent = auditDao.findByUserId(cur.id(), 8);
            actions = auditDao.countByUserId(cur.id());
        } catch (SQLException ex) {
            SaUi.message(owner, "Erreur", "Profil indisponible : " + ex.getMessage(), true);
            return;
        }

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);

        // ----- identité -----
        avatar = new AvatarBadge(me.getUsername());
        nameLabel = SaUi.label(me.getUsername(), Font.BOLD, 20, Skin.TEXT);
        emailLabel = SaUi.label(me.getEmail(), Font.PLAIN, 13, Skin.MUTED);

        JLabel badge = SaUi.label("  SUPER ADMINISTRATEUR  ", Font.BOLD, 10, new Color(40, 30, 10));
        badge.setOpaque(true);
        badge.setBackground(Skin.GOLD);
        badge.putClientProperty("skin.skip", Boolean.TRUE);

        JPanel idTexts = new JPanel();
        idTexts.setOpaque(false);
        idTexts.setLayout(new BoxLayout(idTexts, BoxLayout.Y_AXIS));
        nameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        emailLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeRow.setOpaque(false);
        badgeRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        badgeRow.setBorder(new EmptyBorder(6, 0, 0, 0));
        badgeRow.add(badge);
        idTexts.add(nameLabel);
        idTexts.add(emailLabel);
        idTexts.add(badgeRow);

        JPanel identity = new JPanel(new BorderLayout(16, 0));
        identity.setOpaque(false);
        identity.add(avatar, BorderLayout.WEST);
        identity.add(idTexts, BorderLayout.CENTER);

        // ----- onglets -----
        CardLayout cards = new CardLayout();
        JPanel content = new JPanel(cards);
        content.setOpaque(false);
        content.add(infoTab(me, logins, actions), "info");
        content.add(securityTab(me), "security");
        content.add(activityTab(recent, actions), "activity");

        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tabs.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        tabs.add(tab("Informations", "info", cards, content, group, true));
        tabs.add(tab("Sécurité", "security", cards, content, group, false));
        tabs.add(tab("Activité", "activity", cards, content, group, false));

        JPanel north = new JPanel(new BorderLayout(0, 14));
        north.setOpaque(false);
        north.add(identity, BorderLayout.NORTH);
        north.add(tabs, BorderLayout.SOUTH);

        body.add(north, BorderLayout.NORTH);
        body.add(content, BorderLayout.CENTER);

        dialog = SaUi.dialog(owner, "Mon profil", "Compte connecté", body, 560);

        Btn close = new Btn("Fermer", Skin.BLUE);
        close.addActionListener(e -> dialog.dispose());
        body.add(SaUi.buttonRow(close), BorderLayout.SOUTH);

        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private JToggleButton tab(String text, String key, CardLayout cards, JPanel content, ButtonGroup g, boolean selected) {
        JToggleButton b = new JToggleButton(text) {
            @Override
            protected void paintComponent(Graphics gr) {
                Graphics2D g2 = (Graphics2D) gr.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isSelected() ? Skin.BLUE : Skin.FIELD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(gr);
            }
        };
        b.putClientProperty("skin.skip", Boolean.TRUE);
        b.setFont(Skin.font(Font.BOLD, 13));
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setForeground(Color.WHITE);
        b.setBorder(new EmptyBorder(8, 16, 8, 16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setSelected(selected);
        b.addActionListener(e -> cards.show(content, key));
        g.add(b);
        return b;
    }

    // =====================================================================
    //  ONGLET INFORMATIONS
    // =====================================================================

    private JComponent infoTab(AppUser me, List<LocalDateTime> logins, int actions) {

        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JPanel grid = new JPanel(new GridLayout(2, 2, 10, 10));
        grid.setOpaque(false);
        grid.add(infoBox("Membre depuis", me.getCreatedAt() == null ? "—" : me.getCreatedAt().format(SaUi.DATE)));
        grid.add(infoBox("Actions enregistrées", String.valueOf(actions)));
        grid.add(infoBox("Connexion actuelle", SaUi.dateTime(logins.isEmpty() ? null : logins.get(0), "—")));
        grid.add(infoBox("Connexion précédente",
                logins.size() < 2 ? "Première connexion" : SaUi.dateTime(logins.get(1), "—")));
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(grid);
        p.add(Box.createVerticalStrut(16));

        SaUi.Field username = new SaUi.Field(null, 20);
        SaUi.Field email = new SaUi.Field(null, 20);
        username.setText(me.getUsername());
        email.setText(me.getEmail());
        SaUi.limit(username, 20, true);
        SaUi.limit(email, ValidationUtils.EMAIL_MAX_LENGTH, true);
        JLabel usernameErr = SaUi.errorLabel();
        JLabel emailErr = SaUi.errorLabel();
        JLabel status = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);

        JPanel fields = new JPanel(new GridLayout(1, 2, 12, 0));
        fields.setOpaque(false);
        fields.add(SaUi.fieldBlock("Nom d'utilisateur", username, usernameErr));
        fields.add(SaUi.fieldBlock("Adresse email", email, emailErr));
        fields.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(fields);

        Btn save = new Btn("Enregistrer les modifications", Skin.BLUE);
        p.add(SaUi.actionRow(status, save));

        Runnable validate = () -> {
            String u = username.getText().trim();
            String m = email.getText().trim();
            String uErr = ValidationUtils.isValidUsername(u) ? null
                    : "3 à 20 caractères : lettres, chiffres ou _ uniquement.";
            String mErr = m.equalsIgnoreCase(me.getEmail()) ? null : ValidationUtils.emailError(m);
            SaUi.showError(usernameErr, uErr);
            SaUi.showError(emailErr, mErr);
            username.setError(uErr != null);
            email.setError(mErr != null);
            save.setEnabled(uErr == null && mErr == null
                    && (!u.equals(me.getUsername()) || !m.equals(me.getEmail())));
            status.setText(" ");
        };
        username.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        email.getDocument().addDocumentListener(new SaUi.SimpleDocListener(validate));
        validate.run();

        save.addActionListener(e -> {
            String u = username.getText().trim();
            String m = email.getText().trim();
            try {
                boolean bad = false;
                if (userDao.usernameExists(u, me.getId())) {
                    SaUi.showError(usernameErr, "Ce nom d'utilisateur est déjà utilisé.");
                    username.setError(true);
                    bad = true;
                }
                if (userDao.emailExists(m, me.getId())) {
                    SaUi.showError(emailErr, "Cette adresse email est déjà utilisée.");
                    email.setError(true);
                    bad = true;
                }
                if (bad) return;

                AppUser fresh = userDao.findById(me.getId());
                if (fresh == null) throw new SQLException("Compte introuvable.");
                fresh.setUsername(u);
                fresh.setEmail(m);
                userDao.update(fresh);
                audit.logCurrentUser("PROFILE_UPDATE", "app_user",
                        "Profil modifié : « " + me.getUsername() + " / " + me.getEmail()
                                + " » → « " + u + " / " + m + " »");

                User cur = SessionManager.getCurrentUser();
                if (cur != null) {
                    SessionManager.setCurrentUser(new User(cur.id(), u, m, cur.role(), cur.cityId(), cur.active()));
                }
                me.setUsername(u);
                me.setEmail(m);
                nameLabel.setText(u);
                emailLabel.setText(m);
                avatar.setLetter(u);
                validate.run();
                status.setForeground(Skin.GREEN);
                status.setText("Profil mis à jour ✓");
                if (onChanged != null) onChanged.run();
            } catch (SQLException ex) {
                status.setForeground(Skin.DANGER);
                status.setText(ex.getMessage());
            }
        });

        return p;
    }

    private static JComponent infoBox(String title, String value) {
        Skin.Card c = new Skin.Card(new BorderLayout(), new Color(19, 29, 50), Skin.BORDER, 14);
        c.setBorder(new EmptyBorder(10, 14, 10, 14));
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.add(SaUi.label(title, Font.PLAIN, 11, Skin.MUTED));
        JLabel v = SaUi.label(value, Font.BOLD, 14, Skin.GOLD);
        v.setBorder(new EmptyBorder(3, 0, 0, 0));
        box.add(v);
        c.add(box, BorderLayout.CENTER);
        return c;
    }

    // =====================================================================
    //  ONGLET SÉCURITÉ
    // =====================================================================

    private JComponent securityTab(AppUser me) {

        SaUi.PasswordBox oldPw = new SaUi.PasswordBox();
        SaUi.PasswordBox newPw = new SaUi.PasswordBox();
        SaUi.PasswordBox confirm = new SaUi.PasswordBox();
        SaUi.StrengthBar strength = new SaUi.StrengthBar();
        JLabel oldErr = SaUi.errorLabel();
        JLabel newErr = SaUi.errorLabel();
        JLabel confirmErr = SaUi.errorLabel();
        JLabel status = SaUi.label(" ", Font.BOLD, 12, Skin.GREEN);

        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(SaUi.fieldBlock("Mot de passe actuel", oldPw, oldErr));
        p.add(SaUi.fieldBlock("Nouveau mot de passe", newPw, newErr));
        JPanel sb = new JPanel(new BorderLayout());
        sb.setOpaque(false);
        sb.add(strength, BorderLayout.CENTER);
        sb.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(sb);
        p.add(SaUi.fieldBlock("Confirmer le nouveau mot de passe", confirm, confirmErr));

        String rule = ValidationUtils.PASSWORD_MIN_LENGTH == ValidationUtils.PASSWORD_MAX_LENGTH
                ? "exactement " + ValidationUtils.PASSWORD_MAX_LENGTH + " caractères"
                : ValidationUtils.PASSWORD_MIN_LENGTH + " à " + ValidationUtils.PASSWORD_MAX_LENGTH + " caractères";
        JLabel hint = SaUi.label("Nouveau mot de passe : " + rule + ", avec au moins une lettre et un chiffre.",
                Font.PLAIN, 11, Skin.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setBorder(new EmptyBorder(2, 2, 8, 0));
        p.add(hint);

        Btn change = new Btn("Changer le mot de passe", new Color(120, 90, 200));
        p.add(SaUi.actionRow(status, change));

        Runnable validate = () -> {
            String o = oldPw.getText();
            String n = newPw.getText();
            String c = confirm.getText();
            String nErr = ValidationUtils.passwordError(n);
            if (nErr == null && n.equals(o)) nErr = "Le nouveau mot de passe doit être différent de l'ancien.";
            String cErr = nErr == null && !n.equals(c) ? "Les deux mots de passe ne correspondent pas." : null;
            SaUi.showError(newErr, n.isEmpty() ? null : nErr);
            SaUi.showError(confirmErr, c.isEmpty() ? null : cErr);
            newPw.setError(!n.isEmpty() && nErr != null);
            confirm.setError(!c.isEmpty() && cErr != null);
            strength.update(n);
            change.setEnabled(!o.isEmpty() && nErr == null && cErr == null);
            status.setText(" ");
        };
        oldPw.onChange(validate);
        newPw.onChange(validate);
        confirm.onChange(validate);
        validate.run();

        change.addActionListener(e -> {
            try {
                var row2 = new ma.tawkit.auth.UserDao().findForLogin(me.getUsername());
                if (row2.isEmpty() || !PasswordHasher.verify(oldPw.getText(), row2.get().passwordHash())) {
                    SaUi.showError(oldErr, "Mot de passe actuel incorrect.");
                    oldPw.setError(true);
                    return;
                }
                oldPw.setError(false);
                SaUi.showError(oldErr, null);

                userDao.updatePassword(me.getId(), PasswordHasher.hash(newPw.getText()));
                audit.logCurrentUser("PASSWORD_CHANGED", "app_user", "Mot de passe modifié depuis le profil");

                oldPw.setText("");
                newPw.setText("");
                confirm.setText("");
                status.setForeground(Skin.GREEN);
                status.setText("Mot de passe modifié ✓");
            } catch (SQLException ex) {
                status.setForeground(Skin.DANGER);
                status.setText(ex.getMessage());
            }
        });

        return p;
    }

    // =====================================================================
    //  ONGLET ACTIVITÉ
    // =====================================================================

    private JComponent activityTab(List<AuditLog> recent, int total) {

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));

        if (recent.isEmpty()) {
            list.add(SaUi.label("Aucune activité enregistrée.", Font.PLAIN, 13, Skin.MUTED));
        }

        for (AuditLog l : recent) {
            Skin.Card c = new Skin.Card(new BorderLayout(10, 0), new Color(19, 29, 50), Skin.BORDER, 12);
            c.setBorder(new EmptyBorder(8, 14, 8, 14));
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));

            JPanel texts = new JPanel();
            texts.setOpaque(false);
            texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
            texts.add(SaUi.label(SaUi.actionLabel(l.getAction()), Font.BOLD, 13, Skin.TEXT));
            if (l.getDetails() != null && !l.getDetails().isBlank()) {
                String d = l.getDetails().length() > 70 ? l.getDetails().substring(0, 67) + "…" : l.getDetails();
                texts.add(SaUi.label(d, Font.PLAIN, 11, Skin.MUTED));
            }
            c.add(texts, BorderLayout.CENTER);
            c.add(SaUi.label(SaUi.dateTime(l.getCreatedAt(), ""), Font.PLAIN, 12, Skin.GOLD), BorderLayout.EAST);
            list.add(c);
            list.add(Box.createVerticalStrut(6));
        }

        JScrollPane sp = new JScrollPane(list);
        sp.putClientProperty("skin.skip", Boolean.TRUE);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setPreferredSize(new Dimension(480, 290));
        Skin.thinScrollBars(sp);

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.add(SaUi.label(Math.min(recent.size(), total) + " dernières actions sur " + total, Font.PLAIN, 12, Skin.MUTED),
                BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    // =====================================================================

    /** Pastille dorée avec l'initiale. */
    private static final class AvatarBadge extends JComponent {

        private String letter;

        AvatarBadge(String name) {
            setLetter(name);
            setPreferredSize(new Dimension(72, 72));
        }

        void setLetter(String name) {
            letter = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Skin.GOLD);
            g2.fillOval(0, 0, 70, 70);
            g2.setColor(new Color(40, 30, 10));
            g2.setFont(Skin.font(Font.BOLD, 30));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(letter, (71 - fm.stringWidth(letter)) / 2, (71 + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }
}

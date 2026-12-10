package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.database.DatabaseManager;
import ma.tawkit.model.NotificationItem;
import ma.tawkit.service.NotificationService;
import ma.tawkit.ui.admin.AdminAudit;
import ma.tawkit.ui.theme.Skin;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.File;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Centre de notifications (Super Admin) - interface redessinée.
 * La logique métier (envoi, programmation, brouillons, historique) est inchangée.
 *
 * Changements d'interface :
 *  - plus de JSplitPane ni de barres de défilement internes dans les cartes ;
 *  - toute la page défile (jamais de champs coupés) ;
 *  - cartes numérotées 1 / 2 / 3, champs alignés et pleine largeur ;
 *  - aperçu fidèle (image à bon ratio, badge de priorité coloré) ;
 *  - tableaux : lignes zébrées, statuts colorés, message si vide ;
 *  - bandeau « Modification en cours » quand un brouillon est chargé.
 */
public class NotificationCenterPanel extends JPanel {

    private static final DateTimeFormatter DT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Color CARD_BG = new Color(19, 29, 50, 235);
    private static final Color ROW_A = new Color(15, 23, 42);
    private static final Color ROW_B = new Color(19, 29, 52);

    private record LocationOption(Integer id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final NotificationService service = new NotificationService();

    private final SaUi.StatCard sentCard =
            new SaUi.StatCard("ENVOYÉES", "Notifications envoyées", Skin.BLUE);
    private final SaUi.StatCard scheduledCard =
            new SaUi.StatCard("PROGRAMMÉES", "Envois planifiés", Skin.AMBER);
    private final SaUi.StatCard draftsCard =
            new SaUi.StatCard("BROUILLONS", "En préparation", new Color(130, 145, 175));
    private final SaUi.StatCard recipientsCard =
            new SaUi.StatCard("DESTINATAIRES", "Total clients ciblés", Skin.GREEN);
    private final SaUi.StatCard readCard =
            new SaUi.StatCard("LUES", "Lectures enregistrées", Skin.GOLD);

    // Formulaire de création
    private final JComboBox<String> categoryCombo = new JComboBox<>(
            new String[]{"RELIGIEUSE", "CONTENU", "SYSTEME", "IMPORTANTE"});
    private final JComboBox<String> priorityCombo = new JComboBox<>(
            new String[]{"NORMALE", "IMPORTANTE", "URGENTE"});
    private final SaUi.Field titleField =
            new SaUi.Field("Ex. : Ramadan approche, Aïd Moubarak...", 26);
    private final JTextArea messageArea = new JTextArea(5, 26);
    private final SaUi.Field imageField =
            new SaUi.Field("Chemin fichier ou URL image (facultatif)", 20);
    private final SaUi.Btn browseImageBtn = new SaUi.Btn("Parcourir...", Skin.BLUE);
    private final SaUi.Field urlField =
            new SaUi.Field("Lien associé / action (facultatif)", 26);

    // Ciblage et planification
    private final JRadioButton targetAllRadio = new JRadioButton("Tous les utilisateurs", true);
    private final JRadioButton targetCountryRadio = new JRadioButton("Par pays");
    private final JRadioButton targetCityRadio = new JRadioButton("Par ville");
    private final JComboBox<LocationOption> countryCombo = new JComboBox<>();
    private final JComboBox<LocationOption> cityCombo = new JComboBox<>();

    private final JRadioButton sendNowRadio = new JRadioButton("Envoyer maintenant", true);
    private final JRadioButton scheduleRadio = new JRadioButton("Programmer pour :");
    private final SaUi.Field scheduleField =
            new SaUi.Field("AAAA-MM-JJ HH:MM", 16);

    // Aperçu en direct
    private final JLabel previewCategoryBadge = new JLabel("RELIGIEUSE");
    private final JLabel previewPriorityBadge = new JLabel("NORMALE");
    private final JLabel previewTitleLabel = new JLabel("Titre de la notification");
    private final JTextArea previewMessageArea = new JTextArea(3, 24);
    private final JLabel previewImageBox = new JLabel();
    private final JLabel previewTargetLabel = new JLabel("Cible : Tous les utilisateurs");
    private final JLabel previewMetaLabel = new JLabel("Envoi : Immédiat");

    // Bandeau d'édition
    private final JLabel editingBanner = new JLabel("");

    // Filtre et historique global
    private final JComboBox<String> statusFilterCombo = new JComboBox<>(
            new String[]{"TOUS", "DRAFT", "SCHEDULED", "SENT", "CANCELLED"});

    private final DefaultTableModel historyModel = new DefaultTableModel(
            new Object[]{
                    "ID", "Titre", "Catégorie", "Créée le",
                    "Envoi / Planif.", "Destinataires", "Statut", "Lues"
            }, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable historyTable = new EmptyAwareTable(historyModel, "Aucune notification à afficher");
    private final List<NotificationItem> displayedHistoryItems = new ArrayList<>();

    // Historique dédié aux brouillons
    private final DefaultTableModel draftsModel = new DefaultTableModel(
            new Object[]{"ID", "Titre", "Catégorie", "Cible", "Modifié / Créé le"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable draftsTable = new EmptyAwareTable(draftsModel, "Aucun brouillon");
    private final List<NotificationItem> draftItems = new ArrayList<>();

    private final List<NotificationItem> allItems = new ArrayList<>();
    private Integer editingNotificationId = null;

    public NotificationCenterPanel() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(14, 18, 12, 18));

        add(buildHeaderAndStats(), BorderLayout.NORTH);
        add(buildMainScroll(), BorderLayout.CENTER);

        styleComponents();
        wireListeners();
        loadLocations();
        refreshAll();
        updatePreview();
    }

    // ------------------------------------------------------------------
    //  Structure de la page
    // ------------------------------------------------------------------

    private JPanel buildHeaderAndStats() {
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = SaUi.label("Centre de notifications", Font.BOLD, 24, Skin.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = SaUi.label(
                "Envoyez, programmez et gérez les brouillons d'alertes pour les utilisateurs de Tawkit Salat",
                Font.PLAIN, 13, Skin.MUTED);
        subtitle.setBorder(new EmptyBorder(4, 0, 0, 0));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        titles.add(title);
        titles.add(subtitle);

        JPanel statsGrid = new JPanel(new GridLayout(1, 5, 12, 0));
        statsGrid.setOpaque(false);
        statsGrid.add(sentCard);
        statsGrid.add(scheduledCard);
        statsGrid.add(draftsCard);
        statsGrid.add(recipientsCard);
        statsGrid.add(readCard);

        top.add(titles, BorderLayout.NORTH);
        top.add(statsGrid, BorderLayout.CENTER);
        return top;
    }

    /** Toute la zone centrale défile verticalement : plus aucun champ n'est coupé. */
    private JScrollPane buildMainScroll() {
        ScrollPanel content = new ScrollPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JPanel topRow = new JPanel(new GridBagLayout());
        topRow.setOpaque(false);
        addColumn(topRow, buildComposeCard(), 0, 3, 1.25);
        addColumn(topRow, buildTargetAndScheduleCard(), 1, 3, 1.0);
        addColumn(topRow, buildPreviewCard(), 2, 3, 1.0);
        fixedHeight(topRow, 450);

        JPanel bar = buildActionButtonsBar();
        fixedHeight(bar, 52);

        JPanel bottomRow = new JPanel(new GridBagLayout());
        bottomRow.setOpaque(false);
        addColumn(bottomRow, buildHistoryCard(), 0, 2, 1.55);
        addColumn(bottomRow, buildDraftsHistoryCard(), 1, 2, 1.0);
        fixedHeight(bottomRow, 300);

        content.add(topRow);
        content.add(Box.createVerticalStrut(12));
        content.add(bar);
        content.add(Box.createVerticalStrut(12));
        content.add(bottomRow);
        content.add(Box.createVerticalStrut(6));

        JScrollPane scroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        Skin.thinScrollBars(scroll);
        return scroll;
    }

    private static void addColumn(JPanel row, JComponent comp, int col, int total, double weight) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = col;
        g.gridy = 0;
        g.weightx = weight;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(0, col == 0 ? 0 : 6, 0, col == total - 1 ? 0 : 6);
        row.add(comp, g);
    }

    private static void fixedHeight(JComponent c, int h) {
        c.setPreferredSize(new Dimension(0, h));
        c.setMinimumSize(new Dimension(0, h));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private static void addRow(JPanel form, JComponent c, int row, int top, int left) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;
        g.insets = new Insets(top, left, 0, 0);
        form.add(c, g);
    }

    private static void addFiller(JPanel form, int row) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = row;
        g.weighty = 1;
        g.fill = GridBagConstraints.VERTICAL;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        form.add(filler, g);
    }

    private Skin.Card newCard() {
        Skin.Card card = new Skin.Card(new BorderLayout(0, 12), CARD_BG, Skin.BORDER, 18);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        return card;
    }

    /** Titre de carte avec pastille d'étape (step peut être null). */
    private JPanel cardTitle(String step, String text) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        p.setOpaque(false);
        if (step != null) {
            JLabel badge = new JLabel(step, SwingConstants.CENTER);
            badge.setOpaque(true);
            badge.setBackground(Skin.BLUE);
            badge.setForeground(Color.WHITE);
            badge.setFont(Skin.font(Font.BOLD, 12));
            badge.setPreferredSize(new Dimension(24, 24));
            p.add(badge);
        }
        p.add(SaUi.label(text, Font.BOLD, 16, Skin.GOLD));
        return p;
    }

    private JPanel divider() {
        JPanel d = new JPanel();
        d.setBackground(Skin.BORDER);
        d.setPreferredSize(new Dimension(0, 1));
        return d;
    }

    private JPanel buildStackedTableHeader(JPanel titleRow, JPanel actions) {
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        header.add(titleRow);
        header.add(Box.createVerticalStrut(6));
        header.add(actions);
        return header;
    }

    // ------------------------------------------------------------------
    //  Cartes
    // ------------------------------------------------------------------

    private Skin.Card buildComposeCard() {
        Skin.Card card = newCard();
        card.add(cardTitle("1", "Créer une notification"), BorderLayout.NORTH);

        JPanel combos = new JPanel(new GridLayout(1, 2, 12, 0));
        combos.setOpaque(false);
        combos.add(SaUi.fieldBlock("Catégorie", categoryCombo, SaUi.errorLabel()));
        combos.add(SaUi.fieldBlock("Priorité", priorityCombo, SaUi.errorLabel()));

        messageArea.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane msgScroll = new JScrollPane(messageArea);
        msgScroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        msgScroll.setPreferredSize(new Dimension(220, 104));
        Skin.thinScrollBars(msgScroll);

        JPanel imageRow = new JPanel(new BorderLayout(8, 0));
        imageRow.setOpaque(false);
        imageRow.add(imageField, BorderLayout.CENTER);
        imageRow.add(browseImageBtn, BorderLayout.EAST);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, combos, 0, 0, 0);
        addRow(form, SaUi.fieldBlock("Titre *", titleField, SaUi.errorLabel()), 1, 6, 0);
        addRow(form, SaUi.fieldBlock("Message *", msgScroll, SaUi.errorLabel()), 2, 6, 0);
        addRow(form, SaUi.fieldBlock("Image facultative", imageRow, SaUi.errorLabel()), 3, 6, 0);
        addRow(form, SaUi.fieldBlock("Lien facultatif", urlField, SaUi.errorLabel()), 4, 6, 0);
        addFiller(form, 5);

        card.add(form, BorderLayout.CENTER);
        return card;
    }

    private Skin.Card buildTargetAndScheduleCard() {
        Skin.Card card = newCard();
        card.add(cardTitle("2", "Destinataires & planification"), BorderLayout.NORTH);

        ButtonGroup targetGroup = new ButtonGroup();
        targetGroup.add(targetAllRadio);
        targetGroup.add(targetCountryRadio);
        targetGroup.add(targetCityRadio);

        ButtonGroup schedGroup = new ButtonGroup();
        schedGroup.add(sendNowRadio);
        schedGroup.add(scheduleRadio);

        countryCombo.setPreferredSize(new Dimension(200, 34));
        cityCombo.setPreferredSize(new Dimension(200, 34));

        scheduleField.setText(LocalDateTime.now().plusHours(1).format(DT_FORMAT));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);

        int r = 0;
        addRow(form, SaUi.label("Ciblage des utilisateurs", Font.BOLD, 13, Skin.TEXT), r++, 0, 0);
        addRow(form, targetAllRadio, r++, 4, 0);
        addRow(form, targetCountryRadio, r++, 2, 0);
        addRow(form, countryCombo, r++, 2, 26);
        addRow(form, targetCityRadio, r++, 6, 0);
        addRow(form, cityCombo, r++, 2, 26);
        addRow(form, divider(), r++, 14, 0);
        addRow(form, SaUi.label("Envoi et programmation", Font.BOLD, 13, Skin.TEXT), r++, 12, 0);
        addRow(form, sendNowRadio, r++, 4, 0);
        addRow(form, scheduleRadio, r++, 2, 0);
        addRow(form, SaUi.fieldBlock("Date et heure (AAAA-MM-JJ HH:MM)", scheduleField, SaUi.errorLabel()),
                r++, 6, 26);
        addFiller(form, r);

        card.add(form, BorderLayout.CENTER);
        return card;
    }

    private Skin.Card buildPreviewCard() {
        Skin.Card card = newCard();
        card.add(cardTitle("3", "Aperçu avant envoi"), BorderLayout.NORTH);

        Skin.Card mock = new Skin.Card(new BorderLayout(0, 10), new Color(13, 21, 38), Skin.BLUE, 14);
        mock.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel badges = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        badges.setOpaque(false);
        previewCategoryBadge.setFont(Skin.font(Font.BOLD, 11));
        previewCategoryBadge.setForeground(Skin.GOLD);
        previewPriorityBadge.setFont(Skin.font(Font.BOLD, 11));
        previewPriorityBadge.setForeground(new Color(147, 197, 253));
        badges.add(previewCategoryBadge);
        badges.add(SaUi.label("•", Font.BOLD, 12, Skin.MUTED));
        badges.add(previewPriorityBadge);

        previewTitleLabel.setFont(Skin.font(Font.BOLD, 17));
        previewTitleLabel.setForeground(Skin.TEXT);

        previewMessageArea.setEditable(false);
        previewMessageArea.setOpaque(false);
        previewMessageArea.setLineWrap(true);
        previewMessageArea.setWrapStyleWord(true);
        previewMessageArea.setFont(Skin.font(Font.PLAIN, 13));
        previewMessageArea.setForeground(new Color(209, 219, 238));
        previewMessageArea.setBorder(null);

        previewImageBox.setHorizontalAlignment(SwingConstants.LEFT);
        previewImageBox.setVerticalAlignment(SwingConstants.CENTER);
        previewImageBox.setPreferredSize(new Dimension(200, 112));
        previewImageBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        previewImageBox.setVisible(false);

        JPanel textBlock = new JPanel();
        textBlock.setOpaque(false);
        textBlock.setLayout(new BoxLayout(textBlock, BoxLayout.Y_AXIS));
        previewTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewMessageArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewImageBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        textBlock.add(previewTitleLabel);
        textBlock.add(Box.createVerticalStrut(6));
        textBlock.add(previewMessageArea);
        textBlock.add(Box.createVerticalStrut(8));
        textBlock.add(previewImageBox);

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.setOpaque(false);
        body.add(badges, BorderLayout.NORTH);
        body.add(textBlock, BorderLayout.CENTER);

        JPanel footer = new JPanel();
        footer.setOpaque(false);
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        previewTargetLabel.setFont(Skin.font(Font.PLAIN, 12));
        previewTargetLabel.setForeground(Skin.MUTED);
        previewMetaLabel.setFont(Skin.font(Font.PLAIN, 12));
        previewMetaLabel.setForeground(Skin.MUTED);
        footer.add(divider());
        footer.add(Box.createVerticalStrut(8));
        footer.add(previewTargetLabel);
        footer.add(Box.createVerticalStrut(2));
        footer.add(previewMetaLabel);

        mock.add(body, BorderLayout.CENTER);
        mock.add(footer, BorderLayout.SOUTH);

        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);
        wrap.add(mock, BorderLayout.NORTH);
        wrap.add(SaUi.label("L'aperçu se met à jour pendant la saisie.", Font.ITALIC, 12, Skin.MUTED),
                BorderLayout.CENTER);

        card.add(wrap, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionButtonsBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        buttons.setOpaque(false);

        SaUi.Btn sendNowBtn = new SaUi.Btn("Envoyer maintenant", Skin.BLUE);
        SaUi.Btn scheduleBtn = new SaUi.Btn("Programmer l'envoi", Skin.AMBER);
        SaUi.Btn draftBtn = new SaUi.Btn("Enregistrer comme brouillon", new Color(55, 68, 96));
        SaUi.Btn clearBtn = new SaUi.Btn("Réinitialiser", new Color(40, 52, 76));

        for (SaUi.Btn b : List.of(sendNowBtn, scheduleBtn, draftBtn, clearBtn)) {
            b.setPreferredSize(new Dimension(b.getPreferredSize().width + 20, 42));
        }

        sendNowBtn.addActionListener(e -> handleSendNow());
        scheduleBtn.addActionListener(e -> handleSchedule());
        draftBtn.addActionListener(e -> handleSaveDraft());
        clearBtn.addActionListener(e -> clearForm());

        buttons.add(sendNowBtn);
        buttons.add(scheduleBtn);
        buttons.add(draftBtn);
        buttons.add(clearBtn);

        editingBanner.setFont(Skin.font(Font.BOLD, 12));
        editingBanner.setForeground(Skin.AMBER);

        bar.add(buttons, BorderLayout.WEST);
        bar.add(editingBanner, BorderLayout.CENTER);
        return bar;
    }

    private Skin.Card buildHistoryCard() {
        Skin.Card card = newCard();

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);

        statusFilterCombo.setPreferredSize(new Dimension(130, 32));
        SaUi.Btn detailsBtn = new SaUi.Btn("Détails", Skin.BLUE);
        SaUi.Btn editBtn = new SaUi.Btn("Modifier", Skin.AMBER);
        SaUi.Btn cancelBtn = new SaUi.Btn("Annuler", Skin.DANGER);
        SaUi.Btn refreshBtn = new SaUi.Btn("Actualiser", new Color(55, 68, 96));

        detailsBtn.addActionListener(e -> showSelectedDetails());
        editBtn.addActionListener(e -> loadItemIntoFormForEdit(getSelectedHistoryItem()));
        cancelBtn.addActionListener(e -> cancelSelectedScheduled());
        refreshBtn.addActionListener(e -> refreshAll());

        actions.add(statusFilterCombo);
        actions.add(detailsBtn);
        actions.add(editBtn);
        actions.add(cancelBtn);
        actions.add(refreshBtn);

        JScrollPane scroll = new JScrollPane(historyTable);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        Skin.thinScrollBars(scroll);

        card.add(buildStackedTableHeader(cardTitle(null, "Historique des notifications"), actions),
                BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private Skin.Card buildDraftsHistoryCard() {
        Skin.Card card = newCard();

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);

        SaUi.Btn editDraftBtn = new SaUi.Btn("Charger", Skin.AMBER);
        SaUi.Btn sendDraftBtn = new SaUi.Btn("Envoyer", Skin.BLUE);
        SaUi.Btn deleteDraftBtn = new SaUi.Btn("Supprimer", new Color(130, 45, 50));

        editDraftBtn.addActionListener(e -> loadItemIntoFormForEdit(getSelectedDraftItem()));
        sendDraftBtn.addActionListener(e -> sendSelectedDraftNow());
        deleteDraftBtn.addActionListener(e -> deleteDraftItem(getSelectedDraftItem()));

        actions.add(editDraftBtn);
        actions.add(sendDraftBtn);
        actions.add(deleteDraftBtn);

        JScrollPane scroll = new JScrollPane(draftsTable);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(Skin.BORDER, 1));
        Skin.thinScrollBars(scroll);

        card.add(buildStackedTableHeader(cardTitle(null, "Historique des brouillons"), actions),
                BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    // ------------------------------------------------------------------
    //  Style
    // ------------------------------------------------------------------

    private void styleComponents() {
        SaUi.styleCombo(categoryCombo);
        SaUi.styleCombo(priorityCombo);
        SaUi.styleCombo(countryCombo);
        SaUi.styleCombo(cityCombo);
        SaUi.styleCombo(statusFilterCombo);

        for (JRadioButton rb : List.of(targetAllRadio, targetCountryRadio, targetCityRadio, sendNowRadio, scheduleRadio)) {
            rb.setOpaque(false);
            rb.setForeground(Skin.TEXT);
            rb.setFont(Skin.font(Font.PLAIN, 13));
            rb.setFocusPainted(false);
        }

        countryCombo.setEnabled(false);
        cityCombo.setEnabled(false);
        scheduleField.setEnabled(false);

        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setFont(Skin.font(Font.PLAIN, 13));
        messageArea.setForeground(Skin.TEXT);
        messageArea.setBackground(new Color(15, 23, 42));
        messageArea.setCaretColor(Skin.GOLD);

        styleTable(historyTable, new int[]{0, 2, 3, 4, 5, 6, 7}, 6);
        setColumnWidths(historyTable, new int[]{45, 200, 110, 130, 130, 150, 100, 55});
        styleTable(draftsTable, new int[]{0, 2, 3, 4}, -1);
        setColumnWidths(draftsTable, new int[]{45, 170, 100, 130, 130});
    }

    private void styleTable(JTable table, int[] centeredCols, int statusCol) {
        table.setRowHeight(34);
        table.setFont(Skin.font(Font.PLAIN, 13));
        table.setForeground(Skin.TEXT);
        table.setBackground(ROW_A);
        table.setSelectionBackground(Skin.BLUE);
        table.setSelectionForeground(Color.WHITE);
        table.setGridColor(Skin.BORDER);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(Skin.font(Font.BOLD, 12));
        table.getTableHeader().setBackground(new Color(22, 34, 58));
        table.getTableHeader().setForeground(Skin.GOLD);
        table.getTableHeader().setPreferredSize(new Dimension(0, 36));

        for (int i = 0; i < table.getColumnCount(); i++) {
            boolean center = false;
            for (int c : centeredCols) {
                if (c == i) {
                    center = true;
                    break;
                }
            }
            table.getColumnModel().getColumn(i).setCellRenderer(new CellRenderer(center, i == statusCol));
        }
    }

    private void setColumnWidths(JTable table, int[] widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private static Color statusColor(String status) {
        switch (status.toUpperCase()) {
            case "SENT":
                return new Color(74, 222, 128);
            case "SCHEDULED":
                return new Color(251, 191, 36);
            case "CANCELLED":
                return new Color(248, 113, 113);
            case "DRAFT":
                return new Color(148, 163, 184);
            default:
                return Skin.TEXT;
        }
    }

    // ------------------------------------------------------------------
    //  Classes internes d'interface
    // ------------------------------------------------------------------

    /** Panneau qui épouse la largeur de la fenêtre et défile en hauteur. */
    private static class ScrollPanel extends JPanel implements Scrollable {
        ScrollPanel() {
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? visibleRect.height - 40 : visibleRect.width - 40;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** Tableau qui affiche un message quand il est vide. */
    private static class EmptyAwareTable extends JTable {
        private final String emptyText;

        EmptyAwareTable(TableModel model, String emptyText) {
            super(model);
            this.emptyText = emptyText;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getRowCount() == 0) {
                g.setColor(Skin.MUTED);
                g.setFont(Skin.font(Font.ITALIC, 13));
                FontMetrics fm = g.getFontMetrics();
                int x = Math.max(8, (getWidth() - fm.stringWidth(emptyText)) / 2);
                int y = Math.max(fm.getHeight() + 16, getHeight() / 2);
                g.drawString(emptyText, x, y);
            }
        }
    }

    /** Lignes zébrées, marges internes et statuts colorés. */
    private static class CellRenderer extends DefaultTableCellRenderer {
        private final boolean center;
        private final boolean status;

        CellRenderer(boolean center, boolean status) {
            this.center = center;
            this.status = status;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setHorizontalAlignment(center ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(table.getFont());
            if (!isSelected) {
                setBackground(row % 2 == 0 ? ROW_A : ROW_B);
                setForeground(Skin.TEXT);
                if (status && value != null) {
                    setFont(table.getFont().deriveFont(Font.BOLD));
                    setForeground(statusColor(value.toString()));
                }
            }
            return this;
        }
    }

    // ------------------------------------------------------------------
    //  Écouteurs et données (logique inchangée)
    // ------------------------------------------------------------------

    private void wireListeners() {
        SaUi.SimpleDocListener docListener = new SaUi.SimpleDocListener(this::updatePreview);
        titleField.getDocument().addDocumentListener(docListener);
        messageArea.getDocument().addDocumentListener(docListener);
        imageField.getDocument().addDocumentListener(docListener);
        scheduleField.getDocument().addDocumentListener(docListener);

        browseImageBtn.addActionListener(e -> chooseImageFile());

        categoryCombo.addActionListener(e -> updatePreview());
        priorityCombo.addActionListener(e -> updatePreview());
        countryCombo.addActionListener(e -> updatePreview());
        cityCombo.addActionListener(e -> updatePreview());
        statusFilterCombo.addActionListener(e -> rebuildTables());

        targetAllRadio.addActionListener(e -> {
            countryCombo.setEnabled(false);
            cityCombo.setEnabled(false);
            updatePreview();
        });
        targetCountryRadio.addActionListener(e -> {
            countryCombo.setEnabled(true);
            cityCombo.setEnabled(false);
            updatePreview();
        });
        targetCityRadio.addActionListener(e -> {
            countryCombo.setEnabled(false);
            cityCombo.setEnabled(true);
            updatePreview();
        });

        sendNowRadio.addActionListener(e -> {
            scheduleField.setEnabled(false);
            updatePreview();
        });
        scheduleRadio.addActionListener(e -> {
            scheduleField.setEnabled(true);
            updatePreview();
        });
    }

    private void chooseImageFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choisir une image pour la notification");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Images (PNG, JPG, JPEG, GIF)", "png", "jpg", "jpeg", "gif"));
        int res = chooser.showOpenDialog(this);
        if (res == JFileChooser.APPROVE_OPTION && chooser.getSelectedFile() != null) {
            imageField.setText(chooser.getSelectedFile().getAbsolutePath());
            updatePreview();
        }
    }

    private void loadLocations() {
        countryCombo.removeAllItems();
        cityCombo.removeAllItems();

        try (Connection conn = DatabaseManager.getConnection()) {
            loadLocationTable(conn, "public.country", countryCombo);
            loadLocationTable(conn, "public.city", cityCombo);
        } catch (SQLException ignored) {
        }

        if (countryCombo.getItemCount() == 0) {
            countryCombo.addItem(new LocationOption(null, "Aucun pays disponible"));
        }
        if (cityCombo.getItemCount() == 0) {
            cityCombo.addItem(new LocationOption(null, "Aucune ville disponible"));
        }
    }

    private void loadLocationTable(Connection conn, String tableName, JComboBox<LocationOption> combo) throws SQLException {
        String sql = "SELECT * FROM " + tableName + " ORDER BY 1";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData md = rs.getMetaData();
            String labelCol = null;
            for (int i = 1; i <= md.getColumnCount(); i++) {
                String col = md.getColumnName(i).toLowerCase();
                if (col.equals("name_fr") || col.equals("name") || col.equals("nom") || col.equals("libelle")) {
                    labelCol = md.getColumnName(i);
                    break;
                }
            }
            if (labelCol == null && md.getColumnCount() >= 2) {
                labelCol = md.getColumnName(2);
            }
            while (rs.next()) {
                int id = rs.getInt(1);
                String name = labelCol != null ? rs.getString(labelCol) : ("#" + id);
                combo.addItem(new LocationOption(id, name));
            }
        }
    }

    private void updateEditingBanner() {
        if (editingNotificationId != null) {
            editingBanner.setText("Modification en cours : notification #" + editingNotificationId);
        } else {
            editingBanner.setText("");
        }
    }

    private void updatePreview() {
        String cat = String.valueOf(categoryCombo.getSelectedItem());
        String prio = String.valueOf(priorityCombo.getSelectedItem());
        String t = titleField.getText().trim();
        String m = messageArea.getText().trim();
        String imgPath = imageField.getText().trim();

        previewCategoryBadge.setText(cat);
        previewPriorityBadge.setText(prio);
        if ("URGENTE".equalsIgnoreCase(prio)) {
            previewPriorityBadge.setForeground(new Color(248, 113, 113));
        } else if ("IMPORTANTE".equalsIgnoreCase(prio)) {
            previewPriorityBadge.setForeground(new Color(251, 191, 36));
        } else {
            previewPriorityBadge.setForeground(new Color(147, 197, 253));
        }
        previewTitleLabel.setText(t.isEmpty() ? "Titre de la notification" : t);
        previewMessageArea.setText(m.isEmpty() ? "Contenu du message destiné aux clients Tawkit Salat..." : m);

        updatePreviewImage(imgPath);

        String targetDesc;
        if (targetCountryRadio.isSelected()) {
            LocationOption opt = (LocationOption) countryCombo.getSelectedItem();
            targetDesc = "Pays : " + (opt != null ? opt.label() : "Non sélectionné");
        } else if (targetCityRadio.isSelected()) {
            LocationOption opt = (LocationOption) cityCombo.getSelectedItem();
            targetDesc = "Ville : " + (opt != null ? opt.label() : "Non sélectionnée");
        } else {
            targetDesc = "Tous les utilisateurs";
        }
        previewTargetLabel.setText("Cible : " + targetDesc);

        if (scheduleRadio.isSelected()) {
            previewMetaLabel.setText("Envoi programmé : " + scheduleField.getText().trim());
        } else {
            previewMetaLabel.setText("Envoi : Immédiat");
        }

        updateEditingBanner();
    }

    private void updatePreviewImage(String path) {
        if (path.isEmpty()) {
            previewImageBox.setVisible(false);
            previewImageBox.setIcon(null);
            previewImageBox.setText("");
            return;
        }

        ImageIcon rawIcon = null;
        try {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                rawIcon = new ImageIcon(f.getAbsolutePath());
            } else if (path.startsWith("http://") || path.startsWith("https://")) {
                rawIcon = new ImageIcon(new URL(path));
            }
        } catch (Exception ignored) {
            rawIcon = null;
        }

        previewImageBox.setVisible(true);
        if (rawIcon != null && rawIcon.getIconWidth() > 0 && rawIcon.getIconHeight() > 0) {
            // Mise à l'échelle en conservant le ratio (plus de déformation)
            double ratio = Math.min(Math.min(280.0 / rawIcon.getIconWidth(),
                    110.0 / rawIcon.getIconHeight()), 1.0);
            int w = Math.max(1, (int) (rawIcon.getIconWidth() * ratio));
            int h = Math.max(1, (int) (rawIcon.getIconHeight() * ratio));
            Image scaled = rawIcon.getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH);
            previewImageBox.setIcon(new ImageIcon(scaled));
            previewImageBox.setText("");
        } else {
            previewImageBox.setIcon(null);
            previewImageBox.setFont(Skin.font(Font.ITALIC, 12));
            previewImageBox.setForeground(Skin.MUTED);
            previewImageBox.setText("Image : " + path);
        }
    }

    private NotificationItem buildItemFromForm() {
        NotificationItem item = new NotificationItem();
        if (editingNotificationId != null) {
            item.setId(editingNotificationId);
        }
        item.setTitle(titleField.getText().trim());
        item.setMessage(messageArea.getText().trim());
        item.setCategory(String.valueOf(categoryCombo.getSelectedItem()));
        item.setPriority(String.valueOf(priorityCombo.getSelectedItem()));
        item.setImageUrl(blankToNull(imageField.getText()));
        item.setTargetUrl(blankToNull(urlField.getText()));

        if (targetCountryRadio.isSelected()) {
            LocationOption opt = (LocationOption) countryCombo.getSelectedItem();
            if (opt == null || opt.id() == null) {
                throw new IllegalArgumentException("Veuillez sélectionner un pays valide.");
            }
            item.setTargetType("COUNTRY");
            item.setTargetCountryId(opt.id());
            item.setTargetCityId(null);
        } else if (targetCityRadio.isSelected()) {
            LocationOption opt = (LocationOption) cityCombo.getSelectedItem();
            if (opt == null || opt.id() == null) {
                throw new IllegalArgumentException("Veuillez sélectionner une ville valide.");
            }
            item.setTargetType("CITY");
            item.setTargetCityId(opt.id());
            item.setTargetCountryId(null);
        } else {
            item.setTargetType("ALL");
            item.setTargetCountryId(null);
            item.setTargetCityId(null);
        }

        var current = SessionManager.getCurrentUser();
        item.setCreatedBy(current != null ? current.id() : null);
        return item;
    }

    private LocalDateTime parseScheduleDateTime() {
        String raw = scheduleField.getText().trim();
        try {
            return LocalDateTime.parse(raw, DT_FORMAT);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(
                    "Format de date/heure invalide. Utilisez AAAA-MM-JJ HH:MM (ex. 2026-12-10 09:30).");
        }
    }

    private void handleSendNow() {
        try {
            NotificationItem item = buildItemFromForm();
            int id = service.sendNow(item);
            AdminAudit.log("CREATE", "NOTIFICATION", "Envoi immédiat notification #" + id + " : " + item.getTitle());
            clearForm();
            refreshAll();
            SaUi.message(this, "Succès", "Notification #" + id + " envoyée aux destinataires ciblés.", false);
        } catch (Exception ex) {
            SaUi.message(this, "Erreur d'envoi", ex.getMessage(), true);
        }
    }

    private void handleSchedule() {
        try {
            NotificationItem item = buildItemFromForm();
            LocalDateTime sched = parseScheduleDateTime();
            int id = service.scheduleNotification(item, sched);
            AdminAudit.log("UPDATE", "NOTIFICATION", "Programmation notification #" + id + " pour " + sched.format(DT_FORMAT));
            clearForm();
            refreshAll();
            SaUi.message(this, "Programmé", "Notification #" + id + " programmée pour " + sched.format(DT_FORMAT) + ".", false);
        } catch (Exception ex) {
            SaUi.message(this, "Erreur de programmation", ex.getMessage(), true);
        }
    }

    private void handleSaveDraft() {
        try {
            NotificationItem item = buildItemFromForm();
            int id = service.saveDraft(item);
            AdminAudit.log("CREATE", "NOTIFICATION", "Brouillon notification #" + id + " : " + item.getTitle());
            clearForm();
            refreshAll();
            SaUi.message(this, "Brouillon enregistré", "Notification #" + id + " enregistrée dans l'historique des brouillons.", false);
        } catch (Exception ex) {
            SaUi.message(this, "Erreur brouillon", ex.getMessage(), true);
        }
    }

    private NotificationItem getSelectedHistoryItem() {
        int viewRow = historyTable.getSelectedRow();
        if (viewRow < 0) {
            SaUi.message(this, "Sélection requise", "Veuillez sélectionner une notification dans l'historique.", false);
            return null;
        }
        int modelRow = historyTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= displayedHistoryItems.size()) {
            return null;
        }
        return displayedHistoryItems.get(modelRow);
    }

    private NotificationItem getSelectedDraftItem() {
        int viewRow = draftsTable.getSelectedRow();
        if (viewRow < 0) {
            SaUi.message(this, "Sélection requise", "Veuillez sélectionner un brouillon dans l'historique des brouillons.", false);
            return null;
        }
        int modelRow = draftsTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= draftItems.size()) {
            return null;
        }
        return draftItems.get(modelRow);
    }

    private void showSelectedDetails() {
        NotificationItem item = getSelectedHistoryItem();
        if (item == null) return;

        String info = "ID : " + item.getId()
                + "\nTitre : " + item.getTitle()
                + "\nCatégorie : " + item.getCategory()
                + "\nPriorité : " + item.getPriority()
                + "\nStatut : " + item.getStatus()
                + "\nDestinataires : " + item.getTargetLabel() + " (" + item.getRecipientCount() + ")"
                + "\nLues : " + item.getReadCount()
                + "\nCréée le : " + formatDt(item.getCreatedAt())
                + "\nProgrammée le : " + formatDt(item.getScheduledAt())
                + "\nEnvoyée le : " + formatDt(item.getSentAt())
                + (item.getImageUrl() != null ? "\nImage : " + item.getImageUrl() : "")
                + (item.getTargetUrl() != null ? "\nLien : " + item.getTargetUrl() : "")
                + "\n\nMessage :\n" + item.getMessage();

        SaUi.message(this, "Détails de la notification #" + item.getId(), info, false);
    }

    private void loadItemIntoFormForEdit(NotificationItem item) {
        if (item == null) return;

        if (!"DRAFT".equalsIgnoreCase(item.getStatus()) && !"SCHEDULED".equalsIgnoreCase(item.getStatus())) {
            SaUi.message(this, "Modification impossible",
                    "Seuls les brouillons (DRAFT) ou notifications programmées (SCHEDULED) peuvent être modifiés.", false);
            return;
        }

        editingNotificationId = item.getId();
        titleField.setText(nullToEmpty(item.getTitle()));
        messageArea.setText(nullToEmpty(item.getMessage()));
        categoryCombo.setSelectedItem(item.getCategory());
        priorityCombo.setSelectedItem(item.getPriority());
        imageField.setText(nullToEmpty(item.getImageUrl()));
        urlField.setText(nullToEmpty(item.getTargetUrl()));

        if ("COUNTRY".equalsIgnoreCase(item.getTargetType())) {
            targetCountryRadio.setSelected(true);
            countryCombo.setEnabled(true);
            cityCombo.setEnabled(false);
            selectOptionById(countryCombo, item.getTargetCountryId());
        } else if ("CITY".equalsIgnoreCase(item.getTargetType())) {
            targetCityRadio.setSelected(true);
            countryCombo.setEnabled(false);
            cityCombo.setEnabled(true);
            selectOptionById(cityCombo, item.getTargetCityId());
        } else {
            targetAllRadio.setSelected(true);
            countryCombo.setEnabled(false);
            cityCombo.setEnabled(false);
        }

        if ("SCHEDULED".equalsIgnoreCase(item.getStatus()) && item.getScheduledAt() != null) {
            scheduleRadio.setSelected(true);
            scheduleField.setEnabled(true);
            scheduleField.setText(item.getScheduledAt().format(DT_FORMAT));
        } else {
            sendNowRadio.setSelected(true);
            scheduleField.setEnabled(false);
        }

        updatePreview();
    }

    private void sendSelectedDraftNow() {
        NotificationItem draft = getSelectedDraftItem();
        if (draft == null) return;

        if (!SaUi.confirm(this, "Envoyer le brouillon",
                "Envoyer immédiatement le brouillon #" + draft.getId() + " (« " + draft.getTitle() + " ») ?",
                "Envoyer", Skin.BLUE)) {
            return;
        }

        try {
            int id = service.sendNow(draft);
            AdminAudit.log("CREATE", "NOTIFICATION", "Envoi brouillon #" + id + " : " + draft.getTitle());
            if (editingNotificationId != null && editingNotificationId.equals(draft.getId())) {
                editingNotificationId = null;
                updateEditingBanner();
            }
            refreshAll();
            SaUi.message(this, "Envoyé", "Le brouillon #" + id + " a bien été envoyé.", false);
        } catch (Exception ex) {
            SaUi.message(this, "Erreur d'envoi", ex.getMessage(), true);
        }
    }

    private void cancelSelectedScheduled() {
        NotificationItem item = getSelectedHistoryItem();
        if (item == null) return;

        if (!"SCHEDULED".equalsIgnoreCase(item.getStatus())) {
            SaUi.message(this, "Action impossible",
                    "Seules les notifications programmées (SCHEDULED) peuvent être annulées.", false);
            return;
        }

        if (!SaUi.confirm(this, "Annuler l'envoi programmé",
                "Annuler la notification programmée #" + item.getId() + " (« " + item.getTitle() + " ») ?",
                "Annuler l'envoi", Skin.DANGER)) {
            return;
        }

        try {
            if (service.cancelScheduled(item.getId())) {
                AdminAudit.log("UPDATE", "NOTIFICATION", "Annulation notification programmée #" + item.getId());
                refreshAll();
                SaUi.message(this, "Annulée", "La notification programmée a été annulée.", false);
            }
        } catch (Exception ex) {
            SaUi.message(this, "Erreur", ex.getMessage(), true);
        }
    }

    private void deleteDraftItem(NotificationItem item) {
        if (item == null) return;

        if (!"DRAFT".equalsIgnoreCase(item.getStatus())) {
            SaUi.message(this, "Action impossible",
                    "Seuls les brouillons (DRAFT) peuvent être supprimés.", false);
            return;
        }

        if (!SaUi.confirm(this, "Supprimer le brouillon",
                "Supprimer définitivement le brouillon #" + item.getId() + " (« " + item.getTitle() + " ») ?",
                "Supprimer", Skin.DANGER)) {
            return;
        }

        try {
            if (service.deleteDraft(item.getId())) {
                AdminAudit.log("DELETE", "NOTIFICATION", "Suppression brouillon #" + item.getId());
                if (editingNotificationId != null && editingNotificationId.equals(item.getId())) {
                    editingNotificationId = null;
                    updateEditingBanner();
                }
                refreshAll();
                SaUi.message(this, "Supprimé", "Le brouillon a été supprimé.", false);
            }
        } catch (Exception ex) {
            SaUi.message(this, "Erreur", ex.getMessage(), true);
        }
    }

    private void clearForm() {
        editingNotificationId = null;
        titleField.setText("");
        messageArea.setText("");
        imageField.setText("");
        urlField.setText("");
        categoryCombo.setSelectedIndex(0);
        priorityCombo.setSelectedIndex(0);
        targetAllRadio.setSelected(true);
        countryCombo.setEnabled(false);
        cityCombo.setEnabled(false);
        sendNowRadio.setSelected(true);
        scheduleField.setEnabled(false);
        scheduleField.setText(LocalDateTime.now().plusHours(1).format(DT_FORMAT));
        updatePreview();
    }

    private void refreshAll() {
        try {
            service.processDueScheduledNotifications();
            var stats = service.getStats();
            sentCard.setValue(stats.sentCount());
            scheduledCard.setValue(stats.scheduledCount());
            draftsCard.setValue(stats.draftCount());
            recipientsCard.setValue(stats.totalRecipients());
            readCard.setValue(stats.totalReadCount());

            allItems.clear();
            allItems.addAll(service.listAllNotifications());
            rebuildTables();
        } catch (Exception ex) {
            SaUi.message(this, "Erreur de chargement", ex.getMessage(), true);
        }
    }

    private void rebuildTables() {
        String selectedStatus = String.valueOf(statusFilterCombo.getSelectedItem());

        displayedHistoryItems.clear();
        historyModel.setRowCount(0);

        draftItems.clear();
        draftsModel.setRowCount(0);

        for (NotificationItem item : allItems) {
            if ("DRAFT".equalsIgnoreCase(item.getStatus())) {
                draftItems.add(item);
                draftsModel.addRow(new Object[]{
                        item.getId(),
                        item.getTitle(),
                        item.getCategory(),
                        item.getTargetLabel(),
                        formatDt(item.getCreatedAt())
                });
            }

            if ("TOUS".equalsIgnoreCase(selectedStatus) || selectedStatus.equalsIgnoreCase(item.getStatus())) {
                displayedHistoryItems.add(item);
                String sendDate = item.getSentAt() != null
                        ? formatDt(item.getSentAt())
                        : formatDt(item.getScheduledAt());

                historyModel.addRow(new Object[]{
                        item.getId(),
                        item.getTitle(),
                        item.getCategory(),
                        formatDt(item.getCreatedAt()),
                        sendDate,
                        item.getTargetLabel(),
                        item.getStatus(),
                        item.getReadCount()
                });
            }
        }
    }

    private void selectOptionById(JComboBox<LocationOption> combo, Integer id) {
        if (id == null) return;
        for (int i = 0; i < combo.getItemCount(); i++) {
            LocationOption opt = combo.getItemAt(i);
            if (opt != null && id.equals(opt.id())) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private String formatDt(LocalDateTime dt) {
        return dt == null ? "-" : dt.format(DT_FORMAT);
    }

    private String blankToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
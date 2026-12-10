
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.AppUserDao;
import ma.tawkit.dao.NationalMessageDao;
import ma.tawkit.model.AppUser;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class NationalMessagingPanel extends JPanel {

    private final NationalMessageDao messageDao = new NationalMessageDao();
    private final AppUserDao userDao = new AppUserDao();

    private final DefaultListModel<String> recipientModel =
            new DefaultListModel<>();

    private final JList<String> recipientList =
            new JList<>(recipientModel);

    private final List<AppUser> administrators = new ArrayList<>();

    private final JTextField subjectField = new JTextField();
    private final JTextArea bodyArea = new JTextArea(8, 30);

    private final DefaultTableModelWrapper sentModel =
            new DefaultTableModelWrapper();

    private final JTable sentTable = new JTable(sentModel);

    public NationalMessagingPanel() {

        setLayout(new BorderLayout(15, 15));
        setBorder(new EmptyBorder(20, 20, 20, 20));
        setBackground(new Color(245, 247, 250));

        add(createTitle(), BorderLayout.NORTH);
        add(createMainContent(), BorderLayout.CENTER);

        loadAdministrators();
        loadSentMessages();
    }

    private JPanel createTitle() {

        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        JLabel title = new JLabel("Messagerie nationale");
        title.setFont(new Font("Arial", Font.BOLD, 24));

        JLabel subtitle = new JLabel(
                "Envoyer des messages aux administrateurs"
        );
        subtitle.setForeground(Color.GRAY);

        JPanel texts = new JPanel(new GridLayout(2, 1, 0, 5));
        texts.setOpaque(false);
        texts.add(title);
        texts.add(subtitle);

        panel.add(texts, BorderLayout.WEST);

        return panel;
    }

    private JPanel createMainContent() {

        JPanel main = new JPanel(new GridLayout(1, 2, 15, 0));
        main.setOpaque(false);

        main.add(createComposePanel());
        main.add(createSentPanel());

        return main;
    }

    private JPanel createComposePanel() {

        JPanel panel = createCard();
        panel.setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("Nouveau message");
        title.setFont(new Font("Arial", Font.BOLD, 18));

        // Destinataires
        recipientList.setSelectionMode(
                ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
        );

        JScrollPane recipientsScroll =
                new JScrollPane(recipientList);

        recipientsScroll.setPreferredSize(new Dimension(250, 120));

        JButton selectAllButton =
                new JButton("Tous les administrateurs");

        selectAllButton.addActionListener(e -> {
            if (recipientModel.size() > 0) {
                recipientList.setSelectionInterval(
                        0, recipientModel.size() - 1
                );
            }
        });

        JButton clearButton =
                new JButton("Effacer la sélection");

        clearButton.addActionListener(e ->
                recipientList.clearSelection()
        );

        JPanel recipientButtons =
                new JPanel(new FlowLayout(FlowLayout.LEFT));

        recipientButtons.setOpaque(false);
        recipientButtons.add(selectAllButton);
        recipientButtons.add(clearButton);

        JPanel recipientSection =
                new JPanel(new BorderLayout(5, 5));

        recipientSection.setOpaque(false);
        recipientSection.add(
                new JLabel("Destinataires :"),
                BorderLayout.NORTH
        );
        recipientSection.add(
                recipientsScroll,
                BorderLayout.CENTER
        );
        recipientSection.add(
                recipientButtons,
                BorderLayout.SOUTH
        );

        // Champ Objet : correction principale
        JPanel subjectSection =
                new JPanel(new BorderLayout(5, 5));

        subjectSection.setOpaque(false);
        subjectSection.add(
                new JLabel("Objet :"),
                BorderLayout.NORTH
        );
        subjectSection.add(
                subjectField,
                BorderLayout.CENTER
        );

        subjectField.setPreferredSize(new Dimension(200, 32));

        // Corps du message
        bodyArea.setLineWrap(true);
        bodyArea.setWrapStyleWord(true);

        JScrollPane bodyScroll =
                new JScrollPane(bodyArea);

        JPanel bodySection =
                new JPanel(new BorderLayout(5, 5));

        bodySection.setOpaque(false);
        bodySection.add(
                new JLabel("Message :"),
                BorderLayout.NORTH
        );
        bodySection.add(
                bodyScroll,
                BorderLayout.CENTER
        );

        // Regrouper Objet et Message
        JPanel messageFields =
                new JPanel(new BorderLayout(10, 10));

        messageFields.setOpaque(false);
        messageFields.add(
                subjectSection,
                BorderLayout.NORTH
        );
        messageFields.add(
                bodySection,
                BorderLayout.CENTER
        );

        // Zone centrale
        JPanel center =
                new JPanel(new BorderLayout(10, 10));

        center.setOpaque(false);
        center.add(
                recipientSection,
                BorderLayout.NORTH
        );
        center.add(
                messageFields,
                BorderLayout.CENTER
        );

        // Bouton Envoyer
        JButton sendButton =
                new JButton("Envoyer le message");

        sendButton.addActionListener(e -> sendMessage());

        JPanel bottom =
                new JPanel(new FlowLayout(FlowLayout.RIGHT));

        bottom.setOpaque(false);
        bottom.add(sendButton);

        panel.add(title, BorderLayout.NORTH);
        panel.add(center, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createSentPanel() {

        JPanel panel = createCard();
        panel.setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("Messages envoyés");
        title.setFont(new Font("Arial", Font.BOLD, 18));

        sentModel.setColumns(
                new String[]{"ID", "Objet", "Date", "Destinataires"}
        );

        sentTable.setRowHeight(28);
        sentTable.setAutoResizeMode(
                JTable.AUTO_RESIZE_ALL_COLUMNS
        );

        JButton refreshButton = new JButton("Actualiser");
        refreshButton.addActionListener(e -> loadSentMessages());

        panel.add(title, BorderLayout.NORTH);
        panel.add(new JScrollPane(sentTable), BorderLayout.CENTER);
        panel.add(refreshButton, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createCard() {

        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));

        return panel;
    }

    private void loadAdministrators() {

        try {

            List<AppUser> users = userDao.findAllAdmins();

            administrators.clear();
            recipientModel.clear();

            for (AppUser admin : users) {

                if (!admin.isActive()) {
                    continue;
                }

                administrators.add(admin);

                recipientModel.addElement(
                        admin.getUsername()
                                + " (" + admin.getEmail() + ")"
                );
            }

        } catch (SQLException e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors du chargement des administrateurs : "
                            + e.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void sendMessage() {

        User currentUser = SessionManager.getCurrentUser();

        if (currentUser == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "Aucun utilisateur connecté."
            );
            return;
        }

        String subject = subjectField.getText().trim();
        String body = bodyArea.getText().trim();

        if (subject.isEmpty() || body.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez remplir l'objet et le message."
            );
            return;
        }

        List<Integer> recipientIds = new ArrayList<>();

        for (int index : recipientList.getSelectedIndices()) {
            recipientIds.add(
                    administrators.get(index).getId()
            );
        }

        if (recipientIds.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez sélectionner au moins un administrateur."
            );
            return;
        }

        try {

            int messageId = messageDao.sendMessage(
                    currentUser.id(),
                    subject,
                    body,
                    recipientIds
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Message n°" + messageId
                            + " envoyé avec succès !"
            );

            subjectField.setText("");
            bodyArea.setText("");
            recipientList.clearSelection();

            loadSentMessages();

        } catch (SQLException e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors de l'envoi : " + e.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void loadSentMessages() {

        User currentUser = SessionManager.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        try {

            sentModel.clearRows();

            List<String[]> messages =
                    messageDao.findSentMessages(currentUser.id());

            for (String[] message : messages) {

                sentModel.addRow(new Object[]{
                        message[0],
                        message[1],
                        message[3],
                        message[4]
                });
            }

        } catch (SQLException e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors du chargement des messages : "
                            + e.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static class DefaultTableModelWrapper
            extends javax.swing.table.DefaultTableModel {

        public void setColumns(String[] columns) {
            setColumnIdentifiers(columns);
        }

        public void clearRows() {
            setRowCount(0);
        }
    }
}

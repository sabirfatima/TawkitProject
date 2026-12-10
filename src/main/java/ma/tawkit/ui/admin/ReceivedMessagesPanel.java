
package ma.tawkit.ui.admin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.auth.User;
import ma.tawkit.dao.NationalMessageDao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.List;

public class ReceivedMessagesPanel extends JPanel {

    private final NationalMessageDao messageDao =
            new NationalMessageDao();

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{
                            "ID", "Objet", "Expéditeur", "Date", "Statut"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable messagesTable = new JTable(tableModel);

    public ReceivedMessagesPanel() {

        setLayout(new BorderLayout(15, 15));
        setBorder(new EmptyBorder(20, 20, 20, 20));
        setBackground(new Color(245, 247, 250));

        add(createHeader(), BorderLayout.NORTH);
        add(new JScrollPane(messagesTable), BorderLayout.CENTER);
        add(createBottom(), BorderLayout.SOUTH);

        messagesTable.setRowHeight(30);
        messagesTable.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        loadMessages();
    }

    private JPanel createHeader() {

        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        JLabel title = new JLabel("Messages reçus");
        title.setFont(new Font("Arial", Font.BOLD, 23));

        JLabel subtitle = new JLabel(
                "Consultez les messages envoyés par le SUPER_ADMIN"
        );
        subtitle.setForeground(Color.GRAY);

        JPanel texts = new JPanel(new GridLayout(2, 1, 0, 5));
        texts.setOpaque(false);
        texts.add(title);
        texts.add(subtitle);

        panel.add(texts, BorderLayout.WEST);

        return panel;
    }

    private JPanel createBottom() {

        JPanel panel = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 5)
        );

        panel.setOpaque(false);

        JButton openButton = new JButton("Ouvrir le message");
        JButton refreshButton = new JButton("Actualiser");

        openButton.addActionListener(e -> openSelectedMessage());
        refreshButton.addActionListener(e -> loadMessages());

        panel.add(openButton);
        panel.add(refreshButton);

        return panel;
    }

    private void loadMessages() {

        User currentUser = SessionManager.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        try {

            tableModel.setRowCount(0);

            List<String[]> messages =
                    messageDao.findReceivedMessages(currentUser.id());

            for (String[] message : messages) {

                String status = Boolean.parseBoolean(message[5])
                        ? "Lu"
                        : "Non lu";

                tableModel.addRow(new Object[]{
                        message[0],
                        message[1],
                        message[4],
                        message[3],
                        status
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

    private void openSelectedMessage() {

        int selectedRow = messagesTable.getSelectedRow();

        if (selectedRow == -1) {

            JOptionPane.showMessageDialog(
                    this,
                    "Veuillez sélectionner un message."
            );

            return;
        }

        int modelRow =
                messagesTable.convertRowIndexToModel(selectedRow);

        int messageId = Integer.parseInt(
                tableModel.getValueAt(modelRow, 0).toString()
        );

        String subject =
                tableModel.getValueAt(modelRow, 1).toString();

        String sender =
                tableModel.getValueAt(modelRow, 2).toString();

        User currentUser = SessionManager.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        try {

            List<String[]> messages =
                    messageDao.findReceivedMessages(currentUser.id());

            String[] selectedMessage = null;

            for (String[] message : messages) {

                if (Integer.parseInt(message[0]) == messageId) {
                    selectedMessage = message;
                    break;
                }
            }

            if (selectedMessage == null) {
                JOptionPane.showMessageDialog(
                        this,
                        "Message introuvable."
                );
                return;
            }

            String body = selectedMessage[2];
            String date = selectedMessage[3];

            JOptionPane.showMessageDialog(
                    this,
                    createMessageDetails(
                            subject, sender, date, body
                    ),
                    "Lecture du message",
                    JOptionPane.INFORMATION_MESSAGE
            );

            if (!Boolean.parseBoolean(selectedMessage[5])) {

                messageDao.markAsRead(
                        messageId,
                        currentUser.id()
                );
            }

            loadMessages();

        } catch (SQLException e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Erreur lors de l'ouverture du message : "
                            + e.getMessage(),
                    "Erreur",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private JPanel createMessageDetails(
            String subject,
            String sender,
            String date,
            String body
    ) {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setPreferredSize(new Dimension(400, 250));

        JPanel information = new JPanel(
                new GridLayout(3, 1, 5, 5)
        );

        information.add(new JLabel("Objet : " + subject));
        information.add(new JLabel("Expéditeur : " + sender));
        information.add(new JLabel("Date : " + date));

        JTextArea textArea = new JTextArea(body);
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setCaretPosition(0);

        panel.add(information, BorderLayout.NORTH);
        panel.add(new JScrollPane(textArea), BorderLayout.CENTER);

        return panel;
    }
}

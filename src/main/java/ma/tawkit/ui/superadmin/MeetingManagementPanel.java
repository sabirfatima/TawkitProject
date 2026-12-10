
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.dao.MeetingDao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class MeetingManagementPanel extends JPanel {

    private final MeetingDao meetingDao = new MeetingDao();

    private final Color green = new Color(35, 90, 70);
    private final Color background = new Color(245, 247, 246);

    private final JTextField meetingTitle = new JTextField();
    private final JTextField meetingDate = new JTextField();
    private final JTextField meetingLocation = new JTextField();
    private final JTextArea meetingDescription = new JTextArea(3, 20);

    private final DefaultTableModel meetingModel = new DefaultTableModel(
            new String[]{"ID", "Titre", "Description", "Date", "Lieu", "Statut", "Créé par"}, 0
    ) {
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable meetingTable = new JTable(meetingModel);

    private final DefaultTableModel participantModel = new DefaultTableModel(
            new String[]{"ID utilisateur", "Nom", "Présence"}, 0
    ) {
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable participantTable = new JTable(participantModel);

    private final JTextField decisionMeetingId = new JTextField();
    private final JTextField decisionTitle = new JTextField();
    private final JTextField decisionResponsible = new JTextField();
    private final JTextField decisionDueDate = new JTextField();
    private final JTextArea decisionDescription = new JTextArea(3, 20);

    private final DefaultTableModel decisionModel = new DefaultTableModel(
            new String[]{"ID", "ID réunion", "Réunion", "Décision", "Description",
                    "Responsable", "Échéance", "Statut"}, 0
    ) {
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable decisionTable = new JTable(decisionModel);

    public MeetingManagementPanel() {
        setLayout(new BorderLayout());
        setBackground(background);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Réunions", createMeetingsTab());
        tabs.addTab("Décisions", createDecisionsTab());

        add(tabs, BorderLayout.CENTER);

        loadMeetings();
        loadDecisions();
    }

    // ================= ONGLET REUNIONS =================

    private JPanel createMeetingsTab() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(background);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));

        JPanel form = new JPanel(new BorderLayout(10, 10));
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(15, 15, 15, 15));

        JLabel title = new JLabel("Organiser une réunion");
        title.setFont(new Font("Arial", Font.BOLD, 18));
        title.setForeground(green);

        JPanel fields = new JPanel(new GridLayout(0, 2, 10, 8));
        fields.setBackground(Color.WHITE);

        fields.add(new JLabel("Titre :"));
        fields.add(meetingTitle);

        fields.add(new JLabel("Date et heure (AAAA-MM-JJTHH:MM) :"));
        fields.add(meetingDate);

        fields.add(new JLabel("Lieu :"));
        fields.add(meetingLocation);

        fields.add(new JLabel("Description :"));
        fields.add(new JScrollPane(meetingDescription));

        JButton createButton = new JButton("Créer la réunion");
        createButton.addActionListener(e -> createMeeting());

        form.add(title, BorderLayout.NORTH);
        form.add(fields, BorderLayout.CENTER);
        form.add(createButton, BorderLayout.SOUTH);

        meetingTable.setRowHeight(25);
        meetingTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JScrollPane tableScroll = new JScrollPane(meetingTable);

        JButton refreshButton = new JButton("Actualiser les réunions");
        JButton addParticipantButton = new JButton("Ajouter un participant");
        JButton showParticipantsButton = new JButton("Voir les participants");
        JButton attendanceButton = new JButton("Modifier la présence");

        refreshButton.addActionListener(e -> loadMeetings());
        addParticipantButton.addActionListener(e -> addParticipant());
        showParticipantsButton.addActionListener(e -> loadParticipants());
        attendanceButton.addActionListener(e -> updateAttendance());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setBackground(background);
        actions.add(refreshButton);
        actions.add(addParticipantButton);
        actions.add(showParticipantsButton);
        actions.add(attendanceButton);

        JPanel participantsPanel = new JPanel(new BorderLayout(5, 5));
        participantsPanel.setBackground(background);
        participantsPanel.setBorder(new EmptyBorder(5, 0, 0, 0));

        JLabel participantsTitle = new JLabel("Participants de la réunion sélectionnée");
        participantsTitle.setFont(new Font("Arial", Font.BOLD, 14));

        participantTable.setRowHeight(23);

        participantsPanel.add(participantsTitle, BorderLayout.NORTH);
        participantsPanel.add(new JScrollPane(participantTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(background);
        bottom.add(actions, BorderLayout.NORTH);
        bottom.add(participantsPanel, BorderLayout.CENTER);

        panel.add(form, BorderLayout.NORTH);
        panel.add(tableScroll, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private void createMeeting() {

        String title = meetingTitle.getText().trim();
        String dateText = meetingDate.getText().trim();

        if (title.isEmpty() || dateText.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Le titre et la date sont obligatoires.");
            return;
        }

        try {
            LocalDateTime dateTime = LocalDateTime.parse(dateText);

            int userId = SessionManager.getCurrentUser().id();

            int id = meetingDao.createMeeting(
                    title,
                    meetingDescription.getText().trim(),
                    Timestamp.valueOf(dateTime),
                    meetingLocation.getText().trim(),
                    userId
            );

            JOptionPane.showMessageDialog(this,
                    "Réunion n°" + id + " créée avec succès !");

            meetingTitle.setText("");
            meetingDate.setText("");
            meetingLocation.setText("");
            meetingDescription.setText("");

            loadMeetings();

        } catch (java.time.format.DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this,
                    "Format incorrect. Exemple : 2026-11-25T14:30");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private int getSelectedMeetingId() {
        int row = meetingTable.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Sélectionne d'abord une réunion.");
            return -1;
        }

        return Integer.parseInt(meetingModel.getValueAt(row, 0).toString());
    }

    private void addParticipant() {

        int meetingId = getSelectedMeetingId();
        if (meetingId == -1) return;

        String input = JOptionPane.showInputDialog(
                this, "Entre l'ID de l'utilisateur à ajouter :");

        if (input == null || input.trim().isEmpty()) return;

        try {
            int userId = Integer.parseInt(input.trim());
            meetingDao.addParticipant(meetingId, userId);

            loadParticipants();

            JOptionPane.showMessageDialog(this,
                    "Participant ajouté à la réunion.");

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "L'ID doit être un nombre.");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void loadParticipants() {

        int meetingId = getSelectedMeetingId();
        if (meetingId == -1) return;

        try {
            participantModel.setRowCount(0);

            List<String[]> participants =
                    meetingDao.findParticipants(meetingId);

            for (String[] participant : participants) {
                participantModel.addRow(participant);
            }

        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void updateAttendance() {

        int meetingId = getSelectedMeetingId();
        if (meetingId == -1) return;

        int row = participantTable.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Sélectionne un participant.");
            return;
        }

        int userId = Integer.parseInt(
                participantModel.getValueAt(row, 0).toString());

        String[] statuses = {"EN_ATTENTE", "PRESENT", "ABSENT"};

        String status = (String) JOptionPane.showInputDialog(
                this,
                "Choisir le statut de présence :",
                "Présence",
                JOptionPane.QUESTION_MESSAGE,
                null,
                statuses,
                participantModel.getValueAt(row, 2)
        );

        if (status == null) return;

        try {
            meetingDao.updateAttendance(meetingId, userId, status);
            loadParticipants();

        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void loadMeetings() {

        try {
            meetingModel.setRowCount(0);

            List<String[]> meetings = meetingDao.findAllMeetings();

            for (String[] meeting : meetings) {
                meetingModel.addRow(meeting);
            }

        } catch (SQLException ex) {
            showError(ex);
        }
    }

    // ================= ONGLET DECISIONS =================

    private JPanel createDecisionsTab() {

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(background);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));

        JPanel form = new JPanel(new BorderLayout(10, 10));
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(15, 15, 15, 15));

        JLabel heading = new JLabel("Enregistrer une décision");
        heading.setFont(new Font("Arial", Font.BOLD, 18));
        heading.setForeground(green);

        JPanel fields = new JPanel(new GridLayout(0, 2, 10, 8));
        fields.setBackground(Color.WHITE);

        fields.add(new JLabel("ID de la réunion :"));
        fields.add(decisionMeetingId);

        fields.add(new JLabel("Titre de la décision :"));
        fields.add(decisionTitle);

        fields.add(new JLabel("ID du responsable (facultatif) :"));
        fields.add(decisionResponsible);

        fields.add(new JLabel("Échéance (AAAA-MM-JJ, facultative) :"));
        fields.add(decisionDueDate);

        fields.add(new JLabel("Description :"));
        fields.add(new JScrollPane(decisionDescription));

        JButton createButton = new JButton("Enregistrer la décision");
        createButton.addActionListener(e -> createDecision());

        form.add(heading, BorderLayout.NORTH);
        form.add(fields, BorderLayout.CENTER);
        form.add(createButton, BorderLayout.SOUTH);

        decisionTable.setRowHeight(25);
        decisionTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton refreshButton = new JButton("Actualiser");
        JButton statusButton = new JButton("Modifier le statut");

        refreshButton.addActionListener(e -> loadDecisions());
        statusButton.addActionListener(e -> updateDecisionStatus());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setBackground(background);
        actions.add(refreshButton);
        actions.add(statusButton);

        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(decisionTable), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);

        return panel;
    }

    private void createDecision() {

        String meetingText = decisionMeetingId.getText().trim();
        String title = decisionTitle.getText().trim();
        String responsibleText = decisionResponsible.getText().trim();
        String dueText = decisionDueDate.getText().trim();

        if (meetingText.isEmpty() || title.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "L'ID de la réunion et le titre sont obligatoires.");
            return;
        }

        try {
            int meetingId = Integer.parseInt(meetingText);

            Integer responsibleId = responsibleText.isEmpty()
                    ? null : Integer.parseInt(responsibleText);

            Date dueDate = dueText.isEmpty()
                    ? null : Date.valueOf(LocalDate.parse(dueText));

            int id = meetingDao.createDecision(
                    meetingId,
                    title,
                    decisionDescription.getText().trim(),
                    responsibleId,
                    dueDate
            );

            JOptionPane.showMessageDialog(this,
                    "Décision n°" + id + " enregistrée avec succès !");

            decisionMeetingId.setText("");
            decisionTitle.setText("");
            decisionResponsible.setText("");
            decisionDueDate.setText("");
            decisionDescription.setText("");

            loadDecisions();

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Les identifiants doivent être des nombres.");
        } catch (java.time.format.DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this,
                    "Format de date incorrect. Exemple : 2026-12-01");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void updateDecisionStatus() {

        int row = decisionTable.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Sélectionne une décision.");
            return;
        }

        int decisionId = Integer.parseInt(
                decisionModel.getValueAt(row, 0).toString());

        String[] statuses = {
                "EN_ATTENTE", "EN_COURS", "APPLIQUEE", "ANNULEE"
        };

        String status = (String) JOptionPane.showInputDialog(
                this,
                "Choisir le nouveau statut :",
                "Statut de la décision",
                JOptionPane.QUESTION_MESSAGE,
                null,
                statuses,
                decisionModel.getValueAt(row, 7)
        );

        if (status == null) return;

        try {
            meetingDao.updateDecisionStatus(decisionId, status);
            loadDecisions();

            JOptionPane.showMessageDialog(this,
                    "Statut de la décision modifié.");

        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void loadDecisions() {

        try {
            decisionModel.setRowCount(0);

            List<String[]> decisions = meetingDao.findAllDecisions();

            for (String[] decision : decisions) {
                decisionModel.addRow(decision);
            }

        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void showError(SQLException ex) {
        JOptionPane.showMessageDialog(
                this,
                "Erreur : " + ex.getMessage(),
                "Erreur base de données",
                JOptionPane.ERROR_MESSAGE
        );
    }
}

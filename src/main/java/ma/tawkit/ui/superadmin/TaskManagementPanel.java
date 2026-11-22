
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.SessionManager;
import ma.tawkit.dao.AdminTaskDao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class TaskManagementPanel extends JPanel {

    private final AdminTaskDao taskDao = new AdminTaskDao();

    private final JTextField titleField = new JTextField();
    private final JTextField assignedField = new JTextField();
    private final JTextField dueDateField = new JTextField();
    private final JTextArea descriptionArea = new JTextArea(3, 20);

    private final JComboBox<String> statusBox = new JComboBox<>(
            new String[]{"A_FAIRE", "EN_COURS", "TERMINEE", "ANNULEE"}
    );

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{
                    "ID", "Titre", "Description", "Responsable",
                    "Échéance", "Statut", "Créé par", "Date création"
            }, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable taskTable = new JTable(tableModel);

    public TaskManagementPanel() {
        setLayout(new BorderLayout(15, 15));
        setBorder(new EmptyBorder(20, 20, 20, 20));
        setBackground(new Color(245, 247, 246));

        add(createForm(), BorderLayout.NORTH);
        add(createTable(), BorderLayout.CENTER);
        add(createActions(), BorderLayout.SOUTH);

        loadTasks();
    }

    private JPanel createForm() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 222)),
                new EmptyBorder(15, 15, 15, 15)
        ));

        JLabel heading = new JLabel("Créer une nouvelle tâche");
        heading.setFont(new Font("SansSerif", Font.BOLD, 17));
        heading.setForeground(new Color(25, 65, 52));

        JPanel fields = new JPanel(new GridLayout(0, 2, 12, 10));
        fields.setBackground(Color.WHITE);

        fields.add(new JLabel("Titre :"));
        fields.add(titleField);

        fields.add(new JLabel("ID du responsable :"));
        fields.add(assignedField);

        fields.add(new JLabel("Échéance (AAAA-MM-JJ) :"));
        fields.add(dueDateField);

        fields.add(new JLabel("Description :"));

        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        fields.add(new JScrollPane(descriptionArea));

        fields.add(new JLabel("Statut initial :"));
        fields.add(statusBox);

        JButton createButton = new JButton("Créer la tâche");
        createButton.setBackground(new Color(25, 105, 75));
        createButton.setForeground(Color.WHITE);
        createButton.addActionListener(e -> createTask());

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setBackground(Color.WHITE);
        bottom.add(createButton);

        panel.add(heading, BorderLayout.NORTH);
        panel.add(fields, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private JScrollPane createTable() {
        taskTable.setRowHeight(28);
        taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskTable.getTableHeader().setReorderingAllowed(false);

        return new JScrollPane(taskTable);
    }

    private JPanel createActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        panel.setBackground(new Color(245, 247, 246));

        JButton updateButton = new JButton("Modifier le statut");
        JButton deleteButton = new JButton("Supprimer");
        JButton refreshButton = new JButton("Actualiser");

        updateButton.addActionListener(e -> updateStatus());
        deleteButton.addActionListener(e -> deleteTask());
        refreshButton.addActionListener(e -> loadTasks());

        panel.add(updateButton);
        panel.add(deleteButton);
        panel.add(refreshButton);

        return panel;
    }

    private void createTask() {
        String title = titleField.getText().trim();
        String description = descriptionArea.getText().trim();
        String assignedText = assignedField.getText().trim();
        String dueText = dueDateField.getText().trim();

        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le titre est obligatoire.");
            return;
        }

        try {
            Integer assignedTo = assignedText.isEmpty()
                    ? null : Integer.parseInt(assignedText);

            LocalDate dueDate = dueText.isEmpty()
                    ? null : LocalDate.parse(dueText);

            int currentUserId = SessionManager.getCurrentUser().id();

            int taskId = taskDao.createTask(
                    title,
                    description,
                    assignedTo,
                    currentUserId,
                    dueDate
            );

            JOptionPane.showMessageDialog(
                    this,
                    "Tâche n°" + taskId + " créée avec succès !"
            );

            titleField.setText("");
            descriptionArea.setText("");
            assignedField.setText("");
            dueDateField.setText("");

            loadTasks();

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "L'ID du responsable doit être un nombre.");
        } catch (java.time.format.DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Format de date incorrect. Exemple : 2026-12-01");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void updateStatus() {
        int row = taskTable.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Sélectionne une tâche.");
            return;
        }

        int taskId = Integer.parseInt(
                tableModel.getValueAt(row, 0).toString()
        );

        String[] statuses = {
                "A_FAIRE", "EN_COURS", "TERMINEE", "ANNULEE"
        };

        String selectedStatus = (String) JOptionPane.showInputDialog(
                this,
                "Choisir le nouveau statut :",
                "Modifier le statut",
                JOptionPane.QUESTION_MESSAGE,
                null,
                statuses,
                tableModel.getValueAt(row, 5)
        );

        if (selectedStatus == null) {
            return;
        }

        try {
            taskDao.updateTaskStatus(taskId, selectedStatus);
            loadTasks();
            JOptionPane.showMessageDialog(this, "Statut modifié avec succès.");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void deleteTask() {
        int row = taskTable.getSelectedRow();

        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Sélectionne une tâche.");
            return;
        }

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment supprimer cette tâche ?",
                "Confirmation",
                JOptionPane.YES_NO_OPTION
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        int taskId = Integer.parseInt(
                tableModel.getValueAt(row, 0).toString()
        );

        try {
            taskDao.deleteTask(taskId);
            loadTasks();
            JOptionPane.showMessageDialog(this, "Tâche supprimée.");
        } catch (SQLException ex) {
            showError(ex);
        }
    }

    private void loadTasks() {
        try {
            tableModel.setRowCount(0);

            List<String[]> tasks = taskDao.findAllTasks();

            for (String[] task : tasks) {
                tableModel.addRow(task);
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

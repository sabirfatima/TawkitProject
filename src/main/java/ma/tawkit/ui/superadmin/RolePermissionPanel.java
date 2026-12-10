
package ma.tawkit.ui.superadmin;

import ma.tawkit.auth.Role;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class RolePermissionPanel extends JPanel {

    private final Color background = new Color(245, 247, 250);
    private final Color surface = Color.WHITE;

    public RolePermissionPanel() {
        setLayout(new BorderLayout(15, 15));
        setBackground(background);
        setBorder(new EmptyBorder(20, 20, 20, 20));

        JLabel title = new JLabel("Gestion des rôles et permissions");
        title.setFont(new Font("Arial", Font.BOLD, 23));

        JLabel subtitle = new JLabel(
                "Consultation des niveaux d'accès de Tawkit."
        );

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(background);

        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(subtitle);

        add(header, BorderLayout.NORTH);

        String[] columns = {
                "Permission",
                "SUPER_ADMIN",
                "ADMIN",
                "USER"
        };

        Object[][] data = {
                {"Consulter le tableau de bord", "Oui", "Oui", "Oui"},
                {"Gérer les administrateurs", "Oui", "Non", "Non"},
                {"Gérer les utilisateurs", "Oui", "Oui", "Non"},
                {"Gérer les pays et villes", "Oui", "Oui", "Non"},
                {"Gérer les jours fériés", "Oui", "Oui", "Non"},
                {"Gérer les récitateurs", "Oui", "Oui", "Non"},
                {"Gérer le contenu religieux", "Oui", "Oui", "Non"},
                {"Gérer les annonces", "Oui", "Oui", "Non"},
                {"Consulter le journal global", "Oui", "Non", "Non"},
                {"Gérer les paramètres nationaux", "Oui", "Non", "Non"},
                {"Gérer les rôles", "Oui", "Non", "Non"}
        };

        JTable table = new JTable(data, columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table.setRowHeight(35);
        table.setFont(new Font("Arial", Font.PLAIN, 13));
        table.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 13)
        );

        table.setSelectionBackground(new Color(220, 230, 245));

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(
                BorderFactory.createLineBorder(new Color(220, 225, 230))
        );

        add(scrollPane, BorderLayout.CENTER);

        JLabel info = new JLabel(
                "Rôles disponibles : SUPER_ADMIN, ADMIN et USER."
        );
        info.setBorder(new EmptyBorder(10, 0, 0, 0));

        add(info, BorderLayout.SOUTH);
    }
}

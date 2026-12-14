
package ma.tawkit.ui.superadmin;

import ma.tawkit.ui.admin.SettingsManagementPanel;

public class SuperAdminSettingsPanel extends SettingsManagementPanel {

    public SuperAdminSettingsPanel() {
        super(true); // horaires de prière et calendrier hijri ont leurs propres écrans
    }
}


package ma.tawkit.ui.base;

import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.Toolkit;

public class BaseFrame extends JFrame {

    public BaseFrame(String title) {
        super(title);

        initializeFrame();
    }

    private void initializeFrame() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        setMinimumSize(new Dimension(800, 600));
        setSize(1100, 700);

        setLocationRelativeTo(null);

        getContentPane().setBackground(
                ThemeManager.getColor("background")
        );
    }

    /**
     * Refreshes the frame after a theme change.
     */
    public void refreshTheme() {
        SwingUtilities.updateComponentTreeUI(this);

        getContentPane().setBackground(
                ThemeManager.getColor("background")
        );

        repaint();
    }

    /**
     * Sets the application window icon.
     */
    public void setAppIcon(String resourcePath) {
        java.net.URL iconURL =
                getClass().getResource(resourcePath);

        if (iconURL != null) {
            Image icon = Toolkit.getDefaultToolkit()
                    .getImage(iconURL);

            setIconImage(icon);
        }
    }
}

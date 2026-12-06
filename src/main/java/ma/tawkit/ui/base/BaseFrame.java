package ma.tawkit.ui.base;

import ma.tawkit.chatbot.ChatbotOverlay;
import ma.tawkit.chatbot.TafsirService;
import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.Toolkit;
import java.util.function.Supplier;

public class BaseFrame extends JFrame {

    private ChatbotOverlay chatbot;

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
     * Adds the floating Quran tafsir chatbot on top of this window.
     * Call it once, from the frame that contains the pages.
     * If anything fails, the app keeps working without the chatbot.
     */
    public void installChatbot(Supplier<String> lang) {
        if (chatbot != null) {
            return; // already installed
        }
        try {
            TafsirService tafsir = new TafsirService(TafsirService.apiKeyFromEnv(), lang);
            chatbot = ChatbotOverlay.install(this, tafsir, lang);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Call this when the user changes the app language.
     */
    public void onChatbotLanguageChanged() {
        if (chatbot != null) {
            chatbot.onLanguageChanged();
        }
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
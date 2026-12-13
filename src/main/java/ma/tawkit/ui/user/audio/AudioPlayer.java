package ma.tawkit.ui.user.audio;

import javazoom.jl.player.Player;

import javax.swing.SwingUtilities;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.util.List;
import java.util.function.Consumer;

/** Un seul lecteur MP3 pour toute l'application (Coran et adhan) : un nouveau son coupe l'ancien. */
public final class AudioPlayer {

    private static int session = 0;        // change à chaque play/stop
    private static Player current;

    private AudioPlayer() { }

    /**
     * Lit les adresses MP3 (https:, file: ou jar:) l'une après l'autre, en arrière-plan.
     * onEnd reçoit null si tout s'est bien passé (ou si on a arrêté), sinon le message d'erreur.
     */
    public static void play(List<String> urls, Consumer<String> onEnd) {
        final int mine;
        synchronized (AudioPlayer.class) {
            stop();
            mine = session;
        }
        Thread t = new Thread(() -> {
            String error = null;
            try {
                for (String url : urls) {
                    URLConnection c = URI.create(url).toURL().openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(15000);
                    c.setRequestProperty("User-Agent", "Tawkit/1.0");
                    try (InputStream in = new BufferedInputStream(c.getInputStream())) {
                        Player p = new Player(in);
                        synchronized (AudioPlayer.class) {
                            if (mine != session) break;
                            current = p;
                        }
                        p.play();
                        p.close();
                    }
                    synchronized (AudioPlayer.class) {
                        if (mine != session) break;
                    }
                }
            } catch (Exception e) {
                synchronized (AudioPlayer.class) {
                    if (mine == session) error = e.getMessage();
                }
            }
            String result = error;
            if (onEnd != null) SwingUtilities.invokeLater(() -> onEnd.accept(result));
        }, "tawkit-audio");
        t.setDaemon(true);
        t.start();
    }

    public static synchronized void stop() {
        session++;
        if (current != null) {
            current.close();
            current = null;
        }
    }
}
